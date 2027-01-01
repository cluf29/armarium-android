package ch.cluf.armarium.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ch.cluf.armarium.AppContainer
import ch.cluf.armarium.R
import ch.cluf.armarium.data.model.Compartment
import ch.cluf.armarium.data.model.CompartmentInput
import ch.cluf.armarium.data.model.CompartmentKind
import ch.cluf.armarium.data.model.CompartmentWithCount
import ch.cluf.armarium.data.model.Wardrobe
import ch.cluf.armarium.data.model.WardrobeInput
import ch.cluf.armarium.data.model.WardrobeTree
import ch.cluf.armarium.ui.AppNav
import ch.cluf.armarium.ui.components.ConfirmDialog
import ch.cluf.armarium.ui.components.EmptyState
import ch.cluf.armarium.ui.components.LoadingState
import ch.cluf.armarium.ui.format.compartmentKindLabel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private sealed interface WardrobeDialog {
    data object CreateWizard : WardrobeDialog
    data class EditWardrobe(val wardrobe: Wardrobe) : WardrobeDialog
    data class DeleteWardrobe(val wardrobe: Wardrobe) : WardrobeDialog
    data class AddCompartment(val wardrobeId: Long) : WardrobeDialog
    data class EditCompartment(val compartment: Compartment) : WardrobeDialog
    data class DeleteCompartment(val compartment: Compartment) : WardrobeDialog
}

private val WIZARD_KINDS = listOf(
    CompartmentKind.HANGING,
    CompartmentKind.SHELF,
    CompartmentKind.DRAWER,
    CompartmentKind.BOX,
)

@Composable
fun WardrobesScreen(container: AppContainer, nav: AppNav) {
    val repository = container.repository
    val scope = rememberCoroutineScope()

    var trees by remember { mutableStateOf<List<WardrobeTree>>(emptyList()) }
    var unplacedCount by remember { mutableStateOf(0) }
    var loaded by remember { mutableStateOf(false) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var dialog by remember { mutableStateOf<WardrobeDialog?>(null) }

    val genericError = stringResource(R.string.error_generic)
    val savedWardrobeMsg = stringResource(R.string.wardrobes_saved)
    val savedCompartmentMsg = stringResource(R.string.compartment_saved)
    val deleteWardrobeDoneOne = stringResource(R.string.wardrobes_delete_done_one)
    val deleteWardrobeDoneOther = stringResource(R.string.wardrobes_delete_done_other)
    val deleteCompartmentDoneOne = stringResource(R.string.compartments_delete_done_one)
    val deleteCompartmentDoneOther = stringResource(R.string.compartments_delete_done_other)

    LaunchedEffect(reloadKey) {
        val result = withContext(Dispatchers.IO) {
            repository.getWardrobeTree() to repository.countUnplacedItems()
        }
        trees = result.first
        unplacedCount = result.second
        loaded = true
    }

    fun runAction(action: suspend () -> String?) {
        scope.launch {
            try {
                val message = withContext(Dispatchers.IO) { action() }
                if (message != null) nav.showMessage(message)
                reloadKey++
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                nav.showMessage(t.message ?: genericError)
            }
        }
    }

    fun swapWardrobes(index: Int, delta: Int) {
        val target = index + delta
        if (index !in trees.indices || target !in trees.indices) return
        val reordered = trees.toMutableList().apply {
            val moved = removeAt(index)
            add(target, moved)
        }
        val ids = reordered.map { it.wardrobe.id }
        runAction {
            repository.reorderWardrobes(ids)
            null
        }
    }

    fun moveCompartment(tree: WardrobeTree, index: Int, delta: Int) {
        val list = tree.compartments
        val target = index + delta
        if (index !in list.indices || target !in list.indices) return
        val reordered = list.toMutableList().apply {
            val moved = removeAt(index)
            add(target, moved)
        }
        val ids = reordered.map { it.compartment.id }
        runAction {
            repository.reorderCompartments(tree.wardrobe.id, ids)
            null
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Text(
                    text = stringResource(R.string.wardrobes_title),
                    style = MaterialTheme.typography.headlineSmall,
                )
            }

            item {
                Card(
                    onClick = { nav.openUnplacedInventory() },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_inventory),
                            contentDescription = null,
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.wardrobes_unplaced),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = if (unplacedCount == 1) {
                                stringResource(R.string.inventory_count_one, unplacedCount)
                            } else {
                                stringResource(R.string.inventory_count_other, unplacedCount)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            when {
                !loaded -> item {
                    LoadingState(modifier = Modifier.fillMaxWidth().padding(32.dp))
                }
                trees.isEmpty() -> item {
                    EmptyState(
                        title = stringResource(R.string.wardrobes_empty_title),
                        subtitle = stringResource(R.string.wardrobes_empty_body),
                        actionLabel = stringResource(R.string.wardrobes_add),
                        onAction = { dialog = WardrobeDialog.CreateWizard },
                    )
                }
                else -> itemsIndexed(trees, key = { _, tree -> tree.wardrobe.id }) { index, tree ->
                    WardrobeCard(
                        tree = tree,
                        canMoveUp = index > 0,
                        canMoveDown = index < trees.lastIndex,
                        onEdit = { dialog = WardrobeDialog.EditWardrobe(tree.wardrobe) },
                        onDelete = { dialog = WardrobeDialog.DeleteWardrobe(tree.wardrobe) },
                        onMoveUp = { swapWardrobes(index, -1) },
                        onMoveDown = { swapWardrobes(index, 1) },
                        onAddCompartment = { dialog = WardrobeDialog.AddCompartment(tree.wardrobe.id) },
                        onEditCompartment = { dialog = WardrobeDialog.EditCompartment(it) },
                        onDeleteCompartment = { dialog = WardrobeDialog.DeleteCompartment(it) },
                        onMoveCompartment = { compIndex, delta -> moveCompartment(tree, compIndex, delta) },
                    )
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = { dialog = WardrobeDialog.CreateWizard },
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

    when (val current = dialog) {
        null -> Unit
        WardrobeDialog.CreateWizard -> WardrobeWizardDialog(
            onDismiss = { dialog = null },
            onCreate = { name, location, kinds ->
                dialog = null
                runAction {
                    val wardrobe = repository.createWardrobe(WardrobeInput(name = name, location = location))
                    kinds.forEach { kind ->
                        repository.createCompartment(
                            wardrobe.id,
                            CompartmentInput(name = null, kind = kind),
                        )
                    }
                    savedWardrobeMsg
                }
            },
        )
        is WardrobeDialog.EditWardrobe -> WardrobeEditDialog(
            wardrobe = current.wardrobe,
            onDismiss = { dialog = null },
            onSave = { name, location ->
                dialog = null
                runAction {
                    repository.updateWardrobe(
                        current.wardrobe.id,
                        WardrobeInput(name = name, location = location),
                    )
                    savedWardrobeMsg
                }
            },
        )
        is WardrobeDialog.DeleteWardrobe -> ConfirmDialog(
            title = stringResource(R.string.wardrobes_delete_title),
            message = stringResource(R.string.wardrobes_delete_body, current.wardrobe.name),
            confirmLabel = stringResource(R.string.action_delete),
            destructive = true,
            onConfirm = {
                dialog = null
                runAction {
                    val moved = repository.deleteWardrobe(current.wardrobe.id)
                    if (moved == 1) {
                        deleteWardrobeDoneOne.format(moved)
                    } else {
                        deleteWardrobeDoneOther.format(moved)
                    }
                }
            },
            onDismiss = { dialog = null },
        )
        is WardrobeDialog.AddCompartment -> CompartmentDialog(
            compartment = null,
            onDismiss = { dialog = null },
            onSave = { name, kind ->
                dialog = null
                runAction {
                    repository.createCompartment(
                        current.wardrobeId,
                        CompartmentInput(name = name, kind = kind),
                    )
                    savedCompartmentMsg
                }
            },
        )
        is WardrobeDialog.EditCompartment -> CompartmentDialog(
            compartment = current.compartment,
            onDismiss = { dialog = null },
            onSave = { name, kind ->
                dialog = null
                runAction {
                    repository.updateCompartment(
                        current.compartment.id,
                        CompartmentInput(name = name, kind = kind),
                    )
                    savedCompartmentMsg
                }
            },
        )
        is WardrobeDialog.DeleteCompartment -> ConfirmDialog(
            title = stringResource(R.string.compartment_delete_title),
            message = stringResource(R.string.compartment_delete_body, current.compartment.name),
            confirmLabel = stringResource(R.string.action_delete),
            destructive = true,
            onConfirm = {
                dialog = null
                runAction {
                    val moved = repository.deleteCompartment(current.compartment.id)
                    if (moved == 1) {
                        deleteCompartmentDoneOne.format(moved)
                    } else {
                        deleteCompartmentDoneOther.format(moved)
                    }
                }
            },
            onDismiss = { dialog = null },
        )
    }
}

@Composable
private fun WardrobeCard(
    tree: WardrobeTree,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onAddCompartment: () -> Unit,
    onEditCompartment: (Compartment) -> Unit,
    onDeleteCompartment: (Compartment) -> Unit,
    onMoveCompartment: (Int, Int) -> Unit,
) {
    val wardrobe = tree.wardrobe
    var menuOpen by remember { mutableStateOf(false) }
    val totalItems = tree.compartments.sumOf { it.itemCount }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = wardrobe.name,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    val location = wardrobe.location?.takeIf { it.isNotBlank() }
                    if (location != null) {
                        Text(
                            text = location,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Text(
                    text = if (totalItems == 1) {
                        stringResource(R.string.inventory_count_one, totalItems)
                    } else {
                        stringResource(R.string.inventory_count_other, totalItems)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                IconButton(onClick = onEdit) {
                    Icon(
                        painter = painterResource(R.drawable.ic_edit),
                        contentDescription = stringResource(R.string.action_edit_wardrobe),
                    )
                }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_more),
                            contentDescription = stringResource(R.string.cd_more),
                        )
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_move_up)) },
                            enabled = canMoveUp,
                            onClick = {
                                menuOpen = false
                                onMoveUp()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_move_down)) },
                            enabled = canMoveDown,
                            onClick = {
                                menuOpen = false
                                onMoveDown()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.action_delete)) },
                            onClick = {
                                menuOpen = false
                                onDelete()
                            },
                        )
                    }
                }
            }
            if (tree.compartments.isEmpty()) {
                Text(
                    text = stringResource(R.string.compartments_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 6.dp),
                )
            } else {
                tree.compartments.forEachIndexed { index, entry ->
                    CompartmentRow(
                        entry = entry,
                        canMoveUp = index > 0,
                        canMoveDown = index < tree.compartments.lastIndex,
                        onEdit = { onEditCompartment(entry.compartment) },
                        onDelete = { onDeleteCompartment(entry.compartment) },
                        onMoveUp = { onMoveCompartment(index, -1) },
                        onMoveDown = { onMoveCompartment(index, 1) },
                    )
                }
            }
            TextButton(onClick = onAddCompartment, modifier = Modifier.heightIn(min = 48.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_add),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.action_add_compartment))
            }
        }
    }
}

@Composable
private fun CompartmentRow(
    entry: CompartmentWithCount,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.compartment.name,
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = compartmentKindLabel(entry.compartment.kind),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = if (entry.itemCount == 1) {
                stringResource(R.string.inventory_count_one, entry.itemCount)
            } else {
                stringResource(R.string.inventory_count_other, entry.itemCount)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box {
            IconButton(
                onClick = { menuOpen = true },
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_more),
                    contentDescription = stringResource(R.string.cd_more),
                    modifier = Modifier.size(20.dp),
                )
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_edit_compartment)) },
                    onClick = {
                        menuOpen = false
                        onEdit()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_move_up)) },
                    enabled = canMoveUp,
                    onClick = {
                        menuOpen = false
                        onMoveUp()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_move_down)) },
                    enabled = canMoveDown,
                    onClick = {
                        menuOpen = false
                        onMoveDown()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_delete)) },
                    onClick = {
                        menuOpen = false
                        onDelete()
                    },
                )
            }
        }
    }
}

@Composable
private fun WardrobeWizardDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String?, List<CompartmentKind>) -> Unit,
) {
    val defaultName = stringResource(R.string.default_wardrobe_name)
    var name by remember { mutableStateOf(defaultName) }
    var location by remember { mutableStateOf("") }
    var selectedKinds by remember { mutableStateOf(WIZARD_KINDS.toSet()) }
    var error by remember { mutableStateOf<String?>(null) }
    val nameRequired = stringResource(R.string.error_name_required)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.wardrobes_wizard_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.wardrobes_wizard_intro),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        error = null
                    },
                    label = { Text(stringResource(R.string.label_name_required)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text(stringResource(R.string.label_location)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = stringResource(R.string.wardrobes_wizard_zones),
                    style = MaterialTheme.typography.titleSmall,
                )
                WIZARD_KINDS.forEach { kind ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedKinds = if (kind in selectedKinds) {
                                    selectedKinds - kind
                                } else {
                                    selectedKinds + kind
                                }
                            },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = kind in selectedKinds, onCheckedChange = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = compartmentKindLabel(kind),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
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
                if (name.isBlank()) {
                    error = nameRequired
                    return@TextButton
                }
                val kinds = WIZARD_KINDS.filter { it in selectedKinds }
                onCreate(name.trim(), location.trim().ifEmpty { null }, kinds)
            }) { Text(stringResource(R.string.action_create)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
private fun WardrobeEditDialog(
    wardrobe: Wardrobe,
    onDismiss: () -> Unit,
    onSave: (String, String?) -> Unit,
) {
    var name by remember { mutableStateOf(wardrobe.name) }
    var location by remember { mutableStateOf(wardrobe.location.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    val nameRequired = stringResource(R.string.error_name_required)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.wardrobes_edit_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        error = null
                    },
                    label = { Text(stringResource(R.string.label_name_required)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text(stringResource(R.string.label_location)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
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
                if (name.isBlank()) {
                    error = nameRequired
                    return@TextButton
                }
                onSave(name.trim(), location.trim().ifEmpty { null })
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
private fun CompartmentDialog(
    compartment: Compartment?,
    onDismiss: () -> Unit,
    onSave: (String?, CompartmentKind) -> Unit,
) {
    var kind by remember {
        mutableStateOf(compartment?.kind ?: CompartmentKind.HANGING)
    }
    var name by remember { mutableStateOf(compartment?.name.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (compartment == null) R.string.compartment_add_title
                    else R.string.compartment_edit_title,
                ),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.field_compartment_name_optional)) },
                    supportingText = { Text(stringResource(R.string.field_compartment_name_auto)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = stringResource(R.string.label_kind),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CompartmentKind.entries.forEach { option ->
                        FilterChip(
                            selected = kind == option,
                            onClick = { kind = option },
                            label = { Text(compartmentKindLabel(option)) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(name.trim().ifEmpty { null }, kind)
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
