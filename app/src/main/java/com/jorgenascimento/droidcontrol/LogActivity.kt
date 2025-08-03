package com.jorgenascimento.droidcontrol

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.jorgenascimento.droidcontrol.databinding.ActivityLogBinding // <-- NOVO IMPORT
import java.io.File

class LogActivity : AppCompatActivity() {

    // Declara a variável de binding
    private lateinit var binding: ActivityLogBinding
    private val logFileName = "droidcontrol_log.txt"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // --- MUDANÇA PRINCIPAL: Usando o ViewBinding para inflar o layout ---
        binding = ActivityLogBinding.inflate(layoutInflater)
        setContentView(binding.root)
        // --- FIM DA MUDANÇA ---

        // Acessando os componentes através do 'binding'
        binding.clearLogButton.setOnClickListener {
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
            binding.logTextview.text = if (logText.isNotEmpty()) logText else "O arquivo de log está vazio."
        } else {
            binding.logTextview.text = "Arquivo de log ainda não foi criado."
        }
    }

    private fun clearLogFile() {
        val logFile = getLogFile()
        if (logFile.exists()) {
            logFile.delete()
            Toast.makeText(this, "Log limpo com sucesso!", Toast.LENGTH_SHORT).show()
        }
        readLogFile()
    }
}