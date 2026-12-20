package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ExcelInterop
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusHealthy
import com.example.ui.theme.StatusHealthyBg

@Composable
fun ExcelImportDialog(
    onPickFile: () -> Unit,
    onImportPastedText: (String) -> Unit,
    onSaveTemplate: () -> Unit,
    onDismiss: () -> Unit
) {
    var pastedText by remember { mutableStateOf("") }

    val previewRows = remember(pastedText) {
        if (pastedText.isBlank()) emptyList()
        else ExcelInterop.parseComponentsFromText(pastedText).getOrDefault(emptyList())
    }
    val detectedPlasticsCount = remember(previewRows) {
        previewRows.flatMap { it.plastics }.map { it.name.lowercase() }.distinct().size
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Import Excel / CSV",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close import dialog")
                    }
                }

                Text(
                    text = "Import your Shushil Rubber component list from an Excel (.xlsx) or CSV file, or paste rows copied straight from Excel / Google Sheets. New plastic types & 2+ plastic combos are auto-saved.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Option 1: Pick .xlsx or .csv file from device
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = onPickFile,
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("pick_excel_file_button")
                    ) {
                        Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pick .xlsx / .csv")
                    }
                    OutlinedButton(
                        onClick = onSaveTemplate,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("save_excel_template_button")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Template")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Option 2: Direct Copy-Paste from Excel / Sheets
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.ContentPaste,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Or Paste Rows From Excel / CSV",
                        style = MaterialTheme.typography.titleSmall
                    )
                }

                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Supports both formats:\n1) Shushil BOM: Component, Component Weight (kg/pc), Raw Material, KG per Piece, Note\n2) Single-Row: Component Name, DRG Number, Size, Plastic Combo, Weight (kg/pc)",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                OutlinedTextField(
                    value = pastedText,
                    onValueChange = { pastedText = it },
                    placeholder = {
                        Text("Paste copied Excel cells or CSV lines here...")
                    },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("paste_excel_input")
                )

                if (previewRows.isNotEmpty()) {
                    StatusPill(
                        label = "READY: ${previewRows.size} DRG PART(S) • $detectedPlasticsCount PLASTIC TYPE(S)",
                        containerColor = StatusHealthyBg,
                        contentColor = StatusHealthy
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = { onImportPastedText(pastedText) },
                        enabled = previewRows.isNotEmpty(),
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("import_pasted_excel_button")
                    ) {
                        Text(
                            text = if (previewRows.isNotEmpty()) "Import ${previewRows.size} Parts" else "Import Pasted",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
