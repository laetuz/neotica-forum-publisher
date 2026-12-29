package id.neotica.forumpublisher.domain

enum class ForumTopic(val value: String) {
    HOLOMARKET("HoloMarket"),
    NEOVERSE("Neoverse"),
    MINIDROID("MiniDroid"),
    LEGACY_ANDROID("Legacy Android"),
    ECOSYSTEM("Ecosystem");

    companion object {
        val all: List<ForumTopic> get() = entries

        fun fromValue(raw: String?): ForumTopic? =
            entries.firstOrNull { it.value.equals(raw?.trim(), ignoreCase = true) }

        fun resolve(raw: String?): ForumTopic = fromValue(raw) ?: HOLOMARKET
    }
}

enum class PostPrefix(val value: String) {
    OPINION("Opinion"),
    DEVLOG("Devlog"),
    DISCUSSION("Discussion"),
    RELEASE("Release"),
    ANNOUNCEMENT("Announcement"),
    GUIDE("Guide");

    companion object {
        val all: List<PostPrefix> get() = entries

        fun fromValue(raw: String?): PostPrefix? =
            entries.firstOrNull { it.value.equals(raw?.trim(), ignoreCase = true) }

        fun resolve(raw: String?): PostPrefix = fromValue(raw) ?: OPINION
    }
}

enum class PublishMode(val label: String) {
    DIRECT_MAIN("Direct to main"),
    PR_FROM_PRODUCTION("PR from production")
}
