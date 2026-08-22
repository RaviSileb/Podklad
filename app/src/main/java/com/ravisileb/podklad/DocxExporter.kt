package com.ravisileb.podklad

import android.content.Context
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object DocxExporter {
    fun saveJsonDocument(
        context: Context,
        json: String,
        fileName: String = "podklad-export-${OffsetDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))}.docx",
    ): File {
        val exportDir = File(context.filesDir, "Podklad/exports").apply { mkdirs() }
        val outputFile = File(exportDir, fileName)
        outputFile.outputStream().use { stream -> stream.write(createJsonDocument(json)) }
        return outputFile
    }

    fun createJsonDocument(json: String): ByteArray {
        val documentXml = buildDocumentXml(json)
        val output = ByteArrayOutputStream()

        ZipOutputStream(output).use { zip ->
            addEntry(zip, "[Content_Types].xml", contentTypesXml())
            addEntry(zip, "_rels/.rels", relationshipsXml())
            addEntry(zip, "docProps/core.xml", coreXml())
            addEntry(zip, "docProps/app.xml", appXml())
            addEntry(zip, "word/document.xml", documentXml)
            addEntry(zip, "word/styles.xml", stylesXml())
        }

        return output.toByteArray()
    }

    private fun addEntry(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun buildDocumentXml(json: String): String {
        val body = json.lines()
            .ifEmpty { listOf("") }
            .joinToString(separator = "") { line ->
                val text = escapeXml(line)
                "<w:p><w:r><w:t xml:space=\"preserve\">$text</w:t></w:r></w:p>"
            }

        return """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"
                xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
              <w:body>
                $body
                <w:sectPr>
                  <w:pgSz w:w="12240" w:h="15840"/>
                  <w:pgMar w:top="1440" w:right="1440" w:bottom="1440" w:left="1440" w:header="720" w:footer="720" w:gutter="0"/>
                </w:sectPr>
              </w:body>
            </w:document>
            """.trimIndent()
    }

    private fun contentTypesXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
          <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
          <Default Extension="xml" ContentType="application/xml"/>
          <Override PartName="/docProps/core.xml" ContentType="application/vnd.openxmlformats-package.core-properties+xml"/>
          <Override PartName="/docProps/app.xml" ContentType="application/vnd.openxmlformats-officedocument.extended-properties+xml"/>
          <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
          <Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>
        </Types>
        """.trimIndent()

    private fun relationshipsXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
          <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
          <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties" Target="docProps/core.xml"/>
          <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/extended-properties" Target="docProps/app.xml"/>
        </Relationships>
        """.trimIndent()

    private fun coreXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <cp:coreProperties xmlns:cp="http://schemas.openxmlformats.org/package/2006/metadata/core-properties"
            xmlns:dc="http://purl.org/dc/elements/1.1/"
            xmlns:dcterms="http://purl.org/dc/terms/"
            xmlns:dcmitype="http://purl.org/dc/dcmitype/"
            xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance">
          <dc:title>Podklad export</dc:title>
          <dc:creator>Podklad app</dc:creator>
          <cp:lastModifiedBy>Podklad app</cp:lastModifiedBy>
          <dcterms:created xsi:type="dcterms:W3CDTF">${OffsetDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)}</dcterms:created>
          <dcterms:modified xsi:type="dcterms:W3CDTF">${OffsetDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)}</dcterms:modified>
        </cp:coreProperties>
        """.trimIndent()

    private fun appXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Properties xmlns="http://schemas.openxmlformats.org/officeDocument/2006/extended-properties"
            xmlns:vt="http://schemas.openxmlformats.org/officeDocument/2006/docPropsVTypes">
          <Application>Podklad</Application>
        </Properties>
        """.trimIndent()

    private fun stylesXml(): String = """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"/>
        """.trimIndent()

    private fun escapeXml(value: String): String =
        value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
}
