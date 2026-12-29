package id.neotica.forumpublisher.domain

object ForumPaths {
    const val DEFAULT_OWNER = "laetuz"
    const val DEFAULT_REPO = "neotica-kobweb"

    const val MAIN_BRANCH = "main"
    const val PR_BRANCH = "production"

    const val MARKDOWN_DIR = "site/src/jsMain/resources/markdown/forum"
    const val IMAGE_DIR = "site/src/jsMain/resources/public/forum"

    const val SITE_BASE = "https://neotica.id"

    /** Kotlin-safe PascalCase file name, e.g. `why-holo-ui-aged-well` -> `WhyHoloUiAgedWell.md`. */
    fun markdownFileName(slug: String): String = Slug.markdownFileName(slug)

    fun markdownPath(slug: String): String = "$MARKDOWN_DIR/${markdownFileName(slug)}"

    fun markdownPathForFile(fileName: String): String = "$MARKDOWN_DIR/$fileName"

    fun imageRepoPath(fileName: String): String = "$IMAGE_DIR/$fileName"

    fun imagePublicPath(fileName: String): String = "/forum/$fileName"

    fun liveUrl(slug: String): String = "$SITE_BASE/forum/$slug"

    fun slugFromMarkdownFileName(fileName: String): String = Slug.fromPascalCase(fileName)

    fun coverRemoteName(slug: String, extension: String): String = "$slug-cover.$extension"

    fun inlineRemoteName(slug: String, index: Int, extension: String): String = "$slug-img-$index.$extension"
}
