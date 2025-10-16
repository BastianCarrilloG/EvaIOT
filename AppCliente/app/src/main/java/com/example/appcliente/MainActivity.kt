package com.example.appcliente

import android.content.Context
import android.net.wifi.WifiManager
import android.os.Bundle
import android.text.format.Formatter
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.ServerSocket
import java.net.Socket

class MainActivity : AppCompatActivity() {
    private lateinit var tvIp: TextView
    private lateinit var tvPort: TextView
    private lateinit var tvEstado: TextView
    private lateinit var btnReset: Button

    private val serverPort = 5000
    @Volatile private var intrusoDetectado = false
    @Volatile private var resetRequested = false

    private var serverJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.layout)

        tvIp = findViewById(R.id.tvIp)
        tvPort = findViewById(R.id.tvPort)
        tvEstado = findViewById(R.id.tvEstado)
        btnReset = findViewById(R.id.btnReset)

        val ip = getLocalIpAddress()
        tvIp.text = getString(R.string.label_ip, ip)
        tvPort.text = getString(R.string.label_port, serverPort.toString())

        btnReset.setOnClickListener {
            if (intrusoDetectado) {
                resetRequested = true           // Al siguiente STATUS responderemos RESET
                intrusoDetectado = false
                updateEstado("Sistema en reposo")
            }
        }

        startServer()
    }

    override fun onDestroy() {
        super.onDestroy()
        serverJob?.cancel()
    }

    private fun updateEstado(text: String) {
        runOnUiThread {
            tvEstado.text = text
            if (text.contains("ALARMA")) {
                tvEstado.setBackgroundColor(ContextCompat.getColor(this, R.color.alarm_red))
                tvEstado.setTextColor(ContextCompat.getColor(this, android.R.color.white))
            } else {
                tvEstado.setBackgroundColor(ContextCompat.getColor(this, android.R.color.white))
                tvEstado.setTextColor(ContextCompat.getColor(this, R.color.brand_blue))
            }
        }
    }

    private fun getLocalIpAddress(): String {
        return try {
            val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            Formatter.formatIpAddress(wm.connectionInfo.ipAddress)
        } catch (e: Exception) { "0.0.0.0" }
    }

    private fun startServer() {
        serverJob = CoroutineScope(Dispatchers.IO).launch {
            val serverSocket = ServerSocket(serverPort)
            while (isActive) {
                try {
                    val client = serverSocket.accept()
                    handleClient(client)
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
            serverSocket.close()
        }
    }

    private suspend fun handleClient(client: Socket) {
        withContext(Dispatchers.IO) {
            val reader = BufferedReader(InputStreamReader(client.getInputStream()))
            val writer = PrintWriter(client.getOutputStream(), true)
            val line = reader.readLine()?.trim()
            if (line != null) {
                when {
                    line.startsWith("ALERT") -> {
                        intrusoDetectado = true
                        resetRequested = false
                        updateEstado("🚨 ¡ALARMA ACTIVADA!")
                    }
                    line.startsWith("STATUS") -> {
                        if (resetRequested) {
                            writer.println("RESET")
                            resetRequested = false
                        } else {
                            writer.println("OK")
                        }
                    }
                }
            }
            client.close()
        }
    }
}
