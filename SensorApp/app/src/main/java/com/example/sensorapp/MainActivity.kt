package com.example.sensorapp

import android.content.Context
import android.net.wifi.WifiManager
import android.os.Bundle
import android.text.format.Formatter
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.Socket

class MainActivity : AppCompatActivity() {
    private lateinit var tvLocalIp: TextView
    private lateinit var edtServerIp: EditText
    private lateinit var edtServerPort: EditText
    private lateinit var tvStatus: TextView
    private lateinit var btnDetect: Button
    private lateinit var btnStop: Button

    @Volatile private var alarmaActiva = false
    private var listenJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.layout)

        tvLocalIp = findViewById(R.id.tvLocalIp)
        edtServerIp = findViewById(R.id.edtServerIp)
        edtServerPort = findViewById(R.id.edtServerPort)
        tvStatus = findViewById(R.id.tvStatus)
        btnDetect = findViewById(R.id.btnDetect)
        btnStop = findViewById(R.id.btnStop)

        tvLocalIp.text = getString(R.string.local_ip, getLocalIpAddress())
        edtServerPort.setText(R.string.default_port)

        btnDetect.setOnClickListener {
            if (!alarmaActiva) {
                alarmaActiva = true
                tvStatus.text = getString(R.string.status_alarm_active)
                tvStatus.setTextColor(ContextCompat.getColor(this, R.color.alarm_red))
                val ip = edtServerIp.text.toString().ifEmpty { "192.168.4.1" }
                val port = edtServerPort.text.toString().toIntOrNull() ?: 5000
                sendAlert(ip, port)
                startListeningForReset(ip, port)
            }
        }

        btnStop.setOnClickListener {
            alarmaActiva = false
            tvStatus.text = getString(R.string.status_alarm_stopped_manual)
            tvStatus.setTextColor(ContextCompat.getColor(this, R.color.brand_green))
            listenJob?.cancel()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        listenJob?.cancel()
    }

    private fun getLocalIpAddress(): String {
        return try {
            val wm = applicationContext.getSystemService(WIFI_SERVICE) as WifiManager
            @Suppress("DEPRECATION")
            Formatter.formatIpAddress(wm.connectionInfo.ipAddress)
        } catch (_: Exception) {
            "0.0.0.0"
        }
    }

    private fun sendAlert(serverIp: String, serverPort: Int) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val socket = Socket(serverIp, serverPort)
                val writer = PrintWriter(socket.getOutputStream(), true)
                writer.println("ALERT")
                socket.close()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun startListeningForReset(serverIp: String, serverPort: Int) {
        listenJob = CoroutineScope(Dispatchers.IO).launch {
            while (isActive && alarmaActiva) {
                try {
                    val socket = Socket(serverIp, serverPort)
                    val writer = PrintWriter(socket.getOutputStream(), true)
                    val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                    writer.println("STATUS")
                    val response = reader.readLine()
                    if (response != null && response.trim() == "RESET") {
                        alarmaActiva = false
                        withContext(Dispatchers.Main) {
                            tvStatus.text = getString(R.string.status_alarm_reset_server)
                            tvStatus.setTextColor(ContextCompat.getColor(this@MainActivity, R.color.brand_green))
                        }
                    }
                    socket.close()
                } catch (e: Exception) {
                    e.printStackTrace()
                }
                delay(1000)
            }
        }
    }
}
