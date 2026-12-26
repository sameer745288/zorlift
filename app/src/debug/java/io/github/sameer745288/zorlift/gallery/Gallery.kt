package io.github.sameer745288.zorlift.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.sameer745288.zorlift.designsystem.LoadedBar
import io.github.sameer745288.zorlift.designsystem.MainButton
import io.github.sameer745288.zorlift.designsystem.NumberStepper
import io.github.sameer745288.zorlift.designsystem.QuietButton
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.StepperLabels
import io.github.sameer745288.zorlift.designsystem.StrongButton
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftChip
import io.github.sameer745288.zorlift.designsystem.ZorliftTab
import io.github.sameer745288.zorlift.designsystem.ZorliftTabBar
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.formatKilograms
import io.github.sameer745288.zorlift.domain.training.loadBar
import io.github.sameer745288.zorlift.designsystem.R as DesignR

private const val BAR = 20_000
private const val HEAVIEST = 500_000

@Composable
fun Gallery() {
    val systemDark = isSystemInDarkTheme()
    var dark by rememberSaveable { mutableStateOf(systemDark) }
    var tab by rememberSaveable { mutableIntStateOf(0) }

    ZorliftTheme(darkTheme = dark) {
        Surface(Modifier.fillMaxSize()) {
            Column {
                Column(
                    modifier =
                        Modifier
                            .weight(1f)
                            .imePadding()
                            .verticalScroll(rememberScrollState())
                            .statusBarsPadding()
                            .padding(vertical = Spacing.screenEdge),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xxl),
                ) {
                    Section {
                        Text("Gallery", style = ZorliftType.title)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                            ZorliftChip("Light", selected = !dark, onClick = { dark = false })
                            ZorliftChip("Dark", selected = dark, onClick = { dark = true })
                        }
                    }
                    LoggingParts()
                    Buttons()
                    Cards()
                    Colours()
                    TextStyles()
                }
                ZorliftTabBar(tabs = Tabs, selected = tab, onSelect = { tab = it })
            }
        }
    }
}

@Composable
private fun LoggingParts() {
    var weight by rememberSaveable { mutableIntStateOf(72_500) }
    var reps by rememberSaveable { mutableIntStateOf(8) }

    loadBar(total = weight, bar = BAR)?.let { load ->
        LoadedBar(platesPerSide = load.platesPerSide, bar = BAR, leftover = load.leftover)
    }
    Section {
        NumberStepper(
            value = formatKilograms(weight),
            unit = "kg",
            labels = StepperLabels(decrease = "Less weight", increase = "More weight", type = "Type the weight"),
            onDecrease = { weight = (weight - 2_500).coerceAtLeast(BAR) },
            onIncrease = { weight = (weight + 2_500).coerceAtMost(HEAVIEST) },
            onTyped = { text ->
                val kilograms = text.toBigDecimalOrNull()
                if (kilograms != null && kilograms.toInt() in 0..HEAVIEST / 1_000) {
                    weight = kilograms.movePointRight(3).toInt().coerceIn(BAR, HEAVIEST)
                }
            },
            keyboardType = KeyboardType.Decimal,
        )
        NumberStepper(
            value = reps.toString(),
            unit = "reps",
            labels = StepperLabels(decrease = "Less reps", increase = "More reps", type = "Type the reps"),
            onDecrease = { reps = (reps - 1).coerceAtLeast(0) },
            onIncrease = { reps = (reps + 1).coerceAtMost(100) },
            onTyped = { text -> text.toIntOrNull()?.takeIf { it in 0..100 }?.let { reps = it } },
        )
    }
}

@Composable
private fun Buttons() =
    Section("Buttons") {
        MainButton("Main, large", onClick = {}, large = true, modifier = Modifier.fillMaxWidth())
        MainButton("Main", onClick = {}, modifier = Modifier.fillMaxWidth())
        StrongButton("Strong", onClick = {}, modifier = Modifier.fillMaxWidth())
        QuietButton("Quiet", onClick = {}, modifier = Modifier.fillMaxWidth())
        MainButton("Disabled", onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth())
    }

@Composable
private fun Cards() =
    Section("Cards") {
        val colors = ZorliftTheme.colors
        ZorliftCard(Modifier.fillMaxWidth()) {
            Text("Card", style = ZorliftType.section)
            Text("Quiet text on a card", color = colors.mut)
        }
        ZorliftCard(Modifier.fillMaxWidth(), color = colors.food) {
            Text("Notice", style = ZorliftType.section)
            Text("Tips and gentle warnings", color = colors.mut)
        }
        ZorliftCard(Modifier.fillMaxWidth(), color = colors.water) {
            Text("Notice", style = ZorliftType.section)
            Text("Water and exercise demos", color = colors.mut)
        }
    }

@Composable
private fun Colours() =
    Section("Colours") {
        val swatches =
            with(ZorliftTheme.colors) {
                listOf(
                    "bg" to bg,
                    "surf" to surf,
                    "card" to card,
                    "line" to line,
                    "ink" to ink,
                    "mut" to mut,
                    "hi" to hi,
                    "acc" to acc,
                    "bar" to bar,
                    "water" to water,
                    "food" to food,
                    "protein" to chartProtein,
                    "carbs" to chartCarbs,
                    "fat" to chartFat,
                    "muscle" to workingMuscle,
                )
            }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Spacing.m),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            swatches.forEach { (name, colour) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.size(56.dp).background(colour, CircleShape))
                    Text(name, style = ZorliftType.label)
                }
            }
        }
    }

@Composable
private fun TextStyles() =
    Section("Text") {
        Text("72.5", style = ZorliftType.setNumber)
        Text("1,840", style = ZorliftType.bigNumber)
        Text("Title", style = ZorliftType.title)
        Text("Heading", style = ZorliftType.heading)
        Text("Card", style = ZorliftType.card)
        Text("Section and button", style = ZorliftType.section)
        Text("Sub, for list rows", style = ZorliftType.sub)
        Text("Body: ₹1,20,000, −15 s, 1½ medium, 72.5 × 8", style = ZorliftType.body)
        Text("Label", style = ZorliftType.label)
    }

@Composable
private fun Section(
    title: String? = null,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier.padding(horizontal = Spacing.screenEdge),
        verticalArrangement = Arrangement.spacedBy(Spacing.l),
    ) {
        title?.let { Text(it, style = ZorliftType.section) }
        content()
    }
}

private val Tabs =
    listOf(
        ZorliftTab("Home", DesignR.drawable.ic_tab_home),
        ZorliftTab("Workout", DesignR.drawable.ic_tab_workout),
        ZorliftTab("Nutrition", DesignR.drawable.ic_tab_nutrition),
        ZorliftTab("Planner", DesignR.drawable.ic_tab_planner),
        ZorliftTab("Profile", DesignR.drawable.ic_tab_profile),
    )
