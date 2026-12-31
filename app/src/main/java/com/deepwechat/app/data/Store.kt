package com.deepwechat.app.data

import android.content.Context
import org.json.JSONArray
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class Store(context: Context) {

    private val dir: File = context.applicationContext.filesDir
    private val convFile = File(dir, "conversations.json")
    private val personaFile = File(dir, "personas.json")
    private val toolFile = File(dir, "tool_log.json")
    private val momentFile = File(dir, "moments.json")

    fun loadConversations(): List<Conversation> = runCatching {
        if (!convFile.exists()) return@runCatching emptyList<Conversation>()
        val arr = JSONArray(convFile.readText())
        val out = ArrayList<Conversation>()
        for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { out.add(Conversation.fromJson(it)) }
        out.sortedWith(compareByDescending<Conversation> { it.pinned }.thenByDescending { it.updatedAt })
    }.getOrElse { emptyList() }

    fun saveConversations(list: List<Conversation>) {
        runCatching {
            val arr = JSONArray()
            list.forEach { arr.put(it.toJson()) }
            convFile.writeText(arr.toString())
        }
    }

    fun loadPersonas(): List<Persona> = runCatching {
        if (!personaFile.exists()) return@runCatching emptyList<Persona>()
        val arr = JSONArray(personaFile.readText())
        val out = ArrayList<Persona>()
        for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { out.add(Persona.fromJson(it)) }
        out
    }.getOrElse { emptyList() }

    fun savePersonas(list: List<Persona>) {
        runCatching {
            val arr = JSONArray()
            list.forEach { arr.put(it.toJson()) }
            personaFile.writeText(arr.toString())
        }
    }

    fun loadToolLog(): List<ToolLogEntry> = runCatching {
        if (!toolFile.exists()) return@runCatching emptyList<ToolLogEntry>()
        val arr = JSONArray(toolFile.readText())
        val out = ArrayList<ToolLogEntry>()
        for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { out.add(ToolLogEntry.fromJson(it)) }
        out
    }.getOrElse { emptyList() }

    fun saveToolLog(list: List<ToolLogEntry>) {
        runCatching {
            val arr = JSONArray()
            list.take(300).forEach { arr.put(it.toJson()) }
            toolFile.writeText(arr.toString())
        }
    }

    fun loadMoments(): List<Moment> = runCatching {
        if (!momentFile.exists()) return@runCatching emptyList<Moment>()
        val arr = JSONArray(momentFile.readText())
        val out = ArrayList<Moment>()
        for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { out.add(Moment.fromJson(it)) }
        out.sortedByDescending { it.createdAt }
    }.getOrElse { emptyList() }

    fun saveMoments(list: List<Moment>) {
        runCatching {
            val arr = JSONArray()
            list.forEach { arr.put(it.toJson()) }
            momentFile.writeText(arr.toString())
        }
    }

    // ---------------- 备份 / 恢复 ----------------

    fun exportBackup(dest: File): Boolean {
        return try {
            val out = ZipOutputStream(dest.outputStream())
            val names = listOf("conversations.json", "personas.json", "tool_log.json", "moments.json")
            names.forEach { n ->
                val f = File(dir, n)
                if (f.exists()) {
                    out.putNextEntry(ZipEntry(n))
                    f.inputStream().use { it.copyTo(out) }
                    out.closeEntry()
                }
            }
            val media = File(dir, "media")
            if (media.exists() && media.isDirectory) {
                media.listFiles()?.forEach { f ->
                    if (f.isFile) {
                        out.putNextEntry(ZipEntry("media/" + f.name))
                        f.inputStream().use { it.copyTo(out) }
                        out.closeEntry()
                    }
                }
            }
            out.close()
            true
        } catch (t: Throwable) {
            false
        }
    }

    fun importBackup(zip: File): Boolean {
        return try {
            val media = File(dir, "media")
            if (!media.exists()) media.mkdirs()
            ZipInputStream(zip.inputStream()).use { zin ->
                var entry = zin.nextEntry
                while (entry != null) {
                    val name = entry.name.replace('\\', '/')
                    val allowed = !name.contains("..") && (name == "conversations.json" ||
                        name == "personas.json" || name == "tool_log.json" || name == "moments.json" ||
                        (name.startsWith("media/") && name.length > 6 && !name.substring(6).contains('/')))
                    if (allowed && !entry.isDirectory) {
                        val target = if (name.startsWith("media/")) File(media, name.substring(6)) else File(dir, name)
                        target.outputStream().use { zin.copyTo(it) }
                    }
                    zin.closeEntry()
                    entry = zin.nextEntry
                }
            }
            true
        } catch (t: Throwable) {
            false
        }
    }
}
