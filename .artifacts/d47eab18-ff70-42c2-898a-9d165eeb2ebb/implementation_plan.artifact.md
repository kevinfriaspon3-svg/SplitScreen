# Plan de Implementación: Primera Vista del Splitter de Speedrun (MVP Offline)

Diseñar e implementar la primera vista funcional del splitter de speedrun en Android, enfocada en cronometraje en tiempo real, gestión de splits en memoria y colores dinámicos (adelante/atras respecto a un tiempo de referencia).

## User Review Required

> [!IMPORTANT]
> - **Tecnología UI:** Utilizaremos vistas tradicionales de Android (`XML` + `RecyclerView` + `ConstraintLayout`) con soporte para ViewBinding, acorde a la estructura inicial del proyecto, garantizando un rendimiento óptimo y bajo consumo.
> - **Almacenamiento:** Todo funcionará **en memoria** (ViewModel con corrutinas y StateFlow) sin base de datos ni persistencia por ahora, tal como lo solicitó el usuario.

## Open Questions

- ¿Deseas que los nombres y cantidad de splits sean predeterminados en esta primera versión o prefieres que incluyamos una pantalla de configuración básica para editarlos? *(Por defecto, iniciaremos con una lista de ejemplo personalizable en el código del ViewModel).*

## Proposed Changes

### Componente Principal: Interfaz y Lógica del Splitter

#### [MODIFY] [activity_main.xml](file:///C:/Users/Kevin/AndroidStudioProjects/SplitScreen/app/src/main/res/layout/activity_main.xml)
- Diseñar la interfaz principal con:
  - Cronómetro gigante en la parte superior.
  - `RecyclerView` central para listar los splits (Nombre, Tiempo Parcial, Delta de tiempo).
  - Botones de control inferiores: **Split / Siguiente**, **Reset**, y **Undo (Deshacer)**.

#### [NEW] [SplitItem.kt](file:///C:/Users/Kevin/AndroidStudioProjects/SplitScreen/app/src/main/java/com/ipn/upiicsa/splitscreen/SplitItem.kt)
- Modelo de datos que representa cada bloque/split (nombre, tiempo objetivo de referencia, tiempo alcanzado, estado).

#### [NEW] [SplitAdapter.kt](file:///C:/Users/Kevin/AndroidStudioProjects/SplitScreen/app/src/main/java/com/ipn/upiicsa/splitscreen/SplitAdapter.kt)
- Adaptador para el `RecyclerView` que pinte dinámicamente los splits, resaltando el split actual y mostrando colores (Verde/Rojo) según el delta comparado con el objetivo.

#### [NEW] [SplitterViewModel.kt](file:///C:/Users/Kevin/AndroidStudioProjects/SplitScreen/app/src/main/java/com/ipn/upiicsa/splitscreen/SplitterViewModel.kt)
- ViewModel para manejar la lógica de negocio en memoria:
  - Cronómetro en tiempo real usando `viewModelScope` y `delay`.
  - Acción de `split()` (avanzar al siguiente split y calcular delta).
  - Acción de `reset()` y `undo()`.

#### [MODIFY] [MainActivity.kt](file:///C:/Users/Kevin/AndroidStudioProjects/SplitScreen/app/src/main/java/com/ipn/upiicsa/splitscreen/MainActivity.kt)
- Conectar el `MainActivity` con el `SplitterViewModel` y configurar los listeners de los botones y el RecyclerView.

## Verification Plan

### Automated Tests
- Pruebas unitarias de la lógica del cronómetro y cálculo de deltas en el ViewModel.

### Manual Verification
- Ejecutar la app en un emulador o dispositivo físico.
- Verificar que el cronómetro corra fluidamente.
- Probar el botón de Split para comprobar el cambio de splits, actualización de tiempos y cambio de color (verde/rojo).
- Probar Reset y Undo.
