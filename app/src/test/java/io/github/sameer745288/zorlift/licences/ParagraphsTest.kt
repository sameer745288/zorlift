package io.github.sameer745288.zorlift.licences

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ParagraphsTest {
    @Test
    fun `lines become paragraphs, but headings and lists stay apart`() {
        val text =
            """
            |-----------
            |A LICENSE Version 1.1
            |-----------
            |
            |DISCLAIMER
            |THIS SOFTWARE IS PROVIDED "AS IS", WITHOUT
            |WARRANTY.
            |
            |You may do this:
            |
            |   * Keep the
            |notice.
            |   * Be kind.
            """.trimMargin()
        assertEquals(
            listOf(
                "A LICENSE Version 1.1",
                "DISCLAIMER",
                "THIS SOFTWARE IS PROVIDED \"AS IS\", WITHOUT WARRANTY.",
                "You may do this:",
                "* Keep the notice.",
                "* Be kind.",
            ),
            paragraphs(text),
        )
    }

    @Test
    fun `no word of a licence is lost`() {
        val texts = File("src/main/res/raw").listFiles().orEmpty()
        assertTrue(texts.size >= Licence.entries.size)
        texts.forEach { file ->
            val words = file.readText().split(Regex("\\s+")).filterNot { it.isEmpty() || it.startsWith("-----") }
            assertEquals(file.name, words, paragraphs(file.readText()).flatMap { it.split(Regex("\\s+")) })
        }
    }
}
