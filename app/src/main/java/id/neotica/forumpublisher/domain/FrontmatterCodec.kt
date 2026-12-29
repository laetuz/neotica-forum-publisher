package id.neotica.forumpublisher.domain

data class ParsedPost(
    val frontmatter: ForumFrontmatter,
    val body: String,
)

/**
 * Serializes and parses the exact YAML frontmatter contract used by `ForumPostLayout.kt`.
 */
object FrontmatterCodec {

    fun normalizeTags(raw: String): String = raw.split(',')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .joinToString(", ")

    /** Escapes a value for a double-quoted YAML scalar. */
    fun yamlQuote(value: String): String {
        val singleLine = value.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ').replace('\t', ' ').trim()
        val sb = StringBuilder("\"")
        for (ch in singleLine) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                else -> sb.append(ch)
            }
        }
        sb.append('"')
        return sb.toString()
    }

    fun serializePost(frontmatter: ForumFrontmatter, body: String): String {
        val fm = frontmatter
        val sb = StringBuilder()
        sb.append("---\n")
        sb.append("layout: ").append(ForumFrontmatter.LAYOUT).append('\n')
        sb.append("routeOverride: ").append(fm.routeOverride.trim()).append('\n')
        sb.append("title: ").append(yamlQuote(fm.title)).append('\n')
        sb.append("summary: ").append(yamlQuote(fm.summary)).append('\n')
        sb.append("topic: ").append(fm.topic).append('\n')
        val tags = normalizeTags(fm.tags)
        if (tags.isNotEmpty()) {
            sb.append("tags: ").append(tags).append('\n')
        }
        sb.append("prefix: ").append(fm.prefix).append('\n')
        sb.append("author: ").append(yamlSingleLine(fm.author)).append('\n')
        sb.append("role: ").append(yamlSingleLine(fm.role)).append('\n')
        sb.append("date: ").append(yamlQuote(fm.date)).append('\n')
        sb.append("sticky: ").append(fm.sticky).append('\n')
        val image = fm.image?.trim()
        if (!image.isNullOrEmpty()) {
            sb.append("image: ").append(image).append('\n')
            sb.append("show_cover: ").append(fm.showCover).append('\n')
        }
        sb.append("---\n\n")
        val cleanBody = body.replace("\r\n", "\n").replace('\r', '\n').trimStart('\n')
        sb.append(cleanBody.trimEnd())
        sb.append('\n')
        return sb.toString()
    }

    private fun yamlSingleLine(value: String): String =
        value.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ').trim()

    fun parse(markdown: String, fallbackSlug: String? = null): ParsedPost {
        val text = markdown.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
        val lines = text.split("\n")
        if (lines.isEmpty() || lines[0].trim() != "---") {
            throw IllegalArgumentException("Missing YAML frontmatter (expected a leading '---' line)")
        }
        var closingIndex = -1
        for (i in 1 until lines.size) {
            val trimmed = lines[i].trim()
            if (trimmed == "---" || trimmed == "...") {
                closingIndex = i
                break
            }
        }
        if (closingIndex < 0) {
            throw IllegalArgumentException("Unterminated YAML frontmatter (missing closing '---')")
        }

        val values = LinkedHashMap<String, String>()
        for (i in 1 until closingIndex) {
            val line = lines[i]
            if (line.isBlank() || line.trimStart().startsWith("#")) continue
            val separator = line.indexOf(':')
            if (separator <= 0) continue
            val key = line.substring(0, separator).trim()
            val value = line.substring(separator + 1).trim()
            values[key] = value
        }

        val body = lines.drop(closingIndex + 1).joinToString("\n").trim('\n')

        val routeOverride = unquote(values["routeOverride"]).trim().ifBlank { fallbackSlug.orEmpty() }
        val imageValue = values["image"]?.let { unquote(it).trim() }?.takeIf { it.isNotEmpty() }

        val frontmatter = ForumFrontmatter(
            routeOverride = routeOverride,
            title = unquote(values["title"] ?: ""),
            summary = unquote(values["summary"] ?: ""),
            topic = unquote(values["topic"] ?: "").ifBlank { ForumTopic.HOLOMARKET.value },
            tags = normalizeTags(unquote(values["tags"] ?: "")),
            prefix = unquote(values["prefix"] ?: "").ifBlank { PostPrefix.OPINION.value },
            author = unquote(values["author"] ?: "").ifBlank { ForumFrontmatter.DEFAULT_AUTHOR },
            role = unquote(values["role"] ?: "").ifBlank { ForumFrontmatter.DEFAULT_ROLE },
            date = unquote(values["date"] ?: ""),
            sticky = parseBoolean(values["sticky"]),
            image = imageValue,
            showCover = parseBoolean(values["show_cover"], default = true),
        )
        return ParsedPost(frontmatter, body)
    }

    private fun parseBoolean(raw: String?, default: Boolean = false): Boolean {
        val value = raw?.trim()?.lowercase() ?: return default
        return when (value) {
            "true", "yes", "1" -> true
            "false", "no", "0" -> false
            else -> default
        }
    }

    fun unquote(raw: String?): String {
        val value = raw?.trim() ?: return ""
        if (value.length >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
            val inner = value.substring(1, value.length - 1)
            val sb = StringBuilder()
            var escaping = false
            for (ch in inner) {
                if (escaping) {
                    when (ch) {
                        'n' -> sb.append('\n')
                        't' -> sb.append('\t')
                        'r' -> sb.append('\r')
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        else -> sb.append(ch)
                    }
                    escaping = false
                } else if (ch == '\\') {
                    escaping = true
                } else {
                    sb.append(ch)
                }
            }
            if (escaping) sb.append('\\')
            return sb.toString()
        }
        if (value.length >= 2 && value.startsWith("'") && value.endsWith("'")) {
            return value.substring(1, value.length - 1).replace("''", "'")
        }
        return value
    }
}
