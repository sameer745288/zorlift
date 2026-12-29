package io.github.sameer745288.zorlift.data.food

import android.database.SQLException
import io.github.sameer745288.zorlift.data.database.NutritionTargetEntity
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.domain.food.DailyTargets
import io.github.sameer745288.zorlift.domain.food.DatedTargets
import io.github.sameer745288.zorlift.domain.food.TargetRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.ZoneId

class RoomTargetRepository(
    private val database: ZorliftDatabase,
    private val clock: Clock,
    /** Asked each time, because the user may travel while the app is running. */
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) : TargetRepository {
    private val dao = database.food()

    override val all: Flow<List<DatedTargets>> =
        database.invalidationTracker
            .createFlow("nutrition_target")
            .map { dao.targets().map { it.toTargets() } }
            .distinctUntilChanged()

    override suspend fun change(targets: DailyTargets): Boolean =
        try {
            val now = clock.instant()
            dao.save(
                NutritionTargetEntity(
                    sinceDate = now.atZone(zone()).toLocalDate(),
                    kcal = targets.kcal,
                    proteinGrams = targets.proteinGrams,
                    fatGrams = targets.fatGrams,
                    waterMillilitres = targets.waterMillilitres,
                    updatedAt = now,
                ),
            )
            true
        } catch (_: SQLException) {
            false
        }
}

private fun NutritionTargetEntity.toTargets() =
    DatedTargets(sinceDate, DailyTargets(kcal, proteinGrams, fatGrams, waterMillilitres))
