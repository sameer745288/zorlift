package io.github.sameer745288.zorlift.workout

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** Tells the lock screen timer whether it is needed. */
@HiltViewModel
class RestTimerViewModel
    @Inject
    constructor(
        private val timer: RestTimer,
    ) : ViewModel() {
        fun look(isOnScreen: Boolean) {
            timer.isOnScreen = isOnScreen
        }
    }
