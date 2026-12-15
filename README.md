# Linterna Asistente

App Android que se registra como **asistente digital**. Al activar el asistente
(mantener apretado el botón de encendido / acción), en lugar de abrir Google
Assistant o Gemini, **prende o apaga la linterna** del celular.

Usa la linterna del sistema (`CameraManager.setTorchMode`), sin permiso de cámara
y sin app de linterna aparte.

## Cómo compilarla

**Opción A: Android Studio**
1. Abrir la carpeta `LinternaAsistente` con Android Studio y esperar el sync de Gradle.
2. Conectar el celular con depuración USB y apretar Run, o ir a
   Build > Build APK(s) para generar `app/build/outputs/apk/debug/app-debug.apk`.

**Opción B: GitHub Actions (sin instalar nada)**
1. Subir esta carpeta a un repositorio de GitHub.
2. Pestaña Actions > "Compilar APK" > Run workflow.
3. Descargar el artefacto `linterna-asistente-debug` (contiene el APK).

## Cómo activarla en el Xiaomi

1. Instalar el APK (hay que permitir instalar desde esa fuente).
2. Abrir la app y tocar "Elegir como asistente predeterminado". En Ajustes entrar en
   "Asistente digital" (o "Aplicación de asistente predeterminada") y elegir
   **Linterna Asistente**.
3. Revisar que el gesto del botón esté configurado para abrir el asistente
   (en Xiaomi suele estar en Ajustes adicionales > Atajos de botones, según la versión).
4. Si no responde, en los ajustes de la app (Info de la app) activar "Inicio automático"
   y poner el ahorro de batería en "Sin restricciones".

Mientras esta app sea el asistente predeterminado, Google Assistant / Gemini no se
abre con ese gesto. Para volver, se cambia de nuevo en el mismo menú.

## Estructura

- `Linterna.kt`: lógica para prender/apagar la linterna.
- `Asistente.kt`: servicio de asistente, sesión, reconocedor vacío y actividad de respaldo.
- `MainActivity.kt`: pantalla para abrir los ajustes y probar la linterna.
