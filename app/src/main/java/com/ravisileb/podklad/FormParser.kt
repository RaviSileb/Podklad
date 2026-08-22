package com.ravisileb.podklad

object FormParser {
    fun parse(csv: String): FormDefinition {
        val normalizedCsv = CsvStorage.normalizeCsvText(csv)
        val lines = normalizedCsv
            .split(Regex("\\r?\\n"))
            .filter { it.isNotBlank() }

        if (lines.isEmpty()) {
            return FormDefinition(title = "Podklad", questions = emptyList())
        }

        val headers = parseCsvLine(lines.first())
            .map { normalizeHeader(it) }

        val questions = lines.drop(1)
            .mapNotNull { parseCsvLine(it) }
            .filter { it.isNotEmpty() }
            .map { values ->
                val mapped = mutableMapOf<String, String>()
                headers.forEachIndexed { index, header ->
                    mapped[header] = values.getOrNull(index).orEmpty()
                }

                val id = mapped["id"].orEmpty().trim()
                val type = mapped["type"].orEmpty().trim()
                val label = mapped["label"].orEmpty().trim()
                val chapter = mapped["chapter"].orEmpty().trim()
                val required = parseBoolean(mapped["required"])
                val enabled = parseBoolean(mapped["enabled"], default = true)
                val dependsOn = mapped["depends_on"].orEmpty().trim().ifBlank { null }
                val dependsValue = mapped["depends_value"].orEmpty().trim().ifBlank { null }
                val choices = parseChoices(mapped["choices"].orEmpty())

                Question(
                    id = id,
                    type = type,
                    label = label,
                    chapter = chapter,
                    required = required,
                    choices = choices,
                    enabled = enabled,
                    dependsOn = dependsOn,
                    dependsValue = dependsValue,
                )
            }
            .filter { it.id.isNotBlank() }

        return FormDefinition(title = "Podklad", questions = questions)
    }

    private fun normalizeHeader(value: String): String =
        value.replace("\uFEFF", "").trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')

    private fun parseBoolean(raw: String?, default: Boolean = false): Boolean {
        val normalized = raw?.replace("\uFEFF", "")?.trim()?.lowercase() ?: return default
        return when (normalized) {
            "", "null" -> default
            "1", "true", "yes", "y", "on", "enabled" -> true
            "0", "false", "no", "n", "off", "disabled" -> false
            else -> normalized.toBooleanStrictOrNull() ?: default
        }
    }

    // choices = KOD=Label|KOD2=Label2; chybí-li '=', hodnota je kódem i labelem. '|' v labelu se escapuje jako \|.
    private fun parseChoices(raw: String): List<Choice> {
        if (raw.isBlank()) return emptyList()

        return splitEscaped(raw.replace("﻿", ""), '|')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { entry ->
                val separatorIndex = entry.indexOf('=')
                if (separatorIndex < 0) {
                    Choice(code = entry, label = entry)
                } else {
                    val code = entry.substring(0, separatorIndex).trim()
                    val label = entry.substring(separatorIndex + 1).trim()
                    Choice(code = code.ifEmpty { label }, label = label.ifEmpty { code })
                }
            }
    }

    private fun splitEscaped(raw: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var index = 0

        while (index < raw.length) {
            val char = raw[index]
            when {
                char == '\\' && index + 1 < raw.length && raw[index + 1] == delimiter -> {
                    current.append(delimiter)
                    index += 1
                }

                char == delimiter -> {
                    result.add(current.toString())
                    current.setLength(0)
                }

                else -> current.append(char)
            }
            index += 1
        }

        result.add(current.toString())
        return result
    }

    private fun parseCsvLine(raw: String): List<String> {
        val normalizedRaw = raw.replace("\uFEFF", "")
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var index = 0

        while (index < normalizedRaw.length) {
            val char = normalizedRaw[index]
            when {
                char == '"' -> {
                    if (inQuotes && index + 1 < normalizedRaw.length && normalizedRaw[index + 1] == '"') {
                        current.append('"')
                        index += 1
                    } else {
                        inQuotes = !inQuotes
                    }
                }

                char == ',' && !inQuotes -> {
                    result.add(current.toString())
                    current.setLength(0)
                }

                else -> current.append(char)
            }
            index += 1
        }

        result.add(current.toString())
        return result.map { it.trim() }
    }
}
