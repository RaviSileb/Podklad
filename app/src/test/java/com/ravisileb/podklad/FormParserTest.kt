package com.ravisileb.podklad

import java.io.File
import kotlin.io.path.createTempDirectory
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

    @Test
    fun parseCsv_preservesChoicesAndEnabledState() {
        val csv = """
            id,type,label,chapter,required,depends_on,depends_value,choices,enabled
            name,text,Jméno,Osobní,1,,,,1
            access,select_one,Přístup,Lokalita,1,,,,1
            services,select_multi,Typy služeb,Zařízení,1,,,wifi|gsm|internet|parking,1
            gate,select_one,Brána,Zařízení,0,services,wifi,gate_a|gate_b|gate_c,0
        """.trimIndent()

        val form = FormParser.parse(csv)
        assertEquals(4, form.questions.size)
        assertEquals(listOf("wifi", "gsm", "internet", "parking"), form.questions[2].choices.map { it.code })
        assertEquals(listOf("gate_a", "gate_b", "gate_c"), form.questions[3].choices.map { it.code })
        assertEquals(false, form.questions[3].enabled)
        assertEquals("services", form.questions[3].dependsOn)
        assertEquals("wifi", form.questions[3].dependsValue)
    }

    @Test
    fun parseChoices_splitsOnPipe_andSupportsExplicitCodeEqualsLabel() {
        val csv = """
            id,type,label,chapter,choices
            services,select_multi,Služby,Zařízení,DNS=DNS|DHCP=DHCP|NONE=Žádná z uvedených
        """.trimIndent()

        val form = FormParser.parse(csv)
        val choices = form.questions.single().choices
        assertEquals(listOf("DNS", "DHCP", "NONE"), choices.map { it.code })
        assertEquals(listOf("DNS", "DHCP", "Žádná z uvedených"), choices.map { it.label })
    }

    @Test
    fun parseChoices_withoutEqualsSign_usesWholeValueAsCodeAndLabel() {
        val csv = """
            id,type,label,chapter,choices
            device,select_one,Zařízení,Lokalita,Switch|Router
        """.trimIndent()

        val form = FormParser.parse(csv)
        val choices = form.questions.single().choices
        assertEquals(listOf(Choice("Switch", "Switch"), Choice("Router", "Router")), choices)
    }

    @Test
    fun parseChoices_escapedPipe_isKeptInsideLabel() {
        val csv = """
            id,type,label,chapter,choices
            device,select_one,Zařízení,Lokalita,A=Sem \| Tam|B=Jinde
        """.trimIndent()

        val form = FormParser.parse(csv)
        val choices = form.questions.single().choices
        assertEquals("Sem | Tam", choices[0].label)
        assertEquals("Jinde", choices[1].label)
    }

    @Test
    fun csvStorage_listsCsvFilesFromStableDirectory() {
        val directory = createTempDirectory("podklad-csv").toFile()
        val file = directory.resolve("sample.csv")
        file.writeText("id,label\n1,Test\n", Charsets.UTF_8)

        val files = directory.listFiles()
            ?.filter { it.isFile && it.name.lowercase().endsWith(".csv") }
            ?.map { it.name }
            ?.sorted()
            ?: emptyList()

        assertEquals(listOf("sample.csv"), files)
    }

    @Test
    fun displayName_removesCsvSuffixFromButtonLabel() {
        assertEquals("audit_v1_0", CsvStorage.displayName("audit_v1_0.csv"))
        assertEquals("custom", CsvStorage.displayName("custom"))
    }

    @Test
    fun jsonExporter_buildsPayloadForDocxExport() {
        val form = FormDefinition(
            title = "Podklad",
            questions = listOf(
                Question("site", "text", "Název lokality", "Lokalita"),
                Question("services", "select_multi", "Služby", "Zařízení", choices = listOf(Choice("wifi", "Wifi"), Choice("internet", "Internet"))),
            ),
        )

        val payload = JsonExporter.exportFormAnswers(
            form = form,
            selectedCsv = "audit_v1_0.csv",
            answerValues = mapOf("site" to "Praha", "services" to "wifi, internet"),
            multiSelectionValues = mapOf("services" to setOf("wifi", "internet")),
        )

        assertTrue(payload.contains("\"selected_csv\": \"audit_v1_0.csv\""))
        assertTrue(payload.contains("\"site\": \"Praha\""))
        assertTrue(payload.contains("\"services\": [\"wifi\", \"internet\"]"))
    }

    @Test
    fun jsonExporter_includesNonBlankNotes_regardlessOfAnswerState() {
        val form = FormDefinition(
            title = "Podklad",
            questions = listOf(
                Question("site", "text", "Název lokality", "Lokalita"),
                Question("access", "select_one", "Přístup", "Lokalita"),
            ),
        )

        val payload = JsonExporter.exportFormAnswers(
            form = form,
            selectedCsv = "audit_v1_0.csv",
            answerValues = emptyMap(),
            multiSelectionValues = emptyMap(),
            noteValues = mapOf("site" to "Bez přístupu, zamčeno", "access" to "   "),
        )

        assertTrue(payload.contains("\"notes\""))
        assertTrue(payload.contains("\"site\": \"Bez přístupu, zamčeno\""))
        assertTrue(!payload.contains("\"access\": \"   \""))
    }

    @Test
    fun docxExporter_createsWordPackageWithJsonText() {
        val json = """{"selected_csv":"audit_v1_0.csv","title":"Podklad"}"""
        val docx = DocxExporter.createJsonDocument(json)

        val entries = mutableListOf<String>()
        val zip = java.util.zip.ZipInputStream(docx.inputStream())
        var entry = zip.nextEntry
        var documentXml = ""

        while (entry != null) {
            entries.add(entry.name)
            if (entry.name == "word/document.xml") {
                documentXml = zip.readBytes().toString(Charsets.UTF_8)
            }
            entry = zip.nextEntry
        }

        assertTrue(entries.contains("[Content_Types].xml"))
        assertTrue(entries.contains("word/document.xml"))
        assertTrue(documentXml.contains("audit_v1_0.csv"))
    }

    @Test
    fun csvFiles_withDiacritics_andBom_areNormalizedForParsing() {
        val raw = "\uFEFFid,type,label,chapter,choices\nasset,select_one,Příliš žluťoučký,Posouzení,Čistota|Technika|Bezpečnost"
        val normalized = CsvStorage.normalizeCsvText(raw)
        val form = FormParser.parse(normalized)

        assertEquals("asset", form.questions.first().id)
        assertEquals("Příliš žluťoučký", form.questions.first().label)
        assertEquals(listOf("Čistota", "Technika", "Bezpečnost"), form.questions.first().choices.map { it.code })
    }

    @Test
    fun version_1_1_defaultCsv_generatesExpectedQuestions() {
        val file = File("src/main/assets/csv/audit_v1_1.csv")
        val form = FormParser.parse(file.readText(Charsets.UTF_8))

        assertEquals(4, form.questions.size)
        assertEquals("asset_id", form.questions[0].id)
        assertEquals("alerts", form.questions[2].id)
        assertEquals(listOf("BEZ", "CIS", "TECH"), form.questions[2].choices.map { it.code })
        assertEquals(listOf("Bezpečnost", "Čistota", "Technika"), form.questions[2].choices.map { it.label })
    }

    @Test
    fun bundledDefaultCsvFiles_parseIntoGeneratedForms() {
        val directory = File("src/main/assets/csv")
        val csvFiles = directory.listFiles()
            ?.filter { it.isFile && it.name.lowercase().endsWith(".csv") }
            ?.sortedBy { it.name }
            ?: emptyList()

        assertEquals(3, csvFiles.size)

        csvFiles.forEach { file ->
            val content = file.readText(Charsets.UTF_8)
            val form = FormParser.parse(content)
            assertTrue(form.questions.isNotEmpty(), "CSV ${file.name} should generate at least one question")
        }
    }

    @Test
    fun bundledDefaultCsvFiles_haveChoicesForEverySelectQuestion() {
        // select_one/select_multi with an empty choices column renders as a bare label with no
        // tiles - indistinguishable from a rendering bug. Two rounds of "why is this question
        // blank" turned out to both be this, in different sample files - guard against a third.
        val directory = File("src/main/assets/csv")
        val csvFiles = directory.listFiles()
            ?.filter { it.isFile && it.name.lowercase().endsWith(".csv") }
            ?: emptyList()

        csvFiles.forEach { file ->
            val form = FormParser.parse(file.readText(Charsets.UTF_8))
            form.questions
                .filter { it.type.lowercase() in setOf("select_one", "select_multi") }
                .forEach { question ->
                    assertTrue(
                        question.choices.isNotEmpty(),
                        "${file.name}: '${question.id}' (${question.type}) has no choices",
                    )
                }
        }
    }
}
