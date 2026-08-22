package com.ravisileb.podklad

data class Choice(
    val code: String,
    val label: String,
)

data class Question(
    val id: String,
    val type: String,
    val label: String,
    val chapter: String = "",
    val required: Boolean = false,
    val choices: List<Choice> = emptyList(),
    val enabled: Boolean = true,
    val dependsOn: String? = null,
    val dependsValue: String? = null,
    val hint: String? = null,
    val unit: String? = null,
    val order: Int = 0,
)

data class FormDefinition(
    val title: String,
    val questions: List<Question>,
)
