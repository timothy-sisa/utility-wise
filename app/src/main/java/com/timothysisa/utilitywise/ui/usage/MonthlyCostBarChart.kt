package com.timothysisa.utilitywise.ui.usage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.timothysisa.utilitywise.R
import com.timothysisa.utilitywise.ui.theme.Dimens
import java.time.YearMonth
import java.time.format.TextStyle

private val ChartBarAreaHeight = Dimens.MeterDigitHeight * 2
private val ChartBarWidthFraction = 0.62f
private val ChartMinimumBarHeight = Dimens.SpacingSmall

/**
 * Bars for the cost of each month, oldest to newest. The bar for [selectedMonth] is
 * highlighted and labelled with its month and cost.
 */
@Composable
fun MonthlyCostBarChart(
    monthlyCosts: List<MonthlyCost>,
    selectedMonth: YearMonth,
    modifier: Modifier = Modifier
) {
    if (monthlyCosts.isEmpty()) {
        Text(
            text = stringResource(R.string.usage_chart_empty),
            modifier = modifier.fillMaxWidth(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }

    val locale = LocalConfiguration.current.locales[0]
    val maximumCost = monthlyCosts.maxOf { it.totalCost }.coerceAtLeast(1.0)
    val selected = monthlyCosts.firstOrNull { it.month == selectedMonth }
    val chartDescription = stringResource(R.string.usage_chart_description)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = chartDescription },
        verticalArrangement = Arrangement.spacedBy(Dimens.SpacingMedium)
    ) {
        if (selected != null) {
            Surface(
                modifier = Modifier.align(Alignment.End),
                shape = RoundedCornerShape(Dimens.CornerRadiusExtraSmall),
                color = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface
            ) {
                Text(
                    text = stringResource(
                        R.string.usage_tooltip,
                        selected.month.month.getDisplayName(TextStyle.FULL_STANDALONE, locale),
                        stringResource(R.string.money_total, selected.totalCost)
                    ),
                    modifier = Modifier.padding(
                        horizontal = Dimens.SpacingMedium,
                        vertical = Dimens.SpacingSmall
                    ),
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingSmall),
            verticalAlignment = Alignment.Bottom
        ) {
            monthlyCosts.forEach { monthlyCost ->
                val isSelected = monthlyCost.month == selectedMonth
                val fraction = (monthlyCost.totalCost / maximumCost).toFloat().coerceIn(0f, 1f)

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(ChartBarAreaHeight),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(ChartBarWidthFraction)
                                .height((ChartBarAreaHeight * fraction).coerceAtLeast(ChartMinimumBarHeight))
                                .background(
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    shape = RoundedCornerShape(Dimens.CornerRadiusExtraSmall)
                                )
                        )
                    }
                    Text(
                        text = monthlyCost.month.month.getDisplayName(TextStyle.SHORT_STANDALONE, locale),
                        modifier = Modifier.padding(top = Dimens.SpacingSmall),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1
                    )
                }
            }
        }
    }
}
