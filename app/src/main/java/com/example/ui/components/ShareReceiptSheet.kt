package com.example.ui.components

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TextSnippet
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.InvoiceWithDetails
import com.example.data.ShopProfileEntity
import com.example.util.MoneyFormat
import com.example.util.ReceiptImageGenerator
import com.example.util.ReceiptShareFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareReceiptSheet(
    details: InvoiceWithDetails,
    shopProfile: ShopProfileEntity,
    onDismiss: () -> Unit,
    onFeedbackMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val inv = details.invoice
    val currency = shopProfile.currencySymbol.ifBlank { "₹" }

    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isRenderingPreview by remember { mutableStateOf(true) }
    var isProcessingAction by remember { mutableStateOf(false) }

    LaunchedEffect(details, shopProfile) {
        isRenderingPreview = true
        val generated = withContext(Dispatchers.Default) {
            ReceiptImageGenerator.renderReceiptBitmap(details, shopProfile)
        }
        val old = previewBitmap
        previewBitmap = generated
        if (old != null && old != generated && !old.isRecycled) {
            old.recycle()
        }
        isRenderingPreview = false
    }

    DisposableEffect(Unit) {
        onDispose {
            previewBitmap?.let { bmp ->
                if (!bmp.isRecycled) {
                    bmp.recycle()
                }
            }
            previewBitmap = null
        }
    }

    val downloadPngLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { targetUri ->
        if (targetUri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isProcessingAction = true
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(targetUri)?.use { stream ->
                        ReceiptImageGenerator.writeReceiptPngToStream(stream, details, shopProfile)
                    } ?: error("Could not open file location")
                }
            }
            isProcessingAction = false
            result.onSuccess {
                onFeedbackMessage("Receipt PNG saved")
                onDismiss()
            }.onFailure { err ->
                onFeedbackMessage(err.localizedMessage ?: "Failed to save receipt PNG")
            }
        }
    }

    val triggerDownloadFallback: () -> Unit = {
        downloadPngLauncher.launch(ReceiptImageGenerator.suggestedFileName(inv.invoiceNumber))
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Share Receipt",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "${inv.invoiceNumber} • ${ReceiptImageGenerator.paymentStatusLabel(inv.paymentStatus)} • ${ReceiptImageGenerator.paymentModeSummary(details)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 200.dp, max = 380.dp),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                val bmp = previewBitmap
                if (isRenderingPreview || bmp == null || bmp.isRecycled) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(30.dp))
                            Text(
                                text = "Preparing receipt PNG...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(8.dp)
                    ) {
                        val aspect = bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Receipt bill image preview for ${inv.invoiceNumber}",
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(aspect)
                        )
                    }
                }
            }

            Button(
                onClick = {
                    if (isProcessingAction) return@Button
                    scope.launch {
                        isProcessingAction = true
                        val shareSetup = runCatching {
                            withContext(Dispatchers.IO) {
                                val file = ReceiptImageGenerator.writeReceiptPngToCache(
                                    context = context,
                                    details = details,
                                    profile = shopProfile
                                )
                                ReceiptImageGenerator.getShareUriForFile(context, file)
                            }
                        }
                        isProcessingAction = false

                        shareSetup.onSuccess { contentUri ->
                            val caption = "${shopProfile.businessName} • ${inv.invoiceNumber} • ${MoneyFormat.format(inv.totalAmount, currency)}"
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "image/png"
                                putExtra(Intent.EXTRA_STREAM, contentUri)
                                putExtra(Intent.EXTRA_SUBJECT, "${inv.headerTitle} ${inv.invoiceNumber} - ${shopProfile.businessName}")
                                putExtra(Intent.EXTRA_TEXT, caption)
                                clipData = ClipData.newRawUri("Receipt PNG", contentUri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            if (sendIntent.resolveActivity(context.packageManager) != null) {
                                try {
                                    context.startActivity(Intent.createChooser(sendIntent, "Share Receipt Image"))
                                    onDismiss()
                                } catch (_: ActivityNotFoundException) {
                                    onFeedbackMessage("No sharing app found — choose a folder to save PNG")
                                    triggerDownloadFallback()
                                }
                            } else {
                                onFeedbackMessage("Share sheet unavailable — choose a folder to save PNG")
                                triggerDownloadFallback()
                            }
                        }.onFailure { err ->
                            onFeedbackMessage(err.localizedMessage ?: "Could not prepare receipt image")
                        }
                    }
                },
                enabled = !isProcessingAction && !isRenderingPreview,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("share_receipt_image_button")
            ) {
                if (isProcessingAction) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Preparing PNG...")
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Share Receipt Image (PNG)")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        if (!isProcessingAction) {
                            triggerDownloadFallback()
                        }
                    },
                    enabled = !isProcessingAction,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("download_receipt_png_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Download PNG", maxLines = 1)
                }

                OutlinedButton(
                    onClick = {
                        val text = ReceiptShareFormatter.formatInvoiceText(details, shopProfile)
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "${inv.headerTitle} ${inv.invoiceNumber} - ${shopProfile.businessName}")
                            putExtra(Intent.EXTRA_TEXT, text)
                        }
                        if (sendIntent.resolveActivity(context.packageManager) != null) {
                            try {
                                context.startActivity(Intent.createChooser(sendIntent, "Share Receipt Text"))
                                onDismiss()
                            } catch (_: ActivityNotFoundException) {
                                onFeedbackMessage("No text sharing app available")
                            }
                        } else {
                            onFeedbackMessage("No text sharing app available")
                        }
                    },
                    enabled = !isProcessingAction,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("share_receipt_text_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.TextSnippet,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share Text", maxLines = 1)
                }
            }
        }
    }
}
