package io.github.sameer745288.zorlift.planner

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.sameer745288.zorlift.R
import io.github.sameer745288.zorlift.designsystem.OnLimeButton
import io.github.sameer745288.zorlift.designsystem.OnLimeQuietButton
import io.github.sameer745288.zorlift.designsystem.QuietButton
import io.github.sameer745288.zorlift.designsystem.Radius
import io.github.sameer745288.zorlift.designsystem.Spacing
import io.github.sameer745288.zorlift.designsystem.ZorliftCard
import io.github.sameer745288.zorlift.designsystem.ZorliftTheme
import io.github.sameer745288.zorlift.designsystem.ZorliftType
import io.github.sameer745288.zorlift.designsystem.asButton
import io.github.sameer745288.zorlift.domain.training.estimatedMinutes
import io.github.sameer745288.zorlift.equipment.names
import io.github.sameer745288.zorlift.exercise.label
import java.time.DayOfWeek

/** The plan of today, the one after it, and the way to a new one. */
@Composable
fun PlansScreen(
    onBack: () -> Unit,
    onEdit: (planId: String) -> Unit,
    onWeek: () -> Unit,
    onBuild: () -> Unit,
    onReadyPlan: (id: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PlansViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Surface(modifier.fillMaxSize()) {
        PlanPage(onBack) {
            Text(
                text = stringResource(R.string.plans_title),
                style = ZorliftType.title,
                modifier = Modifier.semantics { heading() },
            )
            val current = state ?: return@PlanPage
            Column(
                modifier = Modifier.padding(top = Spacing.l),
                verticalArrangement = Arrangement.spacedBy(Spacing.m),
            ) {
                current.now?.let { MainPlan(it, nowText(it), onEdit, onWeek) }
                current.next?.let {
                    val starts = stringResource(R.string.plans_starts, it.startsOn.dayText(current.today))
                    if (current.now == null) MainPlan(it, starts, onEdit, onWeek) else NextPlan(it, starts, onEdit)
                }
            }
            Text(
                text = stringResource(R.string.plans_new),
                style = ZorliftType.section,
                modifier = Modifier.padding(top = Spacing.xxl, bottom = Spacing.s).semantics { heading() },
            )
            BuildMyOwn(onBuild)
            Text(
                text = stringResource(R.string.plans_ready),
                style = ZorliftType.section,
                modifier = Modifier.padding(top = Spacing.xxl, bottom = Spacing.s).semantics { heading() },
            )
            ReadyPlans(current.ready, onReadyPlan)
        }
    }
}

/** For example "Your plan now, week 3", or "week 3 of 8" when it ends by itself. */
@Composable
private fun nowText(plan: PlanSummary): String =
    if (plan.weeks == null) {
        stringResource(R.string.plans_now, plan.week)
    } else {
        stringResource(R.string.plans_now_of, plan.week, plan.weeks)
    }

/** For example "5 days, about 4 hours 30 a week". */
@Composable
private fun PlanSummary.size(): String =
    stringResource(
        R.string.plans_size,
        pluralStringResource(R.plurals.plan_days, trainingDays, trainingDays),
        lengthText(estimatedMinutes(sets)),
    )

@Composable
private fun MainPlan(
    plan: PlanSummary,
    label: String,
    onEdit: (planId: String) -> Unit,
    onWeek: () -> Unit,
) = Surface(
    shape = RoundedCornerShape(32.dp),
    color = ZorliftTheme.colors.acc,
    contentColor = ZorliftTheme.colors.on,
    modifier = Modifier.fillMaxWidth(),
) {
    Column(Modifier.padding(horizontal = Spacing.xxl, vertical = Spacing.screenEdge)) {
        Text(label)
        Text(plan.name, style = ZorliftType.title)
        Text(plan.size(), modifier = Modifier.padding(top = 4.dp))
        FlowRow(
            modifier = Modifier.padding(top = Spacing.l),
            horizontalArrangement = Arrangement.spacedBy(Spacing.s),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            OnLimeButton(stringResource(R.string.planner_edit), { onEdit(plan.id) }, Modifier.widthIn(min = 112.dp))
            OnLimeQuietButton(stringResource(R.string.plans_see_week), onWeek, Modifier.widthIn(min = 146.dp))
        }
    }
}

@Composable
private fun NextPlan(
    plan: PlanSummary,
    label: String,
    onEdit: (planId: String) -> Unit,
) = ZorliftCard(Modifier.fillMaxWidth()) {
    Text(label, color = ZorliftTheme.colors.mut)
    Text(plan.name, style = ZorliftType.card)
    Text(plan.size(), color = ZorliftTheme.colors.mut, modifier = Modifier.padding(top = 2.dp, bottom = Spacing.m))
    QuietButton(stringResource(R.string.planner_edit), { onEdit(plan.id) }, Modifier.fillMaxWidth())
}

@Composable
private fun BuildMyOwn(onBuild: () -> Unit) =
    Surface(
        onClick = onBuild,
        shape = RoundedCornerShape(Radius.cardLarge),
        color = ZorliftTheme.colors.food,
        contentColor = ZorliftTheme.colors.ink,
        modifier = Modifier.fillMaxWidth().asButton(),
    ) {
        Column(Modifier.padding(Spacing.xl), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(painterResource(R.drawable.ic_plus), contentDescription = null, modifier = Modifier.size(30.dp))
            Text(
                text = stringResource(R.string.plans_build),
                style = ZorliftType.sub,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = Spacing.s),
            )
            Text(stringResource(R.string.plans_build_text))
        }
    }

@Composable
private fun ReadyPlans(
    plans: List<ReadyPlanSummary>,
    onPlan: (id: String) -> Unit,
) = Surface(
    shape = RoundedCornerShape(Radius.cardLarge),
    color = ZorliftTheme.colors.card,
    modifier = Modifier.fillMaxWidth(),
) {
    Column(Modifier.padding(vertical = 6.dp)) {
        plans.forEachIndexed { index, plan ->
            if (index > 0) {
                HorizontalDivider(Modifier.padding(horizontal = Spacing.xl), color = ZorliftTheme.colors.line)
            }
            ReadyPlanRow(plan, onClick = { onPlan(plan.id) })
        }
    }
}

@Composable
private fun ReadyPlanRow(
    plan: ReadyPlanSummary,
    onClick: () -> Unit,
) {
    val days = plan.days.names()
    val row =
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 60.dp)
            .padding(horizontal = Spacing.xl, vertical = Spacing.xs)
    val words: @Composable (Modifier) -> Unit = {
        Column(it) {
            Text(plan.name, style = ZorliftType.sub, fontWeight = FontWeight.SemiBold)
            Text(plan.text(), color = ZorliftTheme.colors.mut, modifier = Modifier.padding(top = 2.dp))
        }
    }
    val week: @Composable () -> Unit = {
        Row(
            modifier = Modifier.semantics { contentDescription = days },
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            DayOfWeek.entries.forEach {
                val color = if (it in plan.days) ZorliftTheme.colors.hi else ZorliftTheme.colors.surf
                Box(Modifier.size(14.dp).background(color, CircleShape))
            }
        }
    }
    if (LocalDensity.current.fontScale > 1.3f) {
        Column(row, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            words(Modifier)
            week()
        }
    } else {
        Row(row, Arrangement.spacedBy(Spacing.m), Alignment.CenterVertically) {
            words(Modifier.weight(1f))
            week()
        }
    }
}

/** For example "3 days, good for beginners" or "4 days, needs barbell and bench". */
@Composable
private fun ReadyPlanSummary.text(): String {
    val length = pluralStringResource(R.plurals.plan_days, days.size, days.size)
    return when {
        missing.isNotEmpty() -> stringResource(R.string.plans_ready_needs, length, missing.names())
        remark != null -> stringResource(R.string.plans_ready_text, length, remark)
        else -> length
    }
}
