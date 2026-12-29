package id.neotica.forumpublisher.domain

data class ForumFrontmatter(
    val routeOverride: String,
    val title: String,
    val summary: String = "",
    val topic: String = ForumTopic.HOLOMARKET.value,
    val tags: String = "",
    val prefix: String = PostPrefix.OPINION.value,
    val author: String = DEFAULT_AUTHOR,
    val role: String = DEFAULT_ROLE,
    val date: String = "",
    val sticky: Boolean = false,
    val image: String? = null,
    val showCover: Boolean = true,
) {
    companion object {
        const val LAYOUT = ".components.layouts.ForumPostLayout"
        const val DEFAULT_AUTHOR = "Martin"
        const val DEFAULT_ROLE = "Neotica Maintainer"
    }
}
