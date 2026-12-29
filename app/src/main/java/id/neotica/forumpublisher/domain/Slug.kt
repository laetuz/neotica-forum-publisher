package id.neotica.forumpublisher.domain

import java.text.Normalizer

/**
 * URL slug utilities.
 *
 * Kobweb posts live in files named in PascalCase (letters and digits only) while the public URL
 * uses the kebab-case slug carried in the `routeOverride` frontmatter field.
 */
object Slug {
    private val VALID = Regex("^[a-z0-9]+(?:-[a-z0-9]+)*$")
    private const val MAX_LENGTH = 80

    /** Turns a human title (or any text) into a lowercase kebab-case slug. */
    fun generate(input: String): String {
        val normalized = Normalizer.normalize(input, Normalizer.Form.NFD)
        val sb = StringBuilder()
        var lastWasDash = false
        for (ch in normalized.lowercase()) {
            val charType = Character.getType(ch)
            if (charType == Character.NON_SPACING_MARK.toInt() || charType == Character.COMBINING_SPACING_MARK.toInt()) {
                continue
            }
            when {
                ch in 'a'..'z' || ch in '0'..'9' -> {
                    sb.append(ch)
                    lastWasDash = false
                }
                ch == '-' -> {
                    if (!lastWasDash && sb.isNotEmpty()) {
                        sb.append('-')
                        lastWasDash = true
                    }
                }
                else -> {
                    // Spaces, punctuation and combining marks become separators.
                    if (!lastWasDash && sb.isNotEmpty()) {
                        sb.append('-')
                        lastWasDash = true
                    }
                }
            }
        }
        return sb.toString().trim('-').take(MAX_LENGTH).trim('-')
    }

    /** Keeps the editable slug field tidy while the user types (trailing dash is allowed mid-typing). */
    fun sanitizeInput(raw: String): String {
        val sb = StringBuilder()
        var lastWasDash = false
        for (ch in raw.lowercase()) {
            val c = when {
                ch in 'a'..'z' || ch in '0'..'9' -> ch
                else -> '-'
            }
            if (c == '-') {
                if (!lastWasDash && sb.isNotEmpty()) {
                    sb.append('-')
                    lastWasDash = true
                }
            } else {
                sb.append(c)
                lastWasDash = false
            }
        }
        return sb.toString().take(MAX_LENGTH)
    }

    fun isValid(slug: String): Boolean = slug.isNotBlank() && slug.length <= MAX_LENGTH && VALID.matches(slug)

    /**
     * `why-holo-ui-aged-well` -> `WhyHoloUiAgedWell`.
     * If the result would start with a digit, `Post` is prefixed so it remains a Kotlin identifier.
     */
    fun pascalCase(slug: String): String {
        val joined = slug.split('-', '_', ' ')
            .filter { it.isNotBlank() }
            .joinToString("") { segment ->
                val cleaned = segment.filter { it.isLetterOrDigit() }
                if (cleaned.isEmpty()) "" else cleaned.replaceFirstChar { it.uppercaseChar() }
            }
        if (joined.isEmpty()) return "Post"
        return if (joined.first().isDigit()) "Post$joined" else joined
    }

    /** Fallback for legacy posts that are missing `routeOverride`: `WhyHoloUiAgedWell` -> `why-holo-ui-aged-well`. */
    fun fromPascalCase(name: String): String {
        val withoutExtension = name.substringBeforeLast('.')
        val withDashes = withoutExtension
            .replace(Regex("(?<=[a-z0-9])(?=[A-Z])"), "-")
            .lowercase()
        return generate(withDashes)
    }

    /** Kobweb-compatible markdown file name derived from the slug. */
    fun markdownFileName(slug: String): String = pascalCase(slug) + ".md"
}
