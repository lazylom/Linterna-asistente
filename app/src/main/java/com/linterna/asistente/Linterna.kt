package com.linterna.asistente

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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

    // Un mismo gesto que llega dos veces se descarta; dos toques distintos no.
    private const val REBOTE_MS = 400L

    // Si el último pedido es más reciente que esto, partimos de lo que pedimos
    // (el sistema puede no haberlo aplicado todavía) en vez de leer el estado real.
    private const val RECIENTE_MS = 2000L

    private val handler = Handler(Looper.getMainLooper())
    private var ultimoUso = 0L
    private var ultimoDeseado: Boolean? = null
    private var generacion = 0

    fun alternar(contexto: Context, origen: String = "desconocido") {
        val app = contexto.applicationContext
        val bloqueado = estaBloqueado(app)

        val ahora = SystemClock.elapsedRealtime()
        val desdeElUltimo = ahora - ultimoUso
        if (desdeElUltimo < REBOTE_MS) {
            Registro.anotar(app, "$origen · bloqueado: ${sino(bloqueado)} · ignorado (repetido)")
            return
        }
        ultimoUso = ahora
        val miGeneracion = ++generacion
        Registro.anotar(app, "$origen · bloqueado: ${sino(bloqueado)}")

        try {
            val cm = app.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val id = idConFlash(cm)
            if (id == null) {
                Registro.anotar(app, "   no se encontró flash")
                return
            }

            val previo = ultimoDeseado
            if (previo != null && desdeElUltimo < RECIENTE_MS) {
                aplicar(app, cm, id, !previo, miGeneracion)
            } else {
                leerEstado(cm, id) { prendida ->
                    aplicar(app, cm, id, !prendida, miGeneracion)
                }
            }
        } catch (e: Exception) {
            Registro.anotar(app, "   error: ${e.javaClass.simpleName}")
        }
    }

    private fun aplicar(
        app: Context,
        cm: CameraManager,
        id: String,
        deseado: Boolean,
        miGeneracion: Int
    ) {
        ultimoDeseado = deseado
        if (esXiaomi() && pedirALaLinternaDeXiaomi(app, deseado)) {
            // Comprobamos que el sistema hizo caso; si no, lo hacemos directo.
            handler.postDelayed({
                // Si hubo otro toque después, esta comprobación ya no corresponde.
                if (miGeneracion != generacion) return@postDelayed
                leerEstado(cm, id) { actual ->
                    if (miGeneracion != generacion) return@leerEstado
                    if (actual != deseado) {
                        Registro.anotar(app, "   Xiaomi no respondió, uso el método directo")
                        poner(app, cm, id, deseado)
                    } else {
                        Registro.anotar(app, "   Xiaomi respondió")
                    }
                }
            }, 700)
        } else {
            poner(app, cm, id, deseado)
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

    private fun poner(app: Context, cm: CameraManager, id: String, prendida: Boolean) {
        try {
            cm.setTorchMode(id, prendida)
        } catch (e: Exception) {
            // Linterna ocupada por otra app u otro problema.
            Registro.anotar(app, "   error al poner la linterna: ${e.javaClass.simpleName}")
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

    private fun estaBloqueado(app: Context): Boolean =
        try {
            (app.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager).isKeyguardLocked
        } catch (_: Exception) {
            false
        }

    private fun sino(valor: Boolean) = if (valor) "sí" else "no"

    private fun idConFlash(cm: CameraManager): String? =
        cm.cameraIdList.firstOrNull { id ->
            val c = cm.getCameraCharacteristics(id)
            c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                c.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
        }
}

/** Guarda las últimas activaciones para poder ver qué pasó (se muestra en la app). */
object Registro {
    private const val ARCHIVO = "registro"
    private const val CLAVE = "eventos"
    private const val MAXIMO = 12

    fun anotar(contexto: Context, texto: String) {
        try {
            val prefs = contexto.applicationContext
                .getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)
            val hora = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
            val anteriores = (prefs.getString(CLAVE, "") ?: "")
                .split("\n")
                .filter { it.isNotBlank() }
            val nuevas = (listOf("$hora  $texto") + anteriores).take(MAXIMO)
            prefs.edit().putString(CLAVE, nuevas.joinToString("\n")).apply()
        } catch (_: Exception) {
        }
    }

    fun leer(contexto: Context): String {
        val texto = contexto.applicationContext
            .getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)
            .getString(CLAVE, "") ?: ""
        return if (texto.isBlank()) "(todavía no hubo activaciones)" else texto
    }
}
