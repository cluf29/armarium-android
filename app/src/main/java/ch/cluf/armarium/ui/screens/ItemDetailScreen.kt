package ch.cluf.armarium.ui.screens

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import ch.cluf.armarium.AppContainer
import ch.cluf.armarium.R
import ch.cluf.armarium.data.model.Item
import ch.cluf.armarium.data.model.ItemDetail
import ch.cluf.armarium.data.model.ItemStatus
import ch.cluf.armarium.ui.AppNav
import ch.cluf.armarium.ui.Dest
import ch.cluf.armarium.ui.components.ConfirmDialog
import ch.cluf.armarium.ui.components.CurrencyChips
import ch.cluf.armarium.ui.components.DangerButton
import ch.cluf.armarium.ui.components.DetailLine
import ch.cluf.armarium.ui.components.EmptyState
import ch.cluf.armarium.ui.components.LoadingState
import ch.cluf.armarium.ui.components.LocalPhoto
import ch.cluf.armarium.ui.components.PhotoViewerDialog
import ch.cluf.armarium.ui.components.Pill
import ch.cluf.armarium.ui.components.SecondaryScaffold
import ch.cluf.armarium.ui.components.SectionTitle
import ch.cluf.armarium.ui.format.Formatters
import ch.cluf.armarium.ui.format.categoryLabel
import ch.cluf.armarium.ui.format.conditionLabel
import ch.cluf.armarium.ui.format.itemStatusLabel
import ch.cluf.armarium.ui.format.seasonsLabel
import ch.cluf.armarium.ui.theme.itemStatusContainerColor
import ch.cluf.armarium.ui.theme.itemStatusContentColor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate

private sealed interface StatusDialog {
    data object ForSale : StatusDialog
    data object Sold : StatusDialog
}

@Composable
fun ItemDetailScreen(container: AppContainer, nav: AppNav, itemId: Long) {
    val repository = container.repository
    val photoStore = container.photoStore
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var detail by remember { mutableStateOf<ItemDetail?>(null) }
    var loaded by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var statusDialog by remember { mutableStateOf<StatusDialog?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var viewerFile by remember { mutableStateOf<File?>(null) }
    var historyOpen by remember { mutableStateOf(false) }

    val genericError = stringResource(R.string.error_generic)
    val shareFailed = stringResource(R.string.share_failed)
    val chooserTitle = stringResource(R.string.share_chooser_title)
    val markedForSaleMsg = stringResource(R.string.item_marked_for_sale)
    val markedSoldMsg = stringResource(R.string.item_marked_sold)
    val markedGiftedMsg = stringResource(R.string.item_marked_gifted)
    val markedLostMsg = stringResource(R.string.item_marked_lost)
    val markedDiscardedMsg = stringResource(R.string.item_marked_discarded)
    val restoredMsg = stringResource(R.string.item_restored)
    val wearMarkedMsg = stringResource(R.string.wear_marked)
    val wearUnmarkedMsg = stringResource(R.string.wear_unmarked)
    val deletedMsg = stringResource(R.string.item_deleted)
    val defaultCurrency = container.prefs.defaultCurrency
    val today = remember { LocalDate.now().toString() }

    LaunchedEffect(itemId, reloadKey) {
        detail = withContext(Dispatchers.IO) { repository.getItemDetail(itemId) }
        loaded = true
    }

    fun runStatusAction(successMessage: String, action: suspend () -> Unit) {
        scope.launch {
            try {
                withContext(Dispatchers.IO) { action() }
                reloadKey++
                nav.showMessage(successMessage)
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                nav.showMessage(t.message ?: genericError)
            }
        }
    }

    val currentDetail = detail
    val shareCaptionText = if (currentDetail != null) shareCaption(currentDetail, defaultCurrency) else ""

    SecondaryScaffold(
        title = currentDetail?.item?.name ?: stringResource(R.string.item_detail_title),
        onBack = { nav.pop() },
    ) { padding ->
        if (!loaded) {
            LoadingState(Modifier.padding(padding))
        } else if (currentDetail == null) {
            Column(Modifier.fillMaxSize().padding(padding)) {
                EmptyState(title = stringResource(R.string.item_not_found))
            }
        } else {
            val item = currentDetail.item
            val wornToday = currentDetail.wears.any { it.wornOn == today } || currentDetail.lastWornOn == today
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (currentDetail.photos.isNotEmpty()) {
                    val photos = currentDetail.photos
                    val files = photos.map { photo ->
                        runCatching { photoStore.resolve(photo.fileName) }.getOrNull()
                    }
                    val pagerState = rememberPagerState(pageCount = { photos.size })
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .clip(RoundedCornerShape(12.dp)),
                    ) {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize(),
                        ) { page ->
                            LocalPhoto(
                                file = files.getOrNull(page),
                                contentDescription = stringResource(R.string.cd_photo),
                                modifier = Modifier.fillMaxSize(),
                                maxDimension = 1200,
                                contentScale = ContentScale.Crop,
                                onClick = { viewerFile = files.getOrNull(page) },
                            )
                        }
                        if (photos.size > 1) {
                            Surface(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(8.dp),
                                shape = RoundedCornerShape(50),
                                color = Color.Black.copy(alpha = 0.6f),
                                contentColor = Color.White,
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.photo_count_format,
                                        pagerState.currentPage + 1,
                                        photos.size,
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                }

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            Pill(
                                text = itemStatusLabel(item.status),
                                containerColor = itemStatusContainerColor(item.status),
                                contentColor = itemStatusContentColor(item.status),
                            )
                        }
                        val subtitle = listOfNotNull(
                            item.brand?.takeIf { it.isNotBlank() },
                            item.size?.takeIf { it.isNotBlank() },
                        ).joinToString(" · ")
                        if (subtitle.isNotEmpty()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        val askingPrice = Formatters.formatPrice(item.askingPrice, item.askingCurrency)
                        if (askingPrice != null) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.detail_asking_price_line, askingPrice),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) {
                                        if (wornToday) {
                                            repository.unmarkWorn(itemId, today)
                                        } else {
                                            repository.markWorn(itemId, today)
                                        }
                                    }
                                    reloadKey++
                                    nav.showMessage(if (wornToday) wearUnmarkedMsg else wearMarkedMsg)
                                } catch (c: CancellationException) {
                                    throw c
                                } catch (t: Throwable) {
                                    nav.showMessage(t.message ?: genericError)
                                }
                            }
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        if (wornToday) {
                            Icon(
                                painter = painterResource(R.drawable.ic_check),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            text = stringResource(R.string.wear_today),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            val coverFile = currentDetail.photos.firstOrNull()?.fileName?.let { name ->
                                runCatching { photoStore.resolve(name) }.getOrNull()
                            }
                            try {
                                shareItem(context, coverFile, shareCaptionText, chooserTitle)
                            } catch (_: Throwable) {
                                nav.showMessage(shareFailed)
                            }
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_share),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_share),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { nav.push(Dest.ItemEdit(itemId = item.id)) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_edit),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_edit), maxLines = 1)
                    }
                    StatusMenuButton(
                        status = item.status,
                        onForSale = { statusDialog = StatusDialog.ForSale },
                        onSold = { statusDialog = StatusDialog.Sold },
                        onGifted = {
                            runStatusAction(markedGiftedMsg) { repository.markGifted(itemId, null) }
                        },
                        onLost = {
                            runStatusAction(markedLostMsg) { repository.markLost(itemId, null) }
                        },
                        onDiscarded = {
                            runStatusAction(markedDiscardedMsg) { repository.markDiscarded(itemId, null) }
                        },
                        onRestore = {
                            runStatusAction(restoredMsg) { repository.restoreOwned(itemId) }
                        },
                        modifier = Modifier.weight(1f),
                    )
                }

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                        SectionTitle(stringResource(R.string.edit_section_info))
                        DetailLine(
                            label = stringResource(R.string.label_category),
                            value = categoryLabel(item.category),
                        )
                        DetailLine(label = stringResource(R.string.label_color), value = item.color)
                        DetailLine(label = stringResource(R.string.label_material), value = item.material)
                        DetailLine(
                            label = stringResource(R.string.label_condition),
                            value = conditionLabel(item.condition),
                        )
                        DetailLine(
                            label = stringResource(R.string.label_seasons),
                            value = seasonsLabel(item.seasons),
                        )
                        if (item.quantity != 1) {
                            DetailLine(
                                label = stringResource(R.string.label_quantity),
                                value = item.quantity.toString(),
                            )
                        }
                        DetailLine(label = stringResource(R.string.label_care), value = item.care)
                        DetailLine(label = stringResource(R.string.label_notes), value = item.notes)
                    }
                }

                val purchasePrice = Formatters.formatPrice(item.purchasePrice, item.purchaseCurrency)
                if (item.purchaseDate != null || purchasePrice != null || !item.purchasePlace.isNullOrBlank()) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                            SectionTitle(stringResource(R.string.detail_section_purchase))
                            DetailLine(
                                label = stringResource(R.string.label_purchase_date),
                                value = item.purchaseDate?.let { Formatters.formatDate(it) },
                            )
                            DetailLine(
                                label = stringResource(R.string.label_purchase_price),
                                value = purchasePrice,
                            )
                            DetailLine(
                                label = stringResource(R.string.label_purchase_place),
                                value = item.purchasePlace,
                            )
                        }
                    }
                }

                val isSold = item.status == ItemStatus.SOLD
                val isExit = item.status == ItemStatus.GIFTED ||
                    item.status == ItemStatus.LOST ||
                    item.status == ItemStatus.DISCARDED
                if (isSold || isExit || item.saleDate != null || item.salePrice != null ||
                    !item.saleChannel.isNullOrBlank()
                ) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                            SectionTitle(
                                stringResource(
                                    if (isSold) R.string.detail_section_sale else R.string.detail_section_exit,
                                ),
                            )
                            DetailLine(
                                label = stringResource(
                                    if (isSold) R.string.label_sale_date else R.string.label_exit_date,
                                ),
                                value = item.saleDate?.let { Formatters.formatDate(it) },
                            )
                            DetailLine(
                                label = stringResource(R.string.label_sale_price),
                                value = Formatters.formatPrice(item.salePrice, item.saleCurrency),
                            )
                            DetailLine(
                                label = stringResource(R.string.label_sale_channel),
                                value = item.saleChannel,
                            )
                        }
                    }
                }

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                        SectionTitle(stringResource(R.string.detail_section_location))
                        val compartment = currentDetail.compartment
                        val locationText = if (compartment != null) {
                            listOfNotNull(
                                currentDetail.wardrobe?.name?.takeIf { it.isNotBlank() },
                                compartment.name,
                            ).joinToString(" · ")
                        } else {
                            stringResource(R.string.detail_unplaced)
                        }
                        Text(locationText, style = MaterialTheme.typography.bodyLarge)
                    }
                }

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                        SectionTitle(stringResource(R.string.detail_section_wear))
                        DetailLine(
                            label = stringResource(R.string.wear_count_label),
                            value = if (currentDetail.wearCount == 1) {
                                stringResource(R.string.wear_count_one, currentDetail.wearCount)
                            } else {
                                stringResource(R.string.wear_count_other, currentDetail.wearCount)
                            },
                        )
                        DetailLine(
                            label = stringResource(R.string.wear_last),
                            value = currentDetail.lastWornOn?.let { Formatters.formatDate(it) }
                                ?: stringResource(R.string.wear_never),
                        )
                        val costPerWear = Formatters.formatPrice(
                            currentDetail.costPerWear,
                            item.purchaseCurrency ?: defaultCurrency,
                        )
                        if (costPerWear != null) {
                            DetailLine(
                                label = stringResource(R.string.wear_cost_per_wear),
                                value = costPerWear,
                            )
                        }
                        if (currentDetail.wears.isNotEmpty()) {
                            TextButton(onClick = { historyOpen = !historyOpen }) {
                                Text(
                                    if (historyOpen) {
                                        stringResource(R.string.wear_history_hide)
                                    } else {
                                        stringResource(
                                            R.string.wear_history_show,
                                            currentDetail.wears.size,
                                        )
                                    },
                                )
                            }
                            if (historyOpen) {
                                currentDetail.wears.forEach { wear ->
                                    Text(
                                        text = Formatters.formatDate(wear.wornOn),
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(vertical = 3.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                DangerButton(
                    text = stringResource(R.string.action_delete_item),
                    onClick = { confirmDelete = true },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    val dialogItem = detail?.item
    val dialog = statusDialog
    if (dialog != null && dialogItem != null) {
        when (dialog) {
            StatusDialog.ForSale -> ForSaleDialog(
                item = dialogItem,
                defaultCurrency = defaultCurrency,
                onDismiss = { statusDialog = null },
                onConfirm = { price, currency ->
                    statusDialog = null
                    runStatusAction(markedForSaleMsg) { repository.setForSale(itemId, price, currency) }
                },
            )
            StatusDialog.Sold -> SoldDialog(
                item = dialogItem,
                defaultCurrency = defaultCurrency,
                onDismiss = { statusDialog = null },
                onConfirm = { salePrice, saleDate, saleChannel, currency ->
                    statusDialog = null
                    runStatusAction(markedSoldMsg) {
                        repository.markSold(
                            itemId = itemId,
                            salePrice = salePrice,
                            saleDate = saleDate,
                            saleChannel = saleChannel,
                            currency = currency,
                        )
                    }
                },
            )
        }
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.delete_item_title),
            message = stringResource(R.string.delete_item_body),
            confirmLabel = stringResource(R.string.action_delete),
            destructive = true,
            onConfirm = {
                confirmDelete = false
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) { repository.deleteItem(itemId) }
                        nav.showMessage(deletedMsg)
                        nav.pop()
                    } catch (c: CancellationException) {
                        throw c
                    } catch (t: Throwable) {
                        nav.showMessage(t.message ?: genericError)
                    }
                }
            },
            onDismiss = { confirmDelete = false },
        )
    }

    val viewer = viewerFile
    if (viewer != null) {
        PhotoViewerDialog(file = viewer, onDismiss = { viewerFile = null })
    }
}

@Composable
private fun StatusMenuButton(
    status: ItemStatus,
    onForSale: () -> Unit,
    onSold: () -> Unit,
    onGifted: () -> Unit,
    onLost: () -> Unit,
    onDiscarded: () -> Unit,
    onRestore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
            Text(
                text = itemStatusLabel(status),
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                painter = painterResource(R.drawable.ic_chevron_down),
                contentDescription = stringResource(R.string.cd_status),
                modifier = Modifier.size(18.dp),
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            val active = status == ItemStatus.OWNED || status == ItemStatus.FOR_SALE
            if (active) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_mark_for_sale)) },
                    onClick = {
                        expanded = false
                        onForSale()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_mark_sold)) },
                    onClick = {
                        expanded = false
                        onSold()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_mark_gifted)) },
                    onClick = {
                        expanded = false
                        onGifted()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_mark_lost)) },
                    onClick = {
                        expanded = false
                        onLost()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_mark_discarded)) },
                    onClick = {
                        expanded = false
                        onDiscarded()
                    },
                )
            }
            if (!active) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_restore_owned)) },
                    onClick = {
                        expanded = false
                        onRestore()
                    },
                )
            } else if (status == ItemStatus.FOR_SALE) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_restore_owned)) },
                    onClick = {
                        expanded = false
                        onRestore()
                    },
                )
            }
        }
    }
}

@Composable
private fun ForSaleDialog(
    item: Item,
    defaultCurrency: String,
    onDismiss: () -> Unit,
    onConfirm: (Double, String) -> Unit,
) {
    var priceText by remember { mutableStateOf(Formatters.formatPriceInput(item.askingPrice)) }
    var currency by remember {
        mutableStateOf(item.askingCurrency?.takeIf { it.isNotBlank() } ?: defaultCurrency)
    }
    var error by remember { mutableStateOf<String?>(null) }
    val priceRequired = stringResource(R.string.error_price_required)
    val priceInvalid = stringResource(R.string.error_price_invalid)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.for_sale_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = priceText,
                    onValueChange = {
                        priceText = it
                        error = null
                    },
                    label = { Text(stringResource(R.string.label_asking_price)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                CurrencyChips(selected = currency, onSelect = { currency = it })
                val message = error
                if (message != null) {
                    Text(
                        text = message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val raw = priceText.trim()
                if (raw.isEmpty()) {
                    error = priceRequired
                    return@TextButton
                }
                val value = Formatters.parseDecimal(raw)
                if (value == null || value < 0.0) {
                    error = priceInvalid
                    return@TextButton
                }
                onConfirm(value, currency)
            }) { Text(stringResource(R.string.action_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
private fun SoldDialog(
    item: Item,
    defaultCurrency: String,
    onDismiss: () -> Unit,
    onConfirm: (salePrice: Double?, saleDate: String?, saleChannel: String?, currency: String) -> Unit,
) {
    var priceText by remember { mutableStateOf(Formatters.formatPriceInput(item.askingPrice)) }
    var currency by remember {
        mutableStateOf(item.askingCurrency?.takeIf { it.isNotBlank() } ?: defaultCurrency)
    }
    var dateText by remember { mutableStateOf(LocalDate.now().toString()) }
    var channelText by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val priceInvalid = stringResource(R.string.error_price_invalid)
    val dateInvalid = stringResource(R.string.error_date_invalid)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.sold_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = priceText,
                    onValueChange = {
                        priceText = it
                        error = null
                    },
                    label = { Text(stringResource(R.string.sold_price_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = dateText,
                    onValueChange = {
                        dateText = it
                        error = null
                    },
                    label = { Text(stringResource(R.string.label_sale_date)) },
                    placeholder = { Text(stringResource(R.string.format_date_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = channelText,
                    onValueChange = { channelText = it },
                    label = { Text(stringResource(R.string.sold_channel_label)) },
                    placeholder = { Text(stringResource(R.string.sold_channel_placeholder)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                CurrencyChips(selected = currency, onSelect = { currency = it })
                val message = error
                if (message != null) {
                    Text(
                        text = message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val rawPrice = priceText.trim()
                var salePrice: Double? = null
                if (rawPrice.isNotEmpty()) {
                    val parsed = Formatters.parseDecimal(rawPrice)
                    if (parsed == null || parsed < 0.0) {
                        error = priceInvalid
                        return@TextButton
                    }
                    salePrice = parsed
                }
                val rawDate = dateText.trim()
                val saleDate: String? = if (rawDate.isEmpty()) {
                    null
                } else {
                    if (Formatters.parseDate(rawDate) == null) {
                        error = dateInvalid
                        return@TextButton
                    }
                    rawDate
                }
                onConfirm(salePrice, saleDate, channelText.trim().ifEmpty { null }, currency)
            }) { Text(stringResource(R.string.action_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
private fun shareCaption(detail: ItemDetail, defaultCurrency: String): String {
    val item = detail.item
    val namePart = if (!item.brand.isNullOrBlank()) {
        stringResource(R.string.share_caption_name_brand, item.name, item.brand)
    } else {
        item.name
    }
    val sizeRaw = item.size?.takeIf { it.isNotBlank() }
    val sizePart = if (sizeRaw != null) {
        stringResource(R.string.share_caption_size, sizeRaw)
    } else {
        null
    }
    val conditionPart = conditionLabel(item.condition)
    val askingPrice = item.askingPrice
    val pricePart = if (askingPrice != null) {
        Formatters.formatSharePrice(askingPrice, item.askingCurrency ?: defaultCurrency)
    } else {
        null
    }
    return listOfNotNull(namePart, sizePart, conditionPart, pricePart).joinToString(" — ")
}

private fun shareItem(context: Context, photoFile: File?, caption: String, chooserTitle: String) {
    val uri = if (photoFile != null && photoFile.isFile) {
        runCatching {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
        }.getOrNull()
    } else {
        null
    }
    val send = Intent(Intent.ACTION_SEND).apply {
        type = if (uri != null) "image/jpeg" else "text/plain"
        putExtra(Intent.EXTRA_TEXT, caption)
        if (uri != null) {
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newUri(context.contentResolver, "photo", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
    val whatsappInstalled = runCatching {
        context.packageManager.getPackageInfo("com.whatsapp", 0)
    }.isSuccess
    if (whatsappInstalled) {
        try {
            context.startActivity(Intent(send).setPackage("com.whatsapp"))
            return
        } catch (_: Throwable) {
            // Fall back to the generic chooser.
        }
    }
    val chooser = Intent.createChooser(send, chooserTitle).apply {
        if (uri != null) addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(chooser)
}
