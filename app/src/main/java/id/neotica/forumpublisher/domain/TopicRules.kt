package id.neotica.forumpublisher.domain

/**
 * Topic rules for the Neotica Forum frontmatter. The five preset topics remain first-class,
 * while any YAML-safe single-line topic (letters, digits, spaces and `& + / . _ -`) is allowed.
 */
object TopicRules {
    val PRESETS: List<String> = ForumTopic.all.map { it.value }
    const val MAX_LENGTH = 40

    private val VALID = Regex("^[A-Za-z0-9][A-Za-z0-9 &/+._-]*$")
    private val WHITESPACE = Regex("\\s+")

    /** Trims, collapses whitespace and canonicalizes preset casing (e.g. `holomarket` -> `HoloMarket`). */
    fun normalize(raw: String): String {
        val collapsed = raw.trim().replace(WHITESPACE, " ")
        return ForumTopic.fromValue(collapsed)?.value ?: collapsed
    }

    fun isValid(raw: String): Boolean {
        val normalized = normalize(raw)
        if (normalized.isEmpty()) return false
        if (ForumTopic.fromValue(normalized) != null) return true
        return normalized.length <= MAX_LENGTH && VALID.matches(normalized)
    }

    fun matches(topic: String, selected: String?): Boolean =
        selected == null || topic.trim().equals(selected.trim(), ignoreCase = true)

    /** Presets in their canonical order, followed by any extra topics used by posts (deduped, sorted). */
    fun availableTopics(used: List<String>): List<String> {
        val extras = used.map { normalize(it) }
            .filter { it.isNotEmpty() }
            .filter { candidate -> PRESETS.none { it.equals(candidate, ignoreCase = true) } }
            .distinctBy { it.lowercase() }
            .sortedBy { it.lowercase() }
        return PRESETS + extras
    }
}
