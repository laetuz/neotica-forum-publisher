package id.neotica.forumpublisher

import id.neotica.forumpublisher.domain.ForumFrontmatter
import id.neotica.forumpublisher.domain.ForumPaths
import id.neotica.forumpublisher.domain.FrontmatterCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class FrontmatterCodecTest {

    private fun sampleFrontmatter(image: String? = "/forum/why-holo-ui-aged-well-cover.webp") = ForumFrontmatter(
        routeOverride = "why-holo-ui-aged-well",
        title = "Why Holo UI Aged Well",
        summary = "A look back at HoloMarket's UI decisions: what worked and what didn't.",
        topic = "HoloMarket",
        tags = "Legacy Android, Engineering",
        prefix = "Opinion",
        author = "Martin",
        role = "Neotica Maintainer",
        date = "2026-12-29",
        sticky = false,
        image = image,
        showCover = true,
    )

    @Test
    fun serializePostMatchesContract() {
        val body = "Opening paragraph.\n\n## Section Heading\n\nBody text."
        val markdown = FrontmatterCodec.serializePost(sampleFrontmatter(), body)
        val expected = listOf(
            "---",
            "layout: .components.layouts.ForumPostLayout",
            "routeOverride: why-holo-ui-aged-well",
            "title: \"Why Holo UI Aged Well\"",
            "summary: \"A look back at HoloMarket's UI decisions: what worked and what didn't.\"",
            "topic: HoloMarket",
            "tags: Legacy Android, Engineering",
            "prefix: Opinion",
            "author: Martin",
            "role: Neotica Maintainer",
            "date: \"2026-12-29\"",
            "sticky: false",
            "image: /forum/why-holo-ui-aged-well-cover.webp",
            "show_cover: true",
            "---",
            "",
            "Opening paragraph.",
            "",
            "## Section Heading",
            "",
            "Body text.",
            "",
        ).joinToString("\n")
        assertEquals(expected, markdown)
    }

    @Test
    fun roundTripPreservesFieldsAndBody() {
        val body = "Intro with **bold**.\n\n![Shot](/forum/why-holo-ui-aged-well-img-1.webp)\n\n- one\n- two"
        val markdown = FrontmatterCodec.serializePost(sampleFrontmatter(), body)
        val parsed = FrontmatterCodec.parse(markdown)
        assertEquals("why-holo-ui-aged-well", parsed.frontmatter.routeOverride)
        assertEquals("Why Holo UI Aged Well", parsed.frontmatter.title)
        assertEquals("A look back at HoloMarket's UI decisions: what worked and what didn't.", parsed.frontmatter.summary)
        assertEquals("HoloMarket", parsed.frontmatter.topic)
        assertEquals("Legacy Android, Engineering", parsed.frontmatter.tags)
        assertEquals("Opinion", parsed.frontmatter.prefix)
        assertEquals("Martin", parsed.frontmatter.author)
        assertEquals("Neotica Maintainer", parsed.frontmatter.role)
        assertEquals("2026-12-29", parsed.frontmatter.date)
        assertFalse(parsed.frontmatter.sticky)
        assertEquals("/forum/why-holo-ui-aged-well-cover.webp", parsed.frontmatter.image)
        assertTrue(parsed.frontmatter.showCover)
        assertEquals(body, parsed.body)
    }

    @Test
    fun withoutCoverOmitsImageAndShowCover() {
        val fm = sampleFrontmatter(image = null).copy(showCover = false)
        val markdown = FrontmatterCodec.serializePost(fm, "Body.")
        assertFalse(markdown.contains("image:"))
        assertFalse(markdown.contains("show_cover:"))
        val parsed = FrontmatterCodec.parse(markdown)
        assertNull(parsed.frontmatter.image)
        assertTrue(parsed.frontmatter.showCover)
    }

    @Test
    fun showCoverFalseIsKeptWhenCoverExists() {
        val markdown = FrontmatterCodec.serializePost(sampleFrontmatter().copy(showCover = false), "Body.")
        assertTrue(markdown.contains("show_cover: false"))
        assertFalse(FrontmatterCodec.parse(markdown).frontmatter.showCover)
    }

    @Test
    fun escapesQuotesBackslashesColonsAndNewlines() {
        val fm = sampleFrontmatter(image = null).copy(
            title = "Holo: \"Quoted\" \\ Test",
            summary = "Line one\nLine two",
            sticky = true,
        )
        val markdown = FrontmatterCodec.serializePost(fm, "Body.")
        assertTrue(markdown.contains("title: \"Holo: \\\"Quoted\\\" \\\\ Test\""))
        assertTrue(markdown.contains("summary: \"Line one Line two\""))
        assertTrue(markdown.contains("sticky: true"))
        val parsed = FrontmatterCodec.parse(markdown)
        assertEquals("Holo: \"Quoted\" \\ Test", parsed.frontmatter.title)
        assertEquals("Line one Line two", parsed.frontmatter.summary)
        assertTrue(parsed.frontmatter.sticky)
    }

    @Test
    fun parsesExistingSampleWithCrLfAndWithoutTags() {
        val sample = "---\r\n" +
            "layout: .components.layouts.ForumPostLayout\r\n" +
            "routeOverride: why-holo-ui-aged-well\r\n" +
            "title: \"Why Holo UI Aged Well\"\r\n" +
            "summary: \"A concise summary.\"\r\n" +
            "topic: Legacy Android\r\n" +
            "prefix: Devlog\r\n" +
            "author: Martin\r\n" +
            "role: Neotica Maintainer\r\n" +
            "date: \"2026-12-29\"\r\n" +
            "sticky: false\r\n" +
            "image: /forum/why-holo-ui-aged-well-cover.webp\r\n" +
            "show_cover: true\r\n" +
            "---\r\n\r\n" +
            "Opening paragraph.\r\n\r\n## Heading\r\n\r\nMore text."
        val parsed = FrontmatterCodec.parse(sample)
        assertEquals("why-holo-ui-aged-well", parsed.frontmatter.routeOverride)
        assertEquals("Legacy Android", parsed.frontmatter.topic)
        assertEquals("Devlog", parsed.frontmatter.prefix)
        assertEquals("", parsed.frontmatter.tags)
        assertEquals("Opening paragraph.\n\n## Heading\n\nMore text.", parsed.body)
    }

    @Test
    fun missingRouteOverrideUsesFallbackSlug() {
        val parsed = FrontmatterCodec.parse("---\ntitle: \"X\"\n---\nBody", fallbackSlug = "from-file")
        assertEquals("from-file", parsed.frontmatter.routeOverride)
        assertEquals("Martin", parsed.frontmatter.author)
        assertEquals("Neotica Maintainer", parsed.frontmatter.role)
        assertEquals("HoloMarket", parsed.frontmatter.topic)
        assertEquals("Opinion", parsed.frontmatter.prefix)
    }

    @Test
    fun missingFrontmatterThrows() {
        assertThrows(IllegalArgumentException::class.java) {
            FrontmatterCodec.parse("# Just a heading\n\nNo frontmatter here.")
        }
        assertThrows(IllegalArgumentException::class.java) {
            FrontmatterCodec.parse("---\ntitle: \"Unterminated\"\nBody")
        }
    }

    @Test
    fun normalizesTagsAndYamlFileNames() {
        assertEquals("Legacy Android, Engineering", FrontmatterCodec.normalizeTags(" Legacy Android ,Engineering , ,"))
        assertEquals("WhyHoloUiAgedWell.md", ForumPaths.markdownFileName("why-holo-ui-aged-well"))
        assertEquals(
            "site/src/jsMain/resources/markdown/forum/WhyHoloUiAgedWell.md",
            ForumPaths.markdownPath("why-holo-ui-aged-well"),
        )
        assertEquals("https://neotica.id/forum/why-holo-ui-aged-well", ForumPaths.liveUrl("why-holo-ui-aged-well"))
        assertEquals("/forum/why-holo-ui-aged-well-img-2.webp", ForumPaths.imagePublicPath(ForumPaths.inlineRemoteName("why-holo-ui-aged-well", 2, "webp")))
    }
}
