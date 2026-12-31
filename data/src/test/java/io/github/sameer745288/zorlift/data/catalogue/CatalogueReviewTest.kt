package io.github.sameer745288.zorlift.data.catalogue

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CatalogueReviewTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `an item is checked only when it says by whom`() {
        listOf("exercises", "plans", "foods", "recipes", "meals").forEach { kind ->
            val items = items(kind)
            assertTrue(kind, items.isNotEmpty())
            items.forEach {
                val role = it["checkedBy"]?.jsonPrimitive?.content
                val expected = if (role.isNullOrBlank()) "draft" else "checked"
                assertEquals(it["id"].toString(), expected, it.getValue("reviewStatus").jsonPrimitive.content)
            }
        }
    }

    @Test
    fun `the app reads every kind once it is checked`() {
        val roles =
            Json.decodeFromJsonElement<Catalogue>(checked("exercises")).exercises.map { it.checkedBy } +
                Json.decodeFromJsonElement<PlanCatalogue>(checked("plans")).plans.map { it.checkedBy } +
                Json.decodeFromJsonElement<FoodCatalogue>(checked("foods")).foods.map { it.checkedBy } +
                Json.decodeFromJsonElement<RecipeCatalogue>(checked("recipes")).recipes.map { it.checkedBy } +
                Json.decodeFromJsonElement<MealCatalogue>(checked("meals")).meals.map { it.checkedBy }
        assertEquals(setOf("trainer"), roles.toSet())
    }

    private fun items(kind: String): List<JsonObject> {
        val text = context.assets.open("$kind.json").use { it.readBytes().decodeToString() }
        return Json
            .parseToJsonElement(text)
            .jsonObject
            .getValue(kind)
            .jsonArray
            .map { it.jsonObject }
    }

    private fun checked(kind: String): JsonObject {
        val review = mapOf("reviewStatus" to JsonPrimitive("checked"), "checkedBy" to JsonPrimitive("trainer"))
        return JsonObject(mapOf(kind to JsonArray(items(kind).map { JsonObject(it + review) })))
    }
}
