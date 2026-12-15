package com.linterna.asistente

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.service.voice.VoiceInteractionService
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService
import android.speech.RecognitionService
import android.speech.SpeechRecognizer

/** Servicio que Android lista como "asistente digital". */
class AsistenteService : VoiceInteractionService() {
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
    override fun onPrepareShow(args: Bundle?, showFlags: Int) {
        super.onPrepareShow(args, showFlags)
        setUiEnabled(false) // sin ventana: evita el recuadro blanco en el borde
    }

    override fun onShow(args: Bundle?, showFlags: Int) {
        super.onShow(args, showFlags)
        Linterna.alternar(context, "sesión del asistente")
        hide() // sin pantalla: solo alterna la linterna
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
