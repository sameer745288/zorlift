package io.github.sameer745288.zorlift.nutrition

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.sameer745288.zorlift.domain.food.Drink
import io.github.sameer745288.zorlift.domain.food.TargetRepository
import io.github.sameer745288.zorlift.domain.food.WaterRepository
import io.github.sameer745288.zorlift.domain.food.on
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import javax.inject.Inject

data class WaterState(
    /** Those of today. The latest comes first. */
    val drinks: List<Drink>,
    val targetMillilitres: Int?,
    /** What was just removed and can still be brought back. */
    val removedMillilitres: Int,
    val changeFailed: Boolean,
) {
    val totalMillilitres: Int get() = drinks.sumOf { it.millilitres }
}

@HiltViewModel
class WaterViewModel
    @Inject
    constructor(
        private val water: WaterRepository,
        targets: TargetRepository,
        private val clock: Clock,
    ) : ViewModel() {
        private val removed = MutableStateFlow(emptyList<Drink>())
        private val changeFailed = MutableStateFlow(false)
        private val oneAtATime = Mutex()

        /** Null until everything has been read. */
        val state: StateFlow<WaterState?> =
            combine(water.today(clock), targets.all, removed, changeFailed) { drinks, targets, removed, failed ->
                WaterState(
                    drinks = drinks.asReversed(),
                    targetMillilitres = targets.on(clock.localTime().toLocalDate())?.waterMillilitres,
                    removedMillilitres = removed.sumOf { it.millilitres },
                    changeFailed = failed,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

        fun add(millilitres: Int) = change { water.drink(millilitres, clock) != null }

        /** Another one soon after it comes back together with it. */
        fun remove(drink: Drink) =
            change {
                // The second half of a double tap.
                if (drink !in water.today(clock).first()) return@change true
                water.delete(drink.id).also { isGone -> if (isGone) removed.value += drink }
            }

        fun undo() =
            change {
                removed.value = removed.value.filterNot { water.save(it) }
                removed.value.isEmpty()
            }

        fun forgetRemoved() {
            removed.value = emptyList()
        }

        private fun change(change: suspend () -> Boolean) {
            viewModelScope.launch { oneAtATime.withLock { changeFailed.value = !change() } }
        }
    }
