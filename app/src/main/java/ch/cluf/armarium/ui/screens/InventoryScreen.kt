package ch.cluf.armarium.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ch.cluf.armarium.AppContainer
import ch.cluf.armarium.R
import ch.cluf.armarium.core.Category
import ch.cluf.armarium.core.ItemFilter
import ch.cluf.armarium.core.ItemSort
import ch.cluf.armarium.core.Seasons
import ch.cluf.armarium.data.model.ItemStatus
import ch.cluf.armarium.data.model.ItemSummary
import ch.cluf.armarium.data.model.Wardrobe
import ch.cluf.armarium.ui.AppNav
import ch.cluf.armarium.ui.Dest
import ch.cluf.armarium.ui.components.EmptyState
import ch.cluf.armarium.ui.components.ItemCard
import ch.cluf.armarium.ui.components.LoadingState
import ch.cluf.armarium.ui.components.SelectOption
import ch.cluf.armarium.ui.format.categoryLabel
import ch.cluf.armarium.ui.format.itemSortLabel
import ch.cluf.armarium.ui.format.itemStatusLabel
import ch.cluf.armarium.ui.format.seasonLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun InventoryScreen(
    container: AppContainer,
    nav: AppNav,
    initialUnplacedOnly: Boolean = false,
    onUnplacedRequestConsumed: () -> Unit = {},
) {
    val repository = container.repository

    var query by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<ItemStatus?>(null) }
    var categoryFilter by remember { mutableStateOf<Category?>(null) }
    var wardrobeFilter by remember { mutableStateOf<Long?>(null) }
    var seasonBit by remember { mutableStateOf<Int?>(null) }
    var unplacedOnly by remember { mutableStateOf(initialUnplacedOnly) }
    var sort by remember { mutableStateOf(ItemSort.RECENT) }

    var items by remember { mutableStateOf<List<ItemSummary>>(emptyList()) }
    var wardrobes by remember { mutableStateOf<List<Wardrobe>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (initialUnplacedOnly) onUnplacedRequestConsumed()
        wardrobes = withContext(Dispatchers.IO) { repository.listWardrobes() }
    }

    LaunchedEffect(query, statusFilter, categoryFilter, wardrobeFilter, seasonBit, unplacedOnly, sort) {
        val result = withContext(Dispatchers.IO) {
            repository.listItems(
                ItemFilter(
                    status = statusFilter,
                    category = categoryFilter,
                    wardrobeId = wardrobeFilter,
                    unplacedOnly = unplacedOnly,
                    seasonBit = seasonBit,
                    query = query.takeIf { it.isNotBlank() },
                ),
                sort,
            )
        }
        items = result
        loaded = true
    }

    fun resetFilters() {
        query = ""
        statusFilter = null
        categoryFilter = null
        wardrobeFilter = null
        seasonBit = null
        unplacedOnly = false
    }

    val hasActiveFilters = query.isNotBlank() || statusFilter != null || categoryFilter != null ||
        wardrobeFilter != null || seasonBit != null || unplacedOnly

    val statusOptions = listOf(SelectOption<ItemStatus?>(null, stringResource(R.string.filter_all_masc))) +
        ItemStatus.entries.map { status -> SelectOption<ItemStatus?>(status, itemStatusLabel(status)) }
    val categoryOptions = listOf(SelectOption<Category?>(null, stringResource(R.string.filter_all_fem))) +
        Category.entries.map { category -> SelectOption<Category?>(category, categoryLabel(category)) }
    val wardrobeOptions = listOf(SelectOption<Long?>(null, stringResource(R.string.filter_all_fem))) +
        wardrobes.map { wardrobe -> SelectOption<Long?>(wardrobe.id, wardrobe.name) }
    val seasonOptions = listOf(SelectOption<Int?>(null, stringResource(R.string.filter_all_fem))) +
        Seasons.BITS.map { bit -> SelectOption<Int?>(bit, seasonLabel(bit)) }

    val selectedStatusLabel = statusFilter?.let { itemStatusLabel(it) }
        ?: stringResource(R.string.filter_all_masc)
    val selectedCategoryLabel = categoryFilter?.let { categoryLabel(it) }
        ?: stringResource(R.string.filter_all_fem)
    val selectedWardrobeLabel = wardrobeFilter?.let { id ->
        wardrobes.firstOrNull { it.id == id }?.name
    } ?: stringResource(R.string.filter_all_fem)
    val selectedSeasonLabel = seasonBit?.let { seasonLabel(it) }
        ?: stringResource(R.string.filter_all_fem)

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(
                        text = stringResource(R.string.inventory_title),
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (items.size == 1) {
                            stringResource(R.string.inventory_count_one, items.size)
                        } else {
                            stringResource(R.string.inventory_count_other, items.size)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.inventory_search_hint)) },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_search),
                            contentDescription = null,
                        )
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_close),
                                    contentDescription = stringResource(R.string.action_clear),
                                )
                            }
                        }
                    },
                    singleLine = true,
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterMenu(
                        label = stringResource(
                            R.string.filter_label_value,
                            stringResource(R.string.label_status),
                            selectedStatusLabel,
                        ),
                        options = statusOptions,
                        onSelect = { statusFilter = it },
                    )
                    FilterMenu(
                        label = stringResource(
                            R.string.filter_label_value,
                            stringResource(R.string.label_category),
                            selectedCategoryLabel,
                        ),
                        options = categoryOptions,
                        onSelect = { categoryFilter = it },
                    )
                    FilterMenu(
                        label = stringResource(
                            R.string.filter_label_value,
                            stringResource(R.string.label_wardrobe),
                            selectedWardrobeLabel,
                        ),
                        options = wardrobeOptions,
                        onSelect = { wardrobeFilter = it },
                    )
                    FilterMenu(
                        label = stringResource(
                            R.string.filter_label_value,
                            stringResource(R.string.label_season_singular),
                            selectedSeasonLabel,
                        ),
                        options = seasonOptions,
                        onSelect = { seasonBit = it },
                    )
                    FilterChip(
                        selected = statusFilter == ItemStatus.FOR_SALE,
                        onClick = {
                            statusFilter = if (statusFilter == ItemStatus.FOR_SALE) null else ItemStatus.FOR_SALE
                        },
                        label = { Text(stringResource(R.string.status_for_sale)) },
                    )
                    FilterChip(
                        selected = unplacedOnly,
                        onClick = { unplacedOnly = !unplacedOnly },
                        label = { Text(stringResource(R.string.detail_unplaced)) },
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SortMenu(sort = sort, onSort = { sort = it })
                    if (hasActiveFilters) {
                        TextButton(onClick = { resetFilters() }) {
                            Text(stringResource(R.string.action_reset_filters))
                        }
                    }
                }
            }

            when {
                !loaded -> item {
                    LoadingState(modifier = Modifier.fillMaxWidth().padding(32.dp))
                }
                items.isEmpty() && !hasActiveFilters -> item {
                    EmptyState(
                        title = stringResource(R.string.inventory_empty_title),
                        subtitle = stringResource(R.string.inventory_empty_body),
                        actionLabel = stringResource(R.string.action_add),
                        onAction = { nav.push(Dest.ItemEdit()) },
                    )
                }
                items.isEmpty() -> item {
                    EmptyState(
                        title = stringResource(R.string.inventory_no_results_title),
                        subtitle = stringResource(R.string.inventory_no_results_body),
                        actionLabel = stringResource(R.string.action_reset_filters),
                        onAction = { resetFilters() },
                    )
                }
                else -> items(items, key = { it.item.id }) { summary ->
                    ItemCard(
                        summary = summary,
                        photoStore = container.photoStore,
                        onClick = { nav.push(Dest.ItemDetail(summary.item.id)) },
                    )
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { nav.push(Dest.ItemEdit()) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_add),
                contentDescription = null,
            )
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.action_add))
        }
    }
}

@Composable
private fun <T> FilterMenu(
    label: String,
    options: List<SelectOption<T>>,
    onSelect: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.heightIn(min = 48.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Text(label, maxLines = 1)
            Spacer(Modifier.width(2.dp))
            Icon(
                painter = painterResource(R.drawable.ic_chevron_down),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    onClick = {
                        expanded = false
                        onSelect(option.value)
                    },
                )
            }
        }
    }
}

@Composable
private fun SortMenu(
    sort: ItemSort,
    onSort: (ItemSort) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(
                stringResource(R.string.inventory_sort, itemSortLabel(sort)),
                maxLines = 1,
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                painter = painterResource(R.drawable.ic_chevron_down),
                contentDescription = stringResource(R.string.cd_sort),
                modifier = Modifier.size(18.dp),
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            ItemSort.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(itemSortLabel(option)) },
                    onClick = {
                        expanded = false
                        onSort(option)
                    },
                )
            }
        }
    }
}
