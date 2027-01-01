package ch.cluf.armarium.data.pdf

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import ch.cluf.armarium.core.InventoryReport
import ch.cluf.armarium.data.repo.ArmariumRepository
import ch.cluf.armarium.settings.AppLocale
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Builds the wardrobe inventory report, writes its PDF to the app cache and
 * builds a FileProvider share intent (no storage permission, no network).
 * Blocking calls must run off the main thread.
 */
class InventoryPdfExporter(
    context: Context,
    private val repository: ArmariumRepository,
    private val labels: InventoryPdfLabels = InventoryPdfLabels.from(context),
) {
    private val appContext = context.applicationContext

    /** Loads the owned items and wardrobe tree, then builds the pure report. */
    fun buildReport(date: LocalDate = LocalDate.now()): InventoryReport =
        InventoryReport.build(
            items = repository.listItems(),
            wardrobes = repository.getWardrobeTree(),
            date = date,
        )

    /**
     * Renders [report] into `cacheDir/exports` as
     * `armarium-inventory-YYYYMMDD-HHmm.pdf` and returns the file. Older exports
     * are deleted first so the private cache stays bounded.
     */
    fun export(report: InventoryReport, now: LocalDateTime = LocalDateTime.now()): File {
        val dir = File(appContext.cacheDir, EXPORT_DIR)
        if (!dir.exists() && !dir.mkdirs()) {
            throw IOException("Cannot create export directory: $dir")
        }
        dir.listFiles()?.forEach { file -> if (file.isFile) file.delete() }
        val stamp = now.format(FILE_TIMESTAMP)
        val file = File(dir, "armarium-inventory-$stamp.pdf")
        val locales = AppLocale.localizedContext(appContext).resources.configuration.locales
        val locale = if (locales.isEmpty) Locale.getDefault() else locales[0]
        InventoryPdfRenderer.write(report, labels, locale, file)
        return file
    }

    /** Chooser intent sharing [file] as `application/pdf` via the app FileProvider. */
    fun shareIntent(file: File): Intent {
        val uri = FileProvider.getUriForFile(appContext, "${appContext.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = PDF_MIME
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, labels.shareSubject)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(send, labels.shareChooser)
    }

    companion object {
        const val EXPORT_DIR = "exports"
        private const val PDF_MIME = "application/pdf"
        private val FILE_TIMESTAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmm", Locale.ROOT)
    }
}
