package id.neotica.forumpublisher.domain

data class PublishedPost(
    val fileName: String,
    val slug: String,
    val frontmatter: ForumFrontmatter,
    val body: String,
)
