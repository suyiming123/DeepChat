package com.deepwechat.app.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

data class ApiMessage(
    val role: String,
    val content: String,
    val images: List<String> = emptyList()
)

sealed class StreamEvent {
    data class Delta(val text: String) : StreamEvent()
    data class Reasoning(val text: String) : StreamEvent()
    data class Completed(val finishReason: String?) : StreamEvent()
    data class Usage(val promptTokens: Int, val completionTokens: Int) : StreamEvent()
    data class Failed(val message: String) : StreamEvent()
}

class DeepSeekClient {

    private val jsonType = "application/json; charset=utf-8".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val active = AtomicReference<Call?>(null)

    fun cancel() {
        active.getAndSet(null)?.cancel()
    }

    fun endpoint(base: String): String {
        var b = base.trim()
        if (b.isEmpty()) b = DEFAULT_BASE_URL
        b = b.trimEnd('/')
        if (b.endsWith("/chat/completions")) return b
        return b + "/chat/completions"
    }

    fun chat(
        apiKey: String,
        baseUrl: String,
        model: String,
        temperature: Double?,
        streaming: Boolean,
        messages: List<ApiMessage>,
        maxTokens: Int = 4096
    ): Flow<StreamEvent> = flow {
        val payload = JSONObject()
        payload.put("model", model)
        payload.put("stream", streaming)
        if (streaming) payload.put("stream_options", JSONObject().put("include_usage", true))
        payload.put("max_tokens", maxTokens)
        if (temperature != null) payload.put("temperature", temperature)

        val arr = JSONArray()
        messages.forEach { m ->
            val o = JSONObject()
            o.put("role", m.role)
            if (m.images.isEmpty()) {
                o.put("content", m.content)
            } else {
                val parts = JSONArray()
                parts.put(JSONObject().put("type", "text").put("text", m.content))
                m.images.forEach { url ->
                    parts.put(
                        JSONObject().put("type", "image_url")
                            .put("image_url", JSONObject().put("url", url))
                    )
                }
                o.put("content", parts)
            }
            arr.put(o)
        }
        payload.put("messages", arr)

        val request = Request.Builder()
            .url(endpoint(baseUrl))
            .addHeader("Authorization", "Bearer " + apiKey.trim())
            .addHeader("Accept", if (streaming) "text/event-stream" else "application/json")
            .post(payload.toString().toRequestBody(jsonType))
            .build()

        val call = client.newCall(request)
        active.set(call)
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    val body = runCatching { response.body?.string() }.getOrNull() ?: ""
                    emit(StreamEvent.Failed(describe(response.code, body)))
                    return@use
                }
                val body = response.body
                if (body == null) {
                    emit(StreamEvent.Failed("服务端没有返回内容"))
                    return@use
                }
                if (!streaming) {
                    val text = runCatching { body.string() }.getOrNull() ?: ""
                    parseFull(text).forEach { emit(it) }
                    return@use
                }
                val source = body.source()
                var reason: String? = null
                while (true) {
                    val line = source.readUtf8Line() ?: break
                    if (!line.startsWith("data:")) continue
                    val data = line.substring(5).trim()
                    if (data.isEmpty()) continue
                    if (data == "[DONE]") break
                    val obj = runCatching { JSONObject(data) }.getOrNull() ?: continue
                    val u = obj.optJSONObject("usage")
                    if (u != null) {
                        val p = u.optInt("prompt_tokens", 0)
                        val c = u.optInt("completion_tokens", 0)
                        if (p > 0 || c > 0) emit(StreamEvent.Usage(p, c))
                    }
                    val choices = obj.optJSONArray("choices") ?: continue
                    if (choices.length() == 0) continue
                    val choice = choices.getJSONObject(0)
                    val fr = choice.optString("finish_reason", "")
                    if (fr.isNotEmpty() && fr != "null") reason = fr
                    val delta = choice.optJSONObject("delta") ?: continue
                    val rc = delta.optString("reasoning_content", "")
                    if (rc.isNotEmpty() && rc != "null") emit(StreamEvent.Reasoning(rc))
                    val c = delta.optString("content", "")
                    if (c.isNotEmpty() && c != "null") emit(StreamEvent.Delta(c))
                }
                emit(StreamEvent.Completed(reason))
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            emit(StreamEvent.Failed(humanize(t)))
        } finally {
            active.compareAndSet(call, null)
        }
    }.flowOn(Dispatchers.IO)

    suspend fun complete(
        apiKey: String,
        baseUrl: String,
        model: String,
        messages: List<ApiMessage>,
        maxTokens: Int = 300
    ): String? {
        var text: String? = null
        chat(apiKey, baseUrl, model, null, false, messages, maxTokens).collect { ev ->
            when (ev) {
                is StreamEvent.Delta -> text = ev.text
                is StreamEvent.Failed -> text = null
                else -> Unit
            }
        }
        return text
    }

    private fun parseFull(text: String): List<StreamEvent> {
        val out = ArrayList<StreamEvent>()
        try {
            val obj = JSONObject(text)
            val choices = obj.optJSONArray("choices")
            if (choices == null || choices.length() == 0) {
                val err = obj.optJSONObject("error")?.optString("message") ?: ""
                out.add(StreamEvent.Failed(err.ifBlank { "无法解析返回内容" }))
                return out
            }
            val choice = choices.getJSONObject(0)
            val msg = choice.optJSONObject("message")
            val rc = msg?.optString("reasoning_content", "").orEmpty()
            if (rc.isNotEmpty() && rc != "null") out.add(StreamEvent.Reasoning(rc))
            val content = msg?.optString("content", "").orEmpty()
            out.add(StreamEvent.Delta(content))
            out.add(StreamEvent.Completed(choice.optString("finish_reason", "")))
            val usage = obj.optJSONObject("usage")
            if (usage != null) {
                val p = usage.optInt("prompt_tokens", 0)
                val c = usage.optInt("completion_tokens", 0)
                if (p > 0 || c > 0) out.add(StreamEvent.Usage(p, c))
            }
        } catch (t: Throwable) {
            out.add(StreamEvent.Failed("无法解析返回内容：" + (t.message ?: "")))
        }
        return out
    }

    private fun describe(code: Int, body: String): String {
        val msg = runCatching {
            JSONObject(body).optJSONObject("error")?.optString("message")
                ?: JSONObject(body).optString("message")
        }.getOrNull()?.trim().orEmpty()
        val head = when (code) {
            400 -> "请求格式错误（400）"
            401 -> "API Key 无效或已过期（401）"
            402 -> "账户余额不足（402）"
            403 -> "无权访问该模型（403）"
            404 -> "接口地址不存在（404），请检查 Base URL"
            422 -> "模型不支持该参数（422）"
            429 -> "请求过于频繁（429）"
            500, 502, 503, 504 -> "服务暂时不可用（" + code + "）"
            else -> "请求失败（" + code + "）"
        }
        val short = msg.take(180)
        return if (short.isBlank()) head else head + "：" + short
    }

    private fun humanize(t: Throwable): String {
        val m = t.message ?: ""
        return when {
            t is java.net.UnknownHostException -> "网络不可用或域名无法解析，请检查网络 / Base URL"
            t is java.net.SocketTimeoutException -> "连接超时，请稍后重试"
            m.contains("Canceled", true) || m.contains("socket closed", true) -> "已取消"
            m.contains("SSL", true) || m.contains("Trust", true) -> "TLS 握手失败：" + m
            m.isBlank() -> "请求失败"
            else -> "请求失败：" + m
        }
    }
}
