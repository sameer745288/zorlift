package io.github.sameer745288.zorlift.nutrition

import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId

/** Asks for the zone each time, because the user may travel while the app is running. */
internal fun Clock.localTime(): LocalDateTime = LocalDateTime.ofInstant(instant(), ZoneId.systemDefault())
