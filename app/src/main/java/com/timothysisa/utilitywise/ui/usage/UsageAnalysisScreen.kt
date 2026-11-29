package com.timothysisa.utilitywise.ui.usage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.timothysisa.utilitywise.R
import com.timothysisa.utilitywise.ui.dashboard.UtilityIconCircle
import com.timothysisa.utilitywise.ui.dashboard.currentReportingMonth
import com.timothysisa.utilitywise.ui.navigation.FloatingNavigationBar
import com.timothysisa.utilitywise.ui.navigation.MainNavigationDestination
import com.timothysisa.utilitywise.ui.theme.Dimens
import com.timothysisa.utilitywise.ui.theme.InkMute
import com.timothysisa.utilitywise.ui.theme.UtilityWiseTheme
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

private val BillBarHeight = Dimens.SpacingSmall

/** The usage analysis screen: monthly cost trend, then the selected month broken down by bill. */
@Composable
fun UsageAnalysisScreen(
    state: UsageAnalysisState,
    onHomeClick: () -> Unit,
    onAddReadingClick: () -> Unit,
    onBillsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val locale = LocalConfiguration.current.locales[0]

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(innerPadding)
                    .padding(
                        start = Dimens.ScreenPadding,
                        top = Dimens.SpacingSmall,
                        end = Dimens.ScreenPadding,
                        bottom = Dimens.FloatingNavigationClearance
                    ),
                verticalArrangement = Arrangement.spacedBy(Dimens.SpacingLarge)
            ) {
                Text(
                    text = stringResource(R.string.usage_title),
                    modifier = Modifier.padding(top = Dimens.SpacingSmall),
                    style = MaterialTheme.typography.headlineLarge
                )
                TrendSummaryCard(state = state, locale = locale)
                MonthlyCostCard(state = state)
                BillBreakdownSection(state = state, locale = locale)
                state.largestChange?.let { InsightText(change = it, state = state, locale = locale) }
            }
            FloatingNavigationBar(
                selectedDestination = MainNavigationDestination.USAGE,
                onHomeClick = onHomeClick,
                onAddReadingClick = onAddReadingClick,
                onUsageClick = {},
                onBillsClick = onBillsClick,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = innerPadding.calculateBottomPadding() + Dimens.SpacingLarge)
            )
        }
    }
}

@Composable
private fun TrendSummaryCard(state: UsageAnalysisState, locale: Locale) {
    val firstMonth = state.monthlyCosts.firstOrNull()?.month ?: state.selectedMonth
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.CornerRadiusHero),
        color = MaterialTheme.colorScheme.inverseSurface,
        contentColor = MaterialTheme.colorScheme.inverseOnSurface
    ) {
        Column(modifier = Modifier.padding(Dimens.HeroPadding)) {
            Text(
                text = stringResource(
                    R.string.usage_range,
                    monthName(firstMonth, locale),
                    monthName(state.selectedMonth, locale)
                ),
                style = MaterialTheme.typography.labelSmall,
                color = InkMute
            )
            Text(
                text = stringResource(R.string.money_total, state.periodTotal),
                modifier = Modifier.padding(top = Dimens.SpacingTiny, bottom = Dimens.SpacingSmall),
                style = MaterialTheme.typography.headlineLarge
            )
            Text(
                text = stringResource(
                    R.string.usage_average,
                    stringResource(R.string.money_total, state.averageMonthlyCost)
                ),
                style = MaterialTheme.typography.bodySmall,
                color = InkMute
            )
        }
    }
}

@Composable
private fun MonthlyCostCard(state: UsageAnalysisState) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.CornerRadiusLarge),
        color = MaterialTheme.colorScheme.surface
    ) {
        MonthlyCostBarChart(
            monthlyCosts = state.monthlyCosts,
            selectedMonth = state.selectedMonth,
            modifier = Modifier.padding(
                horizontal = Dimens.CardPaddingHorizontal,
                vertical = Dimens.CardPaddingVertical
            )
        )
    }
}

@Composable
private fun BillBreakdownSection(state: UsageAnalysisState, locale: Locale) {
    val highestCost = state.utilityBreakdown.maxOfOrNull { it.cost }?.coerceAtLeast(1.0) ?: 1.0
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSmall)) {
        Text(
            text = stringResource(R.string.usage_by_bill, monthName(state.selectedMonth, locale)),
            style = MaterialTheme.typography.titleMedium
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(Dimens.CornerRadiusLarge),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier.padding(
                    horizontal = Dimens.CardPaddingHorizontal,
                    vertical = Dimens.CardPaddingVertical
                ),
                verticalArrangement = Arrangement.spacedBy(Dimens.SpacingLarge)
            ) {
                state.utilityBreakdown.forEach { item ->
                    BillBreakdownRow(item = item, share = (item.cost / highestCost).toFloat())
                }
            }
        }
    }
}

@Composable
private fun BillBreakdownRow(item: UtilityCostBreakdown, share: Float) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        UtilityIconCircle(type = item.type)
        Spacer(modifier = Modifier.width(Dimens.SpacingMedium))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(item.type.displayNameRes),
                style = MaterialTheme.typography.titleSmall
            )
            Box(
                modifier = Modifier
                    .padding(top = Dimens.SpacingSmall)
                    .fillMaxWidth()
                    .height(BillBarHeight)
                    .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(share.coerceIn(0f, 1f))
                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                )
            }
        }
        Spacer(modifier = Modifier.width(Dimens.SpacingLarge))
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = stringResource(R.string.money_total, item.cost),
                style = MaterialTheme.typography.titleSmall
            )
            ChangeLabel(change = item.changeFromPreviousMonth)
        }
    }
}

@Composable
private fun ChangeLabel(change: Double) {
    // Decide the sign on the rounded value so a change of -0.40 reads as "same", not "-€0".
    val rounded = change.roundToLong()
    val text = when {
        rounded > 0 -> stringResource(R.string.usage_change_up, rounded)
        rounded < 0 -> stringResource(R.string.usage_change_down, abs(rounded))
        else -> stringResource(R.string.usage_change_same)
    }
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = if (rounded == 0L) {
            MaterialTheme.colorScheme.onSurfaceVariant
        } else {
            MaterialTheme.colorScheme.onSurface
        }
    )
}

@Composable
private fun InsightText(change: UtilityCostBreakdown, state: UsageAnalysisState, locale: Locale) {
    val previousMonth = monthName(state.selectedMonth.minusMonths(1), locale)
    val amount = abs(change.changeFromPreviousMonth).roundToLong()
    val utility = stringResource(change.type.displayNameRes)
    Text(
        text = if (change.changeFromPreviousMonth > 0) {
            stringResource(R.string.usage_insight_up, utility, amount, previousMonth)
        } else {
            stringResource(R.string.usage_insight_down, utility, amount, previousMonth)
        },
        modifier = Modifier.padding(horizontal = Dimens.SpacingTiny),
        style = MaterialTheme.typography.bodyMedium
    )
}

private fun monthName(month: YearMonth, locale: Locale): String =
    month.month.getDisplayName(TextStyle.FULL_STANDALONE, locale)

@Preview
@Composable
private fun UsageAnalysisScreenPreview() {
    UtilityWiseTheme {
        UsageAnalysisScreen(
            state = usageAnalysisStateFor(currentReportingMonth()),
            onHomeClick = {},
            onAddReadingClick = {},
            onBillsClick = {}
        )
    }
}
