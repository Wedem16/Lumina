package com.example.camera

import android.content.Context
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.luminaPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lumina_camera_prefs"
)

data class PersistedCameraPrefs(
    val filterId: String = FilterPreset.ORIGINAL.id,
    val filterIntensity: Float = 0.85f,
    val aspectRatioName: String = CameraAspectRatio.RATIO_4_3.name,
    val videoResolutionName: String = VideoResolution.UHD_4K.name,
    val proResolutionName: String = ProResolution.MAX_12MP.name,
    val videoFpsName: String = VideoFpsOption.FPS_60.name,
    val videoHdrName: String = VideoHdrMode.SDR.name,
    val rawPhotoEnabled: Boolean = false,
    val rawVideoEnabled: Boolean = false,
    val stabilizationName: String = StabilizationMode.EIS_OIS.name,
    val gridEnabled: Boolean = true,
    val levelEnabled: Boolean = true,
    val mirrorFrontCamera: Boolean = true,
    val micEnabled: Boolean = true,
    val lastPhotoUri: Uri? = null,
)

class CameraPreferences(private val context: Context) {

    private object Keys {
        val FILTER_ID = stringPreferencesKey("filter_id")
        val FILTER_INTENSITY = floatPreferencesKey("filter_intensity")
        val ASPECT_RATIO = stringPreferencesKey("aspect_ratio")
        val VIDEO_RESOLUTION = stringPreferencesKey("video_resolution")
        val PRO_RESOLUTION = stringPreferencesKey("pro_resolution")
        val VIDEO_FPS = stringPreferencesKey("video_fps")
        val VIDEO_HDR = stringPreferencesKey("video_hdr")
        val RAW_PHOTO = booleanPreferencesKey("raw_photo")
        val RAW_VIDEO = booleanPreferencesKey("raw_video")
        val STABILIZATION = stringPreferencesKey("stabilization")
        val GRID_ENABLED = booleanPreferencesKey("grid_enabled")
        val LEVEL_ENABLED = booleanPreferencesKey("level_enabled")
        val MIRROR_FRONT = booleanPreferencesKey("mirror_front")
        val MIC_ENABLED = booleanPreferencesKey("mic_enabled")
        val LAST_PHOTO_URI = stringPreferencesKey("last_photo_uri")
    }

    val prefsFlow: Flow<PersistedCameraPrefs> = context.luminaPrefsDataStore.data.map { prefs ->
        PersistedCameraPrefs(
            filterId = prefs[Keys.FILTER_ID] ?: FilterPreset.ORIGINAL.id,
            filterIntensity = prefs[Keys.FILTER_INTENSITY] ?: 0.85f,
            aspectRatioName = prefs[Keys.ASPECT_RATIO] ?: CameraAspectRatio.RATIO_4_3.name,
            videoResolutionName = prefs[Keys.VIDEO_RESOLUTION] ?: VideoResolution.UHD_4K.name,
            proResolutionName = prefs[Keys.PRO_RESOLUTION] ?: ProResolution.MAX_12MP.name,
            videoFpsName = prefs[Keys.VIDEO_FPS] ?: VideoFpsOption.FPS_60.name,
            videoHdrName = prefs[Keys.VIDEO_HDR] ?: VideoHdrMode.SDR.name,
            rawPhotoEnabled = prefs[Keys.RAW_PHOTO] ?: false,
            rawVideoEnabled = prefs[Keys.RAW_VIDEO] ?: false,
            stabilizationName = prefs[Keys.STABILIZATION] ?: StabilizationMode.EIS_OIS.name,
            gridEnabled = prefs[Keys.GRID_ENABLED] ?: true,
            levelEnabled = prefs[Keys.LEVEL_ENABLED] ?: true,
            mirrorFrontCamera = prefs[Keys.MIRROR_FRONT] ?: true,
            micEnabled = prefs[Keys.MIC_ENABLED] ?: true,
            lastPhotoUri = prefs[Keys.LAST_PHOTO_URI]?.let { runCatching { Uri.parse(it) }.getOrNull() },
        )
    }

    suspend fun saveFilter(preset: FilterPreset, intensity: Float) {
        context.luminaPrefsDataStore.edit {
            it[Keys.FILTER_ID] = preset.id
            it[Keys.FILTER_INTENSITY] = intensity
        }
    }

    suspend fun saveAspectRatio(ratio: CameraAspectRatio) {
        context.luminaPrefsDataStore.edit { it[Keys.ASPECT_RATIO] = ratio.name }
    }

    suspend fun saveVideoResolution(res: VideoResolution) {
        context.luminaPrefsDataStore.edit { it[Keys.VIDEO_RESOLUTION] = res.name }
    }

    suspend fun saveProResolution(res: ProResolution) {
        context.luminaPrefsDataStore.edit { it[Keys.PRO_RESOLUTION] = res.name }
    }

    suspend fun saveVideoFps(fps: VideoFpsOption) {
        context.luminaPrefsDataStore.edit { it[Keys.VIDEO_FPS] = fps.name }
    }

    suspend fun saveVideoHdr(mode: VideoHdrMode) {
        context.luminaPrefsDataStore.edit { it[Keys.VIDEO_HDR] = mode.name }
    }

    suspend fun saveRawPhoto(enabled: Boolean) {
        context.luminaPrefsDataStore.edit { it[Keys.RAW_PHOTO] = enabled }
    }

    suspend fun saveRawVideo(enabled: Boolean) {
        context.luminaPrefsDataStore.edit { it[Keys.RAW_VIDEO] = enabled }
    }

    suspend fun saveStabilization(mode: StabilizationMode) {
        context.luminaPrefsDataStore.edit { it[Keys.STABILIZATION] = mode.name }
    }

    suspend fun saveGridEnabled(enabled: Boolean) {
        context.luminaPrefsDataStore.edit { it[Keys.GRID_ENABLED] = enabled }
    }

    suspend fun saveLevelEnabled(enabled: Boolean) {
        context.luminaPrefsDataStore.edit { it[Keys.LEVEL_ENABLED] = enabled }
    }

    suspend fun saveMirrorFront(mirror: Boolean) {
        context.luminaPrefsDataStore.edit { it[Keys.MIRROR_FRONT] = mirror }
    }

    suspend fun saveMicEnabled(enabled: Boolean) {
        context.luminaPrefsDataStore.edit { it[Keys.MIC_ENABLED] = enabled }
    }

    suspend fun saveLastPhotoUri(uri: Uri?) {
        context.luminaPrefsDataStore.edit {
            if (uri != null) {
                it[Keys.LAST_PHOTO_URI] = uri.toString()
            } else {
                it.remove(Keys.LAST_PHOTO_URI)
            }
        }
    }
}
