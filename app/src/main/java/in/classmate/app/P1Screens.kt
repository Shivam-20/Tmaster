package `in`.classmate.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

internal fun formatMoneyAmount(value: Double): String {
    val format = NumberFormat.getNumberInstance(Locale.forLanguageTag("en-IN"))
    format.maximumFractionDigits = if (value % 1.0 == 0.0) 0 else 2
    format.minimumFractionDigits = 0
    return "₹${format.format(value)}"
}

private fun formatMoneyNumber(value: Double): String {
    val format = NumberFormat.getNumberInstance(Locale.forLanguageTag("en-IN"))
    format.maximumFractionDigits = if (value % 1.0 == 0.0) 0 else 2
    format.minimumFractionDigits = 0
    return format.format(value)
}

internal fun feedbackColor(message: String): Color {
    val text = message.lowercase(Locale.US)
    return if (listOf("could not", "invalid", "required", "must ", "not found", "don't match", "does not", "failed", "unable").any { it in text }) DsRed else DsGreen
}

internal fun formatPeriodLong(period: String): String {
    return runCatching {
        YearMonth.parse(period).format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.US))
    }.getOrDefault(period)
}

private fun formatPeriodShort(period: String): String {
    return runCatching {
        YearMonth.parse(period).format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.US))
    }.getOrDefault(period)
}

internal fun formatPaymentMethod(method: String): String = when (method.lowercase(Locale.US)) {
    "cash" -> "Cash"
    "upi" -> "UPI"
    "bank" -> "Bank"
    "other" -> "Other"
    else -> method.replaceFirstChar { it.uppercase(Locale.US) }
}

internal fun formatDob(iso: String): String {
    if (iso.isBlank()) return ""
    return runCatching {
        LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.US))
    }.getOrDefault(iso)
}

internal fun subjectPreview(subjects: String): String {
    val clean = subjects.trim()
    if (clean.isEmpty()) return "No subjects listed"
    val parts = clean.split(Regex("[,;/&·]")).map { it.trim() }.filter { it.isNotEmpty() }
    return if (parts.isEmpty()) clean else parts.joinToString(" · ")
}

private fun phoneDigits(raw: String): String = raw.filter(Char::isDigit).take(10)

internal fun formatPhoneInput(raw: String): String {
    val digits = phoneDigits(raw)
    return if (digits.length > 5) digits.take(5) + " " + digits.drop(5) else digits
}

internal fun pluralize(count: Int, singular: String, plural: String): String = "$count ${if (count == 1) singular else plural}"

@Composable
private fun DsFieldLabel(text: String) {
    Text(text, color = DsBody, fontSize = 12.sp, fontWeight = FontWeight.Medium, lineHeight = 17.sp)
}

@Composable
private fun DsHelperText(text: String) {
    Text(text, color = DsMuted, fontSize = 11.5.sp, lineHeight = 16.sp)
}

@Composable
internal fun DsInputBox(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 50.dp,
    placeholder: String = "",
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    leadingIcon: DsIcon? = null,
    prefix: String? = null,
    enabled: Boolean = true,
    onDone: () -> Unit = {}
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = true,
        textStyle = TextStyle(color = DsInk, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
        cursorBrush = SolidColor(DsTeal),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = modifier.onFocusChanged { focused = it.isFocused },
        decorationBox = { inner ->
            Row(
                Modifier.fillMaxWidth().height(height).clip(shape)
                    .background(if (enabled) DsCard else DsTrack)
                    .border(1.dp, if (focused) DsTeal else DsBorder, shape)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (leadingIcon != null) {
                    DsIconView(leadingIcon, DsMuted, size = 19.dp)
                    Spacer(Modifier.width(9.dp))
                }
                if (prefix != null) {
                    Text(prefix, color = if (value.isEmpty()) DsMuted else DsInk, fontSize = 14.sp, lineHeight = 20.sp)
                    Spacer(Modifier.width(2.dp))
                }
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) Text(placeholder, color = DsMuted, fontSize = 14.sp, maxLines = 1)
                    inner()
                }
            }
        }
    )
}

@Composable
private fun DsStaticField(text: String, modifier: Modifier = Modifier, height: Dp = 44.dp, onClick: (() -> Unit)? = null, trailingIcon: DsIcon? = null, placeholder: String = "") {
    val shape = RoundedCornerShape(14.dp)
    var base = modifier.fillMaxWidth().height(height).clip(shape).background(DsCard).border(1.dp, DsBorder, shape)
    if (onClick != null) base = base.clickable(onClick = onClick)
    Row(base.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = if (text.isBlank()) placeholder else text,
            color = if (text.isBlank()) DsMuted else DsInk,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (trailingIcon != null) {
            Spacer(Modifier.width(8.dp))
            DsIconView(trailingIcon, DsMuted, size = 20.dp)
        }
    }
}

@Composable
private fun DsFormHeader(title: String, onBack: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(56.dp)) {
        Box(
            Modifier.align(Alignment.CenterStart).padding(start = 16.dp).size(44.dp).clip(CircleShape)
                .clickable(onClick = onBack).semantics { contentDescription = "Back" },
            contentAlignment = Alignment.Center
        ) { DsIconView(DsIcon.Back, DsInk, size = 22.dp) }
        Text(title, modifier = Modifier.align(Alignment.Center), color = DsInk, fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 26.sp)
    }
}

@Composable
private fun DsFormNote(text: String) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 58.dp).clip(RoundedCornerShape(14.dp)).background(DsTealSoft).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DsIconView(DsIcon.Lock, DsTeal, size = 18.dp)
        Spacer(Modifier.width(10.dp))
        Text(text, color = DsBody, fontSize = 12.5.sp, lineHeight = 17.5.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun DsFooterMessage(message: String) {
    if (message.isNotBlank()) {
        Text(
            message,
            color = feedbackColor(message),
            fontSize = 12.5.sp,
            lineHeight = 17.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
        )
    }
}

@Composable
private fun DsChoiceChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier.height(44.dp).clip(shape).background(if (selected) DsTealSoft else DsCard)
            .border(1.dp, if (selected) DsTeal else DsBorder, shape).clickable(onClick = onClick).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (selected) DsTeal else DsBody,
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

@Composable
internal fun DsClassFormScreen(vm: ClassMateViewModel, initial: ClassRecord?) {
    var name by remember(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var subjects by remember(initial?.id) { mutableStateOf(initial?.subjects.orEmpty()) }
    var schedule by remember(initial?.id) { mutableStateOf(initial?.scheduleText.orEmpty()) }
    var fee by remember(initial?.id) { mutableStateOf(initial?.monthlyFee?.let { formatMoneyNumber(it) }.orEmpty()) }
    var saving by remember { mutableStateOf(false) }

    val amount = fee.replace(",", "").toDoubleOrNull()
    val canSave = name.isNotBlank() && amount != null && amount >= 0.0 && !saving

    Column(Modifier.fillMaxSize().background(DsCanvas)) {
        Spacer(Modifier.height(8.dp))
        DsFormHeader(if (initial == null) "Add class" else "Edit class") { if (!saving) vm.classFormOpen = false }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(top = 4.dp, bottom = 24.dp)
        ) {
            DsFieldLabel("Class name")
            Spacer(Modifier.height(4.dp))
            DsInputBox(name, { name = it.take(120) }, height = 50.dp, placeholder = "e.g. Class 10 — Mathematics")
            Spacer(Modifier.height(6.dp))
            DsHelperText("Shown to students and parents.")
            Spacer(Modifier.height(14.dp))

            DsFieldLabel("Subjects")
            Spacer(Modifier.height(4.dp))
            DsInputBox(subjects, { subjects = it.take(240) }, height = 50.dp, placeholder = "e.g. Accounts · Economics")
            Spacer(Modifier.height(14.dp))

            DsFieldLabel("Schedule")
            Spacer(Modifier.height(4.dp))
            DsInputBox(
                schedule, { schedule = it.take(160) }, height = 50.dp,
                placeholder = "e.g. Mon, Wed, Fri · 4:30 PM", leadingIcon = DsIcon.Clock
            )
            Spacer(Modifier.height(6.dp))
            DsHelperText("e.g. Mon, Wed, Fri · 4:30 PM")
            Spacer(Modifier.height(14.dp))

            DsFieldLabel("Monthly fee")
            Spacer(Modifier.height(4.dp))
            DsInputBox(
                fee, { fee = it.filter { c -> c.isDigit() || c == '.' }.take(10) }, height = 50.dp,
                placeholder = "0", prefix = "₹ ", keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done
            )
            Spacer(Modifier.height(6.dp))
            DsHelperText("Charged per student each month.")
            Spacer(Modifier.height(22.dp))

            DsFormNote("You can edit these details or add students to this class at any time.")
        }
        Column(Modifier.fillMaxWidth().background(DsCanvas)) {
            HorizontalDivider(color = DsBorder)
            Column(
                Modifier.padding(horizontal = 20.dp).padding(top = 18.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                DsFooterMessage(vm.message)
                DsButton(
                    text = if (saving) "Saving..." else if (initial == null) "Save class" else "Save changes",
                    enabled = canSave,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val value = fee.replace(",", "").toDoubleOrNull()
                        if (name.isNotBlank() && value != null && value >= 0.0 && !saving) {
                            saving = true
                            vm.saveClass(initial?.id, ClassInput(name.trim(), subjects.trim(), schedule.trim(), value)) { ok ->
                                saving = false
                                if (ok) vm.classFormOpen = false
                            }
                        }
                    }
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "Saved classes appear for students and families.",
                    color = DsMuted,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DsStudentFormScreen(vm: ClassMateViewModel, initial: Student?) {
    var name by remember(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var classId by remember(initial?.id) { mutableStateOf(initial?.classId) }
    var fee by remember(initial?.id) { mutableStateOf(initial?.monthlyFee?.let { formatMoneyNumber(it) }.orEmpty()) }
    var guardianName by remember(initial?.id) { mutableStateOf(initial?.guardianName.orEmpty()) }
    var guardianPhone by remember(initial?.id) { mutableStateOf(formatPhoneInput(initial?.guardianPhone.orEmpty())) }
    var alternatePhone by remember(initial?.id) { mutableStateOf(formatPhoneInput(initial?.alternatePhone.orEmpty())) }
    var dateOfBirth by remember(initial?.id) { mutableStateOf(initial?.dateOfBirth.orEmpty()) }
    var address by remember(initial?.id) { mutableStateOf(initial?.address.orEmpty()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    val amount = fee.replace(",", "").toDoubleOrNull()
    val canSave = name.isNotBlank() && amount != null && amount >= 0.0 && !saving

    if (showDatePicker) {
        val initialMillis = dateOfBirth.takeIf { it.isNotBlank() }?.let { iso ->
            runCatching { LocalDate.parse(iso).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }.getOrNull()
        }
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        dateOfBirth = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toString()
                    }
                    showDatePicker = false
                }) { Text("Select") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { dateOfBirth = ""; showDatePicker = false }) { Text("Clear") }
                    TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
                }
            }
        ) { DatePicker(state = pickerState) }
    }

    Column(Modifier.fillMaxSize().background(DsCanvas)) {
        Spacer(Modifier.height(8.dp))
        DsFormHeader(if (initial == null) "Add student" else "Edit student") { if (!saving) vm.studentFormOpen = false }
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(top = 4.dp, bottom = 12.dp)
        ) {
            DsFieldLabel("Student name")
            Spacer(Modifier.height(4.dp))
            DsInputBox(name, { name = it.take(120) }, height = 44.dp, placeholder = "e.g. Ananya Rao")
            Spacer(Modifier.height(6.dp))

            DsFieldLabel("Class")
            Spacer(Modifier.height(4.dp))
            LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    DsChoiceChip("No class", selected = classId == null, onClick = { classId = null })
                }
                items(vm.classes) { classRecord ->
                    DsChoiceChip(classRecord.name, selected = classId == classRecord.id, onClick = { classId = classRecord.id })
                }
            }
            Spacer(Modifier.height(14.dp))

            DsFieldLabel("Monthly fee")
            Spacer(Modifier.height(4.dp))
            DsInputBox(
                fee, { fee = it.filter { c -> c.isDigit() || c == '.' }.take(10) }, height = 44.dp,
                placeholder = "0", prefix = "₹ ", keyboardType = KeyboardType.Decimal
            )
            Spacer(Modifier.height(6.dp))

            DsFieldLabel("Guardian name")
            Spacer(Modifier.height(4.dp))
            DsInputBox(guardianName, { guardianName = it.take(120) }, height = 44.dp, placeholder = "Optional")
            Spacer(Modifier.height(6.dp))

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    DsFieldLabel("Guardian phone")
                    Spacer(Modifier.height(4.dp))
                    DsInputBox(
                        guardianPhone, { guardianPhone = formatPhoneInput(it) }, height = 44.dp,
                        placeholder = "98765 43210", keyboardType = KeyboardType.Phone
                    )
                }
                Column(Modifier.weight(1f)) {
                    DsFieldLabel("Alternate phone")
                    Spacer(Modifier.height(4.dp))
                    DsInputBox(
                        alternatePhone, { alternatePhone = formatPhoneInput(it) }, height = 44.dp,
                        placeholder = "Optional", keyboardType = KeyboardType.Phone
                    )
                }
            }
            Spacer(Modifier.height(6.dp))

            DsFieldLabel("Date of birth")
            Spacer(Modifier.height(4.dp))
            DsStaticField(
                text = formatDob(dateOfBirth),
                onClick = { showDatePicker = true },
                trailingIcon = DsIcon.Calendar,
                placeholder = "Optional"
            )
            Spacer(Modifier.height(6.dp))

            DsFieldLabel("Address")
            Spacer(Modifier.height(4.dp))
            DsInputBox(address, { address = it.take(300) }, height = 44.dp, placeholder = "Optional", imeAction = ImeAction.Done)
            Spacer(Modifier.height(14.dp))

            DsFormNote(
                if (initial == null) "Students appear in Classes, Attendance and Fees."
                else "Changes are visible to the student's family."
            )
        }
        Column(Modifier.fillMaxWidth().background(DsCanvas)) {
            HorizontalDivider(color = DsBorder)
            Column(
                Modifier.padding(horizontal = 20.dp).padding(top = 18.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                DsFooterMessage(vm.message)
                DsButton(
                    text = if (saving) "Saving..." else if (initial == null) "Save student" else "Save changes",
                    enabled = canSave,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val value = fee.replace(",", "").toDoubleOrNull()
                        if (name.isNotBlank() && value != null && value >= 0.0 && !saving) {
                            saving = true
                            vm.saveStudent(
                                initial?.id,
                                StudentInput(
                                    name = name.trim(),
                                    classId = classId,
                                    monthlyFee = value,
                                    guardianName = guardianName.trim(),
                                    guardianPhone = phoneDigits(guardianPhone),
                                    alternatePhone = phoneDigits(alternatePhone),
                                    dateOfBirth = dateOfBirth.trim(),
                                    address = address.trim()
                                )
                            ) { ok ->
                                saving = false
                                if (ok) vm.studentFormOpen = false
                            }
                        }
                    }
                )
            }
        }
    }
}

@Composable
internal fun DsClassesScreen(vm: ClassMateViewModel) {
    val openForm: (ClassRecord?) -> Unit = { record ->
        vm.message = ""
        vm.editingClass = record
        vm.classFormOpen = true
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Classes", color = DsInk, fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 32.sp)
                if (vm.classes.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "${pluralize(vm.classes.size, "class", "classes")} · ${pluralize(vm.students.size, "student", "students")}",
                        color = DsBody, fontSize = 12.5.sp, lineHeight = 18.sp
                    )
                }
            }
            DsRoundIconButton(DsIcon.Plus, "Add class", onClick = { openForm(null) })
        }
        if (vm.classes.isEmpty()) {
            Spacer(Modifier.height(12.dp))
            DsEmptyClasses { openForm(null) }
        } else {
            Spacer(Modifier.height(16.dp))
            LazyColumn(
                Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                items(vm.classes, key = { it.id }) { classRecord ->
                    val count = vm.students.count { s ->
                        s.classId == classRecord.id || (s.classId == null && s.className == classRecord.name)
                    }
                    DsClassCard(classRecord, count) { openForm(classRecord) }
                }
            }
        }
        if (vm.message.isNotBlank()) {
            Text(
                vm.message, color = feedbackColor(vm.message), fontSize = 12.5.sp,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

private fun classTileText(name: String): String {
    val digits = Regex("\\d+").find(name)?.value
    if (digits != null) return digits.take(2)
    val letters = name.filter(Char::isLetter).take(2).uppercase(Locale.US)
    return letters.ifBlank { "CL" }
}

@Composable
private fun DsClassCard(record: ClassRecord, studentCount: Int, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier.fillMaxWidth().height(136.dp).clip(shape).background(DsCard).border(1.dp, DsBorder, shape)
            .clickable(onClick = onClick).padding(start = 14.dp, end = 14.dp, top = 16.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Box(
                Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(DsTealSoft),
                contentAlignment = Alignment.Center
            ) {
                Text(classTileText(record.name), color = DsTeal, fontSize = 15.sp, fontWeight = FontWeight.Bold, lineHeight = 20.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    record.name, color = DsInk, fontSize = 15.5.sp, fontWeight = FontWeight.Bold,
                    lineHeight = 21.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    subjectPreview(record.subjects), color = DsBody, fontSize = 12.5.sp,
                    lineHeight = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DsIconView(DsIcon.Clock, DsMuted, size = 13.dp)
                    Spacer(Modifier.width(5.dp))
                    Text(
                        record.scheduleText.ifBlank { "Schedule not set" }, color = DsMuted,
                        fontSize = 12.sp, lineHeight = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = DsBorder)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(pluralize(studentCount, "student", "students"), color = DsBody, fontSize = 12.5.sp, lineHeight = 18.sp)
            Spacer(Modifier.weight(1f))
            Text("${formatMoneyAmount(record.monthlyFee)}/mo", color = DsInk, fontSize = 13.sp, fontWeight = FontWeight.Bold, lineHeight = 18.sp)
        }
    }
}

@Composable
internal fun DsStudentsScreen(vm: ClassMateViewModel) {
    var query by remember { mutableStateOf("") }
    var selectedClassId by remember { mutableStateOf<Long?>(null) }
    val canEdit = vm.role == "Tutor"
    val selectedClass = vm.classes.firstOrNull { it.id == selectedClassId }

    LaunchedEffect(vm.classes) {
        if (selectedClassId != null && vm.classes.none { it.id == selectedClassId }) selectedClassId = null
    }

    val openForm: (Student?) -> Unit = { student ->
        vm.message = ""
        vm.editingStudent = student
        vm.studentFormOpen = true
    }

    val trimmedQuery = query.trim()
    val filtered = vm.students.filter { student ->
        val inClass = selectedClassId == null || student.classId == selectedClassId ||
            (student.classId == null && selectedClass != null && student.className == selectedClass.name)
        val matchesQuery = trimmedQuery.isEmpty() || listOf(
            student.name, student.className.orEmpty(), student.guardianName.orEmpty(), student.guardianPhone.orEmpty()
        ).any { it.contains(trimmedQuery, ignoreCase = true) }
        inClass && matchesQuery
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Students", color = DsInk, fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 32.sp)
                if (vm.students.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "${pluralize(vm.students.size, "student", "students")} · ${pluralize(vm.classes.size, "class", "classes")}",
                        color = DsBody, fontSize = 12.5.sp, lineHeight = 18.sp
                    )
                }
            }
            if (canEdit) DsRoundIconButton(DsIcon.Plus, "Add student", onClick = { openForm(null) })
        }
        Spacer(Modifier.height(16.dp))
        DsSearchField(query, { query = it }, modifier = Modifier.fillMaxWidth(), placeholder = "Search name, class or guardian")
        if (vm.students.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    DsFilterChip("All ${vm.students.size}", selected = selectedClassId == null, onClick = { selectedClassId = null })
                }
                items(vm.classes, key = { it.id }) { classRecord ->
                    DsFilterChip(classRecord.name, selected = selectedClassId == classRecord.id, onClick = { selectedClassId = classRecord.id })
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        when {
            vm.students.isEmpty() -> {
                Column(
                    Modifier.fillMaxWidth().weight(1f).padding(top = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(Modifier.size(110.dp).clip(CircleShape).background(DsTealSoft), contentAlignment = Alignment.Center) {
                        DsIconView(DsIcon.Students, DsTeal, size = 42.dp)
                    }
                    Spacer(Modifier.height(20.dp))
                    Text("No students yet", color = DsInk, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (canEdit) "Add your first student to start tracking attendance and fees."
                        else "No student records are linked to your account yet.",
                        color = DsBody, fontSize = 13.5.sp, lineHeight = 19.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.width(270.dp)
                    )
                    if (canEdit) {
                        Spacer(Modifier.height(18.dp))
                        DsButton("Add student", { openForm(null) }, modifier = Modifier.width(200.dp))
                    }
                }
            }
            filtered.isEmpty() && trimmedQuery.isNotEmpty() -> {
                DsEmptyStudentsSearch(query) { query = "" }
            }
            filtered.isEmpty() -> {
                Column(
                    Modifier.fillMaxWidth().weight(1f).padding(top = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(Modifier.size(110.dp).clip(CircleShape).background(DsTealSoft), contentAlignment = Alignment.Center) {
                        DsIconView(DsIcon.Students, DsTeal, size = 42.dp)
                    }
                    Spacer(Modifier.height(20.dp))
                    Text("No students in this class", color = DsInk, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(6.dp))
                    Text("Try another class or show all students.", color = DsBody, fontSize = 13.5.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(16.dp))
                    DsButton("Show all students", { selectedClassId = null }, modifier = Modifier.width(220.dp))
                }
            }
            else -> {
                LazyColumn(
                    Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    items(filtered, key = { it.id }) { student ->
                        val editAction: (() -> Unit)? = if (canEdit) { { openForm(student) } } else null
                        DsStudentCard(student, editAction)
                    }
                }
            }
        }
        if (vm.message.isNotBlank()) {
            Text(
                vm.message, color = feedbackColor(vm.message), fontSize = 12.5.sp,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

@Composable
private fun DsStudentCard(student: Student, onClick: (() -> Unit)?) {
    val shape = RoundedCornerShape(18.dp)
    var cardModifier = Modifier.fillMaxWidth().height(94.dp).clip(shape).background(DsCard).border(1.dp, DsBorder, shape)
    if (onClick != null) cardModifier = cardModifier.clickable(onClick = onClick)

    Row(
        cardModifier.padding(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(42.dp).clip(CircleShape).background(DsTealSoft),
            contentAlignment = Alignment.Center
        ) {
            Text(studentInitials(student.name), color = DsTeal, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, lineHeight = 16.sp)
        }
        Spacer(Modifier.width(14.dp))
        Box(Modifier.weight(1f).fillMaxHeight()) {
            Column(Modifier.fillMaxWidth()) {
                Text(
                    student.name, color = DsInk, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                    lineHeight = 21.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 92.dp)
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    student.className ?: "No class", color = DsBody, fontSize = 11.5.sp,
                    lineHeight = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(5.dp))
                val guardian = student.guardianName?.takeIf { it.isNotBlank() }?.let { "Guardian · $it" }
                    ?: student.guardianPhone?.takeIf { it.isNotBlank() }?.let { "Guardian · $it" }
                    ?: "Guardian not added"
                Text(
                    guardian, color = DsMuted, fontSize = 11.5.sp, lineHeight = 16.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 76.dp)
                )
            }
            Text(
                formatMoneyAmount(student.monthlyFee), color = DsInk, fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold, lineHeight = 19.sp, modifier = Modifier.align(Alignment.TopEnd)
            )
            if (onClick != null) {
                Row(Modifier.align(Alignment.BottomEnd), verticalAlignment = Alignment.CenterVertically) {
                    Text("Edit", color = DsTeal, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, lineHeight = 17.sp)
                    Spacer(Modifier.width(4.dp))
                    DsIconView(DsIcon.ChevronRight, DsMuted, size = 16.dp)
                }
            }
        }
    }
}

@Composable
internal fun DsFeesScreen(vm: ClassMateViewModel) {
    var showSheet by remember { mutableStateOf(false) }
    val displayPeriod = vm.payments.maxByOrNull { it.period }?.period ?: YearMonth.now().toString()
    val periodPayments = vm.payments.filter { it.period == displayPeriod }
    val collected = periodPayments.sumOf { it.amount }
    val monthLabel = formatPeriodLong(displayPeriod)
    val monthShort = formatPeriodShort(displayPeriod)

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text("Fees", color = DsInk, fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 32.sp)
                Spacer(Modifier.height(2.dp))
                Text("Payments recorded this month", color = DsBody, fontSize = 12.5.sp, lineHeight = 18.sp)
            }
            Row(
                Modifier.height(36.dp).clip(RoundedCornerShape(18.dp)).background(DsCard)
                    .border(1.dp, DsBorder, RoundedCornerShape(18.dp)).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DsIconView(DsIcon.Calendar, DsTeal, size = 16.dp)
                Spacer(Modifier.width(6.dp))
                Text(monthShort, color = DsInk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, lineHeight = 16.sp)
            }
        }
        Spacer(Modifier.height(18.dp))
        Box(
            Modifier.fillMaxWidth().height(130.dp).clip(RoundedCornerShape(18.dp)).background(DsCard)
                .border(1.dp, DsBorder, RoundedCornerShape(18.dp))
        ) {
            Column(Modifier.align(Alignment.CenterStart).padding(16.dp)) {
                Text("Collected in ${monthLabel.substringBefore(' ')}", color = DsBody, fontSize = 12.sp, fontWeight = FontWeight.Medium, lineHeight = 17.sp)
                Spacer(Modifier.height(3.dp))
                Text(formatMoneyAmount(collected), color = DsInk, fontSize = 31.sp, fontWeight = FontWeight.Bold, lineHeight = 41.sp)
                Spacer(Modifier.height(19.dp))
                Text("${pluralize(periodPayments.size, "payment", "payments")} recorded", color = DsMuted, fontSize = 12.sp, lineHeight = 17.sp)
            }
            Box(
                Modifier.align(Alignment.TopEnd).padding(top = 18.dp, end = 16.dp).size(46.dp)
                    .clip(RoundedCornerShape(14.dp)).background(DsTealSoft),
                contentAlignment = Alignment.Center
            ) {
                DsIconView(DsIcon.Fees, DsTeal, size = 22.dp)
            }
        }
        Spacer(Modifier.height(18.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 12.dp)) {
            Text("Recent payments", color = DsInk, fontSize = 15.sp, fontWeight = FontWeight.Bold, lineHeight = 21.sp)
            Spacer(Modifier.height(10.dp))
            if (vm.payments.isEmpty()) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(DsCard)
                        .border(1.dp, DsBorder, RoundedCornerShape(18.dp)).padding(horizontal = 16.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    DsIconView(DsIcon.Fees, DsMuted, size = 32.dp)
                    Spacer(Modifier.height(10.dp))
                    Text("No payments recorded yet", color = DsInk, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text("Record a payment to see it appear here.", color = DsBody, fontSize = 12.sp, lineHeight = 17.sp)
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    vm.payments.forEach { payment ->
                        DsPaymentCard(payment)
                    }
                }
            }
        }
        Column(Modifier.fillMaxWidth().background(DsCanvas).padding(bottom = 12.dp)) {
            DsFooterMessage(vm.message)
            Button(
                onClick = { vm.message = ""; showSheet = true },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = DsTeal, contentColor = Color.White),
                contentPadding = PaddingValues(0.dp)
            ) {
                DsIconView(DsIcon.Fees, Color.White, size = 20.dp)
                Spacer(Modifier.width(8.dp))
                Text("Record payment", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
    if (showSheet) {
        PaymentSheet(vm) { showSheet = false }
    }
}

@Composable
private fun DsPaymentCard(payment: PaymentRecord) {
    Row(
        Modifier.fillMaxWidth().height(80.dp).clip(RoundedCornerShape(18.dp)).background(DsCard)
            .border(1.dp, DsBorder, RoundedCornerShape(18.dp)).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(DsTealSoft), contentAlignment = Alignment.Center) {
            Text(studentInitials(payment.studentName), color = DsTeal, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                payment.studentName, color = DsInk, fontSize = 13.5.sp, fontWeight = FontWeight.Bold,
                lineHeight = 19.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Text(
                "${formatPeriodLong(payment.period)} · ${formatPaymentMethod(payment.method)}",
                color = DsBody, fontSize = 11.5.sp, lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            formatMoneyAmount(payment.amount), color = DsInk, fontSize = 15.sp,
            fontWeight = FontWeight.Bold, lineHeight = 21.sp
        )
    }
}

@Composable
private fun DsMethodChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier.height(44.dp).clip(shape).background(if (selected) DsTealSoft else DsCard)
            .border(1.dp, if (selected) DsTeal else DsBorder, shape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (selected) DsTeal else DsBody, fontSize = 12.5.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PaymentSheet(vm: ClassMateViewModel, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedId by remember { mutableStateOf(vm.students.firstOrNull()?.id) }
    var amount by remember {
        mutableStateOf(
            vm.students.firstOrNull()?.monthlyFee?.takeIf { it > 0.0 }?.let { formatMoneyNumber(it) }.orEmpty()
        )
    }
    val period = remember { YearMonth.now().toString() }
    var method by remember { mutableStateOf("cash") }
    var showPicker by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val selected = vm.students.firstOrNull { it.id == selectedId }
    val amountValue = amount.replace(",", "").toDoubleOrNull()
    val canSave = selected != null && amountValue != null && amountValue > 0.0 && !saving

    ModalBottomSheet(
        onDismissRequest = { if (!saving) onDismiss() },
        sheetState = sheetState,
        containerColor = DsCard,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        tonalElevation = 0.dp,
        dragHandle = {
            Box(
                Modifier.padding(top = 14.dp, bottom = 2.dp).size(width = 48.dp, height = 5.dp)
                    .clip(RoundedCornerShape(3.dp)).background(DsBorder)
            )
        }
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 18.dp)) {
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth()) {
                Column(Modifier.align(Alignment.CenterStart).padding(end = 56.dp)) {
                    Text("Record payment", color = DsInk, fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 27.sp)
                    Spacer(Modifier.height(2.dp))
                    Text("Add a payment to a student's fee record.", color = DsBody, fontSize = 12.5.sp, lineHeight = 17.sp)
                }
                Box(
                    Modifier.align(Alignment.TopEnd).offset(y = (-4).dp).size(44.dp).clip(CircleShape)
                        .background(DsTrack).clickable(enabled = !saving, onClick = onDismiss)
                        .semantics { contentDescription = "Close" },
                    contentAlignment = Alignment.Center
                ) { DsIconView(DsIcon.Close, DsInk, size = 18.dp) }
            }
            Spacer(Modifier.height(18.dp))
            DsFieldLabel("Student")
            Spacer(Modifier.height(4.dp))
            val selectShape = RoundedCornerShape(14.dp)
            Row(
                Modifier.fillMaxWidth().height(54.dp).clip(selectShape).background(DsCard)
                    .border(1.dp, DsBorder, selectShape)
                    .clickable(enabled = vm.students.isNotEmpty() && !saving) { showPicker = true }
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selected != null) {
                    Box(Modifier.size(32.dp).clip(CircleShape).background(DsTealSoft), contentAlignment = Alignment.Center) {
                        Text(studentInitials(selected.name), color = DsTeal, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(selected.name, color = DsInk, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, lineHeight = 19.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(1.dp))
                        Text(
                            "${selected.className ?: "No class"} · ${formatMoneyAmount(selected.monthlyFee)}/mo",
                            color = DsBody, fontSize = 11.5.sp, lineHeight = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Text("Select a student", color = DsMuted, fontSize = 14.sp, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.width(8.dp))
                DsIconView(DsIcon.ChevronRight, DsMuted, size = 20.dp)
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    DsFieldLabel("Period")
                    Spacer(Modifier.height(4.dp))
                    DsStaticField(formatPeriodLong(period), height = 50.dp)
                }
                Column(Modifier.weight(1f)) {
                    DsFieldLabel("Amount")
                    Spacer(Modifier.height(4.dp))
                    DsInputBox(
                        amount, { amount = it.filter { c -> c.isDigit() || c == '.' }.take(10) },
                        height = 50.dp, placeholder = "0", prefix = "₹ ",
                        keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            DsFieldLabel("Payment method")
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("cash" to "Cash", "upi" to "UPI", "bank" to "Bank", "other" to "Other").forEach { (value, label) ->
                    DsMethodChip(label, method == value, onClick = { method = value }, modifier = Modifier.weight(1f))
                }
            }
            if (vm.students.isEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text("Add a student before recording a payment.", color = DsRed, fontSize = 12.5.sp, lineHeight = 17.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            if (error.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(error, color = DsRed, fontSize = 12.5.sp, lineHeight = 17.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(22.dp))
            DsButton(
                text = if (saving) "Recording..." else "Record payment",
                enabled = canSave,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val value = amount.replace(",", "").toDoubleOrNull()
                    if (selected != null && value != null && value > 0.0 && !saving) {
                        error = ""
                        saving = true
                        vm.addPayment(selected.id, value, method, period) { ok ->
                            saving = false
                            if (ok) onDismiss() else error = vm.message.ifBlank { "Could not record payment." }
                        }
                    }
                }
            )
            Spacer(Modifier.height(6.dp))
            Box(
                Modifier.fillMaxWidth().height(44.dp).clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = !saving, onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Text("Cancel", color = DsBody, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }

    if (showPicker) {
        Dialog(onDismissRequest = { showPicker = false }) {
            Surface(shape = RoundedCornerShape(20.dp), color = DsCard) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    Text("Select student", color = DsInk, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    if (vm.students.isEmpty()) {
                        Text("No students available.", color = DsBody, fontSize = 13.sp)
                    } else {
                        LazyColumn(Modifier.heightIn(max = 340.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(vm.students, key = { it.id }) { student ->
                                Row(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            selectedId = student.id
                                            amount = student.monthlyFee.takeIf { it > 0.0 }?.let { formatMoneyNumber(it) }.orEmpty()
                                            showPicker = false
                                        }
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(Modifier.size(36.dp).clip(CircleShape).background(DsTealSoft), contentAlignment = Alignment.Center) {
                                        Text(studentInitials(student.name), color = DsTeal, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(student.name, color = DsInk, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, lineHeight = 19.sp)
                                        Text(
                                            "${student.className ?: "No class"} · ${formatMoneyAmount(student.monthlyFee)}/mo",
                                            color = DsBody, fontSize = 11.5.sp, lineHeight = 16.sp
                                        )
                                    }
                                    if (student.id == selectedId) {
                                        Spacer(Modifier.width(8.dp))
                                        DsIconView(DsIcon.Check, DsTeal, size = 18.dp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
