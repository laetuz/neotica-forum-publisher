package id.neotica.forumpublisher

import id.neotica.forumpublisher.domain.ForumFrontmatter
import id.neotica.forumpublisher.domain.FrontmatterCodec
import id.neotica.forumpublisher.domain.TopicRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TopicRulesTest {

    @Test
    fun presetsAreTheFiveForumTopicsInOrder() {
        assertEquals(
            listOf("HoloMarket", "Neoverse", "MiniDroid", "Legacy Android", "Ecosystem"),
            TopicRules.PRESETS,
        )
    }

    @Test
    fun normalizeTrimsCollapsesWhitespaceAndCanonicalizesPresets() {
        assertEquals("HoloMarket", TopicRules.normalize("  holomarket  "))
        assertEquals("Legacy Android", TopicRules.normalize("legacy   android"))
        assertEquals("AI & Robotics", TopicRules.normalize("  AI   &   Robotics \n"))
        assertEquals("", TopicRules.normalize("   "))
    }

    @Test
    fun validatesPresetsAndCustomTopics() {
        assertTrue(TopicRules.isValid("HoloMarket"))
        assertTrue(TopicRules.isValid("neoverse"))
        assertTrue(TopicRules.isValid("AI"))
        assertTrue(TopicRules.isValid("AI & Robotics"))
        assertTrue(TopicRules.isValid("C++ / Rust"))
        assertTrue(TopicRules.isValid("android-16_dev.log"))
        assertTrue(TopicRules.isValid("A".repeat(TopicRules.MAX_LENGTH)))

        assertFalse(TopicRules.isValid(""))
        assertFalse(TopicRules.isValid("   "))
        assertFalse(TopicRules.isValid("A".repeat(TopicRules.MAX_LENGTH + 1)))
        assertFalse(TopicRules.isValid("Bad: Topic"))
        assertFalse(TopicRules.isValid("#hashtag"))
        assertFalse(TopicRules.isValid("quote\"topic"))
        assertFalse(TopicRules.isValid("-leading"))
        assertFalse(TopicRules.isValid("emoji 😀"))
    }

    @Test
    fun matchesIsCaseInsensitiveAndAllMatchesNull() {
        assertTrue(TopicRules.matches("AI", null))
        assertTrue(TopicRules.matches("AI", "ai"))
        assertTrue(TopicRules.matches("HoloMarket", " holomarket "))
        assertFalse(TopicRules.matches("AI", "HoloMarket"))
    }

    @Test
    fun availableTopicsPutsPresetsFirstThenSortedCustomExtras() {
        val available = TopicRules.availableTopics(
            listOf("HoloMarket", "Zeta", "AI", "ai", "Robotics", "Legacy Android", "", "  "),
        )
        assertEquals(
            listOf("HoloMarket", "Neoverse", "MiniDroid", "Legacy Android", "Ecosystem", "AI", "Robotics", "Zeta"),
            available,
        )
    }

    @Test
    fun customTopicRoundTripsThroughFrontmatter() {
        val fm = ForumFrontmatter(
            routeOverride = "ai-and-robotics",
            title = "AI & Robotics",
            summary = "Custom topic test.",
            topic = "AI & Robotics",
            tags = "AI",
            prefix = "Devlog",
            date = "2026-12-30",
        )
        val markdown = FrontmatterCodec.serializePost(fm, "Body.")
        assertTrue(markdown.contains("\ntopic: AI & Robotics\n"))
        val parsed = FrontmatterCodec.parse(markdown)
        assertEquals("AI & Robotics", parsed.frontmatter.topic)
    }
}
