package io.github.sameer745288.zorlift.exercise

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.sameer745288.zorlift.designsystem.Figure
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/** The animated figures inside the app. Each one is read once and then kept, because lists show many of them. */
@Singleton
class Figures
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        private val loaded = ConcurrentHashMap<String, Figure>()

        suspend fun load(demoId: String): Figure =
            loaded[demoId] ?: withContext(Dispatchers.IO) {
                val text = context.assets.open("demos/$demoId.json").use { it.readBytes().decodeToString() }
                Figure.parse(text).also { loaded[demoId] = it }
            }
    }
