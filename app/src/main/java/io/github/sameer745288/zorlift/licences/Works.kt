package io.github.sameer745288.zorlift.licences

import androidx.annotation.RawRes
import androidx.annotation.StringRes
import io.github.sameer745288.zorlift.R

enum class Licence(
    @StringRes val title: Int,
    @RawRes val text: Int,
) {
    OPEN_FONT(R.string.licence_open_font, R.raw.licence_open_font),
    APACHE(R.string.licence_apache, R.raw.licence_apache),
    BSD(R.string.licence_bsd, R.raw.licence_bsd),
    CC0(R.string.licence_cc0, R.raw.licence_cc0),
}

/** The work of others that ships inside the app. A new library or list has to be added here. */
enum class Work(
    @StringRes val title: Int,
    @StringRes val about: Int,
    val licence: Licence,
    /** What the licence or its author asks to pass on with it. */
    @RawRes val notice: Int? = null,
) {
    RUBIK(R.string.work_rubik, R.string.work_rubik_about, Licence.OPEN_FONT),
    FOOD_DATA(R.string.work_food_data, R.string.work_food_data_about, Licence.CC0, notice = R.raw.notice_usda),
    ANDROIDX(R.string.work_androidx, R.string.work_by_google, Licence.APACHE),
    HILT(R.string.work_hilt, R.string.work_by_google, Licence.APACHE),
    KOTLIN(R.string.work_kotlin, R.string.work_by_jetbrains, Licence.APACHE),
    OKIO(R.string.work_okio, R.string.work_by_square, Licence.APACHE),
    PROTOCOL_BUFFERS(R.string.work_protobuf, R.string.work_by_google, Licence.BSD),
    HELPERS(R.string.work_helpers, R.string.work_helpers_about, Licence.APACHE, notice = R.raw.notice_inject),
}

/**
 * Joins the lines of a licence, which are cut for a wide screen, into paragraphs that fit any width.
 * Short headings in capitals and the points of a list keep a line of their own. No word is changed.
 */
fun paragraphs(text: String): List<String> {
    val paragraphs = mutableListOf<String>()
    var isOpen = false
    text.lineSequence().map { it.trim() }.forEach { line ->
        val isRule = line.isNotEmpty() && line.all { it == '-' }
        if (line.isEmpty() || isRule) {
            isOpen = false
        } else if (isOpen && !line.startsWith("* ")) {
            paragraphs += paragraphs.removeAt(paragraphs.lastIndex) + " " + line
        } else {
            paragraphs += line
            isOpen = !line.isHeading()
        }
    }
    return paragraphs
}

private fun String.isHeading() = length <= MAX_HEADING && any { it.isLetter() } && none { it.isLowerCase() }

private const val MAX_HEADING = 30
