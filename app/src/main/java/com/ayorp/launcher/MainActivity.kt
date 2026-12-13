package com.ayorp.launcher

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private val configUrl = "https://raw.githubusercontent.com/ysan6661-droid/ayo-launcher/main/config.json"

    private lateinit var etNick: EditText
    private lateinit var spDataMode: Spinner
    private lateinit var btnPlay: Button
    private lateinit var progressBar: ProgressBar
    private lateinit var tvStatus: TextView

    private var serverIp = "127.0.0.1"
    private var serverPort = 7777
    private var modsLiteUrl = ""
    private var dataLiteUrl = ""
    private var dataFullUrl = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        etNick = findViewById(R.id.etNick)
        spDataMode = findViewById(R.id.spDataMode)
        btnPlay = findViewById(R.id.btnPlay)
        progressBar = findViewById(R.id.progressBar)
        tvStatus = findViewById(R.id.tvStatus)

        val modes = arrayOf(
            "Sudah Punya Data / Alyn (Mod Saja)",
            "Lite Data (900 MB + Mod)",
            "Full Data (2.0 GB + Mod)"
        )
        spDataMode.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, modes)

        fetchRemoteConfig()

        btnPlay.setOnClickListener {
            val nick = etNick.text.toString().trim()
            if (nick.isEmpty()) {
                Toast.makeText(this, "Masukkan Nickname UCP!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val dataFlag = File(getExternalFilesDir(null), "data_installed.flag")
            if (!dataFlag.exists()) {
                showDownloadDataPopup(nick, dataFlag)
            } else {
                startSyncAndLaunch(nick, null)
            }
        }
    }

    private fun fetchRemoteConfig() {
        thread {
            try {
                val jsonText = URL(configUrl).readText()
                val obj = JSONObject(jsonText)
                serverIp = obj.optString("server_ip", serverIp)
                serverPort = obj.optInt("server_port", serverPort)
                modsLiteUrl = obj.optString("mods_lite_url", "")
                dataLiteUrl = obj.optString("data_lite_url", "")
                dataFullUrl = obj.optString("data_full_url", "")
                runOnUiThread {
                    tvStatus.text = "Server Online • $serverIp:$serverPort"
                }
            } catch (_: Exception) {
                runOnUiThread {
                    tvStatus.text = "Mode Offline / Default ($serverIp:$serverPort)"
                }
            }
        }
    }

    private fun showDownloadDataPopup(nick: String, dataFlag: File) {
        val options = arrayOf(
            "Download Lite Data (~900 MB)",
            "Download Full Data (~2.0 GB)",
            "Sudah Punya Data (Sync Mod Saja)"
        )
        androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("Data GTA SA Belum Terpasang")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> startSyncAndLaunch(nick, dataLiteUrl, dataFlag)
                    1 -> startSyncAndLaunch(nick, dataFullUrl, dataFlag)
                    2 -> {
                        dataFlag.writeText("ok")
                        startSyncAndLaunch(nick, null, dataFlag)
                    }
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun startSyncAndLaunch(nick: String, dataUrl: String? = null, dataFlag: File? = null) {
        btnPlay.isEnabled = false
        progressBar.visibility = View.VISIBLE
        progressBar.progress = 0
        tvStatus.text = "Menyiapkan file..."

        thread {
            try {
                if (!dataUrl.isNullOrEmpty() && dataUrl.startsWith("http")) {
                    val dataFile = File(getExternalFilesDir(null), "gtasa_data.zip")
                    downloadFile(dataUrl, dataFile) { pct ->
                        runOnUiThread {
                            progressBar.progress = pct
                            tvStatus.text = "Mengunduh Data GTA SA... $pct%"
                        }
                    }
                    dataFlag?.writeText("ok")
                }
                if (modsLiteUrl.isNotEmpty() && modsLiteUrl.startsWith("http")) {
                    val outFile = File(getExternalFilesDir(null), "mods_pack.zip")
                    downloadFile(modsLiteUrl, outFile) { pct ->
                        runOnUiThread {
                            progressBar.progress = pct
                            tvStatus.text = "Mengunduh mod... $pct%"
                        }
                    }
                }
                runOnUiThread {
                    progressBar.progress = 100
                    tvStatus.text = "Membuka SA-MP ($serverIp:$serverPort)..."
                    btnPlay.isEnabled = true
                    launchSampClient(nick)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    btnPlay.isEnabled = true
                    tvStatus.text = "Gagal: ${e.message}"
                }
            }
        }
    }

    private fun downloadFile(fileUrl: String, dest: File, onProgress: (Int) -> Unit) {
        val conn = URL(fileUrl).openConnection() as HttpURLConnection
        conn.connect()
        val total = conn.contentLength
        BufferedInputStream(conn.inputStream).use { input ->
            FileOutputStream(dest).use { output ->
                val buffer = ByteArray(8192)
                var downloaded = 0
                var count: Int
                while (input.read(buffer).also { count = it } != -1) {
                    output.write(buffer, 0, count)
                    downloaded += count
                    if (total > 0) onProgress((downloaded * 100) / total)
                }
            }
        }
    }

    private fun launchSampClient(nick: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("samp://$nick@$serverIp:$serverPort"))
        try {
            startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(this, "Client SA-MP Mobile belum terpasang di HP!", Toast.LENGTH_LONG).show()
        }
    }
}
