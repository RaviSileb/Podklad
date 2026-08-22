package com.ravisileb.podklad

data class FormDefinition(
    val title: String = "Podklad",
    val questions: List<FormQuestion> = emptyList(),
    val chapters: List<FormChapter> = emptyList()
)

data class FormChapter(
    val id: String,
    val title: String,
    val order: Int,
    val questions: List<FormQuestion>
)

data class FormQuestion(
    val id: String,
    val type: String,
    val label: String,
    val chapter: String = "General",
    val required: Boolean = false,
    val hint: String? = null,
    val unit: String? = null,
    val options: List<FormOption> = emptyList(),
    val value: String? = null,
    val status: String = "answered",
    val order: Int = 0
)

data class FormOption(
    val code: String,
    val label: String
)
