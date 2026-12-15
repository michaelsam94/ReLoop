package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BakeryDining
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.VolunteerActivism
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.ItemCondition
import com.example.data.model.MarketplaceCategory
import java.util.Locale

@DrawableRes
fun sampleDrawableForKey(imageKey: String): Int? = when (imageKey) {
    "sample_jacket" -> R.drawable.img_sample_jacket_1797331997873
    "sample_tech" -> R.drawable.img_sample_tech_1797331998470
    "sample_bakery" -> R.drawable.img_sample_bakery_1797331997531
    else -> null
}

fun defaultImageKeyForCategory(category: MarketplaceCategory): String = when (category) {
    MarketplaceCategory.FASHION -> "sample_jacket"
    MarketplaceCategory.TECH -> "sample_tech"
    MarketplaceCategory.FOOD_RESCUE -> "sample_bakery"
    MarketplaceCategory.FREECYCLE -> "freecycle"
}

fun categoryIcon(category: MarketplaceCategory): ImageVector = when (category) {
    MarketplaceCategory.FASHION -> Icons.Filled.Checkroom
    MarketplaceCategory.TECH -> Icons.Filled.Devices
    MarketplaceCategory.FOOD_RESCUE -> Icons.Filled.BakeryDining
    MarketplaceCategory.FREECYCLE -> Icons.Filled.VolunteerActivism
}

fun formatUsd(amount: Double): String =
    if (amount <= 0.0) "Free" else String.format(Locale.US, "$%.2f", amount)

fun decodeBitmapFromUri(context: Context, uri: Uri): Bitmap? = try {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    } else {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        }
    }
} catch (_: Exception) {
    null
}

fun decodeSampleBitmap(context: Context, imageKey: String): Bitmap? {
    val resId = sampleDrawableForKey(imageKey) ?: return null
    return BitmapFactory.decodeResource(context.resources, resId)
}

@Composable
fun ListingArtwork(
    imageKey: String,
    category: MarketplaceCategory,
    contentDescription: String,
    modifier: Modifier = Modifier,
    imageUrl: String = ""
) {
    val drawableId = sampleDrawableForKey(imageKey)
    if (imageUrl.startsWith("http")) {
        AsyncImage(
            model = imageUrl,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else if (drawableId != null) {
        Image(
            painter = painterResource(id = drawableId),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier.background(
                Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.tertiaryContainer
                    )
                )
            ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = categoryIcon(category),
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(44.dp)
            )
        }
    }
}

@Composable
fun ConditionBadge(
    condition: ItemCondition,
    modifier: Modifier = Modifier
) {
    val containerColor: Color
    val contentColor: Color
    when (condition) {
        ItemCondition.REFURBISHED_A -> {
            containerColor = MaterialTheme.colorScheme.primaryContainer
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        }
        ItemCondition.SURPLUS_BAG -> {
            containerColor = MaterialTheme.colorScheme.secondaryContainer
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
        }
        ItemCondition.FREE_SHARE -> {
            containerColor = MaterialTheme.colorScheme.tertiaryContainer
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
        }
        else -> {
            containerColor = MaterialTheme.colorScheme.surfaceContainer
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
        }
    }

    Surface(
        color = containerColor,
        shape = MaterialTheme.shapes.extraSmall,
        modifier = modifier
    ) {
        Text(
            text = condition.badgeText,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun EcoSavingsPill(
    co2Kg: Double,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.88f),
        shape = MaterialTheme.shapes.extraSmall,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Eco,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(12.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = String.format(Locale.US, "-%.1f kg CO₂", co2Kg),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}
