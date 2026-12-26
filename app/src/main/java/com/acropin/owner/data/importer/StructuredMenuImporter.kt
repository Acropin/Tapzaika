package com.acropin.owner.data.importer

import com.acropin.owner.data.model.dishKey
import com.acropin.owner.data.model.ImageMatchStatus
import com.acropin.owner.data.model.ImportedMenuRow
import com.acropin.owner.data.model.MenuDietaryType
import com.acropin.owner.data.model.MenuImportReport
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

/**
 * Parses CSV, TSV, XLSX, XML-Spreadsheet/text XLS, structured plain text, spreadsheet clipboard,
 * and falls back cleanly to legacy JSON via MenuJsonImporter.
 *
 * Security & correctness invariants:
 * - Never invents missing prices (leaves price = null for inline owner review).
 * - Never guesses dietary types (unknown when missing/ambiguous).
 * - Deduplicates exact rows (item_name + variant) while preserving distinct variants.
 * - Guards ZIP decompression against oversized XML bombs in .xlsx files.
 */
object StructuredMenuImporter {
    const val MAX_FILE_BYTES = 2 * 1024 * 1024 // 2 MB
    const val MAX_ROWS = 500
    private const val MAX_XLSX_ENTRY_BYTES = 4 * 1024 * 1024 // 4 MB uncompressed guard

    private val currencyNoiseRegex = Regex("""(rs\.?|inr|usd|eur|gbp|₹|\$|€|£|/-)""", RegexOption.IGNORE_CASE)
    private val whitespaceRegex = Regex("\\s+")

    fun parseTextOrJson(raw: String, sourceFormat: String = "Pasted data"): MenuImportReport {
        val cleaned = raw.removePrefix("\uFEFF").trim()
        require(cleaned.isNotEmpty()) { "No menu data found. Paste CSV/spreadsheet rows or upload a file." }
        val unfenced = stripMarkdownFence(cleaned)

        // Reuse existing JSON importer seamlessly if the user pastes legacy ChatGPT JSON.
        if (unfenced.startsWith("{") || unfenced.startsWith("[")) {
            val legacyItems = MenuJsonImporter.parse(unfenced)
            val rows = legacyItems.map { item ->
                ImportedMenuRow(
                    localId = UUID.randomUUID().toString(),
                    category = item.category,
                    itemName = item.name,
                    variant = "Regular",
                    price = item.price,
                    dietaryType = if (item.isVeg) MenuDietaryType.VEG else MenuDietaryType.NON_VEG,
                    description = item.description,
                    imageUrl = item.imageUrl,
                    imageMatchStatus = if (item.imageUrl.isNotBlank()) ImageMatchStatus.MANUAL else ImageMatchStatus.UNMATCHED,
                    hasManualImage = item.imageUrl.isNotBlank()
                )
            }
            return MenuImportReport(rows = rows, sourceFormat = "JSON")
        }

        val delimiter = detectDelimiter(unfenced)
        val table = parseDelimitedTable(unfenced, delimiter)
        val detectedFormat = when {
            delimiter == '\t' -> "TSV / Spreadsheet"
            sourceFormat == "CSV" || delimiter == ',' -> "CSV"
            else -> sourceFormat
        }
        return rowsFromTable(table, detectedFormat)
    }

    fun parseBytes(bytes: ByteArray, fileName: String?, mimeType: String? = null): MenuImportReport {
        require(bytes.isNotEmpty()) { "The selected file is empty." }
        require(bytes.size <= MAX_FILE_BYTES) { "Choose a menu file under 2 MB." }

        val lowerName = fileName?.lowercase(Locale.ROOT).orEmpty()
        val lowerMime = mimeType?.lowercase(Locale.ROOT).orEmpty()
        val isZipHeader = bytes.size >= 4 &&
            bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte() &&
            bytes[2] == 0x03.toByte() && bytes[3] == 0x04.toByte()
        val isOleHeader = bytes.size >= 8 &&
            bytes[0] == 0xD0.toByte() && bytes[1] == 0xCF.toByte() &&
            bytes[2] == 0x11.toByte() && bytes[3] == 0xE0.toByte()

        return when {
            isZipHeader || lowerName.endsWith(".xlsx") || lowerMime.contains("spreadsheetml") -> {
                parseXlsx(bytes)
            }
            isOleHeader -> {
                throw IllegalArgumentException(
                    "Legacy binary .xls files aren't supported directly on Android. Save or export it as .xlsx or .csv and upload again."
                )
            }
            lowerName.endsWith(".xls") -> {
                // Many restaurants export TSV/HTML/XML Spreadsheet 2003 with an .xls extension.
                val text = String(bytes, StandardCharsets.UTF_8).removePrefix("\uFEFF").trim()
                if (text.startsWith("<?xml", ignoreCase = true) || text.contains("<Workbook", ignoreCase = true)) {
                    parseSpreadsheetXml2003(text)
                } else {
                    parseTextOrJson(text, sourceFormat = "XLS")
                }
            }
            lowerName.endsWith(".tsv") || lowerMime.contains("tab-separated") -> {
                parseTextOrJson(String(bytes, StandardCharsets.UTF_8), sourceFormat = "TSV")
            }
            lowerName.endsWith(".json") || lowerMime.contains("json") -> {
                parseTextOrJson(String(bytes, StandardCharsets.UTF_8), sourceFormat = "JSON")
            }
            else -> {
                parseTextOrJson(String(bytes, StandardCharsets.UTF_8), sourceFormat = "CSV")
            }
        }
    }

    internal fun parseXlsx(bytes: ByteArray): MenuImportReport {
        var sharedStringsXml: ByteArray? = null
        var firstSheetXml: ByteArray? = null

        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val name = entry.name.replace('\\', '/').lowercase(Locale.ROOT)
                    when {
                        name == "xl/sharedstrings.xml" -> sharedStringsXml = readZipEntryBounded(zip)
                        firstSheetXml == null && name.startsWith("xl/worksheets/sheet") && name.endsWith(".xml") -> {
                            firstSheetXml = readZipEntryBounded(zip)
                        }
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        val sheetBytes = firstSheetXml
            ?: throw IllegalArgumentException("This Excel workbook has no readable worksheet. Export as CSV and try again.")
        val sharedStrings = sharedStringsXml?.let(::parseSharedStrings).orEmpty()
        val table = parseWorksheetXml(sheetBytes, sharedStrings)
        return rowsFromTable(table, sourceFormat = "XLSX")
    }

    private fun parseSpreadsheetXml2003(xmlText: String): MenuImportReport {
        val doc = secureXmlBuilder().parse(ByteArrayInputStream(xmlText.toByteArray(StandardCharsets.UTF_8)))
        val rowNodes = doc.getElementsByTagName("Row")
        val table = mutableListOf<List<String>>()
        for (i in 0 until rowNodes.length) {
            val rowEl = rowNodes.item(i) as? Element ?: continue
            val cellNodes = rowEl.getElementsByTagName("Cell")
            val row = mutableListOf<String>()
            for (c in 0 until cellNodes.length) {
                val cellEl = cellNodes.item(c) as? Element ?: continue
                val dataNodes = cellEl.getElementsByTagName("Data")
                row.add(if (dataNodes.length > 0) dataNodes.item(0).textContent.orEmpty() else "")
            }
            if (row.any { it.isNotBlank() }) table.add(row)
        }
        return rowsFromTable(table, sourceFormat = "XLS")
    }

    private fun readZipEntryBounded(zip: ZipInputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (true) {
            val n = zip.read(buf)
            if (n < 0) break
            if (out.size() + n > MAX_XLSX_ENTRY_BYTES) {
                throw IllegalArgumentException("Excel file is too large when extracted. Use a CSV under 2 MB.")
            }
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    private fun secureXmlBuilder() = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = false
        runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
        runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        runCatching { setFeature("http://javax.xml.XMLConstants/feature/secure-processing", true) }
    }.newDocumentBuilder()

    private fun parseSharedStrings(xmlBytes: ByteArray): List<String> {
        val doc = secureXmlBuilder().parse(ByteArrayInputStream(xmlBytes))
        val items = doc.getElementsByTagName("si")
        val list = ArrayList<String>(items.length)
        for (i in 0 until items.length) {
            val si = items.item(i) as? Element ?: continue
            val tNodes = si.getElementsByTagName("t")
            val sb = StringBuilder()
            for (j in 0 until tNodes.length) {
                sb.append(tNodes.item(j).textContent.orEmpty())
            }
            list.add(sb.toString())
        }
        return list
    }

    private fun parseWorksheetXml(xmlBytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val doc = secureXmlBuilder().parse(ByteArrayInputStream(xmlBytes))
        val rowNodes = doc.getElementsByTagName("row")
        val table = mutableListOf<List<String>>()
        for (i in 0 until rowNodes.length) {
            val rowEl = rowNodes.item(i) as? Element ?: continue
            val cells = rowEl.getElementsByTagName("c")
            val rowValues = mutableListOf<String>()
            for (c in 0 until cells.length) {
                val cell = cells.item(c) as? Element ?: continue
                val ref = cell.getAttribute("r")
                val targetIndex = columnIndexFromCellRef(ref, rowValues.size)
                while (rowValues.size < targetIndex) rowValues.add("")
                val type = cell.getAttribute("t")
                val valueText = when (type) {
                    "s" -> {
                        val idx = cell.getElementsByTagName("v").item(0)?.textContent?.trim()?.toIntOrNull()
                        if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else ""
                    }
                    "inlineStr" -> cell.getElementsByTagName("t").item(0)?.textContent.orEmpty()
                    else -> cell.getElementsByTagName("v").item(0)?.textContent.orEmpty()
                }
                rowValues.add(valueText)
            }
            if (rowValues.any { it.isNotBlank() }) table.add(rowValues)
        }
        return table
    }

    private fun columnIndexFromCellRef(ref: String, fallback: Int): Int {
        if (ref.isBlank()) return fallback
        var col = 0
        var hasLetters = false
        for (ch in ref) {
            if (ch in 'A'..'Z') {
                col = col * 26 + (ch - 'A' + 1)
                hasLetters = true
            } else if (ch in 'a'..'z') {
                col = col * 26 + (ch - 'a' + 1)
                hasLetters = true
            } else break
        }
        return if (hasLetters) (col - 1).coerceAtLeast(0) else fallback
    }

    private fun detectDelimiter(text: String): Char {
        val sampleLines = text.lineSequence().filter { it.isNotBlank() }.take(5).toList()
        if (sampleLines.isEmpty()) return ','
        val tabs = sampleLines.sumOf { it.count { ch -> ch == '\t' } }
        val commas = sampleLines.sumOf { it.count { ch -> ch == ',' } }
        val semis = sampleLines.sumOf { it.count { ch -> ch == ';' } }
        return when {
            tabs > commas && tabs >= sampleLines.size -> '\t'
            semis > commas && semis >= sampleLines.size -> ';'
            commas > 0 -> ','
            else -> ','
        }
    }

    internal fun parseDelimitedTable(text: String, delimiter: Char): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < text.length && text[i + 1] == '"') {
                        field.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == delimiter && !inQuotes -> {
                    currentRow.add(field.toString())
                    field.setLength(0)
                }
                (ch == '\n' || ch == '\r') && !inQuotes -> {
                    if (ch == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                    currentRow.add(field.toString())
                    field.setLength(0)
                    if (currentRow.any { it.isNotBlank() }) rows.add(currentRow.toList())
                    currentRow.clear()
                }
                else -> field.append(ch)
            }
            i++
        }
        currentRow.add(field.toString())
        if (currentRow.any { it.isNotBlank() }) rows.add(currentRow.toList())
        return rows
    }

    private data class ColumnMap(
        val category: Int = -1,
        val name: Int = -1,
        val variant: Int = -1,
        val price: Int = -1,
        val dietary: Int = -1,
        val description: Int = -1,
        val hasHeaderRow: Boolean = false
    )

    private fun detectColumns(firstRow: List<String>): ColumnMap {
        var category = -1
        var name = -1
        var variant = -1
        var price = -1
        var dietary = -1
        var description = -1

        firstRow.forEachIndexed { idx, raw ->
            val h = raw.trim().lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "_")
            when {
                category == -1 && h in setOf("category", "cat", "section", "group", "menu_category") -> category = idx
                name == -1 && h in setOf("item_name", "name", "dish", "dish_name", "item", "title", "product") -> name = idx
                variant == -1 && h in setOf("variant", "size", "portion", "serving", "half_full") -> variant = idx
                price == -1 && h in setOf("price", "rate", "amount", "cost", "selling_price", "mrp", "price_inr") -> price = idx
                dietary == -1 && h in setOf("dietary_type", "diet", "dietary", "type", "veg_nonveg", "veg_type", "is_veg") -> dietary = idx
                description == -1 && h in setOf("description", "desc", "details", "notes") -> description = idx
            }
        }

        val matches = listOf(category, name, variant, price, dietary).count { it >= 0 }
        return if (matches >= 2) {
            ColumnMap(category, name, variant, price, dietary, description, hasHeaderRow = true)
        } else {
            // Heuristic positional fallback for headerless spreadsheet / plain structured rows
            when (firstRow.size) {
                2 -> ColumnMap(name = 0, price = 1, hasHeaderRow = false)
                3 -> ColumnMap(category = 0, name = 1, price = 2, hasHeaderRow = false)
                4 -> ColumnMap(category = 0, name = 1, price = 2, dietary = 3, hasHeaderRow = false)
                else -> ColumnMap(category = 0, name = 1, variant = 2, price = 3, dietary = 4, hasHeaderRow = false)
            }
        }
    }

    private fun isRepeatedHeaderRow(cells: List<String>, colMap: ColumnMap): Boolean {
        if (!colMap.hasHeaderRow) return false
        val nameCell = cells.getOrNull(colMap.name)?.trim()?.lowercase(Locale.ROOT).orEmpty()
        val priceCell = cells.getOrNull(colMap.price)?.trim()?.lowercase(Locale.ROOT).orEmpty()
        return nameCell in setOf("item_name", "name", "dish", "dish_name", "item") &&
            (priceCell.isBlank() || priceCell in setOf("price", "rate", "amount", "selling_price"))
    }

    private fun rowsFromTable(rawTable: List<List<String>>, sourceFormat: String): MenuImportReport {
        require(rawTable.isNotEmpty()) { "No menu rows were found. Check the file or pasted text." }
        val colMap = detectColumns(rawTable.first())
        val dataRows = if (colMap.hasHeaderRow) rawTable.drop(1) else rawTable

        require(dataRows.isNotEmpty()) { "Only headers were found. Add at least one menu item row." }

        val parsed = mutableListOf<ImportedMenuRow>()
        val seenKeys = mutableSetOf<String>()
        var duplicatesSkipped = 0
        var invalidRowsSkipped = 0

        for (rawRow in dataRows) {
            if (parsed.size >= MAX_ROWS) break
            val cells = rawRow.map { cleanWhitespace(it) }
            if (cells.all { it.isBlank() }) continue
            if (isRepeatedHeaderRow(cells, colMap)) continue

            val rawName = cells.getOrNull(colMap.name).orEmpty()
            if (rawName.isBlank()) {
                invalidRowsSkipped++
                continue
            }

            val category = cells.getOrNull(colMap.category)?.ifBlank { "Other" } ?: "Other"
            val variant = cells.getOrNull(colMap.variant)?.ifBlank { "Regular" } ?: "Regular"
            val rawPrice = cells.getOrNull(colMap.price).orEmpty()
            val price = parsePrice(rawPrice)
            val dietary = MenuDietaryType.fromRaw(cells.getOrNull(colMap.dietary))
            val description = if (colMap.description >= 0) cells.getOrNull(colMap.description).orEmpty() else ""

            val dedupeKey = listOf(rawName, variant)
                .joinToString("|") { it.dishKey() }
            if (!seenKeys.add(dedupeKey)) {
                duplicatesSkipped++
                continue
            }

            val validationIssue = when {
                rawPrice.isBlank() -> "Price missing — add before publishing"
                price == null || !price.isFinite() || price <= 0.0 -> "Invalid price '$rawPrice' — verify amount"
                else -> null
            }

            parsed.add(
                ImportedMenuRow(
                    localId = UUID.randomUUID().toString(),
                    category = category,
                    itemName = rawName,
                    variant = variant,
                    price = price?.takeIf { it.isFinite() && it > 0.0 },
                    dietaryType = dietary,
                    description = description,
                    validationIssue = validationIssue
                )
            )
        }

        require(parsed.isNotEmpty()) { "No valid dish rows found. Ensure each row has a dish name and price." }
        return MenuImportReport(
            rows = parsed,
            duplicatesSkipped = duplicatesSkipped,
            invalidRowsSkipped = invalidRowsSkipped,
            sourceFormat = sourceFormat
        )
    }

    internal fun parsePrice(raw: String): Double? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val cleaned = currencyNoiseRegex.replace(trimmed, "")
            .replace(",", "")
            .replace(" ", "")
            .trim()
        if (cleaned.isEmpty()) return null
        val value = cleaned.toDoubleOrNull() ?: return null
        return value.takeIf { it.isFinite() && it > 0.0 }
    }

    private fun cleanWhitespace(value: String): String =
        whitespaceRegex.replace(value.replace('\u00A0', ' ').trim(), " ")

    private fun stripMarkdownFence(source: String): String {
        val trimmed = source.trim()
        if (!trimmed.startsWith("```")) return trimmed
        val firstNewline = trimmed.indexOf('\n')
        val withoutOpen = if (firstNewline >= 0) trimmed.substring(firstNewline + 1) else trimmed.removePrefix("```")
        return withoutOpen.removeSuffix("```").trim()
    }
}
