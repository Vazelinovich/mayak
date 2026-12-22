package ru.isp46.mayak

import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.nio.charset.StandardCharsets

/**
 * Клиент публичного канала ntfy: можно публиковать сообщения и читать новые.
 * Регистрация и ключи не нужны — канал это просто имя.
 */
object NtfyClient {

    private const val UA = "Mayak-Android/1.1"

    data class Message(
        val id: String = "",
        val time: Long = 0L,
        val title: String = "",
        val text: String = "",
        val priority: Int = 3,
        val tags: List<String> = emptyList()
    ) {
        /** Служебное сообщение «сколько контекста осталось» — не показываем как уведомление. */
        val isContext: Boolean
            get() = tags.contains("ctx")
    }

    @JvmStatic
    fun normalizeServer(server: String?): String {
        var value = server?.trim().orEmpty()
        if (value.isEmpty()) {
            value = Prefs.DEFAULT_SERVER
        }
        if (!value.startsWith("http://") && !value.startsWith("https://")) {
            value = "https://$value"
        }
        while (value.endsWith("/")) {
            value = value.substring(0, value.length - 1)
        }
        return value
    }

    @JvmStatic
    @Throws(Exception::class)
    fun get(urlText: String, timeoutMs: Int): String {
        val connection = URI.create(urlText).toURL().openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = timeoutMs
            connection.readTimeout = timeoutMs
            connection.requestMethod = "GET"
            connection.setRequestProperty("User-Agent", UA)
            val code = connection.responseCode
            val body = readAll(if (code >= 400) connection.errorStream else connection.inputStream)
            if (code >= 400) {
                throw IllegalStateException("HTTP $code: $body")
            }
            return body
        } finally {
            connection.disconnect()
        }
    }

    @JvmStatic
    @Throws(Exception::class)
    fun post(server: String, topic: String, title: String, message: String, priority: Int): String {
        val payload = JSONObject()
        payload.put("topic", topic)
        payload.put("title", title)
        payload.put("message", message)
        payload.put("priority", priority)
        payload.put("tags", org.json.JSONArray().put("speech_balloon"))

        val bytes = payload.toString().toByteArray(StandardCharsets.UTF_8)
        val connection = URI.create(normalizeServer(server) + "/").toURL().openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.setRequestProperty("User-Agent", UA)
            connection.outputStream.use { out ->
                out.write(bytes)
                out.flush()
            }
            val code = connection.responseCode
            val body = readAll(if (code >= 400) connection.errorStream else connection.inputStream)
            if (code >= 400) {
                throw IllegalStateException("HTTP $code: $body")
            }
            return body
        } finally {
            connection.disconnect()
        }
    }

    /** Разбирает ответ ntfy: по одной JSON-строке на сообщение. */
    @JvmStatic
    fun parse(body: String): List<Message> {
        val result = ArrayList<Message>()
        for (raw in body.split("\n")) {
            val line = raw.trim()
            if (line.isEmpty()) {
                continue
            }
            val json = try {
                JSONObject(line)
            } catch (e: Exception) {
                continue
            }
            if (json.optString("event", "") != "message") {
                continue
            }

            val tags = ArrayList<String>()
            val array = json.optJSONArray("tags")
            if (array != null) {
                for (i in 0 until array.length()) {
                    tags.add(array.optString(i, ""))
                }
            }

            result.add(
                Message(
                    id = json.optString("id", ""),
                    time = json.optLong("time", 0L),
                    title = json.optString("title", "Сообщение от агента"),
                    text = json.optString("message", ""),
                    priority = json.optInt("priority", 3),
                    tags = tags
                )
            )
        }
        return result
    }

    private fun readAll(stream: InputStream?): String {
        if (stream == null) {
            return ""
        }
        stream.use { input ->
            val buffer = ByteArrayOutputStream()
            val chunk = ByteArray(8192)
            var read = input.read(chunk)
            while (read > 0) {
                buffer.write(chunk, 0, read)
                read = input.read(chunk)
            }
            return String(buffer.toByteArray(), StandardCharsets.UTF_8)
        }
    }
}
