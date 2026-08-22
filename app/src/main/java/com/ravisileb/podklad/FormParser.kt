package com.ravisileb.podklad

import java.util.Locale

object FormParser {
    fun parse(csvText: String): FormDefinition {
        val normalized = csvText.replace("\r\n", "\n").replace('\r', '\n')
        val rows = parseCsv(normalized)
        if (rows.isEmpty()) {
            return FormDefinition(title = "Podklad")
        }

        val header = rows.first().map { it.trim() }
        val dataRows = rows.drop(1)
        val questions = mutableListOf<FormQuestion>()
        val chapters = linkedMapOf<String, MutableList<FormQuestion>>()

        var questionOrder = 0
        for (row in dataRows) {
            if (row.isEmpty()) continue
            val mapped = buildRowMap(header, row)
            val id = mapped["id"]?.trim() ?: continue
            val type = mapped["type"]?.trim()?.ifBlank { "text" } ?: "text"
            val chapterName = mapped["chapter"]?.trim()?.ifBlank { "General" } ?: "General"
            val required = mapped["required"]?.trim().equals("1", ignoreCase = true)
                ?: mapped["required"]?.trim().equals("true", ignoreCase = true)
                ?: false

            val question = FormQuestion(
                id = id,
                type = type.lowercase(Locale.ROOT),
                label = mapped["label"]?.trim() ?: id,
                chapter = chapterName,
                required = required,
                hint = mapped["hint"]?.trim()?.ifBlank { null },
                unit = mapped["unit"]?.trim()?.ifBlank { null },
                options = parseOptions(mapped["choices"]),
                value = mapped["default"]?.trim()?.ifBlank { null },
                status = "answered",
                order = questionOrder++
            )
            questions += question
            chapters.getOrPut(chapterName) { mutableListOf() }.add(question)
        }

        val chapterList = chapters.entries
            .sortedBy { it.key.lowercase(Locale.ROOT) }
            .mapIndexed { index, entry ->
                FormChapter(
                    id = entry.key.replace(Regex("[^A-Za-z0-9_]"), "_").lowercase(Locale.ROOT),
                    title = entry.key,
                    order = index + 1,
                    questions = entry.value.sortedBy { it.order }
                )
            }

        return FormDefinition(
            title = "Podklad",
            questions = questions,
            chapters = chapterList
        )
    }

    private fun parseCsv(csvText: String): List<List<String>> {
        val lines = csvText.split('\n').filter { it.isNotBlank() }
        if (lines.isEmpty()) return emptyList()

        val delimiter = detectDelimiter(lines)
        val records = mutableListOf<List<String>>()
        for (rawLine in lines) {
            val fields = parseCsvLine(rawLine, delimiter)
            if (fields.isNotEmpty()) {
                records.add(fields)
            }
        }
        return records
    }

    private fun detectDelimiter(lines: List<String>): Char {
        val sampleLine = lines.firstOrNull { it.contains(',') && it.contains(';') }
            ?: lines.firstOrNull { it.contains(',') }
            ?: lines.firstOrNull { it.contains(';') }
            ?: return ','

        val commas = sampleLine.count { it == ',' }
        val semicolons = sampleLine.count { it == ';' }
        return if (semicolons > commas) ';' else ','
    }

    private fun parseCsvLine(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false

        var index = 0
        while (index < line.length) {
            val char = line[index]
            when {
                char == '"' -> {
                    if (inQuotes && index + 1 < line.length && line[index + 1] == '"') {
                        current.append('"')
                        index += 2
                        continue
                    }
                    inQuotes = !inQuotes
                    index += 1
                    continue
                }
                char == delimiter && !inQuotes -> {
                    result.add(current.toString())
                    current.clear()
                    index += 1
                    continue
                }
                else -> {
                    current.append(char)
                    index += 1
                }
            }
        }

        result.add(current.toString())
        return result.map { it.trim() }
    }

    private fun buildRowMap(header: List<String>, row: List<String>): Map<String, String> {
        val expanded = if (row.size < header.size) row + List(header.size - row.size) { "" } else row
        return header.indices.associate { index ->
            header[index].trim().lowercase(Locale.ROOT) to expanded[index].trim()
        }
    }

    private fun parseOptions(raw: String?): List<FormOption> {
        if (raw.isNullOrBlank()) return emptyList()
        val items = raw.split('|').filter { it.isNotBlank() }
        return items.mapNotNull { item ->
            val parts = item.split("=", limit = 2)
            val code = parts.firstOrNull()?.trim() ?: return@mapNotNull null
            val label = if (parts.size > 1) parts[1].trim() else code
            if (code.isBlank()) null else FormOption(code = code, label = label)
        }
    }
}
