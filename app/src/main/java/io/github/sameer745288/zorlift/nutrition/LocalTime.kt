package io.github.sameer745288.zorlift.nutrition

import io.github.sameer745288.zorlift.domain.food.FoodDiaryRepository
import io.github.sameer745288.zorlift.domain.food.FoodEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Asks for the zone each time, because the user may travel while the app is running. */
internal fun Clock.localTime(): LocalDateTime = LocalDateTime.ofInstant(instant(), ZoneId.systemDefault())

/** Late enough to think about dinner. Before that there is more left of the day than there will be for it. */
internal fun Clock.isEvening(): Boolean = localTime().hour >= EVENING

private const val EVENING = 16

/** Looks at the clock each time that a screen comes back, because it may be another day. */
internal fun FoodDiaryRepository.today(clock: Clock): Flow<Pair<LocalDate, List<FoodEntry>>> =
    flow {
        val today = clock.localTime().toLocalDate()
        emitAll(since(today).map { entries -> today to entries.filter { it.date == today } })
    }
