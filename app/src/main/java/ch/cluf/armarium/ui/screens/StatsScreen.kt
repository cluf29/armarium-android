package ch.cluf.armarium.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ch.cluf.armarium.AppContainer
import ch.cluf.armarium.R
import ch.cluf.armarium.core.DashboardStats
import ch.cluf.armarium.ui.AppNav
import ch.cluf.armarium.ui.Dest
import ch.cluf.armarium.ui.components.LoadingState
import ch.cluf.armarium.ui.components.SectionTitle
import ch.cluf.armarium.ui.components.StatTile
import ch.cluf.armarium.ui.format.Formatters
import ch.cluf.armarium.ui.format.categoryLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun StatsScreen(container: AppContainer, nav: AppNav) {
    val repository = container.repository
    var stats by remember { mutableStateOf<DashboardStats?>(null) }
    var loaded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        stats = withContext(Dispatchers.IO) { repository.dashboardStats() }
        loaded = true
    }

    val current = stats
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.stats_title),
            style = MaterialTheme.typography.headlineSmall,
        )
        if (!loaded || current == null) {
            LoadingState(modifier = Modifier.fillMaxWidth().padding(32.dp))
        } else {
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    StatTile(
                        value = current.ownedQuantity.toString(),
                        label = stringResource(R.string.stats_kpi_owned),
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        value = current.forSaleCount.toString(),
                        label = stringResource(R.string.stats_kpi_for_sale),
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        value = current.soldCount.toString(),
                        label = stringResource(R.string.stats_kpi_sold),
                        modifier = Modifier.weight(1f),
                    )
                    StatTile(
                        value = current.totalWearCount.toString(),
                        label = stringResource(R.string.stats_kpi_wears),
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SectionTitle(stringResource(R.string.stats_value_by_currency))
                    if (current.totalsByCurrency.isEmpty()) {
                        Text(
                            text = stringResource(R.string.stats_no_values),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        current.totalsByCurrency.forEach { totals ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = totals.currency,
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                ValueRow(
                                    label = stringResource(R.string.stats_currency_purchase),
                                    value = Formatters.formatPrice(
                                        totals.purchaseTotal,
                                        totals.currency,
                                    ) ?: Formatters.NO_VALUE,
                                )
                                ValueRow(
                                    label = stringResource(R.string.stats_currency_asking),
                                    value = Formatters.formatPrice(
                                        totals.askingTotal,
                                        totals.currency,
                                    ) ?: Formatters.NO_VALUE,
                                )
                                ValueRow(
                                    label = stringResource(R.string.stats_currency_sold),
                                    value = Formatters.formatPrice(
                                        totals.soldTotal,
                                        totals.currency,
                                    ) ?: Formatters.NO_VALUE,
                                )
                            }
                        }
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    SectionTitle(stringResource(R.string.stats_by_category))
                    if (current.byCategory.isEmpty()) {
                        Text(
                            text = stringResource(R.string.stats_no_categories),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        val maxCount = current.byCategory.maxOf { it.count }
                        current.byCategory.forEach { entry ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = categoryLabel(entry.category),
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = entry.count.toString(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                ) {
                                    if (maxCount > 0 && entry.count > 0) {
                                        val fraction = (entry.count.toFloat() / maxCount.toFloat())
                                            .coerceIn(0.02f, 1f)
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(fraction)
                                                .fillMaxHeight()
                                                .background(MaterialTheme.colorScheme.primary),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    SectionTitle(stringResource(R.string.stats_most_worn))
                    if (current.mostWorn.isEmpty()) {
                        Text(
                            text = stringResource(R.string.stats_no_most_worn),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        current.mostWorn.forEach { summary ->
                            val count = summary.wearCount
                            val subtitle = if (count == 1) {
                                stringResource(R.string.wear_count_one, count)
                            } else {
                                stringResource(R.string.wear_count_other, count)
                            }
                            StatsItemRow(
                                title = summary.item.name,
                                subtitle = subtitle,
                                onClick = { nav.push(Dest.ItemDetail(summary.item.id)) },
                            )
                        }
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    SectionTitle(stringResource(R.string.stats_not_worn_year))
                    if (current.notWornForYear.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.stats_not_worn_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (current.notWornForYear.isEmpty()) {
                        Text(
                            text = stringResource(R.string.stats_no_not_worn),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        current.notWornForYear.forEach { summary ->
                            val lastWorn = summary.lastWornOn
                            val subtitle = if (lastWorn != null) {
                                stringResource(
                                    R.string.stats_last_worn,
                                    Formatters.formatDate(lastWorn),
                                )
                            } else {
                                stringResource(R.string.wear_never)
                            }
                            StatsItemRow(
                                title = summary.item.name,
                                subtitle = subtitle,
                                onClick = { nav.push(Dest.ItemDetail(summary.item.id)) },
                            )
                        }
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    SectionTitle(stringResource(R.string.stats_sales))
                    if (current.sales.isEmpty()) {
                        Text(
                            text = stringResource(R.string.stats_no_sales),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        current.sales.forEach { sale ->
                            val datePart = sale.saleDate?.let { Formatters.formatDate(it) }
                            val pricePart = Formatters.formatPrice(sale.salePrice, sale.saleCurrency)
                            val channelPart = sale.saleChannel?.takeIf { it.isNotBlank() }
                            val subtitle = listOfNotNull(datePart, pricePart, channelPart)
                                .joinToString(" · ")
                                .ifEmpty { null }
                            StatsItemRow(
                                title = sale.item.name,
                                subtitle = subtitle,
                                onClick = { nav.push(Dest.ItemDetail(sale.item.id)) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ValueRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
private fun StatsItemRow(
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
