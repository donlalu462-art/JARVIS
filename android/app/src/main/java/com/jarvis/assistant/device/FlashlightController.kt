package com.jarvis.assistant.device

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class FlashlightController(private val context: Context) {

    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private val _isSupported = MutableStateFlow(checkSupport())
    val isSupported: StateFlow<Boolean> = _isSupported.asStateFlow()

    private val _isTorchOn = MutableStateFlow(false)
    val isTorchOn: StateFlow<Boolean> = _isTorchOn.asStateFlow()

    private var torchCameraId: String? = findFlashCameraId()

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == torchCameraId) {
                _isTorchOn.value = enabled
            }
        }
    }

    init {
        if (_isSupported.value) {
            runCatching {
                cameraManager.registerTorchCallback(torchCallback, Handler(Looper.getMainLooper()))
            }
        }
    }

    private fun checkSupport(): Boolean {
        return context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH) &&
            findFlashCameraId() != null
    }

    private fun findFlashCameraId(): String? {
        return runCatching {
            cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val lensFacing = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlash && lensFacing == CameraCharacteristics.LENS_FACING_BACK
            } ?: cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
    }

    fun setTorch(enable: Boolean): Result<Boolean> {
        val camId = torchCameraId ?: findFlashCameraId()?.also { torchCameraId = it }
        if (!_isSupported.value || camId == null) {
            return Result.failure(UnsupportedOperationException("Is device par flashlight available nahi hai."))
        }

        return runCatching {
            cameraManager.setTorchMode(camId, enable)
            _isTorchOn.value = enable
            enable
        }
    }

    fun release() {
        runCatching {
            cameraManager.unregisterTorchCallback(torchCallback)
        }
    }
}
