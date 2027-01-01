package ch.cluf.armarium.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ch.cluf.armarium.R
import ch.cluf.armarium.data.model.ItemSummary
import ch.cluf.armarium.data.photo.PhotoStore
import ch.cluf.armarium.ui.format.Formatters
import ch.cluf.armarium.ui.format.itemStatusLabel
import ch.cluf.armarium.ui.theme.itemStatusContainerColor
import ch.cluf.armarium.ui.theme.itemStatusContentColor

@Composable
fun ItemCard(
    summary: ItemSummary,
    photoStore: PhotoStore,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val item = summary.item
    val coverFile = remember(summary.coverPhoto, photoStore) {
        summary.coverPhoto?.let { path -> runCatching { photoStore.resolve(path) }.getOrNull() }
    }
    Card(onClick = onClick, modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LocalPhoto(
                file = coverFile,
                contentDescription = stringResource(R.string.cd_photo),
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(8.dp)),
                maxDimension = 256,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val brandSize = listOfNotNull(
                    item.brand?.takeIf { it.isNotBlank() },
                    item.size?.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                if (brandSize.isNotEmpty()) {
                    Text(
                        text = brandSize,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val location = listOfNotNull(
                    summary.wardrobeName?.takeIf { it.isNotBlank() },
                    summary.compartmentName?.takeIf { it.isNotBlank() },
                ).joinToString(" · ")
                if (location.isNotEmpty()) {
                    Text(
                        text = location,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Pill(
                        text = itemStatusLabel(item.status),
                        containerColor = itemStatusContainerColor(item.status),
                        contentColor = itemStatusContentColor(item.status),
                    )
                    if (item.quantity > 1) {
                        Pill(
                            text = stringResource(R.string.item_quantity_badge, item.quantity),
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    val price = Formatters.formatPrice(item.askingPrice, item.askingCurrency)
                    if (price != null) {
                        Text(
                            text = price,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
