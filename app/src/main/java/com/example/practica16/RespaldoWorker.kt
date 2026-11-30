package com.example.practica16

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/**
 * Tarea diferible que simula el respaldo de un archivo en la nube.
 *
 * Al extender de CoroutineWorker, doWork() se ejecuta en un hilo secundario
 * administrado por WorkManager, por lo que la interfaz nunca se bloquea.
 */
class RespaldoWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val archivo = inputData.getString(KEY_ARCHIVO) ?: "respaldo.zip"

        return try {
            // Simulamos la subida del archivo en cinco pasos (5 segundos).
            for (paso in 1..5) {
                if (isStopped) return Result.failure()
                delay(1_000)
                setProgress(workDataOf(KEY_PROGRESO to paso * 20))
            }

            crearCanalNotificaciones()
            mostrarNotificacion(archivo)

            Result.success(
                workDataOf(
                    KEY_MENSAJE to "Respaldo de $archivo completado correctamente",
                    KEY_ARCHIVO to archivo
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                workDataOf(KEY_MENSAJE to "No se pudo completar el respaldo: ${e.message}")
            )
        }
    }

    private fun crearCanalNotificaciones() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val canal = NotificationChannel(
                CHANNEL_ID,
                "Respaldos en la nube",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Avisos cuando un respaldo termina en segundo plano"
            }
            val manager = applicationContext.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(canal)
        }
    }

    private fun mostrarNotificacion(archivo: String) {
        // En Android 13+ la notificación requiere el permiso POST_NOTIFICATIONS.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        val intent = Intent(applicationContext, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notificacion = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("Respaldo completado")
            .setContentText("$archivo se respaldó correctamente en la nube.")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("$archivo se respaldó correctamente en la nube. WorkManager completó la tarea en segundo plano.")
            )
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(applicationContext)
            .notify(NOTIFICATION_ID, notificacion)
    }

    companion object {
        const val KEY_ARCHIVO = "archivo"
        const val KEY_PROGRESO = "progreso"
        const val KEY_MENSAJE = "mensaje"

        const val CHANNEL_ID = "canal_respaldo"
        const val NOTIFICATION_ID = 1601
    }
}
