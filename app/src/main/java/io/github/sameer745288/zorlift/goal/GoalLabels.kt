package io.github.sameer745288.zorlift.goal

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.domain.settings.Aim
import io.github.sameer745288.zorlift.domain.settings.Experience
import io.github.sameer745288.zorlift.domain.settings.Goal

@get:StringRes
internal val Goal.label: Int
    get() =
        when (this) {
            Goal.BUILD_MUSCLE -> R.string.goal_build_muscle
            Goal.GET_STRONGER -> R.string.goal_get_stronger
            Goal.LOSE_FAT -> R.string.goal_lose_fat
            Goal.STAY_ACTIVE -> R.string.goal_stay_active
        }

@get:StringRes
internal val Goal.text: Int
    get() =
        when (this) {
            Goal.BUILD_MUSCLE -> R.string.goal_build_muscle_text
            Goal.GET_STRONGER -> R.string.goal_get_stronger_text
            Goal.LOSE_FAT -> R.string.goal_lose_fat_text
            Goal.STAY_ACTIVE -> R.string.goal_stay_active_text
        }

@get:StringRes
private val Goal.inProgress: Int
    get() =
        when (this) {
            Goal.BUILD_MUSCLE -> R.string.goal_building_muscle
            Goal.GET_STRONGER -> R.string.goal_getting_stronger
            Goal.LOSE_FAT -> R.string.goal_losing_fat
            Goal.STAY_ACTIVE -> R.string.goal_staying_active
        }

@get:StringRes
internal val Experience.label: Int
    get() =
        when (this) {
            Experience.NEW -> R.string.experience_new
            Experience.UNDER_A_YEAR -> R.string.experience_under_a_year
            Experience.ONE_TO_THREE_YEARS -> R.string.experience_one_to_three_years
            Experience.LONGER -> R.string.experience_longer
        }

@get:StringRes
private val Experience.afterGoal: Int
    get() =
        when (this) {
            Experience.NEW -> R.string.goal_and_new
            Experience.UNDER_A_YEAR -> R.string.goal_and_under_a_year
            Experience.ONE_TO_THREE_YEARS -> R.string.goal_and_one_to_three_years
            Experience.LONGER -> R.string.goal_and_longer
        }

/** For example "Build muscle, under a year". */
@Composable
internal fun aimText(aim: Aim): String {
    val goal = stringResource(aim.goal?.label ?: return stringResource(R.string.goal_why))
    return aim.experience?.let { stringResource(it.afterGoal, goal) } ?: goal
}

/** For example "Building muscle, 5 days a week". Null when there is nothing to say. */
@Composable
internal fun trainingText(
    goal: Goal?,
    daysAWeek: Int?,
): String? {
    val training = goal?.let { stringResource(it.inProgress) }
    val days = daysAWeek?.let { pluralStringResource(R.plurals.days_a_week, it, it) }
    return if (training != null && days != null) {
        stringResource(R.string.goal_and_days, training, days)
    } else {
        training ?: days
    }
}
