package io.github.sameer745288.zorlift.domain.backup

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class CsvTest {
    @Test
    fun `numbers and dates stay as they are, and nothing is an empty cell`() =
        assertEquals("2026-12-27,72.5,8,\r\n", lines(LocalDate.of(2026, 12, 27), "72.5".toBigDecimal(), 8, null))

    @Test
    fun `text with a comma, a quote or a new line keeps to its cell`() =
        assertEquals("\"Push, A\",\"The \"\"big\"\" one\",\"a\nb\"\r\n", lines("Push, A", "The \"big\" one", "a\nb"))

    @Test
    fun `text never runs as a formula`() =
        assertEquals(
            "'=1+1,'+1,'-1,'@A1,' =1+1,\"'=HYPERLINK(\"\"a\"\",\"\"b\"\")\",Pull-up,-1\r\n",
            lines("=1+1", "+1", "-1", "@A1", " =1+1", "=HYPERLINK(\"a\",\"b\")", "Pull-up", -1),
        )

    private fun lines(vararg cells: Any?) = csv(listOf(cells.toList())).removePrefix("\uFEFF")
}
