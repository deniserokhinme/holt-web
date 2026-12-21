package dev.erokhin.holt.web.state

import java.net.URLDecoder

/**
 * What a download is called and what it is, from the server's headers and the address.
 * Plain functions (Android's MIME table comes in as `extensionFor` / `typeFor`) so they're testable.
 */
object DownloadNames {
    const val APK_TYPE = "application/vnd.android.package-archive"
    private const val GENERIC_TYPE = "application/octet-stream"
    /** File systems allow 255 bytes; room is left for " (12)" and ".holtpart" (DownloadFiles). */
    private const val MAX_NAME_BYTES = 200

    /**
     * The file name: Content-Disposition's (filename* first, it may carry non-Latin letters),
     * else the address's last part, else "download"; with an extension from [mime] when it has none.
     */
    fun fileName(
        contentDisposition: String?,
        url: String,
        mime: String?,
        extensionFor: (String) -> String?,
    ): String {
        val raw = fromDisposition(contentDisposition) ?: fromUrl(url) ?: ""
        var name = clean(raw).ifEmpty { "download" }
        if (!name.contains('.') || name.endsWith('.')) {
            val type = baseType(mime)
            val ext = type?.takeIf { it != GENERIC_TYPE }?.let(extensionFor)
            if (!ext.isNullOrBlank()) name = name.trimEnd('.') + "." + ext
        }
        return name
    }

    /**
     * The type to save it as: the server's, unless it says nothing useful (none, octet-stream,
     * or "download me" types), then guessed from the name. APKs are always an APK.
     */
    fun mimeType(serverType: String?, fileName: String, typeFor: (String) -> String?): String {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        if (ext == "apk") return APK_TYPE
        val type = baseType(serverType)
        if (type != null && type != GENERIC_TYPE && type != "binary/octet-stream" && type != "application/force-download" &&
            type != "application/download" && type != "application/x-download"
        ) {
            return type
        }
        return ext.takeIf { it.isNotEmpty() }?.let(typeFor) ?: GENERIC_TYPE
    }

    fun isApk(name: String, mime: String?): Boolean =
        baseType(mime) == APK_TYPE || name.lowercase().endsWith(".apk")

    /** "text/html; charset=utf-8" → "text/html". */
    fun baseType(type: String?): String? =
        type?.substringBefore(';')?.trim()?.lowercase()?.takeIf { it.contains('/') }

    /** "name (1).ext", "name (2).ext", … for a name that's taken. */
    fun numbered(name: String, n: Int): String {
        val dot = name.lastIndexOf('.')
        return if (dot > 0) "${name.substring(0, dot)} ($n)${name.substring(dot)}" else "$name ($n)"
    }

    private fun fromDisposition(header: String?): String? {
        if (header.isNullOrBlank()) return null
        // filename*=UTF-8''na%C3%AFve.txt
        Regex("""filename\*\s*=\s*([^']*)'[^']*'([^;]+)""", RegexOption.IGNORE_CASE).find(header)?.let { m ->
            val charset = m.groupValues[1].ifBlank { "UTF-8" }
            val decoded = runCatching { URLDecoder.decode(m.groupValues[2].trim().trim('"').replace("+", "%2B"), charset) }.getOrNull()
            if (!decoded.isNullOrBlank()) return decoded
        }
        Regex("""filename\s*=\s*"([^"]*)"""", RegexOption.IGNORE_CASE).find(header)?.let { m ->
            if (m.groupValues[1].isNotBlank()) return m.groupValues[1]
        }
        Regex("""filename\s*=\s*([^;]+)""", RegexOption.IGNORE_CASE).find(header)?.let { m ->
            val v = m.groupValues[1].trim()
            if (v.isNotBlank()) return v
        }
        return null
    }

    private fun fromUrl(url: String): String? {
        if (url.startsWith("data:") || url.startsWith("blob:")) return null
        val path = url.substringBefore('#').substringBefore('?').substringAfter("://", "").substringAfter('/', "")
        val last = path.substringAfterLast('/')
        if (last.isBlank()) return null
        return runCatching { URLDecoder.decode(last.replace("+", "%2B"), "UTF-8") }.getOrDefault(last)
    }

    /** No folders, no characters file systems refuse, not hidden, not too long. */
    private fun clean(name: String): String {
        var s = name.substringAfterLast('/').substringAfterLast('\\')
            .map { c -> if (c < ' ' || c in "<>:\"|?*") '_' else c }
            .joinToString("")
            .trim()
            .trimStart('.')
            .trim()
        if (bytes(s) > MAX_NAME_BYTES) {
            val dot = s.lastIndexOf('.')
            val ext = if (dot > 0 && s.length - dot <= 10) s.substring(dot) else ""
            s = cutToBytes(s.substring(0, s.length - ext.length), MAX_NAME_BYTES - bytes(ext)).trimEnd() + ext
        }
        return s
    }

    private fun bytes(s: String) = s.toByteArray(Charsets.UTF_8).size

    /** The longest start of [s] within [max] UTF-8 bytes, not cutting a letter (or an emoji) in two. */
    private fun cutToBytes(s: String, max: Int): String {
        var used = 0
        var end = 0
        while (end < s.length) {
            val step = Character.charCount(s.codePointAt(end))
            val size = bytes(s.substring(end, end + step))
            if (used + size > max) break
            used += size
            end += step
        }
        return s.substring(0, end)
    }
}
