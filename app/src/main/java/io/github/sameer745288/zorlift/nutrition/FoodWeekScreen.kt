package io.github.sameer745288.zorlift.nutrition

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.BackButton
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.budget.toRupees
import io.github.sameer745288.zorlift.budget.wholeRupees
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.isTight
import io.github.sameer745288.zorlift.domain.food.FoodDay
import io.github.sameer745288.zorlift.domain.food.FoodSpending
import io.github.sameer745288.zorlift.domain.food.FoodWeek
import io.github.sameer745288.zorlift.domain.food.ProteinNews
import io.github.sameer745288.zorlift.wholeNumber
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs

@Composable
fun FoodWeekScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FoodWeekViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Surface(modifier.fillMaxSize()) {
        val current = state ?: return@Surface
        val week = current.week
        Column(
            Modifier
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(start = Spacing.screenEdge, end = Spacing.screenEdge, bottom = Spacing.xxl),
        ) {
            BackButton(onBack)
            PageTitle(stringResource(R.string.food_week_title))
            PageText(
                stringResource(
                    R.string.food_week_dates,
                    week.days
                        .first()
                        .date
                        .dayText(),
                    week.days
                        .last()
                        .date
                        .dayText(),
                ),
            )
            if (week.daysWithout == week.days.size) {
                ZorliftCard(Modifier.fillMaxWidth().padding(top = Spacing.xl)) {
                    Text(stringResource(R.string.food_week_nothing), style = ZorliftType.section)
                    Text(
                        text = stringResource(R.string.food_week_nothing_text),
                        color = ZorliftTheme.colors.mut,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                return@Column
            }
            Days(week)
            if (week.daysWithout > 0) {
                Text(
                    text = pluralStringResource(R.plurals.food_week_without, week.daysWithout, week.daysWithout),
                    color = ZorliftTheme.colors.mut,
                    modifier = Modifier.padding(top = Spacing.m),
                )
            }
            Averages(week)
            // The page does not show the other two.
            Missing(week.total.copy(withoutCarbs = 0, withoutFat = 0), Modifier.padding(top = Spacing.m))
            current.spending?.let { Spending(it) }
            week.protein?.let { News(it, current.milkAndDalMilligrams) }
        }
    }
}

/** What each colour says. */
private enum class Mark { HIT, MISSED, UNKNOWN }

/** @param hasLegend false when no day has a protein target. Then the colour says nothing. */
private fun FoodDay.mark(hasLegend: Boolean): Mark =
    when (hitProtein) {
        true -> Mark.HIT
        false -> Mark.MISSED
        null -> if (hasLegend) Mark.UNKNOWN else Mark.HIT
    }

@Composable
private fun Modifier.marked(mark: Mark): Modifier =
    when (mark) {
        Mark.HIT -> background(ZorliftTheme.colors.hi, CircleShape)
        Mark.MISSED -> background(ZorliftTheme.colors.bar, CircleShape)
        Mark.UNKNOWN -> border(2.dp, ZorliftTheme.colors.bar, CircleShape)
    }

@Composable
private fun Days(week: FoodWeek) =
    Surface(
        shape = RoundedCornerShape(Radius.cardLarge),
        color = ZorliftTheme.colors.card,
        modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 18.dp)) {
            val most = week.days.maxOf { it.total?.nutrition?.kcalTenths ?: 0 }.coerceAtLeast(1)
            val hasLegend = week.days.any { it.total != null && it.targets?.proteinGrams != null }
            if (isTight()) {
                week.days.forEach { DayRow(it, most, hasLegend) }
            } else {
                Row(verticalAlignment = Alignment.Bottom) {
                    week.days.forEach { DayColumn(it, most, hasLegend, Modifier.weight(1f)) }
                }
            }
            if (hasLegend) Legend(hasUnknown = week.days.any { it.total != null && it.hitProtein == null })
        }
    }

@Composable
private fun DayColumn(
    day: FoodDay,
    most: Int,
    hasLegend: Boolean,
    modifier: Modifier,
) {
    val spoken = day.spoken()
    Column(
        modifier = modifier.clearAndSetSemantics { contentDescription = spoken },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val tenths = day.total?.nutrition?.kcalTenths
        BasicText(
            text = tenths?.let { wholeNumber(kcal(it)) } ?: NO_NUMBER,
            style = ZorliftType.label.copy(color = ZorliftTheme.colors.mut),
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = ZorliftType.label.fontSize),
        )
        if (tenths != null) {
            Box(
                Modifier
                    .padding(top = 6.dp)
                    .size(width = 32.dp, height = (140 * tenths.toFloat() / most).coerceAtLeast(32f).dp)
                    .marked(day.mark(hasLegend)),
            )
        }
        Text(
            day.date.weekday(TextStyle.SHORT),
            style = ZorliftType.label,
            modifier = Modifier.padding(top = Spacing.xs),
        )
    }
}

/** Seven columns are too narrow for large text. */
@Composable
private fun DayRow(
    day: FoodDay,
    most: Int,
    hasLegend: Boolean,
) {
    val spoken = day.spoken()
    Column(Modifier.padding(bottom = Spacing.m).clearAndSetSemantics { contentDescription = spoken }) {
        val tenths = day.total?.nutrition?.kcalTenths
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            Text(day.date.weekday(TextStyle.SHORT))
            Text(tenths?.let { wholeNumber(kcal(it)) } ?: NO_NUMBER, color = ZorliftTheme.colors.mut)
        }
        if (tenths != null) {
            Box(
                Modifier
                    .padding(top = 4.dp)
                    .fillMaxWidth((tenths.toFloat() / most).coerceAtLeast(0.08f))
                    .height(16.dp)
                    .marked(day.mark(hasLegend)),
            )
        }
    }
}

@Composable
private fun Legend(hasUnknown: Boolean) =
    FlowRow(Modifier.padding(top = 14.dp), Arrangement.spacedBy(18.dp), Arrangement.spacedBy(Spacing.xs)) {
        val marks =
            listOfNotNull(
                Mark.HIT to R.string.food_week_hit,
                Mark.MISSED to R.string.food_week_missed,
                (Mark.UNKNOWN to R.string.food_week_unknown).takeIf { hasUnknown },
            )
        marks.forEach { (mark, text) ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(16.dp).marked(mark))
                Text(stringResource(text), color = ZorliftTheme.colors.mut)
            }
        }
    }

@Composable
private fun Averages(week: FoodWeek) {
    val kcal = week.kcalTenths?.let { wholeNumber(kcal(it)) } ?: NO_NUMBER
    val kcalText =
        week.targets?.kcal?.let { stringResource(R.string.food_week_kcal_goal, wholeNumber(it)) }
            ?: stringResource(R.string.food_week_kcal)
    val proteinText =
        week.targets?.proteinGrams?.let { stringResource(R.string.food_week_protein_goal, wholeNumber(it)) }
            ?: stringResource(R.string.food_week_protein)
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(top = 22.dp),
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        verticalArrangement = Arrangement.spacedBy(Spacing.l),
        maxItemsInEachRow = if (isTight()) 1 else 2,
    ) {
        Average(kcal, kcalText, Modifier.weight(1f))
        Average(gramsText(week.proteinMilligrams), proteinText, Modifier.weight(1f))
    }
}

@Composable
private fun Average(
    number: String,
    text: String,
    modifier: Modifier,
) = Column(modifier.semantics(mergeDescendants = true) {}) {
    NumberText(number, ZorliftType.bigNumber)
    Text(text, color = ZorliftTheme.colors.mut)
}

/** For example "₹84 under budget. You spent ₹756 of ₹840". */
@Composable
private fun Spending(spending: FoodSpending) =
    ZorliftCard(color = ZorliftTheme.colors.food, modifier = Modifier.fillMaxWidth().padding(top = 22.dp)) {
        val spent = spending.spent.paise.toRupees()
        val limit = spending.limitRupees
        val missing = spending.spent.withoutPrice
        val difference = wholeRupees(abs(limit - spent))
        val title =
            when {
                spent > limit -> stringResource(R.string.food_week_over_budget, difference)
                missing > 0 -> stringResource(R.string.food_week_at_least, wholeRupees(spent))
                spent == limit -> stringResource(R.string.food_week_on_budget)
                else -> stringResource(R.string.food_week_under_budget, difference)
            }
        val days = spending.days
        val text =
            if (missing > 0 && spent <= limit) {
                pluralStringResource(R.plurals.food_week_budget, days, wholeRupees(limit), days)
            } else {
                pluralStringResource(R.plurals.food_week_spent, days, wholeRupees(spent), wholeRupees(limit), days)
            }
        val left = pluralStringResource(R.plurals.food_week_without_price, missing, missing)
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = ZorliftType.card)
                Text(if (missing == 0) text else "$text $left")
            }
            Icon(painterResource(R.drawable.ic_rupee), contentDescription = null, Modifier.size(36.dp))
        }
    }

@Composable
private fun News(
    news: ProteinNews,
    milkAndDalMilligrams: Int?,
) = ZorliftCard(color = ZorliftTheme.colors.water, modifier = Modifier.fillMaxWidth().padding(top = 22.dp)) {
    when (news) {
        is ProteinNews.Reached -> {
            Text(stringResource(R.string.food_week_reached), fontWeight = FontWeight.SemiBold)
            Text(pluralStringResource(R.plurals.food_week_reached_text, news.days, news.days))
        }

        is ProteinNews.Short -> {
            val count = news.days.size
            Text(
                text =
                    if (news.onlyOnRestDays) {
                        stringResource(R.string.food_week_rest_days)
                    } else {
                        pluralStringResource(R.plurals.food_week_short, count, count)
                    },
                fontWeight = FontWeight.SemiBold,
            )
            val names = news.days.map { it.weekday(TextStyle.FULL) }
            val short =
                when (count) {
                    1 -> stringResource(R.string.food_week_one_day, names[0], news.grams)
                    2 -> stringResource(R.string.food_week_two_days, names[0], names[1], news.grams)
                    else -> stringResource(R.string.food_week_more_days, news.grams)
                }
            val tip =
                milkAndDalMilligrams
                    ?.takeIf { news.grams >= LEAST_FOR_A_TIP }
                    ?.let { stringResource(R.string.food_week_milk_and_dal, grams(it)) }
            Text(listOfNotNull(short, tip).joinToString(" "), modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun FoodDay.spoken(): String {
    val name = date.weekday(TextStyle.FULL)
    if (total == null) return stringResource(R.string.food_week_spoken_nothing, name)
    val eaten = stringResource(R.string.add_food_amount, name, kcalText(total?.nutrition?.kcalTenths))
    val protein =
        when (hitProtein) {
            true -> R.string.food_week_hit
            false -> R.string.food_week_missed_protein
            null -> return eaten
        }
    return stringResource(R.string.add_food_amount, eaten, stringResource(protein))
}

@Composable
private fun locale(): Locale = LocalConfiguration.current.locales[0]

@Composable
private fun LocalDate.weekday(style: TextStyle): String = dayOfWeek.getDisplayName(style, locale())

@Composable
private fun LocalDate.dayText(): String {
    val locale = locale()
    return format(DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMMM"), locale))
}

/** A few grams need no advice. */
private const val LEAST_FOR_A_TIP = 10
