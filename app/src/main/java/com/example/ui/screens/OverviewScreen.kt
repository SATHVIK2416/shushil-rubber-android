package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.PrecisionManufacturing
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.OrderStatus
import com.example.data.ProductionEntryEntity
import com.example.data.SupplierOrderEntity
import com.example.ui.components.KpiTile
import com.example.ui.components.MonoBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.BlueprintNavy
import com.example.ui.theme.CobaltBright
import com.example.ui.theme.IndustrialTeal
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.PolymerAmber
import com.example.ui.theme.PolymerAmberBright
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusHealthy
import com.example.ui.theme.StatusHealthyBg
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.viewmodel.DashboardStats
import java.util.Locale

@Composable
fun OverviewScreen(
    stats: DashboardStats,
    recentProduction: List<ProductionEntryEntity>,
    activeOrders: List<SupplierOrderEntity>,
    onNavigateTab: (Int) -> Unit,
    onQuickImportExcel: () -> Unit,
    onQuickAddComponent: () -> Unit,
    onQuickLogProduction: () -> Unit,
    onQuickExportReport: () -> Unit,
    onDesk: (Desk) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Hero Blueprint Operations Card
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = BlueprintNavy),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 216.dp)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_blueprint_hero_1797236223576),
                        contentDescription = "Shushil Rubber blueprint operations banner",
                        contentScale = ContentScale.Crop,
                        alpha = 0.55f,
                        modifier = Modifier.matchParentSize()
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        BlueprintNavy.copy(alpha = 0.96f),
                                        BlueprintNavy.copy(alpha = 0.72f),
                                        BlueprintNavy.copy(alpha = 0.35f)
                                    )
                                )
                            )
                    )
                    Column(
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            StatusPill(
                                label = "CLOUD SYNC LIVE",
                                containerColor = StatusHealthy.copy(alpha = 0.22f),
                                contentColor = Color(0xFF6EE7B7)
                            )
                            MonoBadge(
                                text = "${stats.totalComponents} DRG PARTS",
                                containerColor = Color.White.copy(alpha = 0.14f),
                                contentColor = Color.White
                            )
                        }

                        Column {
                            Text(
                                text = "${(stats.todayProducedUnits - stats.todayRejectedUnits).coerceAtLeast(0)} good pieces",
                                style = MaterialTheme.typography.headlineLarge,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${stats.todayRejectedUnits} rejected   •   ${stats.lowStockPlastics.size} low grades   •   ${stats.delayedOrdersCount} delayed orders",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFCBD5E1),
                                maxLines = 2
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onQuickImportExcel,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PolymerAmberBright,
                                    contentColor = BlueprintNavy
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("overview_import_excel_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FileUpload,
                                    contentDescription = "Import Excel",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Import Excel", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = onQuickLogProduction,
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("overview_log_production_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PrecisionManufacturing,
                                    contentDescription = "Log run",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Log Run")
                            }
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onDesk(Desk.PLAN) }, modifier = Modifier.weight(1f)) {
                        Text("Plan & buy")
                    }
                    FilledTonalButton(onClick = { onDesk(Desk.REPORT) }, modifier = Modifier.weight(1f)) {
                        Text("Performance")
                    }
                }
                OutlinedButton(onClick = { onDesk(Desk.TEAM) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Team access & shared drawings")
                }
            }
        }

        // 2x2 KPI Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    KpiTile(
                        title = "Today's Output",
                        value = "${stats.todayProducedUnits} pcs",
                        subtitle = if (stats.todayProducedUnits > 0) {
                            "${String.format(Locale.US, "%.1f", stats.todayPlasticUsedKg)} kg used"
                        } else "No runs logged today",
                        icon = Icons.Default.PrecisionManufacturing,
                        accentColor = PolymerAmber,
                        onClick = { onNavigateTab(3) },
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        title = "Plastic Stock",
                        value = "${String.format(Locale.US, "%.1f", stats.totalPlasticStockKg)} kg",
                        subtitle = "${stats.totalPlasticTypes} saved grades",
                        icon = Icons.Default.Inventory2,
                        accentColor = CobaltBright,
                        onClick = { onNavigateTab(2) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    KpiTile(
                        title = "Component DRGs",
                        value = "${stats.totalComponents}",
                        subtitle = "${stats.multiPlasticComponents} multi-plastic combos",
                        icon = Icons.Default.Architecture,
                        accentColor = IndustrialTeal,
                        onClick = { onNavigateTab(1) },
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        title = "Open Orders",
                        value = "${stats.openOrdersCount}",
                        subtitle = "${stats.totalSuppliers} suppliers listed",
                        icon = Icons.Default.LocalShipping,
                        accentColor = if (stats.delayedOrdersCount > 0) StatusDanger else StatusHealthy,
                        onClick = { onNavigateTab(4) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Quick Action Bar
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                FilledTonalButton(
                    onClick = onQuickAddComponent,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("overview_add_component_button")
                ) {
                    Icon(Icons.Default.AddCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("New Component", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                FilledTonalButton(
                    onClick = onQuickExportReport,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("overview_export_report_button")
                ) {
                    Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Export Report", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // Low-Stock Polymer Alerts
        if (stats.lowStockPlastics.isNotEmpty()) {
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = "Low stock warning",
                                tint = StatusWarning,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Low Plastic Stock (${stats.lowStockPlastics.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        stats.lowStockPlastics.take(4).forEach { plastic ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 5.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = plastic.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${String.format(Locale.US, "%.1f", plastic.stockKg)} kg left  •  Min ${String.format(Locale.US, "%.0f", plastic.minThresholdKg)} kg",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StatusDanger
                                    )
                                }
                                OutlinedButton(
                                    onClick = { onDesk(Desk.PLAN) },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Text("Plan", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Recent Daily Production Runs
        item {
            SectionHeader(
                title = "Recent Production Runs",
                subtitle = "Latest output logged against component DRGs",
                actionLabel = "View All",
                onAction = { onNavigateTab(3) }
            )
        }

        if (recentProduction.isEmpty()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No daily production logged yet. Add components or import your Excel list, then log runs here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(recentProduction.take(4).size) { idx ->
                val run = recentProduction[idx]
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MonoBadge(text = run.drgNumber)
                                Text(
                                    text = "${run.dateIso} • ${run.shift}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = run.componentName,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${run.sizeSpec}  •  ${run.plasticComboSummary}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${run.quantityProduced} pcs",
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${String.format(Locale.US, "%.1f", run.plasticUsedKg)} kg",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Active Supplier Orders
        item {
            SectionHeader(
                title = "Active Supplier Orders",
                subtitle = "Pending & in-transit polymer shipments",
                actionLabel = "Manage",
                onAction = { onNavigateTab(4) }
            )
        }

        if (activeOrders.isEmpty()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No open supplier orders. Track polymer POs in the Suppliers tab.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(activeOrders.take(3).size) { idx ->
                val order = activeOrders[idx]
                val (pillBg, pillFg) = orderStatusColors(order.status)
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MonoBadge(text = order.poNumber)
                                StatusPill(label = order.status, containerColor = pillBg, contentColor = pillFg)
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${order.plasticName}  •  ${String.format(Locale.US, "%.1f", order.quantityKg)} kg",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "${order.supplierName}  •  ETA ${order.expectedDateIso}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}

fun orderStatusColors(status: String): Pair<Color, Color> = when (status) {
    OrderStatus.RECEIVED -> StatusHealthyBg to StatusHealthy
    OrderStatus.IN_TRANSIT -> StatusInfoBg to StatusInfo
    OrderStatus.DELAYED -> StatusDangerBg to StatusDanger
    OrderStatus.CANCELLED -> Color(0xFFE2E8F0) to Color(0xFF475569)
    else -> StatusWarningBg to StatusWarning
}
