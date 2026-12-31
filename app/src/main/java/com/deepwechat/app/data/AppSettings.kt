package com.deepwechat.app.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

const val DEFAULT_BASE_URL = "https://api.deepseek.com"
const val MODEL_CHAT = "deepseek-chat"
const val MODEL_REASONER = "deepseek-reasoner"

data class ModelProfile(val name: String, val baseUrl: String = "")

fun parseModelProfiles(json: String): List<ModelProfile> {
    val defaults = listOf(ModelProfile(MODEL_CHAT), ModelProfile(MODEL_REASONER))
    if (json.isBlank()) return defaults
    val out = ArrayList<ModelProfile>()
    runCatching {
        val arr = org.json.JSONArray(json)
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val n = o.optString("name", "").trim()
            if (n.isNotEmpty()) out.add(ModelProfile(n, o.optString("baseUrl", "").trim()))
        }
    }
    defaults.forEach { d -> if (out.none { it.name == d.name }) out.add(d) }
    return out
}

fun encodeModelProfiles(list: List<ModelProfile>): String {
    val arr = org.json.JSONArray()
    list.forEach { arr.put(org.json.JSONObject().put("name", it.name).put("baseUrl", it.baseUrl)) }
    return arr.toString()
}

fun modelBaseUrl(profiles: List<ModelProfile>, defaultBase: String, model: String): String {
    val p = profiles.firstOrNull { it.name == model.trim() }
    val b = p?.baseUrl.orEmpty()
    return if (b.isNotBlank()) b else defaultBase
}

private object SecretBox {
    private const val ALIAS = "deepwechat_master_v1"
    private const val STORE = "AndroidKeyStore"

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance(STORE)
        ks.load(null)
        val existing = ks.getEntry(ALIAS, null)
        if (existing is KeyStore.SecretKeyEntry) return existing.secretKey
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE)
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return gen.generateKey()
    }

    fun seal(plain: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val iv = cipher.iv
        val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return "v1:" + Base64.encodeToString(iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(ct, Base64.NO_WRAP)
    }

    fun open(blob: String): String {
        val parts = blob.split(":")
        require(parts.size == 3) { "bad secret" }
        val iv = Base64.decode(parts[1], Base64.NO_WRAP)
        val ct = Base64.decode(parts[2], Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(ct), Charsets.UTF_8)
    }
}

class AppSettings(context: Context) {

    private val sp = context.applicationContext.getSharedPreferences("deepwechat_settings", Context.MODE_PRIVATE)

    var apiKey: String
        get() = readSecret()
        set(value) = writeSecret(value)

    var baseUrl: String
        get() = sp.getString("base_url", DEFAULT_BASE_URL)?.ifBlank { DEFAULT_BASE_URL } ?: DEFAULT_BASE_URL
        set(value) = sp.edit().putString("base_url", value.trim().ifBlank { DEFAULT_BASE_URL }).apply()

    var defaultModel: String
        get() = sp.getString("default_model", MODEL_CHAT) ?: MODEL_CHAT
        set(value) = sp.edit().putString("default_model", value).apply()

    var temperature: Float
        get() = sp.getFloat("temperature", 1.0f)
        set(value) = sp.edit().putFloat("temperature", value).apply()

    var streaming: Boolean
        get() = sp.getBoolean("streaming", true)
        set(value) = sp.edit().putBoolean("streaming", value).apply()

    var extraPrompt: String
        get() = sp.getString("extra_prompt", "") ?: ""
        set(value) = sp.edit().putString("extra_prompt", value).apply()

    /** 0 = follow system, 1 = dark, 2 = light */
    var darkMode: Int
        get() = sp.getInt("dark_mode", 0)
        set(value) = sp.edit().putInt("dark_mode", value).apply()

    var deviceControl: Boolean
        get() = sp.getBoolean("device_control", true)
        set(value) = sp.edit().putBoolean("device_control", value).apply()

    var allowRoot: Boolean
        get() = sp.getBoolean("allow_root", true)
        set(value) = sp.edit().putBoolean("allow_root", value).apply()

    var proactive: Boolean
        get() = sp.getBoolean("proactive", true)
        set(value) = sp.edit().putBoolean("proactive", value).apply()

    var nickname: String
        get() = sp.getString("nickname", "我")?.ifBlank { "我" } ?: "我"
        set(value) = sp.edit().putString("nickname", value).apply()

    /** 我的头像（本地文件绝对路径） */
    var userAvatar: String
        get() = sp.getString("user_avatar", "") ?: ""
        set(value) = sp.edit().putString("user_avatar", value).apply()

    /** 全局聊天背景（本地文件绝对路径） */
    var chatBackground: String
        get() = sp.getString("chat_background", "") ?: ""
        set(value) = sp.edit().putString("chat_background", value).apply()

    /** 0 = 无，1..n = BackgroundPresets 下标 */
    var backgroundPreset: Int
        get() = sp.getInt("background_preset", 0)
        set(value) = sp.edit().putInt("background_preset", value).apply()

    /** 背景压暗 0f..0.7f */
    var backgroundDim: Float
        get() = sp.getFloat("background_dim", 0f)
        set(value) = sp.edit().putFloat("background_dim", value.coerceIn(0f, 0.7f)).apply()

    /** 自己气泡配色下标 */
    var bubbleStyle: Int
        get() = sp.getInt("bubble_style", 0)
        set(value) = sp.edit().putInt("bubble_style", value).apply()

    /** 0 小 / 1 标准 / 2 大 */
    var fontScale: Int
        get() = sp.getInt("font_scale", 1)
        set(value) = sp.edit().putInt("font_scale", value.coerceIn(0, 2)).apply()

    /** 自定义模型列表（JSON 数组，元素 {name, baseUrl}） */
    var modelProfiles: String
        get() = sp.getString("model_profiles", "") ?: ""
        set(value) = sp.edit().putString("model_profiles", value).apply()

    /** 自然聊天（去 AI 味）：提示词按真人微信口吻约束 */
    var naturalChat: Boolean
        get() = sp.getBoolean("natural_chat", true)
        set(value) = sp.edit().putBoolean("natural_chat", value).apply()

    /** 拟人分条发送：把长一点的回复拆成 2-3 条气泡 */
    var splitReplies: Boolean
        get() = sp.getBoolean("split_replies", true)
        set(value) = sp.edit().putBoolean("split_replies", value).apply()

    /** 危险工具执行前先确认 */
    var confirmTools: Boolean
        get() = sp.getBoolean("confirm_tools", false)
        set(value) = sp.edit().putBoolean("confirm_tools", value).apply()

    /** 是否已完成首次引导 */
    var onboarded: Boolean
        get() = sp.getBoolean("onboarded", false)
        set(value) = sp.edit().putBoolean("onboarded", value).apply()

    var totalPromptTokens: Long
        get() = sp.getLong("tokens_prompt", 0L)
        set(value) = sp.edit().putLong("tokens_prompt", value).apply()

    var totalCompletionTokens: Long
        get() = sp.getLong("tokens_completion", 0L)
        set(value) = sp.edit().putLong("tokens_completion", value).apply()

    fun hasKey(): Boolean = apiKey.isNotBlank()

    private fun readSecret(): String {
        val raw = sp.getString("api_key", "") ?: ""
        if (raw.isBlank()) return ""
        if (raw.startsWith("plain:")) return raw.removePrefix("plain:")
        return runCatching { SecretBox.open(raw) }.getOrElse { "" }
    }

    private fun writeSecret(value: String) {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) {
            sp.edit().putString("api_key", "").apply()
            return
        }
        val sealed = runCatching { SecretBox.seal(trimmed) }.getOrNull()
        sp.edit().putString("api_key", sealed ?: ("plain:" + trimmed)).apply()
    }
}
