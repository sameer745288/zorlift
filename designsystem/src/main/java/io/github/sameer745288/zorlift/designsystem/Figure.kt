package io.github.sameer745288.zorlift.designsystem

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.PathParser
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.float
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** A person doing an exercise: one moving drawing and up to two still ones. */
class Figure(
    val loopSeconds: Float,
    /** The part of a drawing that fits a small square. */
    val thumbnailBox: Rect,
    val moving: FigureDrawing,
    val stills: List<FigureStill>,
) {
    companion object {
        /** Reads a file from `catalogue/demos`. Throws [IllegalArgumentException] when it is not valid. */
        fun parse(text: String): Figure {
            val json = Json.parseToJsonElement(text).jsonObject
            return Figure(
                loopSeconds = json.number("loopSeconds"),
                thumbnailBox = json.box("thumbnail"),
                moving = json.child("animated").toDrawing(),
                stills =
                    json.list("stills").map {
                        FigureStill(it.jsonObject.text("name"), it.jsonObject.child("art").toDrawing())
                    },
            )
        }
    }
}

class FigureStill(
    val name: String,
    val drawing: FigureDrawing,
)

class FigureDrawing internal constructor(
    val box: Rect,
    /** What a screen reader says. */
    val label: String,
    internal val layers: List<FigureLayer>,
)

internal sealed interface FigureLayer {
    class Group(
        val offset: Track?,
        val degrees: Float,
        val children: List<FigureLayer>,
    ) : FigureLayer

    /** Points that are joined by lines, as x and y in turn. */
    class Lines(
        val points: Track,
        val paint: FigurePaint,
    ) : FigureLayer

    class Shape(
        val path: Path,
        val paint: FigurePaint,
    ) : FigureLayer
}

internal class FigurePaint(
    val fill: FigureColor?,
    val stroke: FigureColor?,
    val strokeWidth: Float,
    val cap: StrokeCap,
    val join: StrokeJoin,
)

internal enum class FigureColor(
    val token: String,
    val of: (ZorliftColors) -> Color,
) {
    CARD("\$card", { it.card }),
    INK("\$ink", { it.ink }),
    MUT("\$mut", { it.mut }),
    HI("\$hi", { it.hi }),
    ACC("\$acc", { it.acc }),
    BAR("\$bar", { it.bar }),
    WATER("\$water", { it.water }),
    WORKING_MUSCLE("\$workingMuscle", { it.workingMuscle }),
}

/** Numbers that change over one loop. [times] run from 0 to 1. */
internal class Track(
    private val times: FloatArray,
    private val values: List<FloatArray>,
) {
    init {
        require(times.size == values.size && times.isNotEmpty()) { "Every time needs its values" }
        require(values.all { it.size == values[0].size }) { "The number of values changes" }
        require(times.asList().zipWithNext().all { (a, b) -> a <= b }) { "Times go backwards" }
    }

    /** Blends in a straight line between the two nearest times. */
    fun at(time: Float): FloatArray {
        val next = times.indexOfFirst { it > time }
        if (next == -1) return values.last()
        if (next == 0) return values.first()
        val from = values[next - 1]
        val to = values[next]
        val part = (time - times[next - 1]) / (times[next] - times[next - 1])
        return FloatArray(from.size) { from[it] + (to[it] - from[it]) * part }
    }
}

private fun JsonObject.toDrawing() =
    FigureDrawing(
        box("viewBox"),
        text("label"),
        list("layers").map {
            it.jsonObject.toLayer()
        },
    )

private fun JsonObject.toLayer(): FigureLayer =
    when (val type = text("type")) {
        "g" -> toGroup()
        "polyline" -> FigureLayer.Lines(track("points", text("points")), paint())
        "path" -> FigureLayer.Shape(PathParser().parsePathString(text("d")).toPath(), paint())
        "rect" -> FigureLayer.Shape(Path().apply { addRoundRect(roundRect()) }, paint())
        "circle" -> FigureLayer.Shape(oval(number("r"), number("r")), paint())
        "ellipse" -> FigureLayer.Shape(oval(number("rx"), number("ry")), paint())
        else -> throw IllegalArgumentException("Unknown shape $type")
    }

private fun JsonObject.toGroup(): FigureLayer.Group {
    val transform = text("transform")
    val children = list("children").map { it.jsonObject.toLayer() }
    return when (transform.substringBefore('(')) {
        "translate" -> FigureLayer.Group(track("transform", transform), degrees = 0f, children)
        "rotate" -> FigureLayer.Group(offset = null, degrees = transform.numbers().single(), children)
        else -> throw IllegalArgumentException("Unknown transform $transform")
    }
}

/** The movement of [attribute], or its one value when it stands still. */
private fun JsonObject.track(
    attribute: String,
    still: String,
): Track {
    val movement =
        this["animate"]?.jsonArray?.map { it.jsonObject }?.firstOrNull { it.text("attribute") == attribute }
            ?: return Track(floatArrayOf(0f), listOf(still.numbers()))
    return Track(
        times = movement.list("keyTimes").map { it.jsonPrimitive.float }.toFloatArray(),
        values = movement.list("values").map { it.jsonPrimitive.content.numbers() },
    )
}

private fun JsonObject.paint() =
    FigurePaint(
        fill = color("fill"),
        stroke = color("stroke"),
        strokeWidth = numberOr("stroke-width", 1f),
        cap = if (textOr("stroke-linecap") == "round") StrokeCap.Round else StrokeCap.Butt,
        join = if (textOr("stroke-linejoin") == "round") StrokeJoin.Round else StrokeJoin.Miter,
    )

private fun JsonObject.color(name: String): FigureColor? {
    val token = textOr(name).takeUnless { it == null || it == "none" } ?: return null
    return requireNotNull(FigureColor.entries.find { it.token == token }) { "Unknown colour $token" }
}

private fun JsonObject.roundRect(): RoundRect {
    val left = number("x")
    val top = number("y")
    val radius = CornerRadius(numberOr("rx", 0f))
    return RoundRect(left, top, left + number("width"), top + number("height"), radius)
}

private fun JsonObject.oval(
    radiusX: Float,
    radiusY: Float,
): Path {
    val x = numberOr("cx", 0f)
    val y = numberOr("cy", 0f)
    return Path().apply { addOval(Rect(x - radiusX, y - radiusY, x + radiusX, y + radiusY)) }
}

/** Four numbers in the order x, y, width and height. */
private fun JsonObject.box(name: String): Rect {
    val (x, y, width, height) = text(name).numbers()
    return Rect(x, y, x + width, y + height)
}

private fun JsonObject.child(name: String): JsonObject = required(name).jsonObject

private fun JsonObject.list(name: String): JsonArray = required(name).jsonArray

private fun JsonObject.text(name: String): String = required(name).jsonPrimitive.content

private fun JsonObject.textOr(name: String): String? = this[name]?.jsonPrimitive?.content

private fun JsonObject.number(name: String): Float = required(name).jsonPrimitive.content.toFloat()

private fun JsonObject.numberOr(
    name: String,
    other: Float,
): Float = textOr(name)?.toFloat() ?: other

private fun JsonObject.required(name: String) = requireNotNull(this[name]) { "$name is missing" }

private val Number = Regex("""-?\d*\.?\d+""")

private fun String.numbers(): FloatArray =
    Number
        .findAll(this)
        .map { it.value.toFloat() }
        .toList()
        .toFloatArray()
