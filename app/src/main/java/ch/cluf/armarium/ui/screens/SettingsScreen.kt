package ch.cluf.armarium.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ch.cluf.armarium.AppContainer
import ch.cluf.armarium.BuildConfig
import ch.cluf.armarium.R
import ch.cluf.armarium.core.Currencies
import ch.cluf.armarium.data.pdf.InventoryPdfExporter
import ch.cluf.armarium.settings.AppLanguage
import ch.cluf.armarium.settings.AppLocale
import ch.cluf.armarium.settings.ThemeMode
import ch.cluf.armarium.ui.AppNav
import ch.cluf.armarium.ui.components.DangerButton
import ch.cluf.armarium.ui.components.OutlinedAccentButton
import ch.cluf.armarium.ui.components.SelectField
import ch.cluf.armarium.ui.components.SelectOption
import ch.cluf.armarium.ui.format.themeModeLabel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private const val SUPPORT_URL = "https://revolut.me/lucasp1e"
private const val REPO_URL = "https://github.com/cluf29/armarium-android"

@Composable
fun SettingsScreen(container: AppContainer, nav: AppNav) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = container.prefs

    var selectedCurrency by remember { mutableStateOf(prefs.defaultCurrency) }
    var language by remember { mutableStateOf(AppLocale.currentLanguage(context)) }
    var customCurrency by remember { mutableStateOf("") }
    var backupBusy by remember { mutableStateOf(false) }
    var backupBusyLabel by remember { mutableStateOf<String?>(null) }
    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    var pdfExporting by remember { mutableStateOf(false) }
    val pdfExporter = remember(context, language) {
        InventoryPdfExporter(context, container.repository)
    }

    val genericError = stringResource(R.string.error_generic)
    val currencyInvalid = stringResource(R.string.settings_currency_invalid)
    val currencySavedMsg = stringResource(R.string.settings_currency_saved)
    val exportingMsg = stringResource(R.string.settings_exporting)
    val importingMsg = stringResource(R.string.settings_importing)
    val exportDoneMsg = stringResource(R.string.settings_export_done)
    val importDoneMsg = stringResource(R.string.settings_import_done)
    val browserError = stringResource(R.string.settings_browser_error)
    val pdfEmptyMsg = stringResource(R.string.pdf_empty_message)

    fun saveCurrency(raw: String) {
        val normalized = Currencies.normalize(raw)
        if (normalized == null || !Currencies.isValid(normalized)) {
            nav.showMessage(currencyInvalid)
            return
        }
        selectedCurrency = normalized
        customCurrency = ""
        scope.launch {
            withContext(Dispatchers.IO) { prefs.defaultCurrency = normalized }
            nav.showMessage(currencySavedMsg)
        }
    }

    fun openUrl(url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Throwable) {
            nav.showMessage(browserError)
        }
    }

    fun exportInventoryPdf() {
        if (pdfExporting) return
        pdfExporting = true
        scope.launch {
            try {
                val report = withContext(Dispatchers.IO) { pdfExporter.buildReport() }
                if (report.isEmpty) {
                    nav.showMessage(pdfEmptyMsg)
                    return@launch
                }
                val file = withContext(Dispatchers.IO) { pdfExporter.export(report) }
                context.startActivity(pdfExporter.shareIntent(file))
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                nav.showMessage(t.message ?: genericError)
            } finally {
                pdfExporting = false
            }
        }
    }

    val createBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri != null && !backupBusy) {
            backupBusy = true
            backupBusyLabel = exportingMsg
            scope.launch {
                try {
                    withContext(Dispatchers.IO) { container.backupService.exportTo(uri) }
                    nav.showMessage(exportDoneMsg)
                } catch (c: CancellationException) {
                    throw c
                } catch (t: Throwable) {
                    nav.showMessage(t.message ?: genericError)
                } finally {
                    backupBusy = false
                    backupBusyLabel = null
                }
            }
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) pendingImportUri = uri
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineSmall,
        )

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.settings_currency_section),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(R.string.settings_currency_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Currencies.SUGGESTED.forEach { code ->
                        FilterChip(
                            selected = selectedCurrency == code,
                            onClick = { saveCurrency(code) },
                            label = { Text(code) },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = customCurrency,
                        onValueChange = { customCurrency = it.uppercase(Locale.ROOT).take(3) },
                        label = { Text(stringResource(R.string.settings_currency_custom_label)) },
                        placeholder = { Text(stringResource(R.string.settings_currency_custom_placeholder)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        onClick = { saveCurrency(customCurrency) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text(stringResource(R.string.action_apply))
                    }
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.settings_theme_section),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(R.string.settings_theme),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.settings_theme_intro),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = container.themeMode == mode,
                            onClick = { container.updateThemeMode(mode) },
                            label = { Text(themeModeLabel(mode)) },
                        )
                    }
                }
                SelectField(
                    label = stringResource(R.string.settings_language),
                    selectedLabel = stringResource(language.labelRes),
                    options = AppLanguage.entries.map { option ->
                        SelectOption(option, stringResource(option.labelRes))
                    },
                    onSelect = { option ->
                        if (option != language) {
                            language = option
                            AppLocale.apply(context, option)
                        }
                    },
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.settings_backup_section),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(R.string.settings_backup_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (backupBusy) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    val label = backupBusyLabel
                    if (label != null) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                OutlinedAccentButton(
                    text = stringResource(R.string.settings_export_button),
                    onClick = {
                        if (!backupBusy) {
                            val name = runCatching {
                                container.backupService.suggestedFileName()
                            }.getOrElse { "armarium-backup.zip" }
                            createBackupLauncher.launch(name)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !backupBusy,
                )
                DangerButton(
                    text = stringResource(R.string.settings_import_button),
                    onClick = {
                        if (!backupBusy) {
                            openBackupLauncher.launch(
                                arrayOf(
                                    "application/zip",
                                    "application/x-zip-compressed",
                                    "application/octet-stream",
                                ),
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !backupBusy,
                )
                Text(
                    text = stringResource(R.string.settings_import_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.settings_export_section),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(R.string.settings_export_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (pdfExporting) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                OutlinedAccentButton(
                    text = stringResource(
                        if (pdfExporting) R.string.pdf_exporting
                        else R.string.settings_export_pdf_button,
                    ),
                    onClick = { exportInventoryPdf() },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !pdfExporting,
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = stringResource(R.string.settings_about_section),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = stringResource(R.string.settings_about_version, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.settings_about_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.settings_about_license),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = stringResource(R.string.settings_about_privacy),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                OutlinedAccentButton(
                    text = stringResource(R.string.settings_repo_button),
                    onClick = { openUrl(REPO_URL) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.settings_support_section),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(R.string.settings_support_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedAccentButton(
                    text = stringResource(R.string.settings_support_button),
                    onClick = { openUrl(SUPPORT_URL) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
    }

    val importUri = pendingImportUri
    if (importUri != null) {
        AlertDialog(
            onDismissRequest = { pendingImportUri = null },
            title = { Text(stringResource(R.string.settings_import_confirm_title)) },
            text = { Text(stringResource(R.string.settings_import_confirm_body)) },
            confirmButton = {
                TextButton(onClick = {
                    pendingImportUri = null
                    if (backupBusy) return@TextButton
                    backupBusy = true
                    backupBusyLabel = importingMsg
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) {
                                container.backupService.importFrom(importUri)
                            }
                            container.notifyDataReplaced()
                            nav.showMessage(importDoneMsg)
                        } catch (c: CancellationException) {
                            throw c
                        } catch (t: Throwable) {
                            nav.showMessage(t.message ?: genericError)
                        } finally {
                            backupBusy = false
                            backupBusyLabel = null
                        }
                    }
                }) {
                    Text(
                        stringResource(R.string.settings_import_confirm_action),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingImportUri = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}
