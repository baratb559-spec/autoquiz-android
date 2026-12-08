package com.example.autoquiz

import android.graphics.Bitmap
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

class ScreenQuizReaderSolver(
    private val apiKey: String,
    private val model: String = "gemini-2.5-flash"
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun readAndAnswer(
        bitmap: Bitmap,
        autoClick: Boolean = false,
        optionCoords: Map<String, Pair<Float, Float>> = emptyMap()
    ): QuizAnswer = withContext(Dispatchers.IO) {
        val jpegBytes = bitmap.toJpegBytes(quality = 80)
        val base64Image = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)

        val prompt = """
            Baca soal kuis yang ada di gambar layar ini dan tentukan jawaban yang paling benar.
            Tulis dengan format singkat:
            Opsi: <A/B/C/D atau - jika tidak ada pilihan huruf>
            Jawaban: <isi jawaban singkat>
        """.trimIndent()

        val bodyJson = JSONObject().apply {
            put("contents", JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply { put("text", prompt) })
                        put(JSONObject().apply {
                            put("inlineData", JSONObject().apply {
                                put("mimeType", "image/jpeg")
                                put("data", base64Image)
                            })
                        })
                    })
                })
            })
            put("generationConfig", JSONObject().apply {
                put("temperature", 0.1)
                put("maxOutputTokens", 80)
            })
        }

        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
        val request = Request.Builder()
            .url(url)
            .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
            .build()

        val rawResult = client.newCall(request).execute().use { res ->
            if (!res.isSuccessful) return@withContext QuizAnswer(null, "Gagal memanggil AI (${res.code})")
            val body = res.body?.string() ?: return@withContext QuizAnswer(null, "Respons kosong")
            JSONObject(body)
                .optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text")
                ?.trim()
                .orEmpty()
        }

        val parsedOption = Regex("""Opsi:\s*([ABCD])""", RegexOption.IGNORE_CASE)
            .find(rawResult)?.groupValues?.get(1)?.uppercase()
            ?: Regex("""\b([ABCD])\b""").find(rawResult)?.groupValues?.get(1)?.uppercase()

        val parsedAnswer = Regex("""Jawaban:\s*(.+)""", RegexOption.IGNORE_CASE)
            .find(rawResult)?.groupValues?.get(1)?.trim()
            ?: rawResult.ifBlank { "Tidak dapat membaca jawaban" }

        if (autoClick && parsedOption != null) {
            optionCoords[parsedOption]?.let { (x, y) ->
                withContext(Dispatchers.Main) {
                    QuizClickService.instance?.tapAt(x, y)
                }
            }
        }

        QuizAnswer(option = parsedOption, answerText = parsedAnswer)
    }

    private fun Bitmap.toJpegBytes(quality: Int): ByteArray {
        val out = ByteArrayOutputStream()
        compress(Bitmap.CompressFormat.JPEG, quality, out)
        return out.toByteArray()
    }
}
