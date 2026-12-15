package com.linterna.asistente

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper

/**
 * Prende o apaga la linterna del celular usando la API estándar de Android
 * (la misma linterna que usa el sistema). No necesita permiso de cámara.
 */
object Linterna {

    fun alternar(contexto: Context) {
        try {
            val cm = contexto.applicationContext
                .getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val id = idConFlash(cm) ?: return

            var hecho = false
            val callback = object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                    // Al registrarse, Android informa de inmediato el estado actual.
                    if (cameraId != id || hecho) return
                    hecho = true
                    cm.unregisterTorchCallback(this)
                    try {
                        cm.setTorchMode(id, !enabled)
                    } catch (_: Exception) {
                        // Linterna ocupada por otra app: no hacemos nada.
                    }
                }
            }
            cm.registerTorchCallback(callback, Handler(Looper.getMainLooper()))
        } catch (_: Exception) {
            // Sin flash o sin acceso a la cámara.
        }
    }

    private fun idConFlash(cm: CameraManager): String? =
        cm.cameraIdList.firstOrNull { id ->
            val c = cm.getCameraCharacteristics(id)
            c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                c.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
        }
}
