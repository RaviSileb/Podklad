package com.ravisileb.podklad

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private const val PREFS_NAME = "podklad_prefs"
private const val PREF_SELECTED_CSV = "selected_csv"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PodkladTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    PodkladScreen()
                }
            }
        }
    }
}

@Composable
private fun PodkladTheme(content: @Composable () -> Unit) {
    val darkColors = darkColorScheme(
        primary = Color(0xFF7DD3FC),
        secondary = Color(0xFF38BDF8),
        background = Color(0xFF020817),
        surface = Color(0xFF0F172A),
        surfaceVariant = Color(0xFF111827),
        onPrimary = Color(0xFF082F49),
        onBackground = Color(0xFFE2E8F0),
        onSurface = Color(0xFFE2E8F0),
        outline = Color(0xFF334155),
        outlineVariant = Color(0xFF1E293B),
        error = Color(0xFFF87171),
    )

    MaterialTheme(
        colorScheme = darkColors,
        content = content,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PodkladScreen() {
    val context = LocalContext.current
    val userCsvDir = remember(context) { CsvStorage.directory(context) }
    // Plain SharedPreferences, since rememberSaveable's Bundle doesn't survive a real process
    // restart (force-stop, "swipe away" on some OEMs) - without this the app always fell back to
    // csvFiles.first() (alphabetically first) instead of what the user last imported/selected.
    val prefs = remember(context) { context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE) }
    val csvFiles = remember { mutableStateListOf<String>() }
    val selectedCsv = rememberSaveable { mutableStateOf(prefs.getString(PREF_SELECTED_CSV, "").orEmpty()) }
    val answerValues = remember { mutableStateMapOf<String, String>() }
    val multiSelectionValues = remember { mutableStateMapOf<String, MutableSet<String>>() }
    val noteValues = remember { mutableStateMapOf<String, String>() }
    var form by remember { mutableStateOf(FormDefinition("Podklad", emptyList())) }

    fun selectCsv(fileName: String) {
        selectedCsv.value = fileName
        prefs.edit().putString(PREF_SELECTED_CSV, fileName).apply()
    }

    fun refreshFiles() {
        csvFiles.clear()
        csvFiles.addAll(CsvStorage.listCsvFiles(context))
        if (csvFiles.isNotEmpty() && selectedCsv.value.isBlank()) {
            selectCsv(csvFiles.first())
        }
        if (selectedCsv.value.isNotBlank() && selectedCsv.value !in csvFiles) {
            selectCsv(csvFiles.firstOrNull() ?: "")
        }
        if (selectedCsv.value.isBlank()) {
            form = FormDefinition("Podklad", emptyList())
        }
    }

    fun loadForm(fileName: String) {
        val content = CsvStorage.readCsv(context, fileName)
        form = FormParser.parse(content)
        answerValues.clear()
        multiSelectionValues.clear()
        noteValues.clear()
    }

    val pickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult

        val pickedName = queryDisplayName(context, uri) ?: "custom.csv"
        val fileName = if (pickedName.lowercase().endsWith(".csv")) pickedName else "$pickedName.csv"
        // writeCsv()'s success/failure used to be discarded, and the caller only re-selected the
        // file if it happened to show up in a fresh listCsvFiles() call - any silent failure here
        // (unreadable stream, write error) left the form showing whatever was selected before,
        // which looked like "importing does nothing" / "always the same form".
        val imported = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val decoded = CsvStorage.decodeCsvText(input.readBytes())
                CsvStorage.writeCsv(context, fileName, decoded)
            }
        }.getOrNull() == true

        if (imported) {
            refreshFiles()
            selectCsv(fileName)
            loadForm(fileName)
        } else {
            android.widget.Toast.makeText(
                context,
                "Import se nezdařil: soubor $fileName se nepodařilo načíst nebo uložit",
                android.widget.Toast.LENGTH_LONG,
            ).show()
        }
    }

    var pendingExportJson by remember { mutableStateOf("") }
    val exportDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
    ) { uri: Uri? ->
        if (uri == null) {
            pendingExportJson = ""
            return@rememberLauncherForActivityResult
        }

        val bytes = DocxExporter.createJsonDocument(pendingExportJson)
        val saved = runCatching {
            context.contentResolver.openOutputStream(uri)?.use { output -> output.write(bytes) }
        }.isSuccess && pendingExportJson.isNotBlank()

        if (saved) {
            android.widget.Toast.makeText(
                context,
                "Export uložen do zvoleného úložiště",
                android.widget.Toast.LENGTH_SHORT,
            ).show()
        } else {
            android.widget.Toast.makeText(
                context,
                "Export se nepodařilo uložit",
                android.widget.Toast.LENGTH_SHORT,
            ).show()
        }

        pendingExportJson = ""
    }

    val deleteSelectedCsv: () -> Unit = {
        if (selectedCsv.value.isNotBlank()) {
            CsvStorage.deleteCsv(context, selectedCsv.value)
            refreshFiles()
            if (csvFiles.isNotEmpty()) {
                selectCsv(csvFiles.first())
                loadForm(selectedCsv.value)
            } else {
                selectCsv("")
                form = FormDefinition("Podklad", emptyList())
            }
        }
    }

    LaunchedEffect(Unit) {
        runCatching { CsvStorage.ensureBundledCsvFiles(context) }
        runCatching { refreshFiles() }
        if (selectedCsv.value.isNotBlank()) {
            runCatching { loadForm(selectedCsv.value) }
        }
    }

    LaunchedEffect(selectedCsv.value) {
        if (selectedCsv.value.isNotBlank()) {
            runCatching { loadForm(selectedCsv.value) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
            ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "CSV input",
                    style = MaterialTheme.typography.titleMedium,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = {
                            pickerLauncher.launch("*/*")
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Import")
                    }

                    if (selectedCsv.value.isNotBlank()) {
                        Button(
                            onClick = deleteSelectedCsv,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Smazat")
                        }
                    }
                }

                if (csvFiles.isEmpty()) {
                    Text(
                        text = "Žádné vstupní soubory nejsou k dispozici.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        csvFiles.forEach { fileName ->
                            val isSelected = selectedCsv.value == fileName
                            val label = CsvStorage.displayName(fileName)
                            Button(
                                onClick = {
                                    selectCsv(fileName)
                                    loadForm(fileName)
                                },
                                colors = if (isSelected) {
                                    ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                    )
                                } else {
                                    ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        contentColor = MaterialTheme.colorScheme.onSurface,
                                    )
                                },
                            ) {
                                Text(label)
                            }
                        }
                    }
                }
            }
        }

        Text(
            text = form.title,
            style = MaterialTheme.typography.headlineSmall,
        )

        if (form.questions.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            ) {
                Text(
                    text = "Žádný formulář nebyl načten.",
                    modifier = Modifier.padding(16.dp),
                )
            }
        } else {
            form.questions.groupBy { it.chapter.ifBlank { "General" } }.forEach { (chapter, questions) ->
                Text(
                    text = chapter,
                    style = MaterialTheme.typography.titleMedium,
                )
                questions.forEach { question ->
                    FormQuestionCard(
                        question = question,
                        answerValues = answerValues,
                        multiSelectionValues = multiSelectionValues,
                        noteValues = noteValues,
                    )
                }
            }
        }

        if (form.questions.isNotEmpty()) {
            Button(
                onClick = {
                    pendingExportJson = JsonExporter.exportFormAnswers(
                        form = form,
                        selectedCsv = selectedCsv.value,
                        answerValues = answerValues,
                        multiSelectionValues = multiSelectionValues,
                        noteValues = noteValues,
                    )
                    val timestamp = java.time.OffsetDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"))
                    exportDocumentLauncher.launch("podklad-export-$timestamp.docx")
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Export do DOCX")
            }

            Spacer(modifier = Modifier.height(96.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FormQuestionCard(
    question: Question,
    answerValues: MutableMap<String, String>,
    multiSelectionValues: MutableMap<String, MutableSet<String>>,
    noteValues: MutableMap<String, String>,
) {
    val enabled = isQuestionEnabled(question, answerValues, multiSelectionValues)

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (enabled) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant,
        ),
        border = androidx.compose.foundation.BorderStroke(1.dp, if (enabled) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = question.label,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                if (question.required) {
                    Text(
                        text = "*",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
            }

            when (question.type.lowercase()) {
                "number", "numeric", "int", "integer" -> {
                    OutlinedTextField(
                        value = answerValues[question.id].orEmpty(),
                        onValueChange = { value: String -> answerValues[question.id] = value },
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        enabled = enabled,
                    )
                }

                "date", "datetime" -> {
                    DateField(question, answerValues, enabled)
                }

                "select_one" -> {
                    SelectOneField(question, answerValues, enabled)
                }

                "select_multi" -> {
                    MultiSelectField(question, answerValues, multiSelectionValues, enabled)
                }

                "boolean", "checkbox" -> {
                    androidx.compose.material3.Switch(
                        checked = answerValues[question.id]?.equals("true", ignoreCase = true) == true,
                        onCheckedChange = { answerValues[question.id] = it.toString() },
                        enabled = enabled,
                    )
                }

                else -> {
                    OutlinedTextField(
                        value = answerValues[question.id].orEmpty(),
                        onValueChange = { value: String -> answerValues[question.id] = value },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = enabled,
                    )
                }
            }

            NoteField(question, noteValues)
        }
    }
}

// Poznámku lze přidat u libovolné otázky bez ohledu na stav odpovědi (FR-FIL-02).
@Composable
private fun NoteField(
    question: Question,
    noteValues: MutableMap<String, String>,
) {
    var expanded by rememberSaveable(question.id) { mutableStateOf(false) }
    val note = noteValues[question.id].orEmpty()

    if (expanded || note.isNotBlank()) {
        OutlinedTextField(
            value = note,
            onValueChange = { value -> noteValues[question.id] = value },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Poznámka") },
            minLines = 2,
            maxLines = 4,
        )
    } else {
        TextButton(onClick = { expanded = true }) {
            Text("+ Poznámka")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateField(
    question: Question,
    answerValues: MutableMap<String, String>,
    enabled: Boolean,
) {
    var dateDialogVisible by rememberSaveable(question.id) { mutableStateOf(false) }
    val selectedValue = answerValues[question.id].orEmpty()

    OutlinedTextField(
        value = selectedValue,
        onValueChange = { },
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        readOnly = true,
        trailingIcon = {
            IconButton(onClick = { if (enabled) dateDialogVisible = true }) {
                Icon(Icons.Default.DateRange, contentDescription = "Vybrat datum")
            }
        },
    )

    if (dateDialogVisible) {
        val initialDate = selectedValue
            .takeIf { it.isNotBlank() }
            ?.let { LocalDate.parse(it, DateTimeFormatter.ISO_LOCAL_DATE) }
            ?: LocalDate.now()
        val state = rememberDatePickerState(
            initialSelectedDateMillis = initialDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(),
        )

        DatePickerDialog(
            onDismissRequest = { dateDialogVisible = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val chosen = state.selectedDateMillis?.let {
                            Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate()
                        }
                        if (chosen != null) {
                            answerValues[question.id] = chosen.format(DateTimeFormatter.ISO_LOCAL_DATE)
                        }
                        dateDialogVisible = false
                    },
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { dateDialogVisible = false }) {
                    Text("Zrušit")
                }
            },
        ) {
            DatePicker(state = state)
        }
    }
}

// select_one/select_multi bez choices vypadá jako nenačtená/rozbitá otázka (jen label + hvězdička,
// prázdná mřížka bez dlaždic). Sloupec choices v CSV je pro tento typ prázdný - to je chyba dat,
// ne renderu, ale bez tohoto varování je od chyby importu/renderu k nerozeznání.
@Composable
private fun EmptyChoicesWarning() {
    Text(
        text = "Otázka nemá v CSV definované žádné možnosti (prázdný sloupec choices).",
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodySmall,
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SelectOneField(
    question: Question,
    answerValues: MutableMap<String, String>,
    enabled: Boolean,
) {
    if (question.choices.isEmpty()) {
        EmptyChoicesWarning()
        return
    }

    val selectedValue = answerValues[question.id].orEmpty()

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        question.choices.forEach { choice ->
            val isSelected = selectedValue == choice.code
            FilterChip(
                selected = isSelected,
                enabled = enabled,
                onClick = { if (enabled) answerValues[question.id] = choice.code },
                label = { Text(choice.label) },
                leadingIcon = if (isSelected) {
                    {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                        )
                    }
                } else {
                    null
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun MultiSelectField(
    question: Question,
    answerValues: MutableMap<String, String>,
    multiSelectionValues: MutableMap<String, MutableSet<String>>,
    enabled: Boolean,
) {
    if (question.choices.isEmpty()) {
        EmptyChoicesWarning()
        return
    }

    val selectedValues = multiSelectionValues.getOrPut(question.id) { mutableSetOf() }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        question.choices.forEach { choice ->
            val isSelected = selectedValues.contains(choice.code)
            FilterChip(
                selected = isSelected,
                enabled = enabled,
                onClick = {
                    if (enabled) {
                        // Mutating selectedValues in place is invisible to Compose - it's a plain
                        // MutableSet held as a SnapshotStateMap value, not itself observable.
                        // Reassigning a new Set back into the map is what triggers recomposition.
                        val updated = selectedValues.toMutableSet()
                        if (updated.contains(choice.code)) {
                            updated.remove(choice.code)
                        } else {
                            updated.add(choice.code)
                        }
                        multiSelectionValues[question.id] = updated
                        answerValues[question.id] = updated.joinToString(", ")
                    }
                },
                label = { Text(choice.label) },
                leadingIcon = if (isSelected) {
                    {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                        )
                    }
                } else {
                    null
                },
            )
        }
    }
}

private fun isQuestionEnabled(
    question: Question,
    answerValues: Map<String, String>,
    multiSelectionValues: Map<String, Set<String>>,
): Boolean {
    if (question.dependsOn.isNullOrBlank()) {
        return question.enabled
    }

    val dependencyValue = answerValues[question.dependsOn]
    val dependencyMulti = multiSelectionValues[question.dependsOn]

    val dependencyMatch = when {
        !dependencyValue.isNullOrBlank() -> {
            if (question.dependsValue.isNullOrBlank()) {
                dependencyValue.isNotBlank()
            } else {
                dependencyValue == question.dependsValue
            }
        }

        !dependencyMulti.isNullOrEmpty() -> {
            if (question.dependsValue.isNullOrBlank()) {
                dependencyMulti.isNotEmpty()
            } else {
                dependencyMulti.contains(question.dependsValue)
            }
        }

        else -> false
    }

    return dependencyMatch
}

private fun queryDisplayName(context: android.content.Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0 && cursor.moveToFirst()) cursor.getString(nameIndex) else null
            }
    }.getOrNull()
}
