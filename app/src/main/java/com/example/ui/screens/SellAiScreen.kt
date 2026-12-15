package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AiListingDraft
import com.example.data.model.AiTaskState
import com.example.data.model.CleanedImageResult
import com.example.data.model.ItemCondition
import com.example.data.model.MarketplaceCategory
import com.example.ui.components.decodeBitmapFromUri
import com.example.ui.components.decodeSampleBitmap
import com.example.ui.components.defaultImageKeyForCategory
import com.example.ui.components.formatUsd
import com.example.ui.viewmodel.SellPrefill

@Composable
fun SellAiScreen(
    prefill: SellPrefill?,
    aiListingState: AiTaskState<AiListingDraft>,
    aiBackgroundState: AiTaskState<CleanedImageResult>,
    isBusy: Boolean,
    onAnalyzePhoto: (Bitmap) -> Unit,
    onCleanBackground: (Bitmap) -> Unit,
    onResetAi: () -> Unit,
    onPublishListing: (
        title: String,
        description: String,
        category: MarketplaceCategory,
        brand: String,
        color: String,
        condition: ItemCondition,
        priceUsd: Double,
        originalRetailUsd: Double,
        co2SavedKg: Double,
        waterSavedLiters: Double,
        meetupSpot: String,
        imageKey: String,
        aiVerified: Boolean,
        bumped: Boolean,
        wardrobeItemId: String,
        photo: Bitmap?,
        existingImageUrl: String
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var photoToUpload by remember { mutableStateOf<Bitmap?>(null) }
    var existingImageUrl by remember { mutableStateOf("") }
    var imageKey by remember { mutableStateOf("sample_jacket") }
    var wardrobeItemId by remember { mutableStateOf("") }

    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(MarketplaceCategory.FASHION) }
    var brand by remember { mutableStateOf("") }
    var color by remember { mutableStateOf("") }
    var condition by remember { mutableStateOf(ItemCondition.GENTLY_USED) }
    var priceText by remember { mutableStateOf("") }
    var retailText by remember { mutableStateOf("") }
    var priceReasoning by remember { mutableStateOf<String?>(null) }
    var co2SavedKg by remember { mutableStateOf(9.5) }
    var waterSavedLiters by remember { mutableStateOf(2700.0) }
    var meetupSpot by remember { mutableStateOf("Mission Public Library Safe-Exchange Locker") }
    var bumpListing by remember { mutableStateOf(false) }
    var aiVerified by remember { mutableStateOf(false) }

    LaunchedEffect(prefill) {
        if (prefill != null) {
            wardrobeItemId = prefill.wardrobeItemId
            title = prefill.title
            category = prefill.category
            brand = prefill.brand
            color = prefill.color
            condition = prefill.condition
            priceText = if (prefill.suggestedPriceUsd > 0) prefill.suggestedPriceUsd.toString() else ""
            retailText = if (prefill.originalRetailUsd > 0) prefill.originalRetailUsd.toString() else ""
            imageKey = prefill.imageKey.ifBlank { defaultImageKeyForCategory(prefill.category) }
            existingImageUrl = prefill.imageUrl
            photoToUpload = null
            co2SavedKg = prefill.category.defaultCo2Kg
            waterSavedLiters = prefill.category.defaultWaterLiters
            if (description.isBlank()) {
                description = "Pre-loved ${prefill.brand.ifBlank { "" }} ${prefill.title} from my ReLoop wardrobe. Ready for a second life!".trim()
            }
            if (prefill.imageUrl.startsWith("http")) {
                selectedBitmap = null
            } else {
                decodeSampleBitmap(context, imageKey)?.let { selectedBitmap = it }
            }
        }
    }

    LaunchedEffect(aiListingState) {
        if (aiListingState is AiTaskState.Success) {
            val draft = aiListingState.data
            title = draft.title
            description = draft.description
            category = draft.category
            brand = draft.brand
            color = draft.color
            condition = draft.condition
            priceText = if (draft.category == MarketplaceCategory.FREECYCLE) "0" else String.format("%.2f", draft.suggestedPriceUsd)
            retailText = String.format("%.2f", draft.originalRetailUsd)
            priceReasoning = draft.priceReasoning
            co2SavedKg = draft.co2SavedKg
            waterSavedLiters = draft.waterSavedLiters
            aiVerified = true
            if (imageKey.isBlank()) {
                imageKey = defaultImageKeyForCategory(draft.category)
            }
        }
    }

    LaunchedEffect(aiBackgroundState) {
        if (aiBackgroundState is AiTaskState.Success) {
            selectedBitmap = aiBackgroundState.data.bitmap
            photoToUpload = aiBackgroundState.data.bitmap
            existingImageUrl = ""
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            decodeBitmapFromUri(context, uri)?.let { bmp ->
                selectedBitmap = bmp
                photoToUpload = bmp
                existingImageUrl = ""
                imageKey = defaultImageKeyForCategory(category)
                onResetAi()
                onAnalyzePhoto(bmp)
            }
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column {
                Text(
                    text = "1-Photo AI Auto-Listing",
                    style = MaterialTheme.typography.headlineMedium
                )
                Text(
                    text = "0% seller fees • AI detects brand, grade, smart price & eco impact",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val bmp = selectedBitmap
                    val savedUrl = existingImageUrl
                    if (bmp != null) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Selected item photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .clip(MaterialTheme.shapes.medium)
                        )
                    } else if (savedUrl.startsWith("http")) {
                        AsyncImage(
                            model = savedUrl,
                            contentDescription = "Saved item photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .clip(MaterialTheme.shapes.medium)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(MaterialTheme.shapes.medium)
                                .clickable {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = Icons.Filled.AddPhotoAlternate,
                                    contentDescription = "Pick item photo",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(40.dp)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Tap to pick 1 photo from device",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("sell_pick_photo_button")
                        ) {
                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Device Photo")
                        }
                        Button(
                            onClick = {
                                selectedBitmap?.let(onAnalyzePhoto)
                            },
                            enabled = selectedBitmap != null && aiListingState !is AiTaskState.Loading,
                            modifier = Modifier
                                .weight(1.1f)
                                .testTag("sell_ai_analyze_button")
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Auto-List AI")
                        }
                    }

                    Text(
                        text = "Quick test with studio photos (runs live Gemini Vision):",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StudioSampleChip(
                            resId = R.drawable.img_sample_jacket_1797331997873,
                            label = "Chore Jacket",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                imageKey = "sample_jacket"
                                photoToUpload = null
                                existingImageUrl = ""
                                decodeSampleBitmap(context, "sample_jacket")?.let { b ->
                                    selectedBitmap = b
                                    onAnalyzePhoto(b)
                                }
                            }
                        )
                        StudioSampleChip(
                            resId = R.drawable.img_sample_tech_1797331998470,
                            label = "Headphones",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                imageKey = "sample_tech"
                                photoToUpload = null
                                existingImageUrl = ""
                                decodeSampleBitmap(context, "sample_tech")?.let { b ->
                                    selectedBitmap = b
                                    onAnalyzePhoto(b)
                                }
                            }
                        )
                        StudioSampleChip(
                            resId = R.drawable.img_sample_bakery_1797331997531,
                            label = "Bakery Bag",
                            modifier = Modifier.weight(1f),
                            onClick = {
                                imageKey = "sample_bakery"
                                photoToUpload = null
                                existingImageUrl = ""
                                decodeSampleBitmap(context, "sample_bakery")?.let { b ->
                                    selectedBitmap = b
                                    onAnalyzePhoto(b)
                                }
                            }
                        )
                    }

                    if (selectedBitmap != null) {
                        OutlinedButton(
                            onClick = { selectedBitmap?.let(onCleanBackground) },
                            enabled = aiBackgroundState !is AiTaskState.Loading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sell_clean_background_button")
                        ) {
                            if (aiBackgroundState is AiTaskState.Loading) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Cleaning background (may take 30-60s)...")
                            } else {
                                Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("AI Background Cleanup (Studio Backdrop)")
                            }
                        }
                    }

                    when (aiListingState) {
                        is AiTaskState.Loading -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text(
                                    text = "Detecting category, brand, condition & smart resale price...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        is AiTaskState.Success -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "AI Auto-List & Smart Price Estimator applied!",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        is AiTaskState.Error -> {
                            Text(
                                text = aiListingState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        AiTaskState.Idle -> Unit
                    }

                    if (aiBackgroundState is AiTaskState.Error) {
                        Text(
                            text = aiBackgroundState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            if (priceReasoning != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.medium
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Eco,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Column {
                            Text(
                                text = "Smart Price Estimator: ${formatUsd(priceText.toDoubleOrNull() ?: 0.0)}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = priceReasoning ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            Text(
                text = "Listing Details",
                style = MaterialTheme.typography.titleMedium
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MarketplaceCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = {
                            category = cat
                            if (cat == MarketplaceCategory.FREECYCLE) {
                                priceText = "0"
                                condition = ItemCondition.FREE_SHARE
                            }
                            co2SavedKg = cat.defaultCo2Kg
                            waterSavedLiters = cat.defaultWaterLiters
                        },
                        label = { Text(cat.shortLabel) }
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sell_title_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = brand,
                    onValueChange = { brand = it },
                    label = { Text("Brand") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = color,
                    onValueChange = { color = it },
                    label = { Text("Color") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ItemCondition.entries.forEach { cond ->
                    FilterChip(
                        selected = condition == cond,
                        onClick = { condition = cond },
                        label = { Text(cond.badgeText) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text("Listing Price (USD)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    enabled = category != MarketplaceCategory.FREECYCLE,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sell_price_input")
                )
                OutlinedTextField(
                    value = retailText,
                    onValueChange = { retailText = it },
                    label = { Text("Orig. Retail (USD)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description") },
                minLines = 3,
                maxLines = 5,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sell_description_input")
            )

            OutlinedTextField(
                value = meetupSpot,
                onValueChange = { meetupSpot = it },
                label = { Text("Preferred Safe Meetup Spot") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                ),
                shape = MaterialTheme.shapes.medium
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Promoted Listing (\"Bump\")",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Boost to top of local search feeds for 48 hours",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = bumpListing,
                        onCheckedChange = { bumpListing = it }
                    )
                }
            }

            Button(
                onClick = {
                    val price = if (category == MarketplaceCategory.FREECYCLE) 0.0 else priceText.toDoubleOrNull() ?: 0.0
                    val retail = (retailText.toDoubleOrNull() ?: (price * 2.0)).coerceAtLeast(price)
                    onPublishListing(
                        title,
                        description,
                        category,
                        brand,
                        color,
                        condition,
                        price,
                        retail,
                        co2SavedKg,
                        waterSavedLiters,
                        meetupSpot,
                        imageKey.ifBlank { defaultImageKeyForCategory(category) },
                        aiVerified,
                        bumpListing,
                        wardrobeItemId,
                        photoToUpload,
                        existingImageUrl
                    )
                },
                enabled = !isBusy && title.trim().length >= 2 && description.trim().length >= 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("publish_listing_button")
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Publish Free (0% Seller Fee)")
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StudioSampleChip(
    resId: Int,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = MaterialTheme.shapes.small
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(id = resId),
                contentDescription = label,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(vertical = 5.dp)
            )
        }
    }
}
