package com.youtubedownloader.app

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.pm.PackageManager
import android.net.Uri
import android.os.*
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.AlphaAnimation
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.bumptech.glide.Glide
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.snackbar.Snackbar
import com.tonyodev.fetch2.*
import com.tonyodev.fetch2okhttp.OkHttpDownloader
import kotlinx.coroutines.*
import okhttp3.*
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : AppCompatActivity() {
    
    private lateinit var urlEditText: EditText
    private lateinit var fetchInfoButton: Button
    private lateinit var downloadButton: Button
    private lateinit var infoProgressBar: ProgressBar
    private lateinit var downloadProgressBar: ProgressBar
    private lateinit var videoInfoCard: androidx.cardview.widget.CardView
    private lateinit var titleTextView: TextView
    private lateinit var thumbnailImageView: ImageView
    private lateinit var durationTextView: TextView
    private lateinit var sizeTextView: TextView
    private lateinit var qualityTextView: TextView
    private lateinit var expiryTextView: TextView
    private lateinit var downloadStatusTextView: TextView
    private lateinit var downloadPercentTextView: TextView
    private lateinit var downloadSpeedTextView: TextView
    private lateinit var logTextView: TextView
    private lateinit var downloadProgressLayout: LinearLayout
    private lateinit var formatToggleGroup: MaterialButtonToggleGroup
    private lateinit var fabSettings: com.google.android.material.floatingactionbutton.FloatingActionButton
    
    private var downloadUrl = ""
    private var fileName = ""
    private var fileSize = 0L
    private var downloadId = 0
    private var startTime = 0L
    
    private val client = OkHttpClient.Builder().build()
    private var fetch: Fetch? = null
    
    private val PERMISSION_REQUEST_CODE = 1001
    private val PERMISSIONS = arrayOf(
        android.Manifest.permission.WRITE_EXTERNAL_STORAGE,
        android.Manifest.permission.READ_EXTERNAL_STORAGE,
        android.Manifest.permission.POST_NOTIFICATIONS
    )
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        
        initializeViews()
        setupFetch()
        setupClickListeners()
        checkPermissions()
        
        logMessage("App iniciada - " + getCurrentTime())
    }
    
    private fun initializeViews() {
        urlEditText = findViewById(R.id.urlEditText)
        fetchInfoButton = findViewById(R.id.fetchInfoButton)
        downloadButton = findViewById(R.id.downloadButton)
        infoProgressBar = findViewById(R.id.infoProgressBar)
        downloadProgressBar = findViewById(R.id.downloadProgressBar)
        videoInfoCard = findViewById(R.id.videoInfoCard)
        titleTextView = findViewById(R.id.titleTextView)
        thumbnailImageView = findViewById(R.id.thumbnailImageView)
        durationTextView = findViewById(R.id.durationTextView)
        sizeTextView = findViewById(R.id.sizeTextView)
        qualityTextView = findViewById(R.id.qualityTextView)
        expiryTextView = findViewById(R.id.expiryTextView)
        downloadStatusTextView = findViewById(R.id.downloadStatusTextView)
        downloadPercentTextView = findViewById(R.id.downloadPercentTextView)
        downloadSpeedTextView = findViewById(R.id.downloadSpeedTextView)
        logTextView = findViewById(R.id.logTextView)
        downloadProgressLayout = findViewById(R.id.downloadProgressLayout)
        formatToggleGroup = findViewById(R.id.formatToggleGroup)
        fabSettings = findViewById(R.id.fabSettings)
    }
    
    private fun setupFetch() {
        val fetchConfiguration = FetchConfiguration.Builder(this)
            .setDownloadConcurrentLimit(1)
            .setHttpDownloader(OkHttpDownloader(client))
            .setNotificationManager(NotificationManager())
            .setAutoRetryMaxAttempts(3)
            .build()
        
        fetch = Fetch.Impl.getInstance(fetchConfiguration)
    }
    
    private fun setupClickListeners() {
        fetchInfoButton.setOnClickListener {
            val url = urlEditText.text.toString().trim()
            if (url.isNotEmpty()) {
                animateButtonClick(fetchInfoButton)
                fetchVideoInfo(url)
            } else {
                showSnackbar("Ingresa una URL de YouTube válida")
            }
        }
        
        downloadButton.setOnClickListener {
            animateButtonClick(downloadButton)
            startDownload()
        }
        
        fabSettings.setOnClickListener {
            showSnackbar("Configuración - Próximamente")
        }
        
        formatToggleGroup.addOnButtonCheckedListener { group, checkedId, isChecked ->
            if (isChecked) {
                val format = when (checkedId) {
                    R.id.btnFormatMp4 -> "mp4"
                    R.id.btnFormatMp3 -> "mp3"
                    else -> "mp4"
                }
                logMessage("Formato seleccionado: $format")
            }
        }
    }
    
    private fun fetchVideoInfo(youtubeUrl: String) {
        val selectedFormat = when (formatToggleGroup.checkedButtonId) {
            R.id.btnFormatMp3 -> "mp3"
            else -> "mp4"
        }
        
        infoProgressBar.visibility = View.VISIBLE
        fetchInfoButton.isEnabled = false
        fetchInfoButton.text = "ANALIZANDO..."
        
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val request = Request.Builder()
                    .url("https://ytv.nikoapis.dpdns.org/api/dl/v1/youtube")
                    .post("".toRequestBody("text/plain".toMediaType()))
                    .addHeader("ur", youtubeUrl)
                    .addHeader("format", selectedFormat)
                    .build()
                
                val response = client.newCall(request).execute()
                val responseBody = response.body?.string()
                
                withContext(Dispatchers.Main) {
                    infoProgressBar.visibility = View.GONE
                    fetchInfoButton.isEnabled = true
                    fetchInfoButton.text = getString(R.string.btn_get_info)
                    
                    if (response.isSuccessful && responseBody != null) {
                        processVideoInfo(responseBody)
                    } else {
                        showError("Error en la respuesta: ${response.code}")
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    infoProgressBar.visibility = View.GONE
                    fetchInfoButton.isEnabled = true
                    fetchInfoButton.text = getString(R.string.btn_get_info)
                    showError("Error de conexión: ${e.message}")
                }
            }
        }
    }
    
    private fun processVideoInfo(jsonString: String) {
        try {
            val json = JSONObject(jsonString)
            
            if (json.getBoolean("success")) {
                val vidinfo = json.getJSONObject("vidinfo")
                
                val title = vidinfo.getString("título")
                val thumbnail = vidinfo.getString("miniatura")
                val duration = vidinfo.getString("duración")
                val size = vidinfo.getString("peso")
                val quality = vidinfo.getString("calidad")
                val expiry = vidinfo.getString("expiración")
                downloadUrl = vidinfo.getString("dl")
                fileName = vidinfo.getString("filename")
                
                titleTextView.text = title
                durationTextView.text = "⏱ $duration"
                sizeTextView.text = "📦 $size"
                qualityTextView.text = "🎬 $quality"
                expiryTextView.text = "⏳ $expiry"
                
                fileSize = parseFileSize(size)
                
                Glide.with(this)
                    .load(thumbnail)
                    .centerCrop()
                    .into(thumbnailImageView)
                
                showVideoInfoCard()
                enableDownloadButton()
                
                logMessage("Video analizado: $title")
                showSnackbar("Información del video obtenida")
                
            } else {
                showError("Error en la API")
            }
        } catch (e: Exception) {
            showError("Error procesando datos: ${e.message}")
        }
    }
    
    private fun parseFileSize(sizeString: String): Long {
        return try {
            val value = sizeString.replace(" MB", "").replace(" ", "").toDouble()
            (value * 1024 * 1024).toLong()
        } catch (e: Exception) {
            0L
        }
    }
    
    private fun showVideoInfoCard() {
        if (videoInfoCard.visibility != View.VISIBLE) {
            videoInfoCard.visibility = View.VISIBLE
            val fadeIn = AlphaAnimation(0f, 1f)
            fadeIn.duration = 500
            fadeIn.interpolator = AccelerateDecelerateInterpolator()
            videoInfoCard.startAnimation(fadeIn)
        }
    }
    
    private fun enableDownloadButton() {
        downloadButton.isEnabled = true
        downloadButton.visibility = View.VISIBLE
        val animator = ValueAnimator.ofFloat(0f, 1f)
        animator.duration = 300
        animator.addUpdateListener {
            downloadButton.alpha = it.animatedValue as Float
        }
        animator.start()
    }
    
    private fun startDownload() {
        if (!hasPermissions()) {
            requestPermissions()
            return
        }
        
        downloadButton.isEnabled = false
        downloadProgressLayout.visibility = View.VISIBLE
        downloadStatusTextView.text = "Preparando descarga..."
        downloadPercentTextView.text = "0%"
        downloadProgressBar.progress = 0
        
        val downloadsDir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "TubeDownload"
        )
        
        if (!downloadsDir.exists()) {
            downloadsDir.mkdirs()
        }
        
        val outputFile = File(downloadsDir, fileName)
        
        val request = Request(downloadUrl, outputFile.path)
            .setPriority(Priority.HIGH)
            .setNetworkType(NetworkType.ALL)
        
        fetch?.enqueue(request, { updatedRequest ->
            downloadId = updatedRequest.id
            startTime = System.currentTimeMillis()
            logMessage("Descarga iniciada: $fileName")
            
            setupDownloadListener()
            
        }) { error ->
            showError("Error al iniciar descarga: ${error}")
            downloadButton.isEnabled = true
        }
    }
    
    private fun setupDownloadListener() {
        fetch?.addListener(downloadListener)
    }
    
    private val downloadListener = object : FetchListener {
        override fun onAdded(download: Download) {
            runOnUiThread {
                downloadStatusTextView.text = "Descarga en cola"
            }
        }
        
        override fun onQueued(download: Download, waitingOnNetwork: Boolean) {
            runOnUiThread {
                downloadStatusTextView.text = "En cola..."
            }
        }
        
        override fun onCompleted(download: Download) {
            runOnUiThread {
                downloadStatusTextView.text = "Descarga completada"
                downloadPercentTextView.text = "100%"
                downloadProgressBar.progress = 100
                downloadSpeedTextView.text = ""
                
                showDownloadComplete(download.file)
                logMessage("Descarga completada: ${download.file}")
            }
            fetch?.removeListener(this)
        }
        
        override fun onError(download: Download) {
            runOnUiThread {
                showError("Error en descarga")
                downloadButton.isEnabled = true
            }
            fetch?.removeListener(this)
        }
        
        override fun onProgress(
            download: Download,
            etaInMilliSeconds: Long,
            downloadedBytesPerSecond: Long
        ) {
            runOnUiThread {
                val progress = download.progress
                downloadStatusTextView.text = "Descargando..."
                downloadPercentTextView.text = "$progress%"
                downloadProgressBar.progress = progress
                
                val speed = if (downloadedBytesPerSecond > 0) {
                    val speedKB = downloadedBytesPerSecond / 1024.0
                    String.format("%.1f KB/s", speedKB)
                } else {
                    ""
                }
                
                val elapsed = System.currentTimeMillis() - startTime
                val remaining = if (etaInMilliSeconds > 0) {
                    formatTime(etaInMilliSeconds / 1000)
                } else {
                    ""
                }
                
                downloadSpeedTextView.text = "$speed • $remaining restante"
            }
        }
        
        override fun onPaused(download: Download) {}
        override fun onResumed(download: Download) {}
        override fun onCancelled(download: Download) {}
        override fun onRemoved(download: Download) {}
        override fun onDeleted(download: Download) {}
    }
    
    private fun showDownloadComplete(filePath: String) {
        val file = File(filePath)
        if (file.exists()) {
            showSnackbar("Descarga completada: ${file.name}")
            
            Handler(Looper.getMainLooper()).postDelayed({
                downloadButton.isEnabled = true
                downloadButton.text = "DESCARGAR OTRO"
                
                val animator = ValueAnimator.ofFloat(1f, 0f)
                animator.duration = 1000
                animator.addUpdateListener {
                    downloadProgressLayout.alpha = it.animatedValue as Float
                }
                animator.addListener(object : AnimatorListenerAdapter() {
                    override fun onAnimationEnd(animation: Animator) {
                        downloadProgressLayout.visibility = View.GONE
                        downloadProgressLayout.alpha = 1f
                    }
                })
                animator.start()
            }, 2000)
        }
    }
    
    private fun formatTime(seconds: Long): String {
        val hours = seconds / 3600
        val minutes = (seconds % 3600) / 60
        val secs = seconds % 60
        
        return if (hours > 0) {
            String.format("%02d:%02d:%02d", hours, minutes, secs)
        } else {
            String.format("%02d:%02d", minutes, secs)
        }
    }
    
    private fun getCurrentTime(): String {
        val sdf = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        return sdf.format(Date())
    }
    
    private fun logMessage(message: String) {
        val timestamp = getCurrentTime()
        val logEntry = "[$timestamp] $message\n"
        
        runOnUiThread {
            logTextView.append(logEntry)
            
            val scrollView = logTextView.parent.parent as? ScrollView
            scrollView?.post {
                scrollView.fullScroll(View.FOCUS_DOWN)
            }
        }
    }
    
    private fun showSnackbar(message: String) {
        Snackbar.make(findViewById(android.R.id.content), message, Snackbar.LENGTH_SHORT)
            .setAnimationMode(Snackbar.ANIMATION_MODE_SLIDE)
            .show()
    }
    
    private fun showError(message: String) {
        logMessage("ERROR: $message")
        showSnackbar(message)
    }
    
    private fun animateButtonClick(button: View) {
        button.animate()
            .scaleX(0.95f)
            .scaleY(0.95f)
            .setDuration(100)
            .withEndAction {
                button.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(100)
                    .start()
            }
            .start()
    }
    
    private fun checkPermissions() {
        if (!hasPermissions()) {
            requestPermissions()
        }
    }
    
    private fun hasPermissions(): Boolean {
        return PERMISSIONS.all {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }
    }
    
    private fun requestPermissions() {
        ActivityCompat.requestPermissions(this, PERMISSIONS, PERMISSION_REQUEST_CODE)
    }
    
    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        
        if (requestCode == PERMISSION_REQUEST_CODE) {
            val allGranted = grantResults.all { it == PackageManager.PERMISSION_GRANTED }
            
            if (allGranted) {
                logMessage("Permisos concedidos")
            } else {
                showSnackbar("Algunos permisos fueron denegados")
            }
        }
    }
    
    override fun onDestroy() {
        super.onDestroy()
        fetch?.removeListener(downloadListener)
        fetch?.close()
    }
}