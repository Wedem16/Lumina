package com.example.camera

import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.Handler
import android.os.Looper
import android.util.Size
import android.view.Surface
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.Executors
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.max

/**
 * High-performance OpenGL ES 2.0 renderer for real-time 60fps filtered CameraX preview.
 *
 * Renders the camera SurfaceTexture using the exact same 4x5 color matrix, vignette, and
 * soft bloom uniforms used during full-resolution JPEG capture. Also captures a tiny
 * unfiltered snapshot into an offscreen FBO (only when the filter strip is open) so every
 * filter swatch in the carousel shows an authentic live preview without double-filtering.
 */
class FilteredCameraRenderer(
    private val glSurfaceView: GLSurfaceView,
    private val onLiveThumbnail: (Bitmap) -> Unit,
) : GLSurfaceView.Renderer, Preview.SurfaceProvider {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val surfaceExecutor = Executors.newSingleThreadExecutor()

    private var program = 0
    private var oesTextureId = 0
    private var surfaceTexture: SurfaceTexture? = null
    private var cameraSurface: Surface? = null

    private var viewWidth = 1
    private var viewHeight = 1
    private var bufferWidth = 1080
    private var bufferHeight = 1440

    private val stMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val vertexBuffer: FloatBuffer
    private val texCoordBuffer: FloatBuffer

    // Uniform / attribute handles
    private var aPositionHandle = -1
    private var aTexCoordHandle = -1
    private var uMvpMatrixHandle = -1
    private var uStMatrixHandle = -1
    private var uColorMatHandle = -1
    private var uColorOffsetHandle = -1
    private var uVignetteHandle = -1
    private var uGlowHandle = -1
    private var uMirrorXHandle = -1
    private var uGlowTintHandle = -1
    private var uTextureHandle = -1

    // Offscreen FBO for clean unfiltered mini-thumbnails
    private var thumbFbo = 0
    private var thumbTex = 0
    private var thumbBuffer: ByteBuffer? = null
    private var lastThumbCaptureMs = 0L
    @Volatile private var wantsLiveThumbnails = false

    // Filter state (updated atomically from UI thread)
    @Volatile private var currentMat4 = identityMat4()
    @Volatile private var currentOffset = floatArrayOf(0f, 0f, 0f, 0f)
    @Volatile private var currentVignette = 0f
    @Volatile private var currentGlow = 0f
    @Volatile private var currentGlowTint = floatArrayOf(1f, 0.96f, 0.93f)
    @Volatile private var mirrorPreviewX = false
    @Volatile private var frameAvailable = false

    // Pending SurfaceRequest if camera binds before GL context is created
    @Volatile private var pendingRequest: SurfaceRequest? = null

    init {
        val vertices = floatArrayOf(
            -1f, -1f,
            1f, -1f,
            -1f, 1f,
            1f, 1f,
        )
        val texCoords = floatArrayOf(
            0f, 0f,
            1f, 0f,
            0f, 1f,
            1f, 1f,
        )
        vertexBuffer = ByteBuffer.allocateDirect(vertices.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(vertices)
        vertexBuffer.position(0)

        texCoordBuffer = ByteBuffer.allocateDirect(texCoords.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(texCoords)
        texCoordBuffer.position(0)

        Matrix.setIdentityM(stMatrix, 0)
        Matrix.setIdentityM(mvpMatrix, 0)
    }

    fun updateFilter(
        preset: FilterPreset,
        intensity: Float,
        isPortraitMode: Boolean,
        mirrorFront: Boolean,
        isFrontCamera: Boolean,
    ) {
        val cm = FilterMath.buildColorMatrix(preset, intensity, isPortraitBoost = isPortraitMode)
        val (mat4, offset) = FilterMath.toGlUniforms(cm)
        currentMat4 = mat4
        currentOffset = offset
        currentVignette = FilterMath.vignetteStrength(preset, intensity, isPortraitMode)
        currentGlow = FilterMath.glowStrength(preset, intensity)
        currentGlowTint = if (preset == FilterPreset.GOLDEN) {
            floatArrayOf(1f, 0.88f, 0.66f)
        } else {
            floatArrayOf(1f, 0.96f, 0.93f)
        }
        // CameraX Preview SurfaceTexture is already mirrored for front camera in most cases;
        // toggle relative to default when user flips "Mirror Front Camera" off.
        mirrorPreviewX = isFrontCamera && !mirrorFront
        glSurfaceView.requestRender()
    }

    fun setLiveThumbnailsEnabled(enabled: Boolean) {
        wantsLiveThumbnails = enabled
    }

    override fun onSurfaceRequested(request: SurfaceRequest) {
        glSurfaceView.queueEvent {
            if (oesTextureId == 0) {
                pendingRequest = request
                return@queueEvent
            }
            provideSurfaceInternal(request)
        }
    }

    private fun provideSurfaceInternal(request: SurfaceRequest) {
        val resolution: Size = request.resolution
        bufferWidth = resolution.width
        bufferHeight = resolution.height
        updateMvpMatrix()

        val st = surfaceTexture ?: run {
            request.willNotProvideSurface()
            return
        }
        st.setDefaultBufferSize(resolution.width, resolution.height)
        cameraSurface?.release()
        val surface = Surface(st)
        cameraSurface = surface

        request.provideSurface(surface, surfaceExecutor) {
            surface.release()
            if (cameraSurface === surface) {
                cameraSurface = null
            }
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        program = createProgram(VERTEX_SHADER, FRAGMENT_SHADER)

        aPositionHandle = GLES20.glGetAttribLocation(program, "aPosition")
        aTexCoordHandle = GLES20.glGetAttribLocation(program, "aTexCoord")
        uMvpMatrixHandle = GLES20.glGetUniformLocation(program, "uMvpMatrix")
        uStMatrixHandle = GLES20.glGetUniformLocation(program, "uStMatrix")
        uColorMatHandle = GLES20.glGetUniformLocation(program, "uColorMat")
        uColorOffsetHandle = GLES20.glGetUniformLocation(program, "uColorOffset")
        uVignetteHandle = GLES20.glGetUniformLocation(program, "uVignette")
        uGlowHandle = GLES20.glGetUniformLocation(program, "uGlow")
        uGlowTintHandle = GLES20.glGetUniformLocation(program, "uGlowTint")
        uMirrorXHandle = GLES20.glGetUniformLocation(program, "uMirrorX")
        uTextureHandle = GLES20.glGetUniformLocation(program, "uTexture")

        val texIds = IntArray(1)
        GLES20.glGenTextures(1, texIds, 0)
        oesTextureId = texIds[0]
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTextureId)
        GLES20.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES20.GL_TEXTURE_MIN_FILTER,
            GLES20.GL_LINEAR,
        )
        GLES20.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES20.GL_TEXTURE_MAG_FILTER,
            GLES20.GL_LINEAR,
        )
        GLES20.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES20.GL_TEXTURE_WRAP_S,
            GLES20.GL_CLAMP_TO_EDGE,
        )
        GLES20.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES20.GL_TEXTURE_WRAP_T,
            GLES20.GL_CLAMP_TO_EDGE,
        )

        surfaceTexture = SurfaceTexture(oesTextureId).apply {
            setOnFrameAvailableListener {
                frameAvailable = true
                glSurfaceView.requestRender()
            }
        }

        setupThumbnailFbo()

        pendingRequest?.let { req ->
            pendingRequest = null
            provideSurfaceInternal(req)
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewWidth = max(1, width)
        viewHeight = max(1, height)
        GLES20.glViewport(0, 0, viewWidth, viewHeight)
        updateMvpMatrix()
    }

    override fun onDrawFrame(gl: GL10?) {
        val st = surfaceTexture ?: return
        if (frameAvailable) {
            frameAvailable = false
            try {
                st.updateTexImage()
                st.getTransformMatrix(stMatrix)
            } catch (_: Exception) {
                return
            }
        }

        // Capture a clean unfiltered thumbnail offscreen if the filter carousel is open
        val now = System.currentTimeMillis()
        if (wantsLiveThumbnails && thumbFbo != 0 && now - lastThumbCaptureMs > 380L) {
            lastThumbCaptureMs = now
            captureUnfilteredThumbnail()
        }

        // Main screen filtered pass
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glViewport(0, 0, viewWidth, viewHeight)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        drawQuad(
            mat4 = currentMat4,
            offset = currentOffset,
            vignette = currentVignette,
            glow = currentGlow,
            glowTint = currentGlowTint,
            mvp = mvpMatrix,
            mirrorX = if (mirrorPreviewX) 1f else 0f,
        )
    }

    private fun drawQuad(
        mat4: FloatArray,
        offset: FloatArray,
        vignette: Float,
        glow: Float,
        glowTint: FloatArray,
        mvp: FloatArray,
        mirrorX: Float,
    ) {
        GLES20.glUseProgram(program)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTextureId)
        GLES20.glUniform1i(uTextureHandle, 0)

        GLES20.glUniformMatrix4fv(uMvpMatrixHandle, 1, false, mvp, 0)
        GLES20.glUniformMatrix4fv(uStMatrixHandle, 1, false, stMatrix, 0)
        GLES20.glUniformMatrix4fv(uColorMatHandle, 1, false, mat4, 0)
        GLES20.glUniform4fv(uColorOffsetHandle, 1, offset, 0)
        GLES20.glUniform1f(uVignetteHandle, vignette)
        GLES20.glUniform1f(uGlowHandle, glow)
        GLES20.glUniform3fv(uGlowTintHandle, 1, glowTint, 0)
        GLES20.glUniform1f(uMirrorXHandle, mirrorX)

        vertexBuffer.position(0)
        GLES20.glEnableVertexAttribArray(aPositionHandle)
        GLES20.glVertexAttribPointer(aPositionHandle, 2, GLES20.GL_FLOAT, false, 0, vertexBuffer)

        texCoordBuffer.position(0)
        GLES20.glEnableVertexAttribArray(aTexCoordHandle)
        GLES20.glVertexAttribPointer(aTexCoordHandle, 2, GLES20.GL_FLOAT, false, 0, texCoordBuffer)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        GLES20.glDisableVertexAttribArray(aPositionHandle)
        GLES20.glDisableVertexAttribArray(aTexCoordHandle)
    }

    private fun setupThumbnailFbo() {
        val fbos = IntArray(1)
        val texs = IntArray(1)
        GLES20.glGenFramebuffers(1, fbos, 0)
        GLES20.glGenTextures(1, texs, 0)
        thumbFbo = fbos[0]
        thumbTex = texs[0]

        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, thumbTex)
        GLES20.glTexImage2D(
            GLES20.GL_TEXTURE_2D,
            0,
            GLES20.GL_RGBA,
            THUMB_SIZE,
            THUMB_SIZE,
            0,
            GLES20.GL_RGBA,
            GLES20.GL_UNSIGNED_BYTE,
            null,
        )
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)

        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, thumbFbo)
        GLES20.glFramebufferTexture2D(
            GLES20.GL_FRAMEBUFFER,
            GLES20.GL_COLOR_ATTACHMENT0,
            GLES20.GL_TEXTURE_2D,
            thumbTex,
            0,
        )
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)

        thumbBuffer = ByteBuffer.allocateDirect(THUMB_SIZE * THUMB_SIZE * 4)
            .order(ByteOrder.nativeOrder())
    }

    private fun captureUnfilteredThumbnail() {
        val buf = thumbBuffer ?: return
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, thumbFbo)
        GLES20.glViewport(0, 0, THUMB_SIZE, THUMB_SIZE)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        val flipMvp = FloatArray(16)
        Matrix.setIdentityM(flipMvp, 0)
        // Flip Y so Bitmap pixels come out upright after glReadPixels
        Matrix.scaleM(flipMvp, 0, 1f, -1f, 1f)

        drawQuad(
            mat4 = IDENTITY_MAT4,
            offset = ZERO_OFFSET,
            vignette = 0f,
            glow = 0f,
            glowTint = WHITE_TINT,
            mvp = flipMvp,
            mirrorX = if (mirrorPreviewX) 1f else 0f,
        )

        buf.position(0)
        GLES20.glReadPixels(
            0,
            0,
            THUMB_SIZE,
            THUMB_SIZE,
            GLES20.GL_RGBA,
            GLES20.GL_UNSIGNED_BYTE,
            buf,
        )
        buf.position(0)

        val bitmap = Bitmap.createBitmap(THUMB_SIZE, THUMB_SIZE, Bitmap.Config.ARGB_8888)
        bitmap.copyPixelsFromBuffer(buf)
        mainHandler.post { onLiveThumbnail(bitmap) }
    }

    private fun updateMvpMatrix() {
        Matrix.setIdentityM(mvpMatrix, 0)
        if (viewWidth <= 0 || viewHeight <= 0 || bufferWidth <= 0 || bufferHeight <= 0) return

        // Camera buffers are typically landscape (e.g., 1920x1440), while portrait views are tall.
        val isViewPortrait = viewHeight > viewWidth
        val srcW = if (isViewPortrait && bufferWidth > bufferHeight) bufferHeight.toFloat() else bufferWidth.toFloat()
        val srcH = if (isViewPortrait && bufferWidth > bufferHeight) bufferWidth.toFloat() else bufferHeight.toFloat()

        val viewAspect = viewWidth.toFloat() / viewHeight.toFloat()
        val srcAspect = srcW / srcH

        // Center-crop camera buffer cleanly inside the viewfinder bounds
        var scaleX = 1f
        var scaleY = 1f
        if (srcAspect > viewAspect) {
            scaleX = srcAspect / viewAspect
        } else {
            scaleY = viewAspect / srcAspect
        }
        Matrix.scaleM(mvpMatrix, 0, scaleX, scaleY, 1f)
    }

    fun release() {
        glSurfaceView.queueEvent {
            runCatching { cameraSurface?.release() }
            cameraSurface = null
            runCatching { surfaceTexture?.release() }
            surfaceTexture = null
            if (program != 0) {
                GLES20.glDeleteProgram(program)
                program = 0
            }
            if (oesTextureId != 0) {
                GLES20.glDeleteTextures(1, intArrayOf(oesTextureId), 0)
                oesTextureId = 0
            }
            if (thumbFbo != 0) {
                GLES20.glDeleteFramebuffers(1, intArrayOf(thumbFbo), 0)
                thumbFbo = 0
            }
            if (thumbTex != 0) {
                GLES20.glDeleteTextures(1, intArrayOf(thumbTex), 0)
                thumbTex = 0
            }
            surfaceExecutor.shutdown()
        }
    }

    private fun createProgram(vertexSource: String, fragmentSource: String): Int {
        val vShader = loadShader(GLES20.GL_VERTEX_SHADER, vertexSource)
        val fShader = loadShader(GLES20.GL_FRAGMENT_SHADER, fragmentSource)
        return GLES20.glCreateProgram().also { prog ->
            GLES20.glAttachShader(prog, vShader)
            GLES20.glAttachShader(prog, fShader)
            GLES20.glLinkProgram(prog)
            GLES20.glDeleteShader(vShader)
            GLES20.glDeleteShader(fShader)
        }
    }

    private fun loadShader(type: Int, code: String): Int {
        return GLES20.glCreateShader(type).also { shader ->
            GLES20.glShaderSource(shader, code)
            GLES20.glCompileShader(shader)
        }
    }

    companion object {
        private const val THUMB_SIZE = 144

        private val IDENTITY_MAT4 = identityMat4()
        private val ZERO_OFFSET = floatArrayOf(0f, 0f, 0f, 0f)
        private val WHITE_TINT = floatArrayOf(1f, 1f, 1f)

        private fun identityMat4(): FloatArray = floatArrayOf(
            1f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f,
            0f, 0f, 1f, 0f,
            0f, 0f, 0f, 1f,
        )

        private const val VERTEX_SHADER = """
            attribute vec4 aPosition;
            attribute vec2 aTexCoord;
            uniform mat4 uMvpMatrix;
            uniform mat4 uStMatrix;
            uniform float uMirrorX;
            varying vec2 vTexCoord;
            varying vec2 vScreenUv;
            void main() {
                gl_Position = uMvpMatrix * aPosition;
                vec2 uv = aTexCoord;
                if (uMirrorX > 0.5) {
                    uv.x = 1.0 - uv.x;
                }
                vTexCoord = (uStMatrix * vec4(uv, 0.0, 1.0)).xy;
                vScreenUv = aTexCoord;
            }
        """

        private const val FRAGMENT_SHADER = """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            varying vec2 vTexCoord;
            varying vec2 vScreenUv;
            uniform samplerExternalOES uTexture;
            uniform mat4 uColorMat;
            uniform vec4 uColorOffset;
            uniform float uVignette;
            uniform float uGlow;
            uniform vec3 uGlowTint;
            void main() {
                vec4 src = texture2D(uTexture, vTexCoord);
                vec3 col = (uColorMat * vec4(src.rgb, 1.0)).rgb + uColorOffset.rgb;
                col = clamp(col, 0.0, 1.0);

                if (uGlow > 0.01) {
                    float gd = length(vScreenUv - vec2(0.5, 0.55));
                    float gMask = clamp(1.0 - gd / 0.78, 0.0, 1.0);
                    float gAlpha = gMask * min(1.0, uGlow) * 0.165;
                    col = mix(col, uGlowTint, gAlpha);
                }

                if (uVignette > 0.01) {
                    float d = length(vScreenUv - vec2(0.5, 0.5));
                    float vMask = smoothstep(0.32, 0.78, d);
                    float vAlpha = vMask * min(0.85, uVignette) * 0.82;
                    col *= (1.0 - vAlpha);
                }

                gl_FragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
            }
        """
    }
}
