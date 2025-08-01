package com.jorgenascimento.droidcontrol

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Logger {

    private const val LOG_FILE_NAME = "droidcontrol_log.txt"

    fun log(context: Context, message: String) {
        // Usamos uma coroutine para não travar a interface ao escrever no arquivo
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Formata a mensagem com data e hora
                val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.getDefault()).format(Date())
                val logMessage = "$timestamp: $message\n"

                // Pega o diretório de arquivos externos do app (não precisa de permissão)
                val directory = context.getExternalFilesDir(null)
                if (directory != null) {
                    val logFile = File(directory, LOG_FILE_NAME)
                    // O método appendText adiciona a nova linha ao final do arquivo, sem apagar o conteúdo antigo
                    logFile.appendText(logMessage)
                }
            } catch (e: Exception) {
                // Em caso de erro, imprime no logcat (se disponível)
                e.printStackTrace()
            }
        }
    }
}