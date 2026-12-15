package com.linterna.asistente

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock

/**
 * Prende o apaga la linterna.
 *
 * En Xiaomi primero intenta pedírselo a la linterna del sistema (la de la isla
 * flotante). Si el celular no responde a ese pedido, usa la API estándar de
 * Android, que funciona en cualquier teléfono y no necesita permiso de cámara.
 */
object Linterna {

    // Pedido interno de MIUI/HyperOS. No está documentado: si no hace nada,
    // el respaldo de abajo se encarga.
    private const val ACCION_XIAOMI = "miui.intent.action.TOGGLE_TORCH"
    private const val EXTRA_XIAOMI = "miui.intent.extra.IS_ENABLE"

    private val handler = Handler(Looper.getMainLooper())
    private var ultimoUso = 0L

    fun alternar(contexto: Context) {
        // Evita dobles activaciones seguidas (la linterna prendía y apagaba sola).
        val ahora = SystemClock.elapsedRealtime()
        if (ahora - ultimoUso < 1500) return
        ultimoUso = ahora

        try {
            val app = contexto.applicationContext
            val cm = app.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val id = idConFlash(cm) ?: return

            leerEstado(cm, id) { prendida ->
                val deseado = !prendida
                if (esXiaomi() && pedirALaLinternaDeXiaomi(app, deseado)) {
                    // Comprobamos que el sistema hizo caso; si no, lo hacemos directo.
                    handler.postDelayed({
                        leerEstado(cm, id) { actual ->
                            if (actual != deseado) poner(cm, id, deseado)
                        }
                    }, 700)
                } else {
                    poner(cm, id, deseado)
                }
            }
        } catch (_: Exception) {
            // Sin flash o sin acceso a la cámara.
        }
    }

    private fun leerEstado(cm: CameraManager, id: String, alTener: (Boolean) -> Unit) {
        var listo = false
        val callback = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                // Al registrarse, Android informa de inmediato el estado actual.
                if (cameraId != id || listo) return
                listo = true
                cm.unregisterTorchCallback(this)
                alTener(enabled)
            }
        }
        cm.registerTorchCallback(callback, handler)
    }

    private fun poner(cm: CameraManager, id: String, prendida: Boolean) {
        try {
            cm.setTorchMode(id, prendida)
        } catch (_: Exception) {
            // Linterna ocupada por otra app: no hacemos nada.
        }
    }

    private fun pedirALaLinternaDeXiaomi(app: Context, prendida: Boolean): Boolean =
        try {
            app.sendBroadcast(Intent(ACCION_XIAOMI).putExtra(EXTRA_XIAOMI, prendida))
            true
        } catch (_: Exception) {
            false
        }

    private fun esXiaomi(): Boolean {
        val fabricante = (Build.MANUFACTURER + " " + Build.BRAND).lowercase()
        return "xiaomi" in fabricante || "redmi" in fabricante || "poco" in fabricante
    }

    private fun idConFlash(cm: CameraManager): String? =
        cm.cameraIdList.firstOrNull { id ->
            val c = cm.getCameraCharacteristics(id)
            c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                c.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
        }
}
