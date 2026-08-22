package com.ravisileb.podklad

object JsonExporter {
    fun export(form: FormDefinition): String {
        val chapters = form.questions
            .map { it.chapter }
            .filter { it.isNotBlank() }
            .distinct()

        val builder = StringBuilder()
        builder.append("{\n")
        builder.append("  \"schema_version\": \"1.0\",\n")
        builder.append("  \"title\": \"${escape(form.title)}\",\n")
        builder.append("  \"chapters\": [${chapters.joinToString(", ") { "\"${escape(it)}\"" }}],\n")
        builder.append("  \"questions\": [")

        form.questions.forEachIndexed { index, question ->
            if (index > 0) builder.append(",")
            builder.append("{\n")
            builder.append("    \"id\": \"${escape(question.id)}\",\n")
            builder.append("    \"type\": \"${escape(question.type)}\",\n")
            builder.append("    \"label\": \"${escape(question.label)}\",\n")
            builder.append("    \"chapter\": \"${escape(question.chapter)}\",\n")
            builder.append("    \"required\": ${question.required},\n")
            val choicesJson = question.choices.joinToString(", ") {
                "{\"code\": \"${escape(it.code)}\", \"label\": \"${escape(it.label)}\"}"
            }
            builder.append("    \"choices\": [$choicesJson],\n")
            builder.append("    \"enabled\": ${question.enabled},\n")
            builder.append("    \"depends_on\": ${if (question.dependsOn == null) "null" else "\"${escape(question.dependsOn)}\""},\n")
            builder.append("    \"depends_value\": ${if (question.dependsValue == null) "null" else "\"${escape(question.dependsValue)}\""}\n")
            builder.append("  }")
        }

        builder.append("]\n")
        builder.append("}\n")
        return builder.toString()
    }

    fun exportFormAnswers(
        form: FormDefinition,
        selectedCsv: String,
        answerValues: Map<String, String>,
        multiSelectionValues: Map<String, Set<String>>,
        noteValues: Map<String, String> = emptyMap(),
    ): String {
        val answersJson = form.questions.associate { question ->
            val rawValue = answerValues[question.id]
            val selectedMulti = multiSelectionValues[question.id].orEmpty()
            val value = when (question.type.lowercase()) {
                "select_multi" -> {
                    if (selectedMulti.isNotEmpty()) {
                        question.choices.filter { it.code in selectedMulti }.map { it.code }
                    } else {
                        rawValue
                            ?.split(",")
                            ?.map { it.trim() }
                            ?.filter { it.isNotEmpty() }
                            ?: emptyList()
                    }
                }
                else -> rawValue ?: ""
            }
            question.id to value
        }

        val builder = StringBuilder()
        builder.append("{\n")
        builder.append("  \"selected_csv\": \"${escape(selectedCsv)}\",\n")
        builder.append("  \"title\": \"${escape(form.title)}\",\n")
        builder.append("  \"answers\": {")

        answersJson.entries.forEachIndexed { index, entry ->
            if (index > 0) builder.append(",")
            val value = entry.value
            when (value) {
                is String -> builder.append("\n    \"${escape(entry.key)}\": \"${escape(value)}\"")
                is List<*> -> builder.append("\n    \"${escape(entry.key)}\": [${value.joinToString(", ") { "\"${escape(it.toString())}\"" }}]")
                else -> builder.append("\n    \"${escape(entry.key)}\": \"${escape(value.toString())}\"")
            }
        }
        builder.append("\n  },\n")
        builder.append("  \"notes\": {")
        val notesToExport = noteValues.filterValues { it.isNotBlank() }
        notesToExport.entries.forEachIndexed { index, entry ->
            if (index > 0) builder.append(",")
            builder.append("\n    \"${escape(entry.key)}\": \"${escape(entry.value)}\"")
        }
        if (notesToExport.isNotEmpty()) builder.append("\n  ")
        builder.append("}\n")
        builder.append("}\n")
        return builder.toString()
    }

    private fun escape(value: String): String =
        value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
}
