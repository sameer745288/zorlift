package io.github.sameer745288.zorlift.domain.food

import java.text.Normalizer

/**
 * The foods that have every word of [text] in their name or in what else people call them. A name that starts with it
 * comes first. Without words it is the whole list.
 */
fun List<Food>.search(text: String): List<Food> {
    val words = text.simple().split(' ').filter { it.isNotEmpty() }
    if (words.isEmpty()) return this
    return mapNotNull { food -> food.rank(words)?.let { food to it } }.sortedBy { it.second }.map { it.first }
}

/** Lower is better. Null when a word is missing. */
private fun Food.rank(words: List<String>): Int? {
    val name = name.simple()
    val names = otherNames.map { it.simple() } + name
    if (words.any { word -> names.none { word in it } }) return null
    val first = words.first()
    return when {
        name.startsWith(first) -> 0
        name.hasWord(first) -> 1
        names.any { it.hasWord(first) } -> 2
        else -> 3
    }
}

private fun String.hasWord(start: String) = startsWith(start) || contains(" $start")

/** The same for all the ways to write a Hindi word with Latin letters, such as "daal" and "dal". */
private fun String.simple(): String =
    Normalizer
        .normalize(lowercase(), Normalizer.Form.NFD)
        .replace(Accents, "")
        .replace(NotLetters, " ")
        .replace(SilentH, "")
        .replace("w", "v")
        .replace("z", "j")
        .replace("ph", "f")
        .replace("ee", "i")
        .replace("oo", "u")
        .replace(Repeated, "$1")
        .trim()

private val Accents = Regex("[\\u0300-\\u036f]")

/** Keeps the marks of Hindi letters, which are vowels. */
private val NotLetters = Regex("[^\\p{L}\\p{N}\\p{M}]+")

/** "gobhi" and "gobi" */
private val SilentH = Regex("(?<=[bdgkt])h")
private val Repeated = Regex("(\\p{L})\\1+")
