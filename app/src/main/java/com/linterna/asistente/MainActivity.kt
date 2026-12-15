package com.linterna.asistente

import android.Manifest
import android.app.Activity
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var estado: TextView
    private lateinit var registro: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val dp = resources.displayMetrics.density
        val pad = (24 * dp).toInt()

        val raiz = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        fun texto(contenido: String, sp: Float, margenInferior: Int = 16): TextView =
            TextView(this).apply {
                text = contenido
                textSize = sp
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = (margenInferior * dp).toInt() }
            }

        raiz.addView(texto("Linterna Asistente", 26f, 8))
        raiz.addView(
            texto(
                "Esta app se registra como asistente digital. Cuando la elegís como " +
                    "asistente predeterminado, el gesto que abría el asistente " +
                    "(mantener apretado el botón) prende o apaga la linterna.",
                15f
            )
        )

        estado = texto("", 15f)
        raiz.addView(estado)

        raiz.addView(Button(this).apply {
            text = "1. Elegir como asistente predeterminado"
            setOnClickListener { abrirAjustes() }
        })

        raiz.addView(Button(this).apply {
            text = "2. Quitar restricciones de batería"
            setOnClickListener { quitarRestriccionesDeBateria() }
        })

        raiz.addView(Button(this).apply {
            text = "3. Abrir info de la app (inicio automático)"
            setOnClickListener { abrirInfoDeLaApp() }
        })

        raiz.addView(Button(this).apply {
            text = "Probar la linterna"
            setOnClickListener {
                Linterna.alternar(this@MainActivity, "botón de prueba")
                mostrarRegistro()
                registro.postDelayed({ mostrarRegistro() }, 1200)
            }
        })

        raiz.addView(texto("\nÚltimas activaciones:", 15f, 4))
        registro = texto("", 13f)
        raiz.addView(registro)

        raiz.addView(
            texto(
                "\nEn Ajustes buscá \"Asistente digital\" (o \"Aplicación de asistente " +
                    "predeterminada\") y elegí Linterna Asistente. Ahí, si aparecen, " +
                    "desactivá \"Usar texto de la pantalla\" y \"Usar captura de pantalla\".\n\n" +
                    "Los pasos 2 y 3 evitan que Xiaomi congele la app cuando pasa un rato sin usarse.",
                14f
            )
        )

        setContentView(ScrollView(this).apply { addView(raiz) })

        pedirPermisoDeNotificaciones()
        MantenerActivoService.iniciar(this)
    }

    override fun onResume() {
        super.onResume()
        mostrarRegistro()
        estado.text = if (esAsistente()) {
            "Estado: ya es tu asistente predeterminado ✔"
        } else {
            "Estado: todavía no figura como asistente predeterminado."
        }
    }

    private fun mostrarRegistro() {
        registro.text = Registro.leer(this)
    }

    private fun pedirPermisoDeNotificaciones() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    private fun esAsistente(): Boolean {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                val rol = getSystemService(RoleManager::class.java)
                if (rol != null && rol.isRoleHeld(RoleManager.ROLE_ASSISTANT)) return true
            }
        } catch (_: Exception) {
        }
        return try {
            Settings.Secure.getString(contentResolver, "assistant")
                ?.startsWith("$packageName/") == true
        } catch (_: Exception) {
            false
        }
    }

    private fun abrirPrimeroQuePueda(vararg intentos: Intent) {
        for (intento in intentos) {
            try {
                startActivity(intento)
                return
            } catch (_: Exception) {
            }
        }
    }

    private fun abrirAjustes() {
        abrirPrimeroQuePueda(
            Intent(Settings.ACTION_VOICE_INPUT_SETTINGS),
            Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )
    }

    private fun quitarRestriccionesDeBateria() {
        abrirPrimeroQuePueda(
            Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:$packageName")
            ),
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        )
    }

    private fun abrirInfoDeLaApp() {
        abrirPrimeroQuePueda(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:$packageName")
            ),
            Intent(Settings.ACTION_SETTINGS)
        )
    }
}
