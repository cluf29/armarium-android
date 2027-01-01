package ch.cluf.armarium.data.pdf

import android.content.Context
import ch.cluf.armarium.R
import ch.cluf.armarium.core.Category
import ch.cluf.armarium.data.model.ItemCondition
import ch.cluf.armarium.settings.AppLocale
import ch.cluf.armarium.ui.format.categoryLabelRes
import ch.cluf.armarium.ui.format.conditionLabelRes

/**
 * Localized labels used by the wardrobe inventory PDF. Resolved from Android
 * string resources by [from] so the renderer stays testable and
 * locale-agnostic.
 */
data class InventoryPdfLabels(
    val documentTitle: String,
    val owned: String,
    val locations: String,
    val locationsValuePattern: String,
    val purchaseValue: String,
    val askingValue: String,
    val colItem: String,
    val colQty: String,
    val colPurchase: String,
    val colAsking: String,
    val total: String,
    val subtotal: String,
    val valueNote: String,
    val pagePattern: String,
    val footerPattern: String,
    val unplaced: String,
    val emptyTitle: String,
    val emptyBody: String,
    val shareChooser: String,
    val shareSubject: String,
    val sizePrefix: String,
    val categoryNames: Map<Category, String>,
    val conditionNames: Map<ItemCondition, String>,
) {
    companion object {
        fun from(context: Context): InventoryPdfLabels {
            val ctx = AppLocale.localizedContext(context)
            return InventoryPdfLabels(
                documentTitle = ctx.getString(R.string.pdf_title),
                owned = ctx.getString(R.string.pdf_kpi_owned),
                locations = ctx.getString(R.string.pdf_kpi_locations),
                locationsValuePattern = ctx.getString(R.string.pdf_kpi_locations_value),
                purchaseValue = ctx.getString(R.string.pdf_kpi_purchase),
                askingValue = ctx.getString(R.string.pdf_kpi_asking),
                colItem = ctx.getString(R.string.pdf_col_item),
                colQty = ctx.getString(R.string.pdf_col_qty),
                colPurchase = ctx.getString(R.string.pdf_col_purchase),
                colAsking = ctx.getString(R.string.pdf_col_asking),
                total = ctx.getString(R.string.pdf_total),
                subtotal = ctx.getString(R.string.pdf_subtotal),
                valueNote = ctx.getString(R.string.pdf_value_note),
                pagePattern = ctx.getString(R.string.pdf_page_pattern),
                footerPattern = ctx.getString(R.string.pdf_footer_pattern),
                unplaced = ctx.getString(R.string.detail_unplaced),
                emptyTitle = ctx.getString(R.string.pdf_empty_title),
                emptyBody = ctx.getString(R.string.pdf_empty_body),
                shareChooser = ctx.getString(R.string.pdf_share_chooser),
                shareSubject = ctx.getString(R.string.pdf_share_subject),
                sizePrefix = ctx.getString(R.string.share_caption_size),
                categoryNames = Category.entries.associateWith { ctx.getString(categoryLabelRes(it)) },
                conditionNames = ItemCondition.entries.associateWith { ctx.getString(conditionLabelRes(it)) },
            )
        }
    }
}
