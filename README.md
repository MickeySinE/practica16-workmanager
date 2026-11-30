# Práctica 16 — Tareas en Segundo Plano con WorkManager

**Repositorio:** <https://github.com/MickeySinE/practica16-workmanager>

Simulador de **Respaldo en la Nube** desarrollado en Kotlin con Jetpack Compose y
`androidx.work:work-runtime-ktx`. La tarea se ejecuta de forma persistente en segundo
plano, respeta restricciones del dispositivo y notifica al usuario al finalizar, incluso
si la aplicación fue cerrada.

## Características

- **CoroutineWorker** (`RespaldoWorker`) con simulación de subida en 5 pasos y reporte de
  progreso mediante `setProgress()`.
- **Datos de entrada y salida** con `workDataOf()`: nombre del archivo, progreso y mensaje
  de resultado.
- **Restricciones configurables desde la interfaz**:
  - `NetworkType.CONNECTED` — `setRequiredNetworkType`.
  - `setRequiresCharging` — reto de la práctica (solo mientras está cargando).
  - `setRequiresBatteryNotLow` — batería no baja.
- **Trabajo único** con `OneTimeWorkRequest` + `enqueueUniqueWork`.
- **Trabajo periódico** cada 15 minutos con `PeriodicWorkRequest` +
  `enqueueUniquePeriodicWork` (evita duplicados).
- **Observación reactiva** del estado con `getWorkInfoByIdFlow()` y `collectAsState()`:
  `ENQUEUED → RUNNING → SUCCEEDED / FAILED / CANCELLED`.
- **Notificación local** al completar el respaldo (canal de notificaciones y permiso
  `POST_NOTIFICATIONS` en Android 13+).
- **Cancelación** de la tarea en curso desde la interfaz.

## Estructura del proyecto

```text
practica16/
├── app/src/main/
│   ├── AndroidManifest.xml
│   ├── java/com/example/practica16/
│   │   ├── MainActivity.kt
│   │   ├── RespaldoWorker.kt
│   │   ├── WorkManagerScreen.kt
│   │   └── ui/theme/
│   └── res/
├── capturas/                     # Evidencias de ejecución
├── gradle/libs.versions.toml
├── app/build.gradle.kts
└── Practica16_WorkManager_Evidencias.pdf
```

## Dependencia

```kotlin
implementation(libs.androidx.work.runtime.ktx) // androidx.work:work-runtime-ktx:2.11.2
```

## Cómo ejecutar

1. Abrir la carpeta `practica16` en Android Studio.
2. Sincronizar Gradle.
3. Ejecutar en un emulador o dispositivo con Android 7.0+ (API 24+).
4. Aceptar el permiso de notificaciones en Android 13+.

## Pruebas de validación

| # | Prueba | Resultado |
|---|--------|-----------|
| 1 | Respaldo único con restricciones cumplidas | `EN EJECUCIÓN` con progreso 20→100 % y `COMPLETADO CON ÉXITO`. |
| 2 | Cerrar la app durante el respaldo | La notificación «Respaldo completado» aparece en la barra de estado. |
| 3 | Modo Avión + restricción de red | La tarea queda `EN ESPERA (EN COLA)` y arranca sola al recuperar la red. |
| 4 | Sin cargador + restricción de carga (reto) | La tarea queda `EN ESPERA (EN COLA)` y arranca sola al conectar el cargador. |
| 5 | Respaldo periódico | Se registra la tarea única periódica cada 15 minutos. |

## Evidencias

| Captura | Descripción |
|---------|-------------|
| ![Inicio](capturas/01_inicio.png) | Pantalla inicial |
| ![Ejecución](capturas/02_ejecucion.png) | Estado `EN EJECUCIÓN` con progreso |
| ![Completado](capturas/03_completado.png) | Estado `COMPLETADO CON ÉXITO` |
| ![Notificación](capturas/04_notificacion_segundo_plano.png) | Notificación con la app cerrada |
| ![Red en espera](capturas/05_restriccion_red_espera.png) | Restricción de red: en cola |
| ![Red cumplida](capturas/06_restriccion_red_cumplida.png) | La red vuelve y arranca sola |
| ![Red completada](capturas/07_red_completado.png) | Completado tras recuperar red |
| ![Carga en espera](capturas/08_restriccion_carga_espera.png) | Restricción de carga: en cola |
| ![Carga cumplida](capturas/09_restriccion_carga_cumplida.png) | Cargador conectado: arranca sola |
| ![Carga completada](capturas/10_carga_completado.png) | Completado tras conectar cargador |
| ![Periódico](capturas/11_respaldo_periodico.png) | Respaldo automático cada 15 min |

El documento **`Practica16_WorkManager_Evidencias.pdf`** contiene el reporte completo con
todas las capturas y explicaciones.
