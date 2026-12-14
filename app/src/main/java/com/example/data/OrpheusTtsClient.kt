package com.example.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class CachedDailyVoiceBrief(
    val dateKey: String,
    val script: String,
    val voice: String,
    val audioFile: File,
    val generatedAtMillis: Long,
    val durationMs: Int = 0
)

/**
 * Dedicated Groq Orpheus English Text-to-Speech client (`canopylabs/orpheus-v1-english`).
 *
 * Handles:
 * 1. Strictly English sanitization ("taka" currency, zero emojis/markdown/৳/Bangla).
 * 2. Smart sentence/clause chunking guaranteed <= 185 characters per request (API hard cap = 200 chars).
 * 3. Sequential `/audio/speech` WAV requests with gentle HTTP 429 backoff (fail-fast on 400/401/403/404).
 * 4. Streaming-safe RIFF/WAVE parsing (handles 0xFFFFFFFF / 0 data sizes & IEEE float → 16-bit PCM conversion).
 * 5. Local caching in `filesDir/briefs/` + exact PCM duration calculation + automatic 7-day pruning.
 */
class OrpheusTtsClient(
    private val appContext: Context
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    companion object {
        const val ORPHEUS_MODEL_ID = "canopylabs/orpheus-v1-english"
        private const val SPEECH_URL = "https://api.groq.com/openai/v1/audio/speech"
        private const val MAX_CHUNK_CHARS = 185
        private const val RETENTION_MS = 7L * 24L * 60L * 60L * 1000L
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()

        val SUPPORTED_VOICES = listOf("troy", "daniel", "austin", "diana", "hannah", "autumn")

        fun normalizeVoice(raw: String): String {
            val clean = raw.trim().lowercase(Locale.US)
            return if (clean in SUPPORTED_VOICES) clean else SUPPORTED_VOICES.first()
        }

        fun todayDateKey(nowMillis: Long = System.currentTimeMillis()): String =
            SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(nowMillis))

        /**
         * Reads exact duration in milliseconds from a standard PCM WAV file header + file length.
         * Works even when MediaPlayer.duration returns 0 or -1.
         */
        fun estimateWavDurationMs(file: File): Int {
            if (!file.exists() || file.length() <= 44L) return 0
            return runCatching {
                val header = ByteArray(44)
                file.inputStream().use { input ->
                    val read = input.read(header)
                    if (read < 44) return@runCatching 0
                }
                val buf = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
                val byteRate = buf.getInt(28)
                val dataBytes = (file.length() - 44L).coerceAtLeast(0L)
                if (byteRate > 0 && dataBytes > 0L) {
                    ((dataBytes * 1000L) / byteRate.toLong()).toInt().coerceAtLeast(1000)
                } else 0
            }.getOrDefault(0)
        }

        /**
         * Sanitizes an English briefing script so Orpheus English pronounces every word cleanly.
         */
        fun sanitizeForOrpheusEnglish(raw: String): String {
            var s = raw
                .replace(Regex("৳\\s*([0-9][0-9,.]*)"), "$1 taka")
                .replace("৳", " taka ")
                .replace(Regex("\\bBDT\\b", RegexOption.IGNORE_CASE), "taka")
                .replace(Regex("[*_`#~•]+"), " ")
                .replace(Regex("(?m)^\\s*[-+]\\s+"), "")
                .replace(Regex("[\\u0980-\\u09FF]+"), " ")

            val sb = StringBuilder(s.length)
            for (ch in s) {
                when {
                    ch in ' '..'~' -> sb.append(ch)
                    ch == '\n' || ch == '\r' || ch == '\t' -> sb.append(' ')
                    ch == '\u2019' || ch == '\u2018' -> sb.append('\'')
                    ch == '\u201C' || ch == '\u201D' -> sb.append('"')
                    ch == '\u2013' || ch == '\u2014' -> sb.append(", ")
                }
            }
            s = sb.toString()
                .replace(Regex("\\s+([.,!?;:])"), "$1")
                .replace(Regex("\\s{2,}"), " ")
                .trim()
            return s
        }

        /**
         * Splits sanitized English text into ordered chunks of strictly <= 185 characters,
         * preferring sentence boundaries (. ! ?), then clause punctuation (, ; :), then word boundaries.
         */
        fun splitIntoOrpheusChunks(sanitizedText: String, maxChars: Int = MAX_CHUNK_CHARS): List<String> {
            val clean = sanitizedText.trim()
            if (clean.isEmpty()) return emptyList()
            if (clean.length <= maxChars) return listOf(clean)

            val rawSentences = clean
                .split(Regex("(?<=[.!?])\\s+"))
                .map { it.trim() }
                .filter { it.isNotEmpty() }

            val atomicSegments = mutableListOf<String>()
            for (sentence in rawSentences) {
                if (sentence.length <= maxChars) {
                    atomicSegments.add(sentence)
                } else {
                    val clauses = sentence
                        .split(Regex("(?<=[,;:])\\s+"))
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                    for (clause in clauses) {
                        if (clause.length <= maxChars) {
                            atomicSegments.add(clause)
                        } else {
                            val words = clause.split(Regex("\\s+"))
                            var cur = StringBuilder()
                            for (w in words) {
                                val wordPiece = if (w.length > maxChars) w.take(maxChars) else w
                                if (cur.isEmpty()) {
                                    cur.append(wordPiece)
                                } else if (cur.length + 1 + wordPiece.length <= maxChars) {
                                    cur.append(' ').append(wordPiece)
                                } else {
                                    atomicSegments.add(cur.toString())
                                    cur = StringBuilder(wordPiece)
                                }
                            }
                            if (cur.isNotEmpty()) atomicSegments.add(cur.toString())
                        }
                    }
                }
            }

            val packed = mutableListOf<String>()
            var bucket = StringBuilder()
            for (seg in atomicSegments) {
                if (bucket.isEmpty()) {
                    bucket.append(seg)
                } else if (bucket.length + 1 + seg.length <= maxChars) {
                    bucket.append(' ').append(seg)
                } else {
                    packed.add(bucket.toString())
                    bucket = StringBuilder(seg)
                }
            }
            if (bucket.isNotEmpty()) packed.add(bucket.toString())

            return packed.map { it.take(maxChars).trim() }.filter { it.isNotEmpty() }
        }
    }

    private fun briefsDir(): File = File(appContext.filesDir, "briefs").apply { mkdirs() }

    private fun filePrefix(isDemoMode: Boolean): String =
        if (isDemoMode) "demo_daily_brief_" else "daily_brief_"

    fun getAudioFileForDate(dateKey: String, isDemoMode: Boolean): File =
        File(briefsDir(), "${filePrefix(isDemoMode)}$dateKey.wav")

    private fun getMetaFileForDate(dateKey: String, isDemoMode: Boolean): File =
        File(briefsDir(), "${filePrefix(isDemoMode)}$dateKey.json")

    /**
     * Loads today's cached English brief if already generated for instant offline replay.
     */
    suspend fun loadTodayCachedBrief(isDemoMode: Boolean): CachedDailyVoiceBrief? = withContext(Dispatchers.IO) {
        val dateKey = todayDateKey()
        val wavFile = getAudioFileForDate(dateKey, isDemoMode)
        val metaFile = getMetaFileForDate(dateKey, isDemoMode)
        if (!wavFile.exists() || wavFile.length() <= 400L || !metaFile.exists()) return@withContext null

        runCatching {
            val json = JSONObject(metaFile.readText(Charsets.UTF_8))
            val script = json.optString("script", "").trim()
            if (script.isBlank()) return@withContext null
            val savedDur = json.optInt("durationMs", 0)
            val resolvedDur = if (savedDur > 0) savedDur else estimateWavDurationMs(wavFile)
            CachedDailyVoiceBrief(
                dateKey = dateKey,
                script = script,
                voice = normalizeVoice(json.optString("voice", "troy")),
                audioFile = wavFile,
                generatedAtMillis = json.optLong("generatedAtMillis", wavFile.lastModified()),
                durationMs = resolvedDur
            )
        }.getOrNull()
    }

    /**
     * Automatically deletes cached brief files older than 7 days to keep local storage lightweight.
     */
    suspend fun pruneOldBriefs() = withContext(Dispatchers.IO) {
        val cutoff = System.currentTimeMillis() - RETENTION_MS
        briefsDir().listFiles()?.forEach { file ->
            if (file.isFile && file.lastModified() < cutoff) {
                runCatching { file.delete() }
            }
        }
    }

    /**
     * Synthesizes a full English briefing script via Groq Orpheus English TTS,
     * splitting into <= 185-char chunks, fetching WAV bytes sequentially, stitching PCM frames
     * into a single valid 16-bit PCM `.wav` file, and persisting metadata for offline replay.
     */
    suspend fun synthesizeAndCacheBrief(
        apiKey: String,
        rawEnglishScript: String,
        voice: String,
        isDemoMode: Boolean,
        onChunkProgress: ((completed: Int, total: Int) -> Unit)? = null
    ): Result<CachedDailyVoiceBrief> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            require(cleanKey.isNotBlank()) { "Configure your Groq API key in Settings first." }

            val sanitized = sanitizeForOrpheusEnglish(rawEnglishScript)
            require(sanitized.isNotBlank()) { "Generated English brief script was empty." }

            val chunks = splitIntoOrpheusChunks(sanitized, MAX_CHUNK_CHARS)
            require(chunks.isNotEmpty()) { "Unable to prepare audio chunks for brief." }

            val safeVoice = normalizeVoice(voice)
            val wavChunks = mutableListOf<ByteArray>()

            chunks.forEachIndexed { index, chunkText ->
                val wavBytes = fetchSingleChunkWavWithRetry(
                    apiKey = cleanKey,
                    voice = safeVoice,
                    chunkText = chunkText
                )
                wavChunks.add(wavBytes)
                onChunkProgress?.invoke(index + 1, chunks.size)
                if (index < chunks.lastIndex) {
                    delay(180L)
                }
            }

            val dateKey = todayDateKey()
            val targetWav = getAudioFileForDate(dateKey, isDemoMode)
            val tempWav = File(briefsDir(), "${targetWav.name}.tmp")
            val stitchedDurationMs = stitchWavChunksToFile(wavChunks, tempWav)
            require(tempWav.exists() && tempWav.length() > 400L) {
                "Orpheus returned empty audio frames. Please try again."
            }
            if (targetWav.exists()) targetWav.delete()
            if (!tempWav.renameTo(targetWav)) {
                tempWav.copyTo(targetWav, overwrite = true)
                tempWav.delete()
            }

            val now = System.currentTimeMillis()
            val finalDurationMs = stitchedDurationMs.coerceAtLeast(estimateWavDurationMs(targetWav))
            val metaObj = JSONObject().apply {
                put("dateKey", dateKey)
                put("model", ORPHEUS_MODEL_ID)
                put("script", sanitized)
                put("voice", safeVoice)
                put("durationMs", finalDurationMs)
                put("generatedAtMillis", now)
            }
            getMetaFileForDate(dateKey, isDemoMode).writeText(metaObj.toString(2), Charsets.UTF_8)

            pruneOldBriefs()

            CachedDailyVoiceBrief(
                dateKey = dateKey,
                script = sanitized,
                voice = safeVoice,
                audioFile = targetWav,
                generatedAtMillis = now,
                durationMs = finalDurationMs
            )
        }
    }

    private class NonRetryableTtsException(message: String) : IllegalStateException(message)

    private suspend fun fetchSingleChunkWavWithRetry(
        apiKey: String,
        voice: String,
        chunkText: String
    ): ByteArray {
        val safeChunk = chunkText.take(MAX_CHUNK_CHARS)
        val payload = JSONObject().apply {
            put("model", ORPHEUS_MODEL_ID)
            put("voice", voice)
            put("input", safeChunk)
            put("response_format", "wav")
        }.toString()

        var lastError: Exception? = null
        val maxAttempts = 3
        for (attempt in 1..maxAttempts) {
            try {
                val req = Request.Builder()
                    .url(SPEECH_URL)
                    .header("Authorization", "Bearer $apiKey")
                    .post(payload.toRequestBody(JSON_MEDIA))
                    .build()

                client.newCall(req).execute().use { resp ->
                    if (resp.code == 429 && attempt < maxAttempts) {
                        val retryAfterSec = resp.header("Retry-After")?.toLongOrNull()
                        val backoffMs = if (retryAfterSec != null && retryAfterSec in 1..15) {
                            retryAfterSec * 1000L
                        } else {
                            attempt * 1_800L
                        }
                        delay(backoffMs)
                        return@use
                    }

                    val bodyBytes = resp.body?.bytes() ?: ByteArray(0)
                    if (!resp.isSuccessful) {
                        val rawStr = runCatching { String(bodyBytes, Charsets.UTF_8) }.getOrDefault("")
                        val apiMsg = runCatching {
                            JSONObject(rawStr).optJSONObject("error")?.optString("message")
                        }.getOrNull()
                        val readable = when {
                            apiMsg != null && apiMsg.contains("terms", ignoreCase = true) ->
                                "Groq requires accepting 'canopylabs/orpheus-v1-english' terms in Groq Console, then tap Play again."
                            resp.code == 401 ->
                                "Invalid Groq API key. Update and verify your key in Settings."
                            resp.code == 429 ->
                                "Groq Orpheus rate limit reached. Wait a moment and tap Retry Audio."
                            !apiMsg.isNullOrBlank() -> apiMsg
                            else -> "Groq Orpheus TTS error (HTTP ${resp.code})"
                        }
                        if (resp.code in listOf(400, 401, 403, 404)) {
                            throw NonRetryableTtsException(readable)
                        }
                        throw IllegalStateException(readable)
                    }
                    if (bodyBytes.size <= 44) {
                        throw IllegalStateException("Received empty WAV audio chunk from Groq Orpheus.")
                    }
                    return bodyBytes
                }
            } catch (e: NonRetryableTtsException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                if (attempt == maxAttempts) throw e
                delay(attempt * 1_200L)
            }
        }
        throw lastError ?: IllegalStateException("Failed to fetch audio chunk from Groq Orpheus.")
    }

    private data class ParsedWav(
        val numChannels: Short,
        val sampleRate: Int,
        val byteRate: Int,
        val blockAlign: Short,
        val bitsPerSample: Short,
        val pcm16Data: ByteArray
    )

    private fun parseWav(bytes: ByteArray): ParsedWav {
        require(bytes.size >= 44) { "Invalid WAV chunk (too short: ${bytes.size} bytes)" }
        val riff = String(bytes, 0, 4, Charsets.US_ASCII)
        val wave = String(bytes, 8, 4, Charsets.US_ASCII)
        require(riff == "RIFF" && wave == "WAVE") { "Response is not a valid RIFF/WAVE file" }

        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        var offset = 12

        var audioFormat: Short = 1
        var numChannels: Short = 1
        var sampleRate = 24_000
        var bitsPerSample: Short = 16
        var rawPcm: ByteArray? = null

        while (offset + 8 <= bytes.size) {
            val chunkId = String(bytes, offset, 4, Charsets.US_ASCII)
            val rawSizeUnsigned = buf.getInt(offset + 4).toLong() and 0xFFFFFFFFL
            val dataStart = offset + 8
            val remaining = (bytes.size - dataStart).toLong().coerceAtLeast(0L)

            if (chunkId == "fmt " && remaining >= 16L) {
                audioFormat = buf.getShort(dataStart)
                numChannels = buf.getShort(dataStart + 2).coerceAtLeast(1)
                sampleRate = buf.getInt(dataStart + 4).coerceAtLeast(8_000)
                bitsPerSample = buf.getShort(dataStart + 14).coerceAtLeast(8)
            } else if (chunkId == "data") {
                // Streaming TTS WAV headers often write 0xFFFFFFFF or 0 for unknown chunk size:
                // treat 0, sentinel (>= 0x7FFFFFFF), or out-of-bounds sizes as "read until EOF".
                val effectiveLen = if (rawSizeUnsigned == 0L || rawSizeUnsigned >= 0x7FFFFFFFL || rawSizeUnsigned > remaining) {
                    remaining.toInt()
                } else {
                    rawSizeUnsigned.toInt()
                }
                rawPcm = bytes.copyOfRange(dataStart, (dataStart + effectiveLen).coerceAtMost(bytes.size))
                break
            }

            if (rawSizeUnsigned > remaining) break
            val paddedSize = rawSizeUnsigned + (rawSizeUnsigned and 1L)
            val nextOffset = dataStart + paddedSize.toInt()
            if (nextOffset <= offset) break
            offset = nextOffset
        }

        val extractedPcm = (rawPcm?.takeIf { it.isNotEmpty() }) ?: bytes.copyOfRange(44, bytes.size)

        // Normalize 32-bit IEEE Float WAV (audioFormat == 3) to universal 16-bit Signed PCM
        // so Android MediaPlayer plays cleanly across all hardware & emulators.
        val normalizedPcm16: ByteArray
        val outBitsPerSample: Short
        if (audioFormat.toInt() == 3 && bitsPerSample.toInt() == 32) {
            val sampleCount = extractedPcm.size / 4
            val floatBuf = ByteBuffer.wrap(extractedPcm).order(ByteOrder.LITTLE_ENDIAN)
            val outBuf = ByteBuffer.allocate(sampleCount * 2).order(ByteOrder.LITTLE_ENDIAN)
            for (i in 0 until sampleCount) {
                val f = floatBuf.getFloat(i * 4).coerceIn(-1f, 1f)
                val s16 = (f * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                outBuf.putShort(s16)
            }
            normalizedPcm16 = outBuf.array()
            outBitsPerSample = 16
        } else {
            normalizedPcm16 = extractedPcm
            outBitsPerSample = bitsPerSample
        }

        val outBlockAlign = (numChannels.toInt() * (outBitsPerSample.toInt() / 8)).coerceAtLeast(1).toShort()
        val outByteRate = sampleRate * outBlockAlign.toInt()

        return ParsedWav(
            numChannels = numChannels,
            sampleRate = sampleRate,
            byteRate = outByteRate,
            blockAlign = outBlockAlign,
            bitsPerSample = outBitsPerSample,
            pcm16Data = normalizedPcm16
        )
    }

    /**
     * Stitches parsed PCM chunks into a single valid standard 16-bit PCM RIFF/WAVE file
     * and returns its exact audio duration in milliseconds.
     */
    private fun stitchWavChunksToFile(wavChunks: List<ByteArray>, outputFile: File): Int {
        require(wavChunks.isNotEmpty()) { "No WAV chunks to stitch" }
        val parsedList = wavChunks.map { parseWav(it) }
        val primary = parsedList.first()

        val silenceBytes = ((primary.byteRate * 90L) / 1000L).toInt().let { raw ->
            val align = primary.blockAlign.toInt().coerceAtLeast(1)
            (raw / align) * align
        }.coerceAtLeast(0)
        val silencePad = ByteArray(silenceBytes)

        val pcmStream = ByteArrayOutputStream()
        parsedList.forEachIndexed { idx, parsed ->
            pcmStream.write(parsed.pcm16Data)
            if (idx < parsedList.lastIndex && silencePad.isNotEmpty()) {
                pcmStream.write(silencePad)
            }
        }
        val combinedPcm = pcmStream.toByteArray()
        require(combinedPcm.isNotEmpty()) { "Orpheus WAV audio stream contained zero PCM samples." }

        val dataSize = combinedPcm.size
        val riffChunkSize = 36 + dataSize

        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(riffChunkSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16)
            putShort(1) // Linear PCM
            putShort(primary.numChannels)
            putInt(primary.sampleRate)
            putInt(primary.byteRate)
            putShort(primary.blockAlign)
            putShort(primary.bitsPerSample)
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }.array()

        FileOutputStream(outputFile).use { fos ->
            fos.write(header)
            fos.write(combinedPcm)
            fos.flush()
        }

        return if (primary.byteRate > 0) {
            ((dataSize.toLong() * 1000L) / primary.byteRate.toLong()).toInt().coerceAtLeast(1000)
        } else {
            0
        }
    }
}
