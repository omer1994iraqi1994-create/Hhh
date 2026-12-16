package com.example.data.network

import com.example.domain.model.SpeedSample
import com.example.domain.model.SpeedTestPhase
import com.example.domain.model.SpeedTestState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToLong

class SpeedTestEngine {

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(12, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    fun runRealSpeedTest(): Flow<SpeedTestState> = flow {
        val samples = mutableListOf<SpeedSample>()
        var state = SpeedTestState(
            phase = SpeedTestPhase.PING,
            progress = 0.05f,
            lastServerHost = "speed.cloudflare.com",
        )
        emit(state)

        // 1. Real Ping & Jitter across 6 consecutive HTTP RTT probes
        val pingUrl = "https://speed.cloudflare.com/__down?bytes=0"
        val rtts = mutableListOf<Long>()
        var usedFallbackHost = false

        for (i in 0 until 6) {
            currentCoroutineContext().ensureActive()
            val probeUrl = if (!usedFallbackHost) pingUrl else "https://www.google.com/generate_204"
            val rtt = measureSingleRttMs(probeUrl)
            if (rtt != null) {
                rtts.add(rtt)
            } else if (!usedFallbackHost) {
                usedFallbackHost = true
                val fallbackRtt = measureSingleRttMs("https://www.google.com/generate_204")
                if (fallbackRtt != null) rtts.add(fallbackRtt)
            }
            state = state.copy(progress = 0.05f + ((i + 1) / 6f) * 0.15f)
            emit(state)
        }

        if (rtts.isEmpty()) {
            emit(
                state.copy(
                    phase = SpeedTestPhase.FAILED,
                    progress = 0f,
                    errorMessage = "تعذر الوصول إلى خادم القياس. تأكد من اتصال الإنترنت ثم أعد المحاولة.",
                ),
            )
            return@flow
        }

        val avgPing = rtts.average().roundToLong().coerceAtLeast(1L)
        val jitter = if (rtts.size >= 2) {
            rtts.zipWithNext { a, b -> abs(a - b) }.average().roundToLong()
        } else {
            0L
        }

        state = state.copy(
            pingMs = avgPing,
            jitterMs = jitter,
            phase = SpeedTestPhase.DOWNLOAD,
            progress = 0.22f,
        )
        emit(state)

        // 2. Real Download Speed Measurement (up to 7 seconds or 15 MB)
        val downloadResult = try {
            measureDownloadMbps(
                onSample = { elapsedSec, instantMbps, progressFraction ->
                    samples.add(SpeedSample(elapsedSec, instantMbps.toFloat(), isUpload = false))
                    state = state.copy(
                        liveMbps = instantMbps,
                        downloadMbps = instantMbps,
                        samples = samples.toList(),
                        progress = 0.22f + progressFraction * 0.43f,
                    )
                    emit(state)
                },
            )
        } catch (e: IOException) {
            emit(
                state.copy(
                    phase = SpeedTestPhase.FAILED,
                    errorMessage = "فشل قياس التنزيل: ${e.localizedMessage ?: "خطأ في الاتصال"}",
                ),
            )
            return@flow
        }

        state = state.copy(
            downloadMbps = downloadResult,
            liveMbps = 0.0,
            phase = SpeedTestPhase.UPLOAD,
            progress = 0.65f,
        )
        emit(state)

        // 3. Real Upload Speed Measurement (up to 6 seconds or 4 MB)
        var uploadResult = 0.0
        try {
            measureUploadMbpsFlow().collect { sampleOrFinal ->
                if (sampleOrFinal.isFinal) {
                    uploadResult = sampleOrFinal.mbps
                } else {
                    samples.add(
                        SpeedSample(
                            elapsedSeconds = sampleOrFinal.elapsedSec,
                            mbps = sampleOrFinal.mbps.toFloat(),
                            isUpload = true,
                        ),
                    )
                    state = state.copy(
                        liveMbps = sampleOrFinal.mbps,
                        uploadMbps = sampleOrFinal.mbps,
                        samples = samples.toList(),
                        progress = 0.65f + sampleOrFinal.progress * 0.35f,
                    )
                    emit(state)
                }
            }
        } catch (e: IOException) {
            emit(
                state.copy(
                    phase = SpeedTestPhase.FAILED,
                    errorMessage = "فشل قياس الرفع: ${e.localizedMessage ?: "خطأ في الاتصال"}",
                ),
            )
            return@flow
        }

        emit(
            state.copy(
                phase = SpeedTestPhase.COMPLETED,
                progress = 1f,
                liveMbps = 0.0,
                downloadMbps = downloadResult,
                uploadMbps = uploadResult,
                pingMs = avgPing,
                jitterMs = jitter,
                samples = samples.toList(),
                errorMessage = null,
                lastServerHost = if (usedFallbackHost) "google.com / cloudflare" else "speed.cloudflare.com",
            ),
        )
    }.flowOn(Dispatchers.IO)

    private data class UploadTick(
        val elapsedSec: Float,
        val mbps: Double,
        val progress: Float,
        val isFinal: Boolean,
    )

    private fun measureSingleRttMs(url: String): Long? {
        val req = Request.Builder()
            .url(url)
            .header("Cache-Control", "no-store")
            .get()
            .build()
        return try {
            val start = System.nanoTime()
            client.newCall(req).execute().use { resp ->
                if (resp.code in 200..399) {
                    ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun measureDownloadMbps(
        onSample: suspend (elapsedSec: Float, mbps: Double, progress: Float) -> Unit,
    ): Double {
        val url = "https://speed.cloudflare.com/__down?bytes=15000000"
        val req = Request.Builder()
            .url(url)
            .header("Cache-Control", "no-store")
            .get()
            .build()

        val maxDurationNs = 7_000_000_000L
        client.newCall(req).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}")
            }
            val body = response.body ?: throw IOException("استجابة فارغة من الخادم")
            val source = body.byteStream()
            val buffer = ByteArray(16 * 1024)
            var totalBytes = 0L
            var windowBytes = 0L
            val startNs = System.nanoTime()
            var lastSampleNs = startNs

            while (true) {
                currentCoroutineContext().ensureActive()
                val read = source.read(buffer)
                if (read == -1) break
                totalBytes += read
                windowBytes += read

                val nowNs = System.nanoTime()
                val totalElapsedNs = nowNs - startNs
                val windowElapsedNs = nowNs - lastSampleNs

                if (windowElapsedNs >= 250_000_000L && windowElapsedNs > 0L) {
                    val windowMbps = (windowBytes * 8.0) / (windowElapsedNs / 1_000_000_000.0) / 1_000_000.0
                    val progress = (totalElapsedNs.toFloat() / maxDurationNs.toFloat()).coerceIn(0f, 1f)
                    onSample(totalElapsedNs / 1_000_000_000f, windowMbps, progress)
                    lastSampleNs = nowNs
                    windowBytes = 0L
                }

                if (totalElapsedNs >= maxDurationNs) break
            }

            val finalElapsedSec = ((System.nanoTime() - startNs).coerceAtLeast(1L)) / 1_000_000_000.0
            if (totalBytes == 0L) throw IOException("لم يتم استلام بيانات")
            return (totalBytes * 8.0) / finalElapsedSec / 1_000_000.0
        }
    }

    private fun measureUploadMbpsFlow(): Flow<UploadTick> = kotlinx.coroutines.flow.channelFlow {
        val totalUploadBytes = 4L * 1024L * 1024L
        val maxDurationNs = 6_000_000_000L
        val startNs = System.nanoTime()
        var uploadedBytes = 0L

        val body = object : RequestBody() {
            override fun contentType() = "application/octet-stream".toMediaType()

            override fun contentLength(): Long = -1L

            override fun writeTo(sink: BufferedSink) {
                val chunk = ByteArray(16 * 1024) { 0x5A }
                var lastEmitNs = System.nanoTime()
                var windowBytes = 0L
                while (uploadedBytes < totalUploadBytes) {
                    val nowNs = System.nanoTime()
                    if (nowNs - startNs >= maxDurationNs) break
                    val remaining = (totalUploadBytes - uploadedBytes).toInt().coerceAtMost(chunk.size)
                    sink.write(chunk, 0, remaining)
                    sink.flush()
                    uploadedBytes += remaining
                    windowBytes += remaining

                    val afterNs = System.nanoTime()
                    val windowElapsedNs = afterNs - lastEmitNs
                    if (windowElapsedNs >= 250_000_000L && windowElapsedNs > 0L) {
                        val mbps = (windowBytes * 8.0) / (windowElapsedNs / 1_000_000_000.0) / 1_000_000.0
                        val totalSec = (afterNs - startNs) / 1_000_000_000f
                        val prog = ((afterNs - startNs).toFloat() / maxDurationNs.toFloat()).coerceIn(0f, 1f)
                        trySend(UploadTick(totalSec, mbps, prog, isFinal = false))
                        lastEmitNs = afterNs
                        windowBytes = 0L
                    }
                }
            }
        }

        val req = Request.Builder()
            .url("https://speed.cloudflare.com/__up")
            .post(body)
            .build()

        client.newCall(req).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}")
            }
        }

        val finalElapsedSec = ((System.nanoTime() - startNs).coerceAtLeast(1L)) / 1_000_000_000.0
        if (uploadedBytes == 0L) throw IOException("لم يتم إرسال بيانات")
        val finalMbps = (uploadedBytes * 8.0) / finalElapsedSec / 1_000_000.0
        trySend(UploadTick(finalElapsedSec.toFloat(), finalMbps, 1f, isFinal = true))
    }.flowOn(Dispatchers.IO)
}
