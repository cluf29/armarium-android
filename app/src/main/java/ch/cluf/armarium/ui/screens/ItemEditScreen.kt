package ch.cluf.armarium.ui.screens

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import ch.cluf.armarium.AppContainer
import ch.cluf.armarium.R
import ch.cluf.armarium.core.Category
import ch.cluf.armarium.core.CategoryFamily
import ch.cluf.armarium.core.Seasons
import ch.cluf.armarium.data.model.Compartment
import ch.cluf.armarium.data.model.ItemCondition
import ch.cluf.armarium.data.model.ItemInput
import ch.cluf.armarium.data.model.ItemPhoto
import ch.cluf.armarium.data.model.ItemStatus
import ch.cluf.armarium.data.model.Wardrobe
import ch.cluf.armarium.ui.AppNav
import ch.cluf.armarium.ui.components.BytesPhoto
import ch.cluf.armarium.ui.components.CurrencyChips
import ch.cluf.armarium.ui.components.EmptyState
import ch.cluf.armarium.ui.components.FormField
import ch.cluf.armarium.ui.components.LocalPhoto
import ch.cluf.armarium.ui.components.LoadingState
import ch.cluf.armarium.ui.components.NumberStepper
import ch.cluf.armarium.ui.components.OutlinedAccentButton
import ch.cluf.armarium.ui.components.PhotoViewerDialog
import ch.cluf.armarium.ui.components.SecondaryScaffold
import ch.cluf.armarium.ui.components.SectionTitle
import ch.cluf.armarium.ui.components.SelectField
import ch.cluf.armarium.ui.components.SelectOption
import ch.cluf.armarium.ui.components.rememberImageAcquirer
import ch.cluf.armarium.ui.format.Formatters
import ch.cluf.armarium.ui.format.categoryFamilyLabel
import ch.cluf.armarium.ui.format.categoryLabel
import ch.cluf.armarium.ui.format.conditionLabel
import ch.cluf.armarium.ui.format.seasonLabel
import ch.cluf.armarium.ui.format.sizeSuggestions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val MAX_PHOTOS = 10

@Composable
fun ItemEditScreen(
    container: AppContainer,
    nav: AppNav,
    itemId: Long?,
    presetCompartmentId: Long? = null,
) {
    val repository = container.repository
    val photoStore = container.photoStore
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isNew = itemId == null
    val defaultCurrency = remember { container.prefs.defaultCurrency }

    var loading by remember { mutableStateOf(true) }
    var notFound by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(Category.T_SHIRT) }
    var family by remember { mutableStateOf(Category.T_SHIRT.family) }
    var brand by remember { mutableStateOf("") }
    var size by remember { mutableStateOf("") }
    var color by remember { mutableStateOf("") }
    var material by remember { mutableStateOf("") }
    var condition by remember { mutableStateOf(ItemCondition.GOOD) }
    var seasons by remember { mutableStateOf(Seasons.ALL) }
    var care by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var quantity by remember { mutableStateOf(1) }
    var status by remember { mutableStateOf(ItemStatus.OWNED) }
    var purchaseDate by remember { mutableStateOf("") }
    var purchasePriceText by remember { mutableStateOf("") }
    var purchaseCurrency by remember { mutableStateOf(defaultCurrency) }
    var purchasePlace by remember { mutableStateOf("") }
    var askingPriceText by remember { mutableStateOf("") }
    var askingCurrency by remember { mutableStateOf(defaultCurrency) }
    var saleDate by remember { mutableStateOf<String?>(null) }
    var salePrice by remember { mutableStateOf<Double?>(null) }
    var saleCurrency by remember { mutableStateOf<String?>(null) }
    var saleChannel by remember { mutableStateOf<String?>(null) }

    var wardrobes by remember { mutableStateOf<List<Wardrobe>>(emptyList()) }
    var compartmentsByWardrobe by remember { mutableStateOf<Map<Long, List<Compartment>>>(emptyMap()) }
    var wardrobeId by remember { mutableStateOf<Long?>(null) }
    var compartmentId by remember { mutableStateOf<Long?>(null) }

    var photos by remember { mutableStateOf<List<ItemPhoto>>(emptyList()) }
    var pendingPhotos by remember { mutableStateOf<List<ByteArray>>(emptyList()) }
    var viewerFile by remember { mutableStateOf<File?>(null) }

    val genericError = stringResource(R.string.error_generic)
    val nameRequiredMsg = stringResource(R.string.error_name_required)
    val priceInvalidMsg = stringResource(R.string.error_price_invalid)
    val dateInvalidMsg = stringResource(R.string.error_date_invalid)
    val maxPhotosMsg = stringResource(R.string.error_max_photos)
    val photoReadMsg = stringResource(R.string.error_photo_read)
    val savedMsg = stringResource(R.string.item_saved)

    LaunchedEffect(itemId) {
        val loadedData = withContext(Dispatchers.IO) {
            val wardrobeList = repository.listWardrobes()
            val compartments = wardrobeList.associate { wardrobe ->
                wardrobe.id to repository.listCompartments(wardrobe.id)
            }
            val detail = if (itemId != null) repository.getItemDetail(itemId) else null
            Triple(wardrobeList, compartments, detail)
        }
        wardrobes = loadedData.first
        compartmentsByWardrobe = loadedData.second
        if (itemId != null) {
            val detail = loadedData.third
            if (detail == null) {
                notFound = true
            } else {
                val item = detail.item
                name = item.name
                category = item.category
                family = item.category.family
                brand = item.brand.orEmpty()
                size = item.size.orEmpty()
                color = item.color.orEmpty()
                material = item.material.orEmpty()
                condition = item.condition
                seasons = item.seasons
                care = item.care.orEmpty()
                notes = item.notes.orEmpty()
                quantity = item.quantity
                status = item.status
                purchaseDate = item.purchaseDate.orEmpty()
                purchasePriceText = Formatters.formatPriceInput(item.purchasePrice)
                purchaseCurrency = item.purchaseCurrency?.takeIf { it.isNotBlank() } ?: defaultCurrency
                purchasePlace = item.purchasePlace.orEmpty()
                askingPriceText = Formatters.formatPriceInput(item.askingPrice)
                askingCurrency = item.askingCurrency?.takeIf { it.isNotBlank() } ?: defaultCurrency
                saleDate = item.saleDate
                salePrice = item.salePrice
                saleCurrency = item.saleCurrency
                saleChannel = item.saleChannel
                wardrobeId = detail.wardrobe?.id
                compartmentId = item.compartmentId
                photos = detail.photos
            }
        } else if (presetCompartmentId != null) {
            compartmentId = presetCompartmentId
            wardrobeId = loadedData.second.entries
                .firstOrNull { (_, list) -> list.any { it.id == presetCompartmentId } }
                ?.key
        }
        loading = false
    }

    suspend fun reloadPhotos() {
        val id = itemId ?: return
        val fresh = withContext(Dispatchers.IO) {
            repository.getItemDetail(id)?.photos ?: emptyList()
        }
        photos = fresh
    }

    fun deleteExistingPhoto(photo: ItemPhoto) {
        scope.launch {
            try {
                withContext(Dispatchers.IO) { repository.deleteItemPhoto(photo.id) }
                reloadPhotos()
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                nav.showMessage(t.message ?: genericError)
            }
        }
    }

    fun moveExistingPhoto(index: Int, delta: Int) {
        val id = itemId ?: return
        val target = index + delta
        if (index !in photos.indices || target !in photos.indices) return
        val reordered = photos.toMutableList().apply {
            val moved = removeAt(index)
            add(target, moved)
        }
        val ids = reordered.map { it.id }
        scope.launch {
            try {
                withContext(Dispatchers.IO) { repository.reorderItemPhotos(id, ids) }
                photos = reordered
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                nav.showMessage(t.message ?: genericError)
            }
        }
    }

    fun removePendingPhoto(index: Int) {
        if (index !in pendingPhotos.indices) return
        pendingPhotos = pendingPhotos.toMutableList().apply { removeAt(index) }
    }

    fun movePendingPhoto(index: Int, delta: Int) {
        val target = index + delta
        if (index !in pendingPhotos.indices || target !in pendingPhotos.indices) return
        pendingPhotos = pendingPhotos.toMutableList().apply {
            val moved = removeAt(index)
            add(target, moved)
        }
    }

    val acquirer = rememberImageAcquirer(
        onImage = { uri ->
            val id = itemId
            if (id != null) {
                if (photos.size >= MAX_PHOTOS) {
                    nav.showMessage(maxPhotosMsg)
                } else {
                    withContext(Dispatchers.IO) { repository.addItemPhoto(id, uri) }
                    reloadPhotos()
                }
            } else {
                if (pendingPhotos.size >= MAX_PHOTOS) {
                    nav.showMessage(maxPhotosMsg)
                } else {
                    val bytes = withContext(Dispatchers.IO) { readBytesFromUri(context, uri) }
                    if (bytes == null || bytes.isEmpty()) {
                        nav.showMessage(photoReadMsg)
                    } else {
                        pendingPhotos = pendingPhotos + bytes
                    }
                }
            }
        },
        onFailure = { _ -> nav.showMessage(genericError) },
    )

    fun save() {
        if (saving) return
        if (name.isBlank()) {
            nav.showMessage(nameRequiredMsg)
            return
        }
        val purchaseRaw = purchasePriceText.trim()
        var purchasePrice: Double? = null
        if (purchaseRaw.isNotEmpty()) {
            val parsed = Formatters.parseDecimal(purchaseRaw)
            if (parsed == null || parsed < 0.0) {
                nav.showMessage(priceInvalidMsg)
                return
            }
            purchasePrice = parsed
        }
        val askingRaw = askingPriceText.trim()
        var askingPrice: Double? = null
        if (askingRaw.isNotEmpty()) {
            val parsed = Formatters.parseDecimal(askingRaw)
            if (parsed == null || parsed < 0.0) {
                nav.showMessage(priceInvalidMsg)
                return
            }
            askingPrice = parsed
        }
        val purchaseDateRaw = purchaseDate.trim()
        val purchaseDateValue: String? = if (purchaseDateRaw.isEmpty()) {
            null
        } else {
            if (Formatters.parseDate(purchaseDateRaw) == null) {
                nav.showMessage(dateInvalidMsg)
                return
            }
            purchaseDateRaw
        }
        val input = ItemInput(
            name = name.trim(),
            category = category,
            brand = brand.trim().ifEmpty { null },
            size = size.trim().ifEmpty { null },
            color = color.trim().ifEmpty { null },
            material = material.trim().ifEmpty { null },
            condition = condition,
            seasons = seasons,
            care = care.trim().ifEmpty { null },
            notes = notes.trim().ifEmpty { null },
            quantity = quantity,
            compartmentId = compartmentId,
            status = status,
            purchaseDate = purchaseDateValue,
            purchasePrice = purchasePrice,
            purchaseCurrency = if (purchasePrice != null) purchaseCurrency else null,
            purchasePlace = purchasePlace.trim().ifEmpty { null },
            askingPrice = askingPrice,
            askingCurrency = if (askingPrice != null) askingCurrency else null,
            saleDate = saleDate,
            salePrice = salePrice,
            saleCurrency = saleCurrency,
            saleChannel = saleChannel,
        )
        saving = true
        val pending = pendingPhotos
        val editId = itemId
        scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    if (editId != null) {
                        repository.updateItem(editId, input)
                    } else {
                        val created = repository.createItem(input)
                        for (bytes in pending) {
                            runCatching { repository.addItemPhotoBytes(created.id, bytes) }
                        }
                    }
                }
                saving = false
                nav.showMessage(savedMsg)
                nav.pop()
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                saving = false
                nav.showMessage(t.message ?: genericError)
            }
        }
    }

    SecondaryScaffold(
        title = stringResource(if (isNew) R.string.edit_item_new_title else R.string.edit_item_title),
        onBack = { nav.pop() },
    ) { padding ->
        when {
            loading -> LoadingState(Modifier.padding(padding))
            notFound -> Column(Modifier.fillMaxSize().padding(padding)) {
                EmptyState(title = stringResource(R.string.item_not_found))
            }
            else -> {
                val photoCount = photos.size + pendingPhotos.size
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SectionTitle(
                            text = stringResource(R.string.edit_photos_title),
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = stringResource(R.string.photo_count_format, photoCount, MAX_PHOTOS),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (photoCount > 0) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            photos.forEachIndexed { index, photo ->
                                key(photo.id) {
                                    val file = runCatching { photoStore.resolve(photo.fileName) }.getOrNull()
                                    PhotoTile(
                                        isCover = index == 0,
                                        canMoveLeft = index > 0,
                                        canMoveRight = index < photoCount - 1,
                                        onDelete = { deleteExistingPhoto(photo) },
                                        onMoveLeft = { moveExistingPhoto(index, -1) },
                                        onMoveRight = { moveExistingPhoto(index, 1) },
                                    ) {
                                        LocalPhoto(
                                            file = file,
                                            contentDescription = stringResource(R.string.cd_photo),
                                            modifier = Modifier.fillMaxSize(),
                                            maxDimension = 400,
                                            onClick = { viewerFile = file },
                                        )
                                    }
                                }
                            }
                            pendingPhotos.forEachIndexed { index, bytes ->
                                val overallIndex = photos.size + index
                                key("pending", index) {
                                    PhotoTile(
                                        isCover = overallIndex == 0,
                                        canMoveLeft = overallIndex > 0,
                                        canMoveRight = overallIndex < photoCount - 1,
                                        onDelete = { removePendingPhoto(index) },
                                        onMoveLeft = { movePendingPhoto(index, -1) },
                                        onMoveRight = { movePendingPhoto(index, 1) },
                                    ) {
                                        BytesPhoto(
                                            bytes = bytes,
                                            contentDescription = stringResource(R.string.cd_photo),
                                            modifier = Modifier.fillMaxSize(),
                                            maxDimension = 300,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Text(
                        text = stringResource(R.string.edit_photos_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedAccentButton(
                            text = stringResource(R.string.action_pick_gallery),
                            onClick = { acquirer.pickFromGallery() },
                            modifier = Modifier.weight(1f),
                            enabled = photoCount < MAX_PHOTOS,
                            leadingIconRes = R.drawable.ic_gallery,
                        )
                        OutlinedAccentButton(
                            text = stringResource(R.string.action_take_photo),
                            onClick = { acquirer.capture() },
                            modifier = Modifier.weight(1f),
                            enabled = photoCount < MAX_PHOTOS,
                            leadingIconRes = R.drawable.ic_camera,
                        )
                    }

                    SectionTitle(stringResource(R.string.edit_section_info))
                    FormField(
                        value = name,
                        onValueChange = { name = it },
                        label = stringResource(R.string.label_name_required),
                        placeholder = stringResource(R.string.field_name_placeholder),
                    )
                    FieldLabel(stringResource(R.string.label_family))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CategoryFamily.entries.forEach { option ->
                            FilterChip(
                                selected = family == option,
                                onClick = { family = option },
                                label = { Text(categoryFamilyLabel(option)) },
                            )
                        }
                    }
                    FieldLabel(stringResource(R.string.label_category))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Category.entries.filter { it.family == family }.forEach { option ->
                            FilterChip(
                                selected = category == option,
                                onClick = {
                                    category = option
                                    family = option.family
                                },
                                label = { Text(categoryLabel(option)) },
                            )
                        }
                    }
                    FormField(
                        value = brand,
                        onValueChange = { brand = it },
                        label = stringResource(R.string.label_brand),
                        placeholder = stringResource(R.string.field_brand_placeholder),
                    )
                    FormField(
                        value = size,
                        onValueChange = { size = it },
                        label = stringResource(R.string.label_size),
                        placeholder = stringResource(R.string.field_size_placeholder),
                        supportingText = stringResource(R.string.edit_size_hint),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        sizeSuggestions(category.sizeKind).forEach { suggestion ->
                            FilterChip(
                                selected = size.trim() == suggestion,
                                onClick = { size = suggestion },
                                label = { Text(suggestion) },
                            )
                        }
                    }
                    FormField(
                        value = color,
                        onValueChange = { color = it },
                        label = stringResource(R.string.label_color),
                        placeholder = stringResource(R.string.field_color_placeholder),
                    )
                    FormField(
                        value = material,
                        onValueChange = { material = it },
                        label = stringResource(R.string.label_material),
                        placeholder = stringResource(R.string.field_material_placeholder),
                    )
                    FieldLabel(stringResource(R.string.label_condition))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ItemCondition.entries.forEach { option ->
                            FilterChip(
                                selected = condition == option,
                                onClick = { condition = option },
                                label = { Text(conditionLabel(option)) },
                            )
                        }
                    }
                    FieldLabel(stringResource(R.string.label_seasons))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = seasons == Seasons.ALL,
                            onClick = { seasons = Seasons.ALL },
                            label = { Text(stringResource(R.string.season_all)) },
                        )
                        Seasons.BITS.forEach { bit ->
                            FilterChip(
                                selected = Seasons.includes(seasons, bit),
                                onClick = {
                                    seasons = if (Seasons.includes(seasons, bit)) {
                                        seasons and bit.inv()
                                    } else {
                                        seasons or bit
                                    }
                                },
                                label = { Text(seasonLabel(bit)) },
                            )
                        }
                    }
                    FormField(
                        value = care,
                        onValueChange = { care = it },
                        label = stringResource(R.string.label_care),
                        placeholder = stringResource(R.string.field_care_placeholder),
                        singleLine = false,
                        minLines = 2,
                    )
                    FormField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = stringResource(R.string.label_notes),
                        placeholder = stringResource(R.string.field_notes_placeholder),
                        singleLine = false,
                        minLines = 3,
                    )
                    NumberStepper(
                        label = stringResource(R.string.label_quantity),
                        value = quantity,
                        range = 1..999,
                        onValueChange = { quantity = it },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    SectionTitle(stringResource(R.string.edit_section_location))
                    val selectedWardrobeName = wardrobes.firstOrNull { it.id == wardrobeId }?.name
                        ?: stringResource(R.string.detail_unplaced)
                    SelectField(
                        label = stringResource(R.string.label_wardrobe),
                        selectedLabel = selectedWardrobeName,
                        options = listOf(SelectOption<Long?>(null, stringResource(R.string.detail_unplaced))) +
                            wardrobes.map { SelectOption<Long?>(it.id, it.name) },
                        onSelect = { selected ->
                            wardrobeId = selected
                            compartmentId = if (selected != null) {
                                compartmentsByWardrobe[selected]?.firstOrNull()?.id
                            } else {
                                null
                            }
                        },
                    )
                    val activeWardrobeId = wardrobeId
                    if (activeWardrobeId != null) {
                        val compartments = compartmentsByWardrobe[activeWardrobeId].orEmpty()
                        if (compartments.isEmpty()) {
                            Text(
                                text = stringResource(R.string.location_no_compartment),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            val selectedCompartmentName = compartments.firstOrNull { it.id == compartmentId }?.name
                                ?: stringResource(R.string.location_choose_compartment)
                            SelectField(
                                label = stringResource(R.string.label_compartment),
                                selectedLabel = selectedCompartmentName,
                                options = compartments.map { SelectOption<Long?>(it.id, it.name) },
                                onSelect = { compartmentId = it },
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.edit_location_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    SectionTitle(stringResource(R.string.edit_section_purchase))
                    FormField(
                        value = purchaseDate,
                        onValueChange = { purchaseDate = it },
                        label = stringResource(R.string.label_purchase_date),
                        placeholder = stringResource(R.string.format_date_hint),
                    )
                    FormField(
                        value = purchasePriceText,
                        onValueChange = { purchasePriceText = it },
                        label = stringResource(R.string.label_purchase_price),
                        keyboardType = KeyboardType.Decimal,
                    )
                    FieldLabel(stringResource(R.string.label_currency))
                    CurrencyChips(
                        selected = purchaseCurrency,
                        onSelect = { purchaseCurrency = it },
                    )
                    FormField(
                        value = purchasePlace,
                        onValueChange = { purchasePlace = it },
                        label = stringResource(R.string.label_purchase_place),
                        placeholder = stringResource(R.string.field_purchase_place_placeholder),
                    )

                    SectionTitle(stringResource(R.string.edit_section_resale))
                    FormField(
                        value = askingPriceText,
                        onValueChange = { askingPriceText = it },
                        label = stringResource(R.string.label_asking_price),
                        keyboardType = KeyboardType.Decimal,
                    )
                    FieldLabel(stringResource(R.string.label_currency))
                    CurrencyChips(
                        selected = askingCurrency,
                        onSelect = { askingCurrency = it },
                    )

                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = { save() },
                        enabled = !saving,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(if (saving) R.string.action_saving else R.string.action_save))
                    }
                }
            }
        }
    }

    val viewer = viewerFile
    if (viewer != null) {
        PhotoViewerDialog(file = viewer, onDismiss = { viewerFile = null })
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun PhotoTile(
    isCover: Boolean,
    canMoveLeft: Boolean,
    canMoveRight: Boolean,
    onDelete: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(modifier = modifier.width(148.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
                .clip(RoundedCornerShape(8.dp)),
        ) {
            content()
            if (isCover) {
                Surface(
                    modifier = Modifier.align(Alignment.TopStart).padding(4.dp),
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ) {
                    Text(
                        text = stringResource(R.string.edit_cover_badge),
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onMoveLeft, enabled = canMoveLeft, modifier = Modifier.size(44.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_left),
                    contentDescription = stringResource(R.string.action_move_left),
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(44.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_delete),
                    contentDescription = stringResource(R.string.action_delete_photo),
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(onClick = onMoveRight, enabled = canMoveRight, modifier = Modifier.size(44.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_right),
                    contentDescription = stringResource(R.string.action_move_right),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

private fun readBytesFromUri(context: Context, uri: Uri): ByteArray? = try {
    context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
} catch (_: Throwable) {
    null
}
