package com.example.data

import android.content.Context
import android.net.Uri
import android.util.Xml
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ParsedPlasticRatio(
    val name: String,
    val ratioPercent: Double
)

data class ImportedComponentRow(
    val name: String,
    val drgNumber: String,
    val sizeSpec: String,
    val plastics: List<ParsedPlasticRatio>,
    val unitWeightGrams: Double = 0.0,
    val revision: String = "Rev 01",
    val toleranceSpec: String = "±0.10 mm",
    val drawingNotes: String = "",
    val targetDailyQty: Int = 0
)

object ExcelInterop {

    /**
     * Parses either a real .xlsx Excel workbook or a .csv/.tsv spreadsheet from a SAF Uri.
     */
    suspend fun parseComponentsFromUri(
        context: Context,
        uri: Uri
    ): Result<List<ImportedComponentRow>> = withContext(Dispatchers.IO) {
        runCatching {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: error("Could not read selected file")
            if (rawBytes.isEmpty()) error("Selected file is empty")

            val isZipXlsx = rawBytes.size >= 4 &&
                rawBytes[0] == 0x50.toByte() &&
                rawBytes[1] == 0x4B.toByte()

            val grid: List<List<String>> = if (isZipXlsx) {
                readXlsxFirstSheet(ByteArrayInputStream(rawBytes))
            } else {
                readCsvRows(ByteArrayInputStream(rawBytes))
            }
            parseGridToRows(grid)
        }
    }

    /**
     * Parses rows copied directly from Microsoft Excel, Google Sheets, or CSV text.
     */
    fun parseComponentsFromText(rawText: String): Result<List<ImportedComponentRow>> = runCatching {
        if (rawText.isBlank()) error("Paste your Excel or CSV rows first")
        val grid = readCsvRows(ByteArrayInputStream(rawText.toByteArray(Charsets.UTF_8)))
        parseGridToRows(grid)
    }

    private fun parseGridToRows(grid: List<List<String>>): List<ImportedComponentRow> {
        if (grid.isEmpty()) {
            error("No rows found in spreadsheet")
        }

        // Find the header row (some sheets like 4401 have a title banner row before the actual column headers)
        val headerRowIdx = grid.indexOfFirst { row ->
            val lower = row.map { it.trim().lowercase(Locale.US) }
            val hits = lower.count { cell ->
                cell.contains("component") || cell.contains("raw material") || cell.contains("drg") ||
                    cell.contains("weight") || cell.contains("kg per piece") || cell.contains("plastic") ||
                    cell.contains("size")
            }
            hits >= 2
        }

        val hasHeader = headerRowIdx >= 0
        val headers = if (hasHeader) grid[headerRowIdx].map { it.trim().lowercase(Locale.US) } else emptyList()
        val dataStartRow = if (hasHeader) headerRowIdx + 1 else 0

        if (dataStartRow >= grid.size) {
            error("File needs at least one component data row below the header")
        }

        fun col(vararg aliases: String): Int {
            for (alias in aliases) {
                val exact = headers.indexOfFirst { it == alias }
                if (exact >= 0) return exact
            }
            for (alias in aliases) {
                val partial = headers.indexOfFirst { it.contains(alias) }
                if (partial >= 0) return partial
            }
            return -1
        }

        val nameCol = col("component name", "part name", "component", "part", "item", "name", "description")
        val drgCol = col("drg no", "drg number", "drawing no", "drawing number", "drg", "drawing", "part no", "code")
        val sizeCol = col("size", "size spec", "dimensions", "dimension", "spec", "od")
        val plastic1Col = col("raw material", "plastic combo", "plastic type", "plastic 1", "primary plastic", "plastic", "material", "polymer", "resin", "compound")
        val plastic2Col = col("plastic 2", "secondary plastic", "second plastic", "combo plastic")
        val weightCol = col("component weight", "weight (kg/pc)", "weight kg", "unit weight", "weight (g)", "weight g", "weight", "grams", "wt")
        val kgPerPieceCol = col("kg per piece", "kg/pc", "material kg")
        val revCol = col("revision", "rev")
        val tolCol = col("tolerance", "tol")
        val notesCol = col("drawing notes", "note", "notes", "remarks", "instructions")
        val targetCol = col("target daily qty", "daily target", "target", "target qty")

        val weightHeaderIsKg = weightCol in headers.indices && headers[weightCol].contains("kg")
        val isMultiRowBomFormat = hasHeader &&
            headers.any { it.contains("raw material") } &&
            (kgPerPieceCol >= 0 || weightHeaderIsKg)

        val effNameCol = if (nameCol >= 0) nameCol else 0
        val effDrgCol = if (drgCol >= 0) drgCol else if (!isMultiRowBomFormat) 1 else -1
        val effSizeCol = if (sizeCol >= 0) sizeCol else if (!isMultiRowBomFormat) 2 else -1
        val effPlastic1Col = if (plastic1Col >= 0) plastic1Col else 3
        val effWeightCol = if (weightCol >= 0) weightCol else if (!hasHeader) 4 else -1
        val effNotesCol = if (notesCol >= 0) notesCol else if (!hasHeader) 5 else -1

        if (isMultiRowBomFormat) {
            data class RawBomLine(
                val name: String,
                val drg: String,
                val size: String,
                val compWeightKg: Double,
                val rawMaterial: String,
                val matKgPerPiece: Double,
                val notes: String
            )

            val grouped = linkedMapOf<String, MutableList<RawBomLine>>()
            for (r in dataStartRow until grid.size) {
                val line = grid[r]
                if (line.all { it.isBlank() }) continue
                fun cell(idx: Int): String = if (idx in line.indices) line[idx].trim() else ""

                val name = cell(effNameCol)
                if (name.isBlank()) continue
                val drg = cell(effDrgCol)
                val size = cell(effSizeCol)
                val wtKg = cell(effWeightCol).replace(Regex("[^0-9.]"), "").toDoubleOrNull() ?: 0.0
                val rawMat = cell(effPlastic1Col)
                val matKg = cell(kgPerPieceCol).replace(Regex("[^0-9.]"), "").toDoubleOrNull() ?: 0.0
                val note = cell(effNotesCol)

                val key = if (drg.isNotBlank()) {
                    "DRG:${drg.lowercase(Locale.US)}"
                } else {
                    "${name.lowercase(Locale.US)}|${String.format(Locale.US, "%.6f", wtKg)}"
                }
                grouped.getOrPut(key) { mutableListOf() }.add(
                    RawBomLine(name, drg, size, wtKg, rawMat, matKg, note)
                )
            }

            return grouped.values.mapIndexed { idx, lines ->
                val first = lines.first()
                val totalWtKg = first.compWeightKg.takeIf { it > 0.0 }
                    ?: lines.sumOf { it.matKgPerPiece }
                val totalMatKg = lines.sumOf { it.matKgPerPiece }
                val validMats = lines.filter { it.rawMaterial.isNotBlank() }
                val plastics = validMats.map { item ->
                    val pct = when {
                        totalMatKg > 0.0 && item.matKgPerPiece > 0.0 -> (item.matKgPerPiece / totalMatKg) * 100.0
                        validMats.isNotEmpty() -> 100.0 / validMats.size
                        else -> 100.0
                    }
                    ParsedPlasticRatio(item.rawMaterial, pct)
                }
                val effSize = first.size.ifBlank {
                    if (totalWtKg > 0.0) {
                        String.format(Locale.US, "%.2fg", totalWtKg * 1000.0)
                    } else "Standard"
                }
                ImportedComponentRow(
                    name = first.name,
                    drgNumber = first.drg.ifBlank { "DRG-IMP-${idx + 1}" },
                    sizeSpec = effSize,
                    plastics = plastics,
                    unitWeightGrams = totalWtKg * 1000.0,
                    drawingNotes = lines.map { it.notes }.filter { it.isNotBlank() }.distinct().joinToString("; ")
                )
            }
        }

        val rows = mutableListOf<ImportedComponentRow>()
        for (r in dataStartRow until grid.size) {
            val line = grid[r]
            if (line.all { it.isBlank() }) continue

            fun cell(idx: Int): String = if (idx in line.indices) line[idx].trim() else ""

            val name = cell(effNameCol)
            val drg = cell(effDrgCol)
            if (name.isBlank() && drg.isBlank()) continue

            val size = cell(effSizeCol)
            val p1Raw = cell(effPlastic1Col)
            val p2Raw = if (plastic2Col >= 0) cell(plastic2Col) else ""
            val plastics = parsePlasticComboText(p1Raw, p2Raw)

            val weightStr = cell(effWeightCol).replace(Regex("[^0-9.]"), "")
            val parsedWeight = weightStr.toDoubleOrNull() ?: 0.0
            val weightGrams = if (weightHeaderIsKg) parsedWeight * 1000.0 else parsedWeight
            val targetStr = cell(targetCol).replace(Regex("[^0-9]"), "")
            val target = targetStr.toIntOrNull() ?: 0

            rows.add(
                ImportedComponentRow(
                    name = name,
                    drgNumber = drg,
                    sizeSpec = size,
                    plastics = plastics,
                    unitWeightGrams = weightGrams,
                    revision = cell(revCol).ifBlank { "Rev 01" },
                    toleranceSpec = cell(tolCol).ifBlank { "±0.10 mm" },
                    drawingNotes = cell(effNotesCol),
                    targetDailyQty = target
                )
            )
        }
        return rows
    }

    /**
     * Parses strings like:
     * - "EPDM 70" -> [EPDM 70 (100%)]
     * - "EPDM + Nylon 66" -> [EPDM (50%), Nylon 66 (50%)]
     * - "60% ABS + 40% TPU" -> [ABS (60%), TPU (40%)]
     * - primary="ABS", secondary="PVC" -> [ABS (50%), PVC (50%)]
     */
    fun parsePlasticComboText(primary: String, secondary: String = ""): List<ParsedPlasticRatio> {
        val combined = listOf(primary.trim(), secondary.trim())
            .filter { it.isNotEmpty() }
            .joinToString(" + ")
        if (combined.isBlank()) return emptyList()

        val tokens = combined.split(Regex("\\s*[+&/,]\\s*"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        if (tokens.isEmpty()) return emptyList()

        val pctRegex = Regex("^(\\d+(?:\\.\\d+)?)\\s*%\\s*(.+)$")
        val trailingPctRegex = Regex("^(.+?)\\s*\\(?(\\d+(?:\\.\\d+)?)\\s*%\\)?$")

        val explicit = mutableListOf<Pair<String, Double?>>()
        for (token in tokens) {
            val m1 = pctRegex.matchEntire(token)
            val m2 = trailingPctRegex.matchEntire(token)
            when {
                m1 != null -> explicit.add(m1.groupValues[2].trim() to m1.groupValues[1].toDoubleOrNull())
                m2 != null -> explicit.add(m2.groupValues[1].trim() to m2.groupValues[2].toDoubleOrNull())
                else -> explicit.add(token to null)
            }
        }

        val assignedSum = explicit.mapNotNull { it.second }.sum()
        val unassignedCount = explicit.count { it.second == null }
        val defaultShare = if (unassignedCount > 0) {
            ((100.0 - assignedSum).coerceAtLeast(0.0) / unassignedCount).let {
                if (it <= 0.0) 100.0 / explicit.size else it
            }
        } else 0.0

        return explicit.mapNotNull { (pName, pct) ->
            val clean = pName.trim()
            if (clean.isEmpty()) null else ParsedPlasticRatio(clean, pct ?: defaultShare)
        }
    }

    private fun readCsvRows(input: InputStream): List<List<String>> {
        val reader = BufferedReader(InputStreamReader(input, Charsets.UTF_8))
        val rows = mutableListOf<List<String>>()
        var firstLine = true
        reader.forEachLine { rawLine ->
            val line = if (firstLine) {
                firstLine = false
                rawLine.removePrefix("\uFEFF")
            } else rawLine
            if (line.isBlank()) return@forEachLine
            val delimiter = if (line.contains('\t')) '\t' else ','
            rows.add(parseCsvLine(line, delimiter))
        }
        return rows
    }

    private fun parseCsvLine(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                c == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                c == delimiter && !inQuotes -> {
                    result.add(current.toString())
                    current.clear()
                }
                else -> current.append(c)
            }
            i++
        }
        result.add(current.toString())
        return result
    }

    private fun readXlsxFirstSheet(input: InputStream): List<List<String>> {
        var sharedStringsXml: ByteArray? = null
        var firstSheetXml: ByteArray? = null
        val sheetCandidates = mutableListOf<Pair<String, ByteArray>>()

        ZipInputStream(BufferedInputStream(input)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val name = entry.name.lowercase(Locale.US)
                when {
                    name == "xl/sharedstrings.xml" -> sharedStringsXml = zis.readBytes()
                    name == "xl/worksheets/sheet1.xml" -> firstSheetXml = zis.readBytes()
                    name.startsWith("xl/worksheets/sheet") && name.endsWith(".xml") -> {
                        sheetCandidates.add(name to zis.readBytes())
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val sheetBytes = firstSheetXml ?: sheetCandidates.sortedBy { it.first }.firstOrNull()?.second
            ?: error("No worksheet found inside Excel file")

        val sharedStrings = sharedStringsXml?.let { parseSharedStrings(it) } ?: emptyList()
        return parseWorksheetXml(sheetBytes, sharedStrings)
    }

    private fun parseSharedStrings(xmlBytes: ByteArray): List<String> {
        val list = mutableListOf<String>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        var inSi = false
        var inT = false
        val sb = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "si" -> {
                            inSi = true
                            sb.clear()
                        }
                        "t" -> if (inSi) inT = true
                    }
                }
                XmlPullParser.TEXT -> if (inSi && inT) sb.append(parser.text ?: "")
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "t" -> inT = false
                        "si" -> {
                            list.add(sb.toString())
                            inSi = false
                        }
                    }
                }
            }
            event = parser.next()
        }
        return list
    }

    private fun parseWorksheetXml(
        xmlBytes: ByteArray,
        sharedStrings: List<String>
    ): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")

        var currentRow = mutableMapOf<Int, String>()
        var currentColIdx = 0
        var currentCellType: String? = null
        var inV = false
        var inInlineT = false
        val cellText = StringBuilder()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "row" -> {
                            currentRow = mutableMapOf()
                            currentColIdx = 0
                        }
                        "c" -> {
                            val ref = parser.getAttributeValue(null, "r")
                            currentColIdx = if (!ref.isNullOrBlank()) {
                                excelRefToColIndex(ref)
                            } else {
                                currentColIdx
                            }
                            currentCellType = parser.getAttributeValue(null, "t")
                            cellText.clear()
                        }
                        "v" -> inV = true
                        "t" -> inInlineT = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inV || inInlineT) {
                        cellText.append(parser.text ?: "")
                    }
                }
                XmlPullParser.END_TAG -> {
                    when (parser.name) {
                        "v" -> inV = false
                        "t" -> inInlineT = false
                        "c" -> {
                            val raw = cellText.toString()
                            val value = when (currentCellType) {
                                "s" -> raw.toIntOrNull()?.let { sharedStrings.getOrNull(it) } ?: ""
                                else -> raw
                            }
                            currentRow[currentColIdx] = value
                            currentColIdx++
                        }
                        "row" -> {
                            if (currentRow.isNotEmpty()) {
                                val maxCol = currentRow.keys.maxOrNull() ?: 0
                                val ordered = (0..maxCol).map { currentRow[it] ?: "" }
                                rows.add(ordered)
                            }
                        }
                    }
                }
            }
            event = parser.next()
        }
        return rows
    }

    private fun excelRefToColIndex(cellRef: String): Int {
        var idx = 0
        for (ch in cellRef) {
            if (ch in 'A'..'Z') {
                idx = idx * 26 + (ch - 'A' + 1)
            } else if (ch in 'a'..'z') {
                idx = idx * 26 + (ch - 'a' + 1)
            } else {
                break
            }
        }
        return (idx - 1).coerceAtLeast(0)
    }

    // ==================== EXPORTERS ====================

    suspend fun writeProductionReportCsv(
        outputStream: OutputStream,
        entries: List<ProductionEntryEntity>
    ) = withContext(Dispatchers.IO) {
        outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
            // UTF-8 BOM for clean Excel opening
            writer.write("\uFEFF")
            writer.write("Date,Shift,Machine,Operator,Component Name,DRG Number,Size Spec,Plastic Combo,Produced Qty,Rejected Qty,Net Good Qty,Rejection %,Plastic Used (kg),Deducted From Stock,Notes\n")
            for (e in entries) {
                val good = (e.quantityProduced - e.quantityRejected).coerceAtLeast(0)
                val rejPct = if (e.quantityProduced > 0) {
                    String.format(Locale.US, "%.2f%%", (e.quantityRejected * 100.0) / e.quantityProduced)
                } else "0.00%"
                val cols = listOf(
                    e.dateIso,
                    e.shift,
                    e.machineId,
                    e.operatorName,
                    e.componentName,
                    e.drgNumber,
                    e.sizeSpec,
                    e.plasticComboSummary,
                    e.quantityProduced.toString(),
                    e.quantityRejected.toString(),
                    good.toString(),
                    rejPct,
                    String.format(Locale.US, "%.2f", e.plasticUsedKg),
                    if (e.deductedFromStock) "Yes" else "No",
                    e.notes
                )
                writer.write(cols.joinToString(",") { csvEscape(it) })
                writer.write("\n")
            }
        }
    }

    suspend fun writeProductionReportXlsx(
        outputStream: OutputStream,
        entries: List<ProductionEntryEntity>
    ) = withContext(Dispatchers.IO) {
        val headers = listOf(
            "Date", "Shift", "Machine", "Operator", "Component Name",
            "DRG Number", "Size Spec", "Plastic Combo", "Produced Qty",
            "Rejected Qty", "Net Good Qty", "Rejection %", "Plastic Used (kg)",
            "Stock Deducted", "Notes"
        )
        val rows = mutableListOf<List<Any>>()
        rows.add(headers)
        for (e in entries) {
            val good = (e.quantityProduced - e.quantityRejected).coerceAtLeast(0)
            val rejPct = if (e.quantityProduced > 0) {
                String.format(Locale.US, "%.2f%%", (e.quantityRejected * 100.0) / e.quantityProduced)
            } else "0.00%"
            rows.add(
                listOf(
                    e.dateIso,
                    e.shift,
                    e.machineId,
                    e.operatorName,
                    e.componentName,
                    e.drgNumber,
                    e.sizeSpec,
                    e.plasticComboSummary,
                    e.quantityProduced,
                    e.quantityRejected,
                    good,
                    rejPct,
                    e.plasticUsedKg,
                    if (e.deductedFromStock) "Yes" else "No",
                    e.notes
                )
            )
        }

        // Totals footer row
        val totalProduced = entries.sumOf { it.quantityProduced }
        val totalRejected = entries.sumOf { it.quantityRejected }
        val totalGood = (totalProduced - totalRejected).coerceAtLeast(0)
        val totalRejPct = if (totalProduced > 0) {
            String.format(Locale.US, "%.2f%%", (totalRejected * 100.0) / totalProduced)
        } else "0.00%"
        val totalPlasticKg = entries.sumOf { it.plasticUsedKg }
        rows.add(
            listOf(
                "TOTAL", "", "", "", "${entries.size} Runs", "", "", "",
                totalProduced, totalRejected, totalGood, totalRejPct, totalPlasticKg, "", ""
            )
        )

        writeSimpleXlsxWorkbook(outputStream, "Production Report", rows)
    }

    suspend fun writeComponentTemplateXlsx(
        outputStream: OutputStream,
        existingComponents: List<ComponentEntity>
    ) = withContext(Dispatchers.IO) {
        val rows = mutableListOf<List<Any>>()
        rows.add(
            listOf(
                "Component Name",
                "DRG Number",
                "Revision",
                "Size",
                "Tolerance",
                "Plastic Combo",
                "Unit Weight (g)",
                "Daily Target Qty",
                "Drawing Notes"
            )
        )
        if (existingComponents.isEmpty()) {
            rows.add(
                listOf(
                    "O-Ring Seal (Example - replace with your parts)",
                    "DRG-SR-101-A",
                    "Rev 01",
                    "OD 42 x ID 32 x T 5.0 mm",
                    "±0.10 mm",
                    "60% EPDM 70 + 40% Nylon 66",
                    18.5,
                    500,
                    "Produce strictly per drawing; inspect inner flash"
                )
            )
        } else {
            for (c in existingComponents) {
                rows.add(
                    listOf(
                        c.name,
                        c.drgNumber,
                        c.revision,
                        c.sizeSpec,
                        c.toleranceSpec,
                        c.plasticComboSummary,
                        c.unitWeightGrams,
                        c.targetDailyQty,
                        c.drawingNotes
                    )
                )
            }
        }
        writeSimpleXlsxWorkbook(outputStream, "Components Catalog", rows)
    }

    suspend fun createShareableFileUri(
        context: Context,
        fileName: String,
        writer: suspend (OutputStream) -> Unit
    ): Uri = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, fileName)
        FileOutputStream(file).use { out ->
            writer(out)
        }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private fun writeSimpleXlsxWorkbook(
        outputStream: OutputStream,
        sheetTitle: String,
        rows: List<List<Any>>
    ) {
        val safeTitle = sheetTitle.replace(Regex("[\\\\/?*\\[\\]:]"), " ").take(31)
        ZipOutputStream(outputStream).use { zos ->
            fun addEntry(path: String, content: String) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }

            addEntry(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""
            )

            addEntry(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
            )

            addEntry(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="${xmlEscape(safeTitle)}" sheetId="1" r:id="rId1"/>
  </sheets>
</workbook>"""
            )

            addEntry(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""
            )

            addEntry(
                "xl/styles.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="2">
    <font><sz val="11"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
  </fonts>
  <fills count="3">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF0F172A"/></patternFill></fill>
  </fills>
  <borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="2">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
  </cellXfs>
</styleSheet>"""
            )

            val sheetXml = buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
                rows.forEachIndexed { rowIdx, row ->
                    val rNum = rowIdx + 1
                    val styleAttr = if (rowIdx == 0) """ s="1"""" else ""
                    append("""<row r="$rNum">""")
                    row.forEachIndexed { colIdx, value ->
                        val ref = "${colIndexToExcelLetters(colIdx)}$rNum"
                        when (value) {
                            is Int, is Long -> append("""<c r="$ref"$styleAttr><v>$value</v></c>""")
                            is Double, is Float -> {
                                val num = String.format(Locale.US, "%.2f", (value as Number).toDouble())
                                append("""<c r="$ref"$styleAttr><v>$num</v></c>""")
                            }
                            else -> {
                                val text = xmlEscape(value.toString())
                                append("""<c r="$ref" t="inlineStr"$styleAttr><is><t>$text</t></is></c>""")
                            }
                        }
                    }
                    append("</row>")
                }
                append("</sheetData></worksheet>")
            }
            addEntry("xl/worksheets/sheet1.xml", sheetXml)
        }
    }

    private fun colIndexToExcelLetters(colIndex: Int): String {
        var n = colIndex + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append(('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    private fun csvEscape(value: String): String {
        return if (value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }

    private fun xmlEscape(value: String): String {
        return value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }
}
