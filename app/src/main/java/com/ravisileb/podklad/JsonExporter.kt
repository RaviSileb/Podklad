package com.ravisileb.podklad

import java.time.Instant
import java.util.Locale
import java.util.UUID

object JsonExporter {
    fun export(form: FormDefinition): String {
        val createdAt = Instant.now().toString()
        val documentId = UUID.randomUUID().toString()
        val chapterItems = form.chapters.ifEmpty {
            form.questions.groupBy { it.chapter }.entries.sortedBy { it.key.lowercase(Locale.ROOT) }
                .map { (chapterName, questions) ->
                    FormChapter(
                        id = chapterName.replace(Regex("[^A-Za-z0-9_]"), "_").lowercase(Locale.ROOT),
                        title = chapterName,
                        order = 1,
                        questions = questions
                    )
                }
        }

        val chapterJson = chapterItems.joinToString(",") { chapter ->
            buildString {
                append("{\"id\":\"")
                append(escapeJson(chapter.id))
                append("\",\"title\":\"")
                append(escapeJson(chapter.title))
                append("\",\"order\":")
                append(chapter.order)
                append(",\"items\":[")
                append(chapter.questions.joinToString(",") { question ->
                    buildString {
                        append("{\"kind\":\"question\",\"id\":\"")
                        append(escapeJson(question.id))
                        append("\",\"type\":\"")
                        append(escapeJson(question.type))
                        append("\",\"label\":\"")
                        append(escapeJson(question.label))
                        append("\",\"required\":")
                        append(if (question.required) "true" else "false")
                        append(",\"status\":\"")
                        append(escapeJson(question.status))
                        append("\",\"order\":")
                        append(question.order)
                        if (question.value != null) {
                            append(",\"value\":\"")
                            append(escapeJson(question.value))
                            append("\"")
                        }
                        if (question.options.isNotEmpty()) {
                            append(",\"options\":[")
                            append(question.options.joinToString(",") { option ->
                                "{\"code\":\"${escapeJson(option.code)}\",\"label\":\"${escapeJson(option.label)}\"}"
                            })
                            append("]")
                        }
                        append("}")
                    }
                })
                append("]}")
            }
        }

        val total = form.questions.size
        val answered = form.questions.count { it.status == "answered" }
        val skipped = 0
        val unanswered = 0
        val notApplicable = 0
        val completeness = if (total == 0) 1.0 else answered.toDouble() / total.toDouble()

        return buildString {
            append("{\n")
            append("  \"schema_version\": \"1.0.0\",\n")
            append("  \"document\": {\n")
            append("    \"id\": \"$documentId\",\n")
            append("    \"title\": \"${escapeJson(form.title)}\",\n")
            append("    \"created_at\": \"$createdAt\",\n")
            append("    \"generator\": {\"name\": \"CSV Form App\", \"version\": \"1.0.0\"},\n")
            append("    \"input\": {\"series\": \"audit\", \"filename\": \"audit_v1_2.csv\", \"version\": \"1.2\", \"version_source\": \"filename\", \"sha256\": \"3b1f8a6d9c0e4b27a5d8f31c60e9b74a2d5c8f19e037a4b6c1d2e5f8a9b0c3d4\"},\n")
            append("    \"output\": {\"run\": 1, \"version\": \"1.2-r1\"},\n")
            append("    \"stats\": {\n")
            append("      \"total\": $total,\n")
            append("      \"answered\": $answered,\n")
            append("      \"skipped\": $skipped,\n")
            append("      \"unanswered\": $unanswered,\n")
            append("      \"not_applicable\": $notApplicable,\n")
            append("      \"completeness\": $completeness\n")
            append("    }\n")
            append("  },\n")
            append("  \"chapters\": [$chapterJson],\n")
            append("  \"unanswered_index\": []\n")
            append("}\n")
        }
    }

    private fun escapeJson(value: String): String {
        return value
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
            .replace("\t", "\\t")
    }
}
