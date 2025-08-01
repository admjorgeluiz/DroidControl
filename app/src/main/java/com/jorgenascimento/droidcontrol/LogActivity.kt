package com.jorgenascimento.droidcontrol

import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.io.File

class LogActivity : AppCompatActivity() {

    private lateinit var logTextView: TextView
    private val logFileName = "droidcontrol_log.txt"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_log)

        logTextView = findViewById(R.id.log_textview)
        val clearLogButton: Button = findViewById(R.id.clear_log_button)

        clearLogButton.setOnClickListener {
            clearLogFile()
        }

        readLogFile()
    }

    private fun getLogFile(): File {
        val directory = getExternalFilesDir(null)
        return File(directory, logFileName)
    }

    private fun readLogFile() {
        val logFile = getLogFile()
        if (logFile.exists()) {
            val logText = logFile.readText()
            logTextView.text = if (logText.isNotEmpty()) logText else "O arquivo de log está vazio."
        } else {
            logTextView.text = "Arquivo de log ainda não foi criado."
        }
    }

    private fun clearLogFile() {
        val logFile = getLogFile()
        if (logFile.exists()) {
            logFile.delete()
            Toast.makeText(this, "Log limpo com sucesso!", Toast.LENGTH_SHORT).show()
        }
        readLogFile() // Atualiza a tela para mostrar que o log está vazio
    }
}