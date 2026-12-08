package com.example.autoquiz

import android.graphics.Bitmap
import kotlinx.coroutines.*
import java.io.ByteArrayOutputStream
import java.security.MessageDigest

class QuizFlowManager(
    private val captureScreen: () -> Bitmap?,
    private val solver: ScreenQuizReaderSolver,
    private val optionCoords: Map<String, Pair<Float, Float>>,
    private val autoClick: Boolean = true,
    private val onStatusUpdate: (String) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var loopJob: Job? = null

    @Volatile private var isRunning = false
    @Volatile private var isProcessing = false
    private var lastScreenHash: String? = null

    fun startLoop(intervalMs: Long = 1000L) {
        if (isRunning) return
        isRunning = true
        postStatus("Memantau layar kuis...")

        loopJob = scope.launch {
            while (isActive && isRunning) {
                if (!isProcessing) {
                    processOnce()
                }
                delay(intervalMs)
            }
        }
    }

    fun stopLoop() {
        isRunning = false
        loopJob?.cancel()
        postStatus("Alur dihentikan")
    }

    suspend fun processOnce() {
        isProcessing = true
        try {
            val bitmap = captureScreen() ?: return
            val hash = computeHash(bitmap)

            if (hash == lastScreenHash) {
                bitmap.recycle()
                return
            }

            postStatus("Membaca soal di layar...")
            val result = solver.readAndAnswer(
                bitmap = bitmap,
                autoClick = false
            )
            bitmap.recycle()

            val chosen = result.option
            if (chosen != null) {
                postStatus("Jawaban: $chosen (${result.answerText})")

                if (autoClick) {
                    optionCoords[chosen]?.let { (x, y) ->
                        withContext(Dispatchers.Main) {
                            QuizClickService.instance?.tapAt(x, y)
                        }
                        postStatus("Klik $chosen (${result.answerText})")
                        delay(1500L)
                    }
                }

                lastScreenHash = hash
            } else {
                postStatus("Soal/opsi belum terdeteksi")
            }
        } catch (e: Exception) {
            postStatus("Error: ${e.message ?: "gagal memproses layar"}")
        } finally {
            isProcessing = false
        }
    }

    private fun computeHash(bitmap: Bitmap): String {
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 50, stream)
        val digest = MessageDigest.getInstance("SHA-256").digest(stream.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun postStatus(text: String) {
        scope.launch(Dispatchers.Main) {
            onStatusUpdate(text)
        }
    }
}
