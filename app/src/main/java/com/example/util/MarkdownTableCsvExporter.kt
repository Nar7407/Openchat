package com.example.util

/**
 * Pure client-side helpers for Live Lens output modes:
 *  - [extractMarkdownTableToCsv]: parses Markdown pipe tables into clean RFC-4180 CSV.
 *  - [extractCleanLatex]: extracts ready-to-copy LaTeX blocks from Live Lens `[TO LATEX]` responses.
 */
object MarkdownTableCsvExporter {

    private val SEPARATOR_ROW_REGEX = Regex("^\\|?(\\s*:?-+:?\\s*\\|)+\\s*:?-+:?\\s*\\|?$")
    private val LATEX_FENCE_REGEX = Regex("```(?:latex|tex)\\s*\\n([\\s\\S]*?)```", RegexOption.IGNORE_CASE)
    private val DISPLAY_MATH_REGEX = Regex("\\$\\$([\\s\\S]*?)\\$\\$")

    fun extractMarkdownTableToCsv(markdown: String): String? {
        val lines = markdown.lines()
        val tableRows = mutableListOf<List<String>>()
        var inTable = false

        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) {
                if (inTable && tableRows.size >= 2) break
                inTable = false
                continue
            }
            val pipeCount = trimmed.count { it == '|' }
            if (pipeCount >= 2 || (pipeCount == 1 && !trimmed.startsWith("```"))) {
                if (SEPARATOR_ROW_REGEX.matches(trimmed)) {
                    inTable = true
                    continue
                }
                val cells = parsePipeRow(trimmed)
                if (cells.size >= 2) {
                    inTable = true
                    tableRows.add(cells)
                }
            } else if (inTable && tableRows.size >= 2) {
                break
            }
        }

        if (tableRows.isEmpty()) return null

        val maxCols = tableRows.maxOf { it.size }
        return tableRows.joinToString("\n") { row ->
            val padded = if (row.size < maxCols) row + List(maxCols - row.size) { "" } else row
            padded.joinToString(",") { cell -> escapeCsvCell(cell) }
        }
    }

    private fun parsePipeRow(line: String): List<String> {
        var s = line.trim()
        if (s.startsWith("|")) s = s.substring(1)
        if (s.endsWith("|")) s = s.substring(0, s.length - 1)
        return s.split('|').map { raw ->
            raw.trim()
                .replace(Regex("\\*\\*(.*?)\\*\\*"), "$1")
                .replace(Regex("`([^`]+)`"), "$1")
        }
    }

    private fun escapeCsvCell(value: String): String {
        val clean = value.replace("\r\n", " ").replace('\n', ' ').trim()
        val needsQuotes = clean.contains(',') || clean.contains('"') || clean.contains('\n')
        return if (needsQuotes) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }

    fun extractCleanLatex(markdown: String): String {
        val fenced = LATEX_FENCE_REGEX.findAll(markdown)
            .map { it.groupValues[1].trim() }
            .filter { it.isNotEmpty() }
            .toList()
        if (fenced.isNotEmpty()) {
            return fenced.joinToString("\n\n")
        }
        val displayBlocks = DISPLAY_MATH_REGEX.findAll(markdown)
            .map { it.groupValues[1].trim() }
            .filter { it.isNotEmpty() }
            .toList()
        if (displayBlocks.isNotEmpty()) {
            return displayBlocks.joinToString("\n\n")
        }
        return markdown.trim()
    }
}
