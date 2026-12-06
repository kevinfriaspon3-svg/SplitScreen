# Walkthrough: Splitter de Speedrun (Detección de Aplausos por Micrófono)

Se implementó un sistema de control por audio utilizando el micrófono del dispositivo para avanzar splits mediante aplausos o sonidos fuertes.

## Nuevos Cambios

### 1. Permiso y Botón de Micrófono (`AndroidManifest.xml` y `activity_main.xml`)
- Se añadió el permiso `<uses-permission android:name="android.permission.RECORD_AUDIO" />`.
- Se colocó un botón de activación (`btnMicToggle` con ícono `🎙️ Mic: OFF / ON`) en la parte superior derecha de la interfaz.

### 2. Algoritmo de Detección de Aplausos (`MainActivity.kt`)
- Al activar el micrófono, la app solicita permisos de audio en tiempo real y comienza a escuchar el entorno usando `AudioRecord` en un hilo de fondo (`Dispatchers.IO`).
- Si detecta un pico de amplitud superior al umbral de un aplauso (con un sistema de *debounce* de 600ms para evitar falsos positivos o rebotes), dispara automáticamente la acción de split (`viewModel.handleSplitAction()`) y emite una vibración corta de confirmación.

## Verificación
- Se compiló el proyecto ejecutando `app:assembleDebug`, obteniendo un **Build exitoso sin errores**.
