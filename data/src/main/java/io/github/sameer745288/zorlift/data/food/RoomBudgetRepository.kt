package io.github.sameer745288.zorlift.data.food

import android.database.SQLException
import io.github.sameer745288.zorlift.data.database.FoodBudgetEntity
import io.github.sameer745288.zorlift.data.database.ZorliftDatabase
import io.github.sameer745288.zorlift.domain.food.BudgetRepository
import io.github.sameer745288.zorlift.domain.food.DatedBudget
import io.github.sameer745288.zorlift.domain.food.FoodBudget
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.ZoneId

class RoomBudgetRepository(
    private val database: ZorliftDatabase,
    private val clock: Clock,
    /** Asked each time, because the user may travel while the app is running. */
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) : BudgetRepository {
    private val dao = database.food()

    override val all: Flow<List<DatedBudget>> =
        database.invalidationTracker
            .createFlow("food_budget")
            .map { dao.budgets().map { DatedBudget(it.sinceDate, FoodBudget(it.rupeesAMonth, it.diet)) } }
            .distinctUntilChanged()

    override suspend fun change(budget: FoodBudget): Boolean =
        try {
            val now = clock.instant()
            dao.save(
                FoodBudgetEntity(
                    sinceDate = now.atZone(zone()).toLocalDate(),
                    rupeesAMonth = budget.rupeesAMonth,
                    diet = budget.diet,
                    updatedAt = now,
                ),
            )
            true
        } catch (_: SQLException) {
            false
        }
}
