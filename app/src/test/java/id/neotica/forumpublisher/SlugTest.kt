package id.neotica.forumpublisher

import id.neotica.forumpublisher.domain.Slug
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SlugTest {

    @Test
    fun generatesKebabCaseFromTitles() {
        assertEquals("why-holo-ui-aged-well", Slug.generate("Why Holo UI Aged Well"))
        assertEquals("hello-world", Slug.generate("  Hello,   World!!  "))
        assertEquals("cafe-deja-vu", Slug.generate("Café déjà vu"))
        assertEquals("kotlin-2-0-release", Slug.generate("Kotlin 2.0 — Release"))
        assertEquals("neotica", Slug.generate("Neotica"))
    }

    @Test
    fun generateHandlesEmptyAndLongInput() {
        assertEquals("", Slug.generate("   !!!   "))
        assertEquals("", Slug.generate(""))
        val long = Slug.generate("word ".repeat(50))
        assertTrue(long.length <= 80)
        assertTrue(Slug.isValid(long))
        assertFalse(long.endsWith("-"))
    }

    @Test
    fun sanitizeInputKeepsEditableSlugShape() {
        assertEquals("why-holo-ui", Slug.sanitizeInput("Why Holo UI"))
        assertEquals("why-holo-ui-", Slug.sanitizeInput("why--holo__ui-"))
        assertEquals("abc", Slug.sanitizeInput(" abc"))
    }

    @Test
    fun validatesSlug() {
        assertTrue(Slug.isValid("why-holo-ui-aged-well"))
        assertTrue(Slug.isValid("post"))
        assertTrue(Slug.isValid("post-2026"))
        assertFalse(Slug.isValid(""))
        assertFalse(Slug.isValid("Why-Holo"))
        assertFalse(Slug.isValid("post--two"))
        assertFalse(Slug.isValid("post-"))
        assertFalse(Slug.isValid("-post"))
        assertFalse(Slug.isValid("post_two"))
        assertFalse(Slug.isValid("post with spaces"))
    }

    @Test
    fun convertsSlugToPascalCaseKotlinIdentifier() {
        assertEquals("WhyHoloUiAgedWell", Slug.pascalCase("why-holo-ui-aged-well"))
        assertEquals("Hello", Slug.pascalCase("hello"))
        assertEquals("Post2026Roadmap", Slug.pascalCase("2026-roadmap"))
        assertEquals("A1B2", Slug.pascalCase("a1-b2"))
        assertEquals("WhyHoloUiAgedWell.md", Slug.markdownFileName("why-holo-ui-aged-well"))
        assertEquals("Post2026Roadmap.md", Slug.markdownFileName("2026-roadmap"))
    }

    @Test
    fun derivesSlugFromPascalCaseFileName() {
        assertEquals("why-holo-ui-aged-well", Slug.fromPascalCase("WhyHoloUiAgedWell.md"))
        assertEquals("hello-world", Slug.fromPascalCase("HelloWorld.md"))
    }
}
