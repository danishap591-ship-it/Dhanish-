package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.util.BackupSerializer
import com.example.util.DateFormats
import com.example.util.TradeLedgerBackupData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun BackupRestoreSection(
    onGenerateBackupJson: suspend () -> String,
    onGenerateSalesCsv: suspend () -> String,
    onGenerateStaffSalaryCsv: suspend () -> String,
    onRestoreBackup: (TradeLedgerBackupData, onDone: () -> Unit) -> Unit,
    onFeedbackMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingRestore by remember { mutableStateOf<TradeLedgerBackupData?>(null) }
    var isBusy by remember { mutableStateOf(false) }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isBusy = true
            try {
                val json = withContext(Dispatchers.IO) { onGenerateBackupJson() }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                        it.write(json)
                    } ?: error("Unable to open destination file")
                }
                onFeedbackMessage("Full JSON backup exported")
            } catch (e: Exception) {
                onFeedbackMessage("Export failed: ${e.localizedMessage ?: "Unknown error"}")
            } finally {
                isBusy = false
            }
        }
    }

    val exportSalesCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isBusy = true
            try {
                val csv = withContext(Dispatchers.IO) { onGenerateSalesCsv() }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                        it.write(csv)
                    } ?: error("Unable to open destination file")
                }
                onFeedbackMessage("Invoices & sales CSV exported")
            } catch (e: Exception) {
                onFeedbackMessage("CSV export failed: ${e.localizedMessage ?: "Unknown error"}")
            } finally {
                isBusy = false
            }
        }
    }

    val exportStaffCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isBusy = true
            try {
                val csv = withContext(Dispatchers.IO) { onGenerateStaffSalaryCsv() }
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                        it.write(csv)
                    } ?: error("Unable to open destination file")
                }
                onFeedbackMessage("Staff salary CSV exported")
            } catch (e: Exception) {
                onFeedbackMessage("CSV export failed: ${e.localizedMessage ?: "Unknown error"}")
            } finally {
                isBusy = false
            }
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isBusy = true
            try {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                        it.readText()
                    } ?: error("Unable to read selected file")
                }
                val parsed = BackupSerializer.parseJsonString(text)
                pendingRestore = parsed
            } catch (e: Exception) {
                onFeedbackMessage("Invalid backup file: ${e.localizedMessage ?: "Parse error"}")
            } finally {
                isBusy = false
            }
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Backup & Restore",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "Save a full JSON backup to restore anytime, or export CSV spreadsheets for invoices and staff salaries.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Button(
                onClick = {
                    val fileName = "tradeledger_backup_${DateFormats.todayKey()}.json"
                    exportJsonLauncher.launch(fileName)
                },
                enabled = !isBusy,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("export_json_backup_button")
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Export JSON (Full Backup)", textAlign = TextAlign.Center)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val fileName = "tradeledger_sales_${DateFormats.todayKey()}.csv"
                        exportSalesCsvLauncher.launch(fileName)
                    },
                    enabled = !isBusy,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("export_sales_csv_button")
                ) {
                    Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sales CSV", textAlign = TextAlign.Center)
                }

                OutlinedButton(
                    onClick = {
                        val fileName = "tradeledger_staff_salary_${DateFormats.todayKey()}.csv"
                        exportStaffCsvLauncher.launch(fileName)
                    },
                    enabled = !isBusy,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("export_salary_csv_button")
                ) {
                    Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Salary CSV", textAlign = TextAlign.Center)
                }
            }

            OutlinedButton(
                onClick = {
                    importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                },
                enabled = !isBusy,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("import_json_restore_button")
            ) {
                Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Import JSON (Restore Backup)", textAlign = TextAlign.Center)
            }
        }
    }

    pendingRestore?.let { backup ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text("Restore Backup?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Shop: ${backup.shopProfile.businessName}",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Exported: ${DateFormats.formatDateTime(backup.exportedAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "• ${backup.invoices.size} invoices\n• ${backup.catalogItems.size} catalog items\n• ${backup.staffWithPayments.size} staff members",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "Restoring will replace all current local data on this device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val toRestore = backup
                        pendingRestore = null
                        onRestoreBackup(toRestore) {
                            onFeedbackMessage("Backup restored successfully")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("confirm_restore_backup_button")
                ) {
                    Text("Restore")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestore = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
