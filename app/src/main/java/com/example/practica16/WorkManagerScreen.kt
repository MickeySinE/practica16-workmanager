package com.example.practica16

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.util.UUID
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkManagerScreen() {
    val context = LocalContext.current
    val workManager = remember { WorkManager.getInstance(context) }

    // Restricciones controlables desde la interfaz
    var requiereInternet by rememberSaveable { mutableStateOf(true) }
    var requiereCarga by rememberSaveable { mutableStateOf(false) }
    var requiereBateria by rememberSaveable { mutableStateOf(false) }

    var nombreArchivo by rememberSaveable { mutableStateOf("respaldo_manual.zip") }

    // Identificador del trabajo único que estamos observando
    var trabajoUnicoId by remember { mutableStateOf<UUID?>(null) }
    var mensajePeriodico by remember { mutableStateOf<String?>(null) }

    // Observación reactiva del WorkInfo (ENQUEUED -> RUNNING -> SUCCEEDED...)
    val flujo: Flow<WorkInfo?> = remember(trabajoUnicoId) {
        trabajoUnicoId?.let { workManager.getWorkInfoByIdFlow(it) } ?: flowOf(null)
    }
    val workInfo by flujo.collectAsState(initial = null)

    // Permiso de notificaciones (obligatorio desde Android 13)
    val permisoNotificaciones = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            permisoNotificaciones.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun construirConstraints(): Constraints = Constraints.Builder()
        .setRequiredNetworkType(
            if (requiereInternet) NetworkType.CONNECTED else NetworkType.NOT_REQUIRED
        )
        .setRequiresCharging(requiereCarga)
        .setRequiresBatteryNotLow(requiereBateria)
        .build()

    val estado = workInfo?.state
    val progreso = when {
        estado == WorkInfo.State.SUCCEEDED -> 100
        else -> workInfo?.progress?.getInt(RespaldoWorker.KEY_PROGRESO, 0) ?: 0
    }
    val mensajeResultado = workInfo?.outputData?.getString(RespaldoWorker.KEY_MENSAJE)
    val colorEstado = colorEstado(estado)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Respaldo en la Nube",
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "WorkManager · Tareas en segundo plano",
                            fontSize = 12.sp
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ---------------- Estado de la tarea ----------------
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "ESTADO DE LA TAREA",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .background(colorEstado, CircleShape)
                        )
                        Spacer(modifier = Modifier.size(10.dp))
                        Text(
                            text = textoEstado(estado),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = colorEstado
                        )
                    }

                    if (estado != null) {
                        LinearProgressIndicator(
                            progress = { progreso / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp),
                            color = colorEstado,
                            trackColor = MaterialTheme.colorScheme.surface
                        )
                        Text(
                            text = "Progreso: $progreso %",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = "Aún no se ha encolado ningún respaldo.",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    AnimatedVisibility(visible = !mensajeResultado.isNullOrBlank()) {
                        Text(
                            text = mensajeResultado.orEmpty(),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    if (estado == WorkInfo.State.ENQUEUED) {
                        Text(
                            text = "WorkManager mantiene la tarea en cola hasta que se cumplan todas las restricciones seleccionadas.",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // ---------------- Archivo de entrada ----------------
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "DATOS DE ENTRADA",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = nombreArchivo,
                        onValueChange = { nombreArchivo = it },
                        label = { Text("Archivo a respaldar") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "El nombre se envía al Worker con workDataOf().",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // ---------------- Restricciones ----------------
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "RESTRICCIONES (CONSTRAINTS)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Se aplican en el momento de encolar la tarea.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    FilaRestriccion(
                        titulo = "Requerir conexión a Internet",
                        descripcion = "NetworkType.CONNECTED · espera si hay Modo Avión",
                        checked = requiereInternet,
                        onCheckedChange = { requiereInternet = it }
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    FilaRestriccion(
                        titulo = "Solo mientras está cargando",
                        descripcion = "setRequiresCharging · Reto de la práctica",
                        checked = requiereCarga,
                        onCheckedChange = { requiereCarga = it }
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    FilaRestriccion(
                        titulo = "Batería no baja",
                        descripcion = "setRequiresBatteryNotLow · evita ejecutar con poca batería",
                        checked = requiereBateria,
                        onCheckedChange = { requiereBateria = it }
                    )
                }
            }

            // ---------------- Acciones ----------------
            Button(
                onClick = {
                    val archivo = nombreArchivo.ifBlank { "respaldo_manual.zip" }
                    val solicitud = OneTimeWorkRequestBuilder<RespaldoWorker>()
                        .setConstraints(construirConstraints())
                        .setInputData(workDataOf(RespaldoWorker.KEY_ARCHIVO to archivo))
                        .addTag("respaldo_unico")
                        .build()

                    workManager.enqueueUniqueWork(
                        "respaldo_unico",
                        ExistingWorkPolicy.REPLACE,
                        solicitud
                    )
                    trabajoUnicoId = solicitud.id
                    mensajePeriodico = null
                },
                enabled = estado != WorkInfo.State.RUNNING,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = "Iniciar Respaldo Único",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp
                )
            }

            FilledTonalButton(
                onClick = {
                    val solicitudPeriodica = PeriodicWorkRequestBuilder<RespaldoWorker>(
                        15, TimeUnit.MINUTES
                    )
                        .setConstraints(construirConstraints())
                        .setInputData(
                            workDataOf(RespaldoWorker.KEY_ARCHIVO to "respaldo_automatico.zip")
                        )
                        .addTag("respaldo_periodico")
                        .build()

                    workManager.enqueueUniquePeriodicWork(
                        "respaldo_periodico",
                        ExistingPeriodicWorkPolicy.UPDATE,
                        solicitudPeriodica
                    )
                    mensajePeriodico =
                        "Respaldo automático programado cada 15 minutos (ID ${solicitudPeriodica.id.toString().take(8)}…)"
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = "Programar Respaldo Automático (15 min)",
                    fontWeight = FontWeight.SemiBold
                )
            }

            AnimatedVisibility(visible = mensajePeriodico != null) {
                Text(
                    text = mensajePeriodico.orEmpty(),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium
                )
            }

            if (estado == WorkInfo.State.ENQUEUED || estado == WorkInfo.State.RUNNING) {
                OutlinedButton(
                    onClick = {
                        trabajoUnicoId?.let { workManager.cancelWorkById(it) }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("Cancelar tarea en curso")
                }
            }

            Text(
                text = "Prueba: activa una restricción, quita la condición (Modo Avión o cargador) y observa cómo la tarea arranca sola al cumplirse.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
    }
}

@Composable
private fun FilaRestriccion(
    titulo: String,
    descripcion: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = titulo,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = descripcion,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

private fun textoEstado(estado: WorkInfo.State?): String = when (estado) {
    null -> "SIN TAREA ACTIVA"
    WorkInfo.State.ENQUEUED -> "EN ESPERA (EN COLA)"
    WorkInfo.State.RUNNING -> "EN EJECUCIÓN..."
    WorkInfo.State.SUCCEEDED -> "COMPLETADO CON ÉXITO"
    WorkInfo.State.FAILED -> "FALLIDO"
    WorkInfo.State.CANCELLED -> "CANCELADO"
    WorkInfo.State.BLOCKED -> "BLOQUEADO"
}

private fun colorEstado(estado: WorkInfo.State?): Color = when (estado) {
    WorkInfo.State.ENQUEUED -> Color(0xFFF59E0B)
    WorkInfo.State.RUNNING -> Color(0xFF2563EB)
    WorkInfo.State.SUCCEEDED -> Color(0xFF16A34A)
    WorkInfo.State.FAILED, WorkInfo.State.CANCELLED -> Color(0xFFDC2626)
    else -> Color(0xFF6B7280)
}
