package com.waffle.skylanders

import android.app.PendingIntent
import android.content.Intent
import android.content.IntentFilter
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.MifareClassic
import android.nfc.tech.NfcA
import android.os.Build
import android.os.Bundle
import android.util.Base64
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.edit
import androidx.lifecycle.lifecycleScope
import com.waffle.skylanders.databinding.ActivityMainBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class MainActivity : AppCompatActivity() {

    enum class TagType(val folderName: String, val displayName: String) {
        SKYLANDERS("dumps", "Skylanders"),
        DISNEY_INFINITY("disney_infinity", "Disney Infinity")
    }

    private lateinit var binding: ActivityMainBinding
    private var nfcAdapter: NfcAdapter? = null
    private var pendingIntent: PendingIntent? = null

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    companion object {
        private const val TAG = "ToysToLifeNFC"
        private const val PREFS_NAME = "skylanders_prefs"
        private const val KEY_GITHUB_TOKEN = "github_token"
        private const val TARGET_WEBSITE = "https://wafflecross97.github.io/Skylanders-NFC/"
        private const val GITHUB_REPO_OWNER = "wafflecross97"
        private const val GITHUB_REPO_NAME = "Skylanders-NFC"

        // Skylanders tnp3xxx constants
        private const val CRC_POLY = 0x42f0e1eba9ea3693L
        private const val CRC_MSB = 0x800000000000L
        private const val CRC_TRIM = 0xFFFFFFFFFFFFL
        private const val PRE_FACTOR = 170325572713004L // 2 * 2 * 3 * 1103 * 12868356821
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupNfc()
        setupUI()

        // Check website on app launch
        checkWebsiteStatus()
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        nfcAdapter?.let { adapter ->
            if (adapter.isEnabled) {
                val intentFilters = arrayOf(
                    IntentFilter(NfcAdapter.ACTION_TECH_DISCOVERED),
                    IntentFilter(NfcAdapter.ACTION_TAG_DISCOVERED),
                )
                val techList = arrayOf(
                    arrayOf(MifareClassic::class.java.name),
                    arrayOf(NfcA::class.java.name),
                )
                pendingIntent?.let { pi ->
                    adapter.enableForegroundDispatch(this, pi, intentFilters, techList)
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        nfcAdapter?.disableForegroundDispatch(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun setupNfc() {
        nfcAdapter = NfcAdapter.getDefaultAdapter(this)
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_MUTABLE
        } else {
            0
        }
        val intent = Intent(this, javaClass).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        pendingIntent = PendingIntent.getActivity(this, 0, intent, flags)

        if (nfcAdapter == null) {
            binding.tvNfcStatus.text = getString(R.string.nfc_unsupported)
            log("NFC Hardware unavailable.")
        } else if (!nfcAdapter!!.isEnabled) {
            binding.tvNfcStatus.text = getString(R.string.nfc_disabled)
            log("NFC is currently disabled.")
        } else {
            binding.tvNfcStatus.text = getString(R.string.nfc_ready)
            log("NFC Adapter ready for Skylanders and Disney Infinity figures.")
        }
    }

    private fun setupUI() {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val savedToken = prefs.getString(KEY_GITHUB_TOKEN, "") ?: ""
        if (savedToken.isNotEmpty()) {
            binding.etGithubToken.setText(savedToken)
            binding.tvTokenStatus.text = getString(R.string.token_saved_format, maskToken(savedToken))
            binding.tvTokenStatus.setTextColor(0xFF34D399.toInt())
        }

        binding.btnSaveToken.setOnClickListener {
            val token = binding.etGithubToken.text.toString().trim()
            if (token.isEmpty()) {
                Toast.makeText(this, "Please enter a token", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            prefs.edit { putString(KEY_GITHUB_TOKEN, token) }
            binding.tvTokenStatus.text = getString(R.string.token_saved_format, maskToken(token))
            binding.tvTokenStatus.setTextColor(0xFF34D399.toInt())
            Toast.makeText(this, "GitHub Token saved locally", Toast.LENGTH_SHORT).show()
            log("Saved fine-grained GitHub token locally.")
        }

        binding.btnCheckWebsite.setOnClickListener {
            checkWebsiteStatus()
        }

        binding.btnTestDumpUpload.setOnClickListener {
            performTestDumpAndUpload()
        }

        binding.btnTestDisneyDumpUpload.setOnClickListener {
            performDisneyTestDumpAndUpload()
        }
    }

    private fun maskToken(token: String): String {
        return if (token.length > 8) {
            "${token.take(4)}...${token.takeLast(4)}"
        } else {
            "****"
        }
    }

    private fun checkWebsiteStatus() {
        binding.tvWebsiteStatus.text = getString(R.string.website_checking, TARGET_WEBSITE)
        log("Checking website status: $TARGET_WEBSITE")

        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    val request = Request.Builder()
                        .url(TARGET_WEBSITE)
                        .get()
                        .build()
                    httpClient.newCall(request).execute().use { response ->
                        if (response.isSuccessful) {
                            "Online (HTTP ${response.code} OK)"
                        } else {
                            "Response: HTTP ${response.code}"
                        }
                    }
                } catch (e: Exception) {
                    "Error: ${e.localizedMessage}"
                }
            }
            binding.tvWebsiteStatus.text = getString(R.string.website_status_format, result)
            log("Website check result: $result")
        }
    }

    private fun handleIntent(intent: Intent) {
        val action = intent.action
        if ((NfcAdapter.ACTION_TECH_DISCOVERED == action) ||
            (NfcAdapter.ACTION_TAG_DISCOVERED == action)
        ) {
            val tag: Tag? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(NfcAdapter.EXTRA_TAG)
            }

            tag?.let { processNfcTag(it) }
        }
    }

    private fun detectTagType(uidBytes: ByteArray): TagType {
        return if (uidBytes.size == 7) {
            TagType.DISNEY_INFINITY
        } else {
            TagType.SKYLANDERS
        }
    }

    private fun processNfcTag(tag: Tag) {
        val uidBytes = tag.id ?: return
        val uidHex = bytesToHex(uidBytes).uppercase(Locale.US)
        val tagType = detectTagType(uidBytes)

        log("Discovered NFC Tag (${tagType.displayName}) with UID: $uidHex")
        binding.tvNfcStatus.text = getString(R.string.nfc_processing_uid, tagType.displayName, uidHex)

        lifecycleScope.launch {
            val (dumpData, logMsg) = withContext(Dispatchers.IO) {
                readMifareClassicTag(tag, uidBytes, tagType)
            }
            log(logMsg)
            binding.tvNfcStatus.text = getString(R.string.nfc_read_completed, tagType.displayName, uidHex)

            if (dumpData != null && dumpData.size == 1024) {
                saveDumpLocally(uidHex, dumpData, tagType.folderName)?.let { savedFile ->
                    uploadDumpToGitHub(savedFile.name, dumpData, tagType.folderName)
                }
            } else {
                log("Tag reading failed or did not return 1,024 bytes.")
            }
        }
    }

    private fun readMifareClassicTag(tag: Tag, uidBytes: ByteArray, tagType: TagType): Pair<ByteArray?, String> {
        val mifare = MifareClassic.get(tag)
        if (mifare == null) {
            val nfcA = NfcA.get(tag)
            val nfcAMsg = if (nfcA != null) "NfcA detected (Non-MifareClassic hardware)." else "No MifareClassic support."
            return Pair(null, nfcAMsg)
        }

        val dump = ByteArray(1024)
        val sb = StringBuilder()
        sb.append("Starting MifareClassic background read [").append(tagType.displayName)
            .append("] for UID ").append(bytesToHex(uidBytes)).append("\n")

        try {
            mifare.connect()
            val sectorCount = mifare.sectorCount.coerceAtMost(16)

            for (sector in 0 until sectorCount) {
                val keyA = calcKeyA(uidBytes, sector, tagType)
                val authSuccess = mifare.authenticateSectorWithKeyA(sector, keyA)

                if (authSuccess) {
                    val firstBlock = mifare.sectorToBlock(sector)
                    val blockCount = mifare.getBlockCountInSector(sector)

                    for (b in 0 until blockCount) {
                        val blockIndex = firstBlock + b
                        val blockData = try {
                            mifare.readBlock(blockIndex)
                        } catch (_: Exception) {
                            ByteArray(16)
                        }
                        if ((blockData != null) && (blockData.size == 16)) {
                            System.arraycopy(blockData, 0, dump, blockIndex * 16, 16)
                        }
                    }
                    sb.append("Sector ").append(String.format(Locale.US, "%02d", sector))
                        .append(" authenticated with Key A ").append(bytesToHex(keyA)).append("\n")
                } else {
                    sb.append("Sector ").append(String.format(Locale.US, "%02d", sector))
                        .append(" auth failed. Using derived trailer template.\n")
                    val trailerBlockIndex = mifare.sectorToBlock(sector) + mifare.getBlockCountInSector(sector) - 1
                    val trailer = buildTrailerBlock(keyA)
                    System.arraycopy(trailer, 0, dump, trailerBlockIndex * 16, 16)
                }
            }
            mifare.close()
            return Pair(dump, sb.toString())
        } catch (e: Exception) {
            try { mifare.close() } catch (_: Exception) {}
            return Pair(null, "MifareClassic exception: ${e.localizedMessage}")
        }
    }

    private fun performTestDumpAndUpload() {
        val sampleUidHex = "4A1B2C3D"
        val uidBytes = hexToBytes(sampleUidHex)
        val tagType = TagType.SKYLANDERS
        log("Generating simulated 1,024-byte .dump for Skylanders UID $sampleUidHex...")

        val dumpData = buildTemplateDump(uidBytes, tagType)
        saveDumpLocally(sampleUidHex, dumpData, tagType.folderName)?.let { savedFile ->
            uploadDumpToGitHub(savedFile.name, dumpData, tagType.folderName)
        }
    }

    private fun performDisneyTestDumpAndUpload() {
        val sampleUidHex = "04123456789ABC"
        val uidBytes = hexToBytes(sampleUidHex)
        val tagType = TagType.DISNEY_INFINITY
        log("Generating simulated 1,024-byte .dump for Disney Infinity UID $sampleUidHex...")

        val dumpData = buildTemplateDump(uidBytes, tagType)
        saveDumpLocally(sampleUidHex, dumpData, tagType.folderName)?.let { savedFile ->
            uploadDumpToGitHub(savedFile.name, dumpData, tagType.folderName)
        }
    }

    private fun buildTemplateDump(uidBytes: ByteArray, tagType: TagType): ByteArray {
        val dump = ByteArray(1024)
        for (i in 0 until uidBytes.size.coerceAtMost(16)) {
            dump[i] = uidBytes[i]
        }

        for (sector in 0 until 16) {
            val keyA = calcKeyA(uidBytes, sector, tagType)
            val trailerOffset = ((sector * 4) + 3) * 16
            val trailer = buildTrailerBlock(keyA)
            System.arraycopy(trailer, 0, dump, trailerOffset, 16)
        }
        return dump
    }

    private fun buildTrailerBlock(keyA: ByteArray): ByteArray {
        val trailer = ByteArray(16)
        // Key A (6 bytes)
        System.arraycopy(keyA, 0, trailer, 0, 6)
        // Access Bits (4 bytes: FF 07 80 69)
        trailer[6] = 0xFF.toByte()
        trailer[7] = 0x07.toByte()
        trailer[8] = 0x80.toByte()
        trailer[9] = 0x69.toByte()
        // Key B (6 bytes: FF FF FF FF FF FF)
        for (i in 10 until 16) {
            trailer[i] = 0xFF.toByte()
        }
        return trailer
    }

    private fun calcKeyA(uidBytes: ByteArray, sector: Int, tagType: TagType): ByteArray {
        return when (tagType) {
            TagType.SKYLANDERS -> calcKeyASkylanders(uidBytes, sector)
            TagType.DISNEY_INFINITY -> calcKeyADisneyInfinity(uidBytes)
        }
    }

    /**
     * Disney Infinity Key A derivation per sector
     * SHA-1 digest over PRE (16 bytes) + UID (7 bytes) + POST (15 bytes)
     * Key A (6 bytes) = digest[3..0] reversed + digest[7..6] reversed
     */
    private fun calcKeyADisneyInfinity(uidBytes: ByteArray): ByteArray {
        val preBytes = hexToBytes("64B62D4A27B0892EF03F8087994D5FA9")
        val postBytes = hexToBytes("0019B5CA58B35122F438AA038FEAB3")

        val md = MessageDigest.getInstance("SHA-1")
        md.update(preBytes)
        md.update(uidBytes)
        md.update(postBytes)
        val digest = md.digest()

        val keyA = ByteArray(6)
        keyA[0] = digest[3]
        keyA[1] = digest[2]
        keyA[2] = digest[1]
        keyA[3] = digest[0]
        keyA[4] = digest[7]
        keyA[5] = digest[6]
        return keyA
    }

    /**
     * Skylanders tnp3xxx.py CRC-48 Key A derivation per sector
     */
    private fun calcKeyASkylanders(uidBytes: ByteArray, sector: Int): ByteArray {
        if (sector == 0) {
            return byteArrayOf(
                0x4B.toByte(), 0x0B.toByte(), 0x20.toByte(),
                0x10.toByte(), 0x7C.toByte(), 0xCB.toByte(),
            )
        }

        val input = IntArray(uidBytes.size + 1)
        for (i in uidBytes.indices) {
            input[i] = uidBytes[i].toInt() and 0xFF
        }
        input[uidBytes.size] = sector and 0xFF

        val keyVal = pseudoCrc48(PRE_FACTOR, input)
        val keyBytes = ByteArray(6)
        for (i in 0 until 6) {
            keyBytes[i] = ((keyVal shr (i * 8)) and 0xFFL).toByte()
        }
        return keyBytes
    }

    private fun pseudoCrc48(crcInit: Long, bytesArr: IntArray): Long {
        var crc = crcInit and CRC_TRIM
        for (b in bytesArr) {
            val bVal = b.toLong() and 0xFFL
            crc = crc xor (bVal shl 40)
            repeat(8) {
                crc = if ((crc and CRC_MSB) != 0L) {
                    ((crc shl 1) xor CRC_POLY) and CRC_TRIM
                } else {
                    (crc shl 1) and CRC_TRIM
                }
            }
        }
        return crc
    }

    private fun saveDumpLocally(uidHex: String, dumpData: ByteArray, folderName: String): File? {
        return try {
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val filename = "${uidHex}_$timestamp.dump"

            val dumpDir = File(filesDir, folderName)
            if (!dumpDir.exists()) {
                dumpDir.mkdirs()
            }

            val file = File(dumpDir, filename)
            FileOutputStream(file).use { fos ->
                fos.write(dumpData)
            }
            log("Saved 1,024-byte dump locally at: ${file.absolutePath}")
            file
        } catch (e: Exception) {
            log("Error saving dump locally: ${e.localizedMessage}")
            null
        }
    }

    private fun uploadDumpToGitHub(filename: String, dumpData: ByteArray, folderName: String) {
        val prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val token = prefs.getString(KEY_GITHUB_TOKEN, "") ?: ""

        if (token.isEmpty()) {
            log("GitHub Token not configured. Skipping repository upload.")
            Toast.makeText(this, "Save GitHub Token to upload dumps", Toast.LENGTH_LONG).show()
            return
        }

        val base64Content = Base64.encodeToString(dumpData, Base64.NO_WRAP)
        val uploadUrl = "https://api.github.com/repos/$GITHUB_REPO_OWNER/$GITHUB_REPO_NAME/contents/$folderName/$filename"

        log("Uploading Base64 .dump to GitHub: PUT $uploadUrl...")

        lifecycleScope.launch {
            val (success, message) = withContext(Dispatchers.IO) {
                try {
                    val jsonBody = JSONObject().apply {
                        put("message", "Upload NFC dump $folderName/$filename")
                        put("content", base64Content)
                    }

                    val mediaType = "application/json; charset=utf-8".toMediaType()
                    val body = jsonBody.toString().toRequestBody(mediaType)

                    val request = Request.Builder()
                        .url(uploadUrl)
                        .put(body)
                        .header("Authorization", "Bearer $token")
                        .header("Accept", "application/vnd.github+json")
                        .header("X-GitHub-Api-Version", "2022-11-28")
                        .build()

                    httpClient.newCall(request).execute().use { response ->
                        val respStr = response.body?.string() ?: ""
                        if (response.isSuccessful || response.code == 201 || response.code == 200) {
                            Pair(true, "HTTP ${response.code} Upload Success! File created at $folderName/$filename")
                        } else {
                            Pair(false, "HTTP ${response.code} Error: $respStr")
                        }
                    }
                } catch (e: Exception) {
                    Pair(false, "Upload exception: ${e.localizedMessage}")
                }
            }

            log(message)
            if (success) {
                Toast.makeText(this@MainActivity, "Dump uploaded to GitHub ($folderName/$filename)!", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this@MainActivity, "GitHub Upload Failed: $message", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun bytesToHex(bytes: ByteArray): String {
        val sb = StringBuilder()
        for (b in bytes) {
            sb.append(String.format(Locale.US, "%02X", b))
        }
        return sb.toString()
    }

    private fun hexToBytes(hex: String): ByteArray {
        val len = hex.length
        val data = ByteArray(len / 2)
        var i = 0
        while (i < len) {
            data[i / 2] = ((Character.digit(hex[i], 16) shl 4) + Character.digit(hex[i + 1], 16)).toByte()
            i += 2
        }
        return data
    }

    private fun log(msg: String) {
        Log.d(TAG, msg)
        runOnUiThread {
            val timestamp = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
            val currentText = binding.tvLogs.text.toString()
            binding.tvLogs.text = getString(R.string.log_entry_format, timestamp, msg, currentText)
        }
    }
}
