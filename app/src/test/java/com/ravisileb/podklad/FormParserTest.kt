package com.ravisileb.podklad

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FormParserTest {
    @Test
    fun parseCsvDefinition_extractsQuestionsAndMetadata() {
        val csv = """
            id,type,label,chapter,required
            site,text,Název lokality,Lokalita,1
            access,select_one,Typ přístupu,Lokalita,1
            services,select_multi,Provozované služby,Zařízení,1
        """.trimIndent()

        val form = FormParser.parse(csv)
        assertEquals("Podklad", form.title)
        assertEquals(3, form.questions.size)
        assertEquals("site", form.questions[0].id)
        assertEquals("text", form.questions[0].type)
        assertEquals("access", form.questions[1].id)
    }

    @Test
    fun exportJson_containsSchemaAndChapters() {
        val csv = """
            id,type,label,chapter
            site,text,Název lokality,Lokalita
            room,text,Místnost,Zařízení
        """.trimIndent()

        val form = FormParser.parse(csv)
        val json = JsonExporter.export(form)

        assertTrue(json.contains("\"schema_version\""))
        assertTrue(json.contains("\"chapters\""))
        assertTrue(json.contains("\"Lokalita\""))
    }
}
