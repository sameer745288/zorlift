package io.github.sameer745288.zorlift.data.catalogue

import android.content.Context
import io.github.sameer745288.zorlift.domain.planning.ReadyPlan
import io.github.sameer745288.zorlift.domain.planning.ReadyPlanRepository
import io.github.sameer745288.zorlift.domain.training.ExerciseRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/** The plans only name their exercises. Everything else about those comes from the library. */
class CataloguePlanRepository(
    private val context: Context,
    private val exercises: ExerciseRepository,
) : ReadyPlanRepository {
    override suspend fun all(): List<ReadyPlan> {
        val catalogue =
            withContext(Dispatchers.IO) {
                val text = context.assets.open(PLANS_FILE).use { it.readBytes().decodeToString() }
                Json.decodeFromString<PlanCatalogue>(text)
            }
        val library = exercises.all.first().associateBy { it.id }
        return catalogue.plans.map { it.toReadyPlan(library) }
    }

    private companion object {
        const val PLANS_FILE = "plans.json"
    }
}
