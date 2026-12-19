package com.ice2322.videodownloader

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.util.Log
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private enum class OutputFormat(val labelRes: Int) {
        BEST_MP4(R.string.format_best),
        MP4_1080(R.string.format_1080),
        MP4_720(R.string.format_720),
        MP3(R.string.format_mp3),
    }

    companion object {
        private const val TAG = "MainActivity"
        private const val REQ_STORAGE = 1001
        private const val PROCESS_ID = "video-downloader-main"
        private const val DOWNLOAD_SUBDIR = "VideoDownloader"
        private const val MAX_LOG_LINES = 200
        private const val MAX_LOG_LINE_LENGTH = 300

        /** yt-dlp 진행률 출력 줄 (예: "[download]  42.3% of ... ETA 00:15") */
        private val PROGRESS_LINE = Regex("""^\[download]\s+\d+(\.\d+)?%""")
        private val URL_IN_TEXT = Regex("""https?://[^\s]+""")
        private val URL_PATTERN = Regex("""^https?://[^\s/$.?#][^\s]*$""")
        private val BARE_DOMAIN = Regex("""^[\w-]+(\.[\w-]+)+([/?#]\S*)?$""")
    }

    private lateinit var etUrl: EditText
    private lateinit var btnPaste: Button
    private lateinit var btnClear: Button
    private lateinit var rgFormat: RadioGroup
    private lateinit var cbAria2c: CheckBox
    private lateinit var btnDownload: Button
    private lateinit var btnCancel: Button
    private lateinit var btnUpdate: Button
    private lateinit var progressBar: ProgressBar
    private lateinit var tvPercent: TextView
    private lateinit var tvStatus: TextView
    private lateinit var tvLog: TextView
    private lateinit var logScroll: ScrollView
    private lateinit var tvVersion: TextView

    private val logLines = ArrayList<String>()

    @Volatile
    private var downloading = false

    @Volatile
    private var updating = false

    private var pendingStartAfterPermission = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        etUrl = findViewById(R.id.et_url)
        btnPaste = findViewById(R.id.btn_paste)
        btnClear = findViewById(R.id.btn_clear)
        rgFormat = findViewById(R.id.rg_format)
        cbAria2c = findViewById(R.id.cb_aria2c)
        btnDownload = findViewById(R.id.btn_download)
        btnCancel = findViewById(R.id.btn_cancel)
        btnUpdate = findViewById(R.id.btn_update)
        progressBar = findViewById(R.id.progress_bar)
        tvPercent = findViewById(R.id.tv_percent)
        tvStatus = findViewById(R.id.tv_status)
        tvLog = findViewById(R.id.tv_log)
        logScroll = findViewById(R.id.log_scroll)
        tvVersion = findViewById(R.id.tv_version)

        btnPaste.setOnClickListener { pasteFromClipboard() }
        btnClear.setOnClickListener {
            etUrl.setText("")
            etUrl.error = null
            etUrl.requestFocus()
        }
        btnDownload.setOnClickListener { onDownloadClicked() }
        btnCancel.setOnClickListener { cancelDownload() }
        btnUpdate.setOnClickListener { updateYtdlp() }
        etUrl.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE) {
                onDownloadClicked()
                true
            } else {
                false
            }
        }

        tvStatus.text = getString(R.string.status_ready)
        updateVersionLabel()
        setDownloadingUi(false)
    }

    // ---------------------------------------------------------------------
    // 클립보드 / 주소 입력
    // ---------------------------------------------------------------------

    private fun pasteFromClipboard() {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clip = cm?.primaryClip
        val raw = if (clip != null && clip.itemCount > 0) {
            clip.getItemAt(0).coerceToText(this)?.toString()
        } else {
            null
        }

        if (raw.isNullOrBlank()) {
            Toast.makeText(this, R.string.toast_clipboard_empty, Toast.LENGTH_SHORT).show()
            return
        }

        val url = extractUrl(raw)
        if (url == null) {
            Toast.makeText(this, R.string.toast_clipboard_not_url, Toast.LENGTH_SHORT).show()
            return
        }

        etUrl.error = null
        etUrl.setText(url)
        etUrl.setSelection(url.length)
        appendLog(getString(R.string.log_pasted))
    }

    /** 공유 문구처럼 주소가 섞여 있어도 첫 번째 http(s) 주소를 뽑아냅니다. */
    private fun extractUrl(text: String): String? {
        val direct = URL_IN_TEXT.find(text)?.value
        if (direct != null) {
            return direct.trimEnd('.', ',', ')', ']', '}', '"', '\'')
        }
        val trimmed = text.trim()
        return if (BARE_DOMAIN.matches(trimmed)) "https://$trimmed" else null
    }

    /** 입력란의 주소를 다듬고 검증합니다. http(s):// 가 없으면 https:// 를 붙입니다. */
    private fun normalizeInputUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val candidate = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
        if (candidate.any { it.isWhitespace() }) return null
        return if (URL_PATTERN.matches(candidate)) candidate else null
    }

    // ---------------------------------------------------------------------
    // 저장 권한 / 다운로드 폴더
    // ---------------------------------------------------------------------

    private fun hasStoragePermission(): Boolean {
        // Android 11(API 30) 이상: Download 폴더에는 권한 없이 내 파일을 만들 수 있습니다.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) return true
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQ_STORAGE) return

        val granted = grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED
        val shouldStart = pendingStartAfterPermission
        pendingStartAfterPermission = false

        if (granted) {
            if (shouldStart) {
                val url = normalizeInputUrl(etUrl.text.toString())
                if (url != null) startDownload(url)
            }
        } else {
            Toast.makeText(this, R.string.toast_storage_permission_needed, Toast.LENGTH_LONG).show()
        }
    }

    @Suppress("DEPRECATION")
    private fun downloadDirectory(): File {
        val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        return File(downloads, DOWNLOAD_SUBDIR)
    }

    // ---------------------------------------------------------------------
    // 다운로드
    // ---------------------------------------------------------------------

    private fun onDownloadClicked() {
        if (downloading) return
        if (updating) {
            Toast.makeText(this, R.string.toast_busy_updating, Toast.LENGTH_SHORT).show()
            return
        }

        val raw = etUrl.text.toString()
        val url = normalizeInputUrl(raw)
        if (url == null) {
            val msg = if (raw.isBlank()) {
                getString(R.string.error_url_empty)
            } else {
                getString(R.string.error_url_invalid)
            }
            etUrl.error = msg
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            return
        }
        etUrl.error = null
        etUrl.setText(url)

        if (!hasStoragePermission()) {
            pendingStartAfterPermission = true
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE),
                REQ_STORAGE
            )
            return
        }

        startDownload(url)
    }

    private fun startDownload(url: String) {
        if (downloading) return

        val dir = downloadDirectory()
        if (!dir.exists() && !dir.mkdirs()) {
            val msg = getString(R.string.error_mkdir, dir.absolutePath)
            tvStatus.text = getString(R.string.status_failed)
            appendLog(msg)
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
            return
        }

        val format = when (rgFormat.checkedRadioButtonId) {
            R.id.rb_best -> OutputFormat.BEST_MP4
            R.id.rb_720 -> OutputFormat.MP4_720
            R.id.rb_mp3 -> OutputFormat.MP3
            else -> OutputFormat.MP4_1080
        }
        val useAria2c = cbAria2c.isChecked
        val before = snapshotDir(dir)

        downloading = true
        setDownloadingUi(true)
        progressBar.progress = 0
        tvPercent.text = getString(R.string.percent_zero)
        tvStatus.text = getString(R.string.status_preparing)

        appendLog("──────────────────────────────")
        appendLog(getString(R.string.log_start))
        appendLog("URL: $url")
        appendLog("형식: ${getString(format.labelRes)} (aria2c ${if (useAria2c) "사용" else "미사용"})")
        appendLog("저장 폴더: ${dir.absolutePath}")

        Thread {
            try {
                if (!App.awaitInit(120)) {
                    val detail = App.initError?.let { " (${it.localizedMessage ?: it.javaClass.simpleName})" } ?: ""
                    throw IllegalStateException(getString(R.string.error_init_failed) + detail)
                }

                val request = buildRequest(url, dir, format, useAria2c)
                YoutubeDL.getInstance().execute(request, PROCESS_ID, false) { progress, etaSeconds, line ->
                    onProgress(progress, etaSeconds, line)
                }

                val newFiles = findNewFiles(dir, before)
                if (newFiles.isNotEmpty()) {
                    MediaScannerConnection.scanFile(
                        applicationContext,
                        newFiles.map { it.absolutePath }.toTypedArray(),
                        null,
                        null
                    )
                }

                runOnUiThread {
                    downloading = false
                    setDownloadingUi(false)
                    progressBar.progress = 100
                    tvPercent.text = getString(R.string.percent_full)
                    tvStatus.text = getString(R.string.status_done_scan)
                    val names = newFiles.joinToString(", ") { it.name }
                    appendLog(getString(R.string.log_done, names.ifEmpty { dir.absolutePath }))
                    val toast = if (newFiles.isNotEmpty()) {
                        getString(R.string.toast_done, newFiles.first().name)
                    } else {
                        getString(R.string.toast_done_no_file)
                    }
                    Toast.makeText(this, toast, Toast.LENGTH_LONG).show()
                }
            } catch (e: YoutubeDL.CanceledException) {
                handleCanceled()
            } catch (e: InterruptedException) {
                handleCanceled()
            } catch (e: Throwable) {
                Log.e(TAG, "다운로드 실패", e)
                val rawMessage = e.localizedMessage ?: e.toString()
                val friendly = friendlyError(rawMessage)
                val tail = errorTail(rawMessage)
                runOnUiThread {
                    downloading = false
                    setDownloadingUi(false)
                    tvStatus.text = getString(R.string.status_failed)
                    appendLog(getString(R.string.log_failed, friendly))
                    tail.forEach { appendLog(it) }
                    Toast.makeText(this, friendly, Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }

    private fun handleCanceled() {
        runOnUiThread {
            if (!downloading) return@runOnUiThread
            downloading = false
            setDownloadingUi(false)
            tvStatus.text = getString(R.string.status_canceled)
            appendLog(getString(R.string.log_canceled))
        }
    }

    private fun cancelDownload() {
        if (!downloading) return
        tvStatus.text = getString(R.string.status_canceling)
        val destroyed = try {
            YoutubeDL.getInstance().destroyProcessById(PROCESS_ID)
        } catch (e: Throwable) {
            Log.w(TAG, "프로세스 취소 중 오류", e)
            false
        }
        if (!destroyed) {
            Log.w(TAG, "취소할 다운로드 프로세스를 찾지 못했습니다.")
        }
    }

    private fun buildRequest(
        url: String,
        dir: File,
        format: OutputFormat,
        useAria2c: Boolean
    ): YoutubeDLRequest {
        val request = YoutubeDLRequest(url)
        request.addOption("--no-mtime")
        request.addOption("--newline")
        request.addOption("--no-playlist")
        request.addOption("-o", File(dir, "%(title).200B [%(id)s].%(ext)s").absolutePath)

        when (format) {
            OutputFormat.BEST_MP4 -> {
                request.addOption(
                    "-f",
                    "bestvideo[ext=mp4]+bestaudio[ext=m4a]/bestvideo+bestaudio/best[ext=mp4]/best"
                )
                request.addOption("--merge-output-format", "mp4")
            }

            OutputFormat.MP4_1080 -> {
                request.addOption(
                    "-f",
                    "bestvideo[height<=1080][ext=mp4]+bestaudio[ext=m4a]/bestvideo[height<=1080]+bestaudio/best[height<=1080][ext=mp4]/best[height<=1080]/best"
                )
                request.addOption("--merge-output-format", "mp4")
            }

            OutputFormat.MP4_720 -> {
                request.addOption(
                    "-f",
                    "bestvideo[height<=720][ext=mp4]+bestaudio[ext=m4a]/bestvideo[height<=720]+bestaudio/best[height<=720][ext=mp4]/best[height<=720]/best"
                )
                request.addOption("--merge-output-format", "mp4")
            }

            OutputFormat.MP3 -> {
                request.addOption("-f", "bestaudio/best")
                request.addOption("-x")
                request.addOption("--audio-format", "mp3")
                request.addOption("--audio-quality", "0")
            }
        }

        if (useAria2c) {
            request.addOption("--downloader", "libaria2c.so")
        }
        return request
    }

    private fun onProgress(progress: Float, etaSeconds: Long, line: String) {
        val text = line.trim()
        val isProgressLine = PROGRESS_LINE.containsMatchIn(text)
        runOnUiThread {
            if (!downloading) return@runOnUiThread
            if (progress >= 0f) {
                val percent = progress.toInt().coerceIn(0, 100)
                progressBar.progress = percent
                tvPercent.text = if (etaSeconds >= 0) {
                    getString(R.string.percent_eta, percent, formatEta(etaSeconds))
                } else {
                    getString(R.string.percent_only, percent)
                }
            }
            if (text.isNotEmpty()) {
                tvStatus.text = if (text.length <= 160) text else getString(R.string.status_downloading)
                if (!isProgressLine) appendLog(text)
            }
        }
    }

    private fun formatEta(seconds: Long): String {
        return if (seconds >= 3600) {
            String.format(Locale.US, "%d:%02d:%02d", seconds / 3600, (seconds % 3600) / 60, seconds % 60)
        } else {
            String.format(Locale.US, "%02d:%02d", seconds / 60, seconds % 60)
        }
    }

    /** 다운로드 전후 폴더를 비교해 새로 생기거나 바뀐 파일만 찾습니다. */
    private fun snapshotDir(dir: File): Map<String, Long> {
        val result = HashMap<String, Long>()
        dir.listFiles()?.forEach { f ->
            if (f.isFile) result[f.name] = f.lastModified()
        }
        return result
    }

    private fun findNewFiles(dir: File, before: Map<String, Long>): List<File> {
        val files = dir.listFiles() ?: return emptyList()
        return files.filter { f ->
            f.isFile &&
                !f.name.endsWith(".part") &&
                !f.name.endsWith(".ytdl") &&
                !f.name.endsWith(".temp") &&
                before[f.name] != f.lastModified()
        }.sortedBy { it.lastModified() }
    }

    // ---------------------------------------------------------------------
    // yt-dlp 업데이트
    // ---------------------------------------------------------------------

    private fun updateYtdlp() {
        if (updating || downloading) return

        updating = true
        btnUpdate.isEnabled = false
        btnUpdate.text = getString(R.string.btn_updating)
        tvStatus.text = getString(R.string.status_updating_ytdlp)
        appendLog(getString(R.string.log_update_start))

        Thread {
            try {
                if (!App.awaitInit(120)) {
                    throw IllegalStateException(getString(R.string.error_init_failed))
                }
                val status = YoutubeDL.getInstance()
                    .updateYoutubeDL(applicationContext, YoutubeDL.UpdateChannel.STABLE)
                val msg = if (status == YoutubeDL.UpdateStatus.DONE) {
                    getString(R.string.log_update_done)
                } else {
                    getString(R.string.log_update_latest)
                }
                runOnUiThread {
                    updating = false
                    restoreUpdateButton()
                    updateVersionLabel()
                    tvStatus.text = msg
                    appendLog(msg)
                    Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                }
            } catch (e: Throwable) {
                Log.e(TAG, "yt-dlp 업데이트 실패", e)
                val msg = getString(
                    R.string.log_update_failed,
                    e.localizedMessage ?: e.javaClass.simpleName
                )
                runOnUiThread {
                    updating = false
                    restoreUpdateButton()
                    tvStatus.text = getString(R.string.status_update_failed)
                    appendLog(msg)
                    Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }

    private fun restoreUpdateButton() {
        btnUpdate.text = getString(R.string.btn_update)
        btnUpdate.isEnabled = !downloading && !updating
    }

    private fun updateVersionLabel() {
        val ytVersion = try {
            YoutubeDL.getInstance().versionName(applicationContext)
        } catch (e: Throwable) {
            null
        }
        val appVersion = try {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, 0).versionName
        } catch (e: Throwable) {
            "1.0.0"
        }
        val shownYt = if (ytVersion.isNullOrBlank()) {
            getString(R.string.ytdlp_version_default)
        } else {
            ytVersion
        }
        tvVersion.text = getString(R.string.version_label, appVersion ?: "-", shownYt)
    }

    // ---------------------------------------------------------------------
    // UI 보조
    // ---------------------------------------------------------------------

    private fun setDownloadingUi(isDownloading: Boolean) {
        btnDownload.isEnabled = !isDownloading
        btnDownload.text = if (isDownloading) {
            getString(R.string.btn_downloading)
        } else {
            getString(R.string.btn_download)
        }
        btnCancel.isEnabled = isDownloading
        btnCancel.visibility = if (isDownloading) View.VISIBLE else View.GONE
        etUrl.isEnabled = !isDownloading
        btnPaste.isEnabled = !isDownloading
        btnClear.isEnabled = !isDownloading
        rgFormat.isEnabled = !isDownloading
        for (i in 0 until rgFormat.childCount) {
            rgFormat.getChildAt(i).isEnabled = !isDownloading
        }
        cbAria2c.isEnabled = !isDownloading
        btnUpdate.isEnabled = !isDownloading && !updating
    }

    private fun appendLog(line: String) {
        val clean = line.replace('\r', ' ').trim()
        if (clean.isEmpty()) return
        val text = if (clean.length > MAX_LOG_LINE_LENGTH) {
            clean.take(MAX_LOG_LINE_LENGTH) + "…"
        } else {
            clean
        }
        logLines.add(text)
        while (logLines.size > MAX_LOG_LINES) {
            logLines.removeAt(0)
        }
        tvLog.text = logLines.joinToString("\n")
        logScroll.post { logScroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun friendlyError(raw: String): String {
        val lower = raw.lowercase(Locale.ROOT)
        return when {
            lower.contains("sign in to confirm") || lower.contains("not a bot") || lower.contains("bot") ||
                lower.contains("cookies") && lower.contains("youtube") ->
                getString(R.string.error_bot_check)

            lower.contains("unsupported url") ->
                getString(R.string.error_unsupported_url)

            lower.contains("video unavailable") || lower.contains("private video") ||
                lower.contains("this video is not available") || lower.contains("has been removed") ||
                lower.contains("removed by the uploader") ->
                getString(R.string.error_unavailable)

            lower.contains("requested format is not available") ->
                getString(R.string.error_format)

            lower.contains("no space left") || lower.contains("enospc") ->
                getString(R.string.error_no_space)

            lower.contains("unable to download") || lower.contains("timed out") ||
                lower.contains("network") || lower.contains("connection") ||
                lower.contains("failed to resolve") || lower.contains("getaddrinfo") ||
                lower.contains("urlopen error") ->
                getString(R.string.error_network)

            else -> getString(R.string.error_generic, shortError(raw))
        }
    }

    private fun shortError(raw: String): String {
        val lines = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val errLine = lines.lastOrNull { it.startsWith("ERROR:") } ?: lines.lastOrNull() ?: raw.trim()
        return if (errLine.length > 240) errLine.take(240) + "…" else errLine
    }

    private fun errorTail(raw: String): List<String> {
        return raw.lines().map { it.trim() }.filter { it.isNotEmpty() }.takeLast(6)
    }
}
