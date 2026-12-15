package com.linterna.asistente

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.service.voice.VoiceInteractionService
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService
import android.speech.RecognitionService
import android.speech.SpeechRecognizer

/** Servicio que Android lista como "asistente digital". */
class AsistenteService : VoiceInteractionService() {

    override fun onReady() {
        super.onReady()
        Registro.anotar(this, "servicio del asistente conectado")
        MantenerActivoService.iniciar(this)
    }

    override fun onShutdown() {
        super.onShutdown()
        Registro.anotar(this, "servicio del asistente desconectado")
    }

    // Con la pantalla bloqueada, mantener el botón también alterna la linterna.
    override fun onLaunchVoiceAssistFromKeyguard() {
        Linterna.alternar(this, "servicio (pantalla bloqueada)")
    }
}

/** Android crea una sesión cada vez que se activa el asistente. */
class SesionService : VoiceInteractionSessionService() {
    override fun onNewSession(args: Bundle?): VoiceInteractionSession = Sesion(this)
}

class Sesion(contexto: Context) : VoiceInteractionSession(contexto) {

    override fun onCreate() {
        super.onCreate()
        // No pedimos texto ni captura de la pantalla. Cuando el sistema las junta,
        // muestra un destello blanco en el borde para avisar al usuario.
        try {
            setDisabledShowContext(
                VoiceInteractionSession.SHOW_WITH_ASSIST or
                    VoiceInteractionSession.SHOW_WITH_SCREENSHOT
            )
        } catch (_: Exception) {
        }
    }

    override fun onPrepareShow(args: Bundle?, showFlags: Int) {
        super.onPrepareShow(args, showFlags)
        setUiEnabled(false) // sin ventana
    }

    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        Linterna.alternar(context, "sesión del asistente")
        hide() // sin pantalla: solo alterna la linterna
    }
}

/**
 * Servicio en primer plano con una notificación mínima. Sirve para que Xiaomi
 * no congele ni cierre la app cuando pasa un rato sin usarse.
 */
class MantenerActivoService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CANAL, "Asistente activo", NotificationManager.IMPORTANCE_MIN)
            )
            val abrir = PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE
            )
            val notificacion = Notification.Builder(this, CANAL)
                .setContentTitle("Linterna Asistente activo")
                .setContentText("Listo para prender la linterna con el botón")
                .setSmallIcon(R.drawable.ic_launcher)
                .setContentIntent(abrir)
                .setOngoing(true)
                .build()

            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(ID, notificacion, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(ID, notificacion)
            }
        } catch (e: Exception) {
            Registro.anotar(this, "no se pudo mantener activa: ${e.javaClass.simpleName}")
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    companion object {
        private const val CANAL = "activo"
        private const val ID = 1

        fun iniciar(contexto: Context) {
            val app = contexto.applicationContext
            try {
                app.startForegroundService(Intent(app, MantenerActivoService::class.java))
            } catch (e: Exception) {
                Registro.anotar(app, "no se pudo iniciar el servicio: ${e.javaClass.simpleName}")
            }
        }
    }
}

/** Vuelve a dejar la app activa cuando se enciende el celular. */
class ArranqueReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            Registro.anotar(context, "celular encendido")
            MantenerActivoService.iniciar(context)
        }
    }
}

/** Reconocedor de voz vacío; solo existe para que el sistema acepte al asistente. */
class ReconocimientoStub : RecognitionService() {
    override fun onStartListening(recognizerIntent: Intent, listener: Callback) {
        listener.error(SpeechRecognizer.ERROR_CLIENT)
    }

    override fun onCancel(listener: Callback) {}

    override fun onStopListening(listener: Callback) {}
}

/** Respaldo para sistemas que lanzan el asistente como una actividad ACTION_ASSIST. */
class AsistenciaActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Linterna.alternar(this, "actividad ASSIST")
        finish()
    }
}
