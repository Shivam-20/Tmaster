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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val DsFamilyAvatar = Color(0xFFD9F2E5)
private val DsChipSelected = Color(0xFF06635E)

private fun attendancePercent(present: Int, total: Int): Int =
    if (total == 0) 0 else Math.round(present * 100.0 / total).toInt()

private fun attendanceFraction(present: Int, total: Int): Float =
    if (total == 0) 0f else (present.toFloat() / total).coerceIn(0f, 1f)

private fun classRecordFor(vm: ClassMateViewModel, student: Student?): ClassRecord? {
    val classId = student?.classId
    val className = student?.className?.trim().orEmpty()
    return vm.classes.firstOrNull {
        (classId != null && it.id == classId) || (className.isNotEmpty() && it.name == className)
    }
}

private fun classLineFor(vm: ClassMateViewModel, student: Student?): String {
    val record = classRecordFor(vm, student)
    val className = student?.className?.trim()?.takeIf { it.isNotEmpty() }
        ?: record?.name?.trim()?.takeIf { it.isNotEmpty() }
        ?: "No class assigned"
    val subjects = record?.subjects?.trim()?.takeIf { it.isNotEmpty() }?.let { subjectPreview(it) }
    return if (subjects != null) "$className — $subjects" else className
}

private fun profileCardMeta(vm: ClassMateViewModel, student: Student?): String {
    val line = classLineFor(vm, student)
    val fee = student?.monthlyFee?.takeIf { it > 0.0 }
    return if (fee != null) "$line · ${formatMoneyAmount(fee)}/mo" else line
}

private fun welcomeName(student: Student?): String? {
    val text = student?.name?.trim().orEmpty()
    if (text.isEmpty()) return null
    return text.split(Regex("\\s+")).firstOrNull()
}

private fun phoneDisplay(raw: String?): String {
    val text = raw?.trim().orEmpty()
    if (text.isEmpty()) return "Not added"
    val digits = text.filter(Char::isDigit)
    val local = when {
        digits.length == 10 -> digits
        digits.length == 11 && digits.startsWith("0") -> digits.drop(1)
        digits.length == 12 && digits.startsWith("91") -> digits.drop(2)
        else -> ""
    }
    return if (local.length == 10) local.take(5) + " " + local.drop(5) else text
}

@Composable
private fun DsFamilyHeader(title: String, subtitle: String, readOnly: Boolean = false) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Text(
                title,
                modifier = Modifier.weight(1f),
                color = DsInk,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 32.sp
            )
            if (readOnly) DsReadOnlyPill()
        }
        Spacer(Modifier.height(2.dp))
        Text(subtitle, color = DsBody, fontSize = 12.5.sp, lineHeight = 18.sp)
    }
}

@Composable
private fun DsReadOnlyPill() {
    Row(
        Modifier.width(96.dp).height(34.dp).clip(RoundedCornerShape(17.dp)).background(DsCard)
            .border(1.dp, DsBorder, RoundedCornerShape(17.dp)).padding(start = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DsIconView(DsIcon.Lock, DsMuted, size = 16.dp)
        Spacer(Modifier.width(5.dp))
        Text("Read only", color = DsMuted, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, lineHeight = 16.sp, maxLines = 1)
    }
}

@Composable
private fun DsProgressTrack(fraction: Float, modifier: Modifier = Modifier) {
    Box(
        modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(DsTrack)
    ) {
        if (fraction > 0f) {
            Box(
                Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp)).background(DsTeal)
            )
        }
    }
}

@Composable
private fun DsFamilyNote(text: String, minHeight: Dp, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().heightIn(min = minHeight).clip(RoundedCornerShape(18.dp))
            .background(DsTealSoft).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        DsIconView(DsIcon.Lock, DsTeal, size = 20.dp)
        Spacer(Modifier.width(10.dp))
        Text(text, color = DsBody, fontSize = 12.5.sp, lineHeight = 17.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun DsFamilyEmpty(title: String, body: String) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(DsCard)
            .border(1.dp, DsBorder, RoundedCornerShape(18.dp)).padding(horizontal = 16.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, color = DsInk, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 19.sp)
        Spacer(Modifier.height(4.dp))
        Text(body, color = DsBody, fontSize = 12.5.sp, lineHeight = 17.sp, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun DsFamilyHomeScreen(vm: ClassMateViewModel, modifier: Modifier = Modifier) {
    val student = vm.students.firstOrNull()
    val totalSessions = vm.attendance.size
    val presentSessions = vm.attendance.count { it.present }
    val percent = attendancePercent(presentSessions, totalSessions)
    val fraction = attendanceFraction(presentSessions, totalSessions)
    val feesTotal = vm.payments.sumOf { it.amount }
    val cardShape = RoundedCornerShape(18.dp)
    val firstName = welcomeName(student)

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (firstName != null) "Welcome, $firstName" else "Welcome",
                    color = DsInk,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 32.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text("Your learning records at a glance.", color = DsBody, fontSize = 12.5.sp, lineHeight = 18.sp)
            }
            Spacer(Modifier.width(12.dp))
            Box(
                Modifier.size(42.dp).clip(CircleShape).background(DsFamilyAvatar)
                    .clickable { vm.page = "Profile"; vm.loadStudents() }
                    .semantics { contentDescription = "Profile" },
                contentAlignment = Alignment.Center
            ) {
                Text(studentInitials(student?.name ?: vm.role), color = DsTeal, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(28.dp))
        Column(
            Modifier.fillMaxWidth().heightIn(min = 196.dp).clip(cardShape).background(DsCard)
                .border(1.dp, DsBorder, cardShape)
                .clickable { vm.page = "Attendance"; vm.loadAttendance() }
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(DsGreenSoft),
                    contentAlignment = Alignment.Center
                ) { DsIconView(DsIcon.Attendance, DsGreen, size = 22.dp) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Attendance", color = DsInk, fontSize = 14.sp, fontWeight = FontWeight.Bold, lineHeight = 18.sp)
                    Spacer(Modifier.height(2.dp))
                    Text("This term", color = DsBody, fontSize = 11.5.sp, lineHeight = 16.sp)
                }
                Box(
                    Modifier.widthIn(min = 54.dp).height(28.dp).clip(RoundedCornerShape(14.dp))
                        .background(DsGreenSoft).padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("$percent%", color = DsGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold, lineHeight = 16.sp)
                }
            }
            Spacer(Modifier.height(6.dp))
            Text("$percent%", color = DsInk, fontSize = 32.sp, fontWeight = FontWeight.Bold, lineHeight = 42.sp)
            Text(
                text = if (totalSessions == 0) "No sessions marked yet" else "$presentSessions of $totalSessions sessions present",
                color = DsBody,
                fontSize = 12.5.sp,
                lineHeight = 17.sp
            )
            Spacer(Modifier.height(11.dp))
            DsProgressTrack(fraction)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.height(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("View attendance", color = DsTeal, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, lineHeight = 17.sp)
                Spacer(Modifier.width(4.dp))
                DsIconView(DsIcon.ChevronRight, DsTeal, size = 16.dp)
            }
        }
        Spacer(Modifier.height(16.dp))
        Column(
            Modifier.fillMaxWidth().heightIn(min = 148.dp).clip(cardShape).background(DsCard)
                .border(1.dp, DsBorder, cardShape)
                .clickable { vm.page = "Fees"; vm.loadPayments() }
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(DsAmberSoft),
                    contentAlignment = Alignment.Center
                ) { DsIconView(DsIcon.Fees, DsAmber, size = 22.dp) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Fee payments", color = DsInk, fontSize = 14.sp, fontWeight = FontWeight.Bold, lineHeight = 18.sp)
                    Spacer(Modifier.height(2.dp))
                    Text("Recorded by your tutor", color = DsBody, fontSize = 11.5.sp, lineHeight = 16.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(formatMoneyAmount(feesTotal), color = DsInk, fontSize = 30.sp, fontWeight = FontWeight.Bold, lineHeight = 38.sp)
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    pluralize(vm.payments.size, "payment", "payments") + " recorded",
                    color = DsMuted,
                    fontSize = 11.5.sp,
                    lineHeight = 17.sp,
                    modifier = Modifier.weight(1f)
                )
                Text("View history", color = DsTeal, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, lineHeight = 17.sp)
            }
        }
        Spacer(Modifier.height(22.dp))
        Text("Your details", color = DsInk, fontSize = 15.sp, fontWeight = FontWeight.Bold, lineHeight = 21.sp)
        Spacer(Modifier.height(4.dp))
        Row(
            Modifier.fillMaxWidth().height(88.dp).clip(cardShape).background(DsCard)
                .border(1.dp, DsBorder, cardShape)
                .clickable { vm.page = "Profile"; vm.loadStudents() }
                .padding(start = 16.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(DsFamilyAvatar),
                contentAlignment = Alignment.Center
            ) {
                Text(studentInitials(student?.name ?: vm.role), color = DsTeal, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    student?.name ?: "Your profile",
                    color = DsInk,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 20.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    profileCardMeta(vm, student),
                    color = DsBody,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            DsIconView(DsIcon.ChevronRight, DsMuted, size = 20.dp)
        }
        Spacer(Modifier.height(18.dp))
        DsFamilyNote("This is a read-only view. Your tutor updates your records.", minHeight = 64.dp)
    }
}

@Composable
private fun DsSubjectChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier.height(38.dp).clip(shape).background(if (selected) DsChipSelected else DsCard)
            .border(1.dp, if (selected) DsChipSelected else DsBorder, shape)
            .clickable(onClick = onClick).padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (selected) Color.White else DsBody,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            lineHeight = 16.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun DsSessionCard(row: AttendanceRecord) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.fillMaxWidth().height(64.dp).clip(shape).background(DsCard)
            .border(1.dp, DsBorder, shape).padding(start = 12.dp, end = 22.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(DsGreenSoft),
            contentAlignment = Alignment.Center
        ) { DsIconView(DsIcon.Attendance, DsGreen, size = 18.dp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                row.subject,
                color = DsInk,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 19.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text("Marked session", color = DsBody, fontSize = 11.5.sp, lineHeight = 16.sp)
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier.width(78.dp).height(28.dp).clip(RoundedCornerShape(14.dp))
                .background(if (row.present) DsGreenSoft else DsRedSoft),
            contentAlignment = Alignment.Center
        ) {
            Text(
                if (row.present) "Present" else "Absent",
                color = if (row.present) DsGreen else DsRed,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = 16.sp
            )
        }
    }
}

@Composable
internal fun DsFamilyAttendanceScreen(vm: ClassMateViewModel, modifier: Modifier = Modifier) {
    val student = vm.students.firstOrNull()
    val total = vm.attendance.size
    val present = vm.attendance.count { it.present }
    val percent = attendancePercent(present, total)
    val fraction = attendanceFraction(present, total)
    val subjects = vm.attendance.map { it.subject.trim() }
        .filter { it.isNotEmpty() && !it.equals("All subjects", ignoreCase = true) }
        .distinct()
    var selectedSubject by remember { mutableStateOf("All subjects") }
    val activeSubject = if (selectedSubject == "All subjects" || selectedSubject in subjects) selectedSubject else "All subjects"
    val filtered = if (activeSubject == "All subjects") vm.attendance else vm.attendance.filter { it.subject.trim() == activeSubject }
    val subtitle = listOfNotNull(
        student?.name?.trim()?.takeIf { it.isNotEmpty() },
        student?.className?.trim()?.takeIf { it.isNotEmpty() }
    ).joinToString(" · ").ifEmpty { "Your attendance record" }
    val cardShape = RoundedCornerShape(18.dp)

    Column(modifier.fillMaxSize()) {
        DsFamilyHeader("Attendance", subtitle, readOnly = true)
        Spacer(Modifier.height(24.dp))
        Column(
            Modifier.fillMaxWidth().heightIn(min = 144.dp).clip(cardShape).background(DsCard)
                .border(1.dp, DsBorder, cardShape).padding(16.dp)
        ) {
            Text("Overall attendance", color = DsBody, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, lineHeight = 17.sp)
            Spacer(Modifier.height(2.dp))
            Text("$percent%", color = DsInk, fontSize = 32.sp, fontWeight = FontWeight.Bold, lineHeight = 48.sp)
            Spacer(Modifier.height(8.dp))
            Text(
                if (total == 0) "No sessions marked yet" else "$present of $total marked sessions",
                color = DsBody,
                fontSize = 12.5.sp,
                lineHeight = 18.sp
            )
            Spacer(Modifier.height(11.dp))
            DsProgressTrack(fraction)
        }
        Spacer(Modifier.height(18.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(end = 4.dp)) {
            item { DsSubjectChip("All subjects", activeSubject == "All subjects") { selectedSubject = "All subjects" } }
            items(subjects) { subject ->
                DsSubjectChip(subject, activeSubject == subject) { selectedSubject = subject }
            }
        }
        Spacer(Modifier.height(20.dp))
        Text("Session history", color = DsInk, fontSize = 15.sp, fontWeight = FontWeight.Bold, lineHeight = 21.sp)
        Spacer(Modifier.height(5.dp))
        LazyColumn(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    DsFamilyEmpty(
                        "No sessions recorded yet",
                        if (activeSubject == "All subjects") "Your tutor will record attendance sessions here."
                        else "No sessions are recorded for $activeSubject yet."
                    )
                }
            } else {
                items(filtered) { row -> DsSessionCard(row) }
            }
            item {
                Text(
                    "Attendance is recorded by your tutor.",
                    color = DsMuted,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun DsFamilyPaymentCard(payment: PaymentRecord) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.fillMaxWidth().height(82.dp).clip(shape).background(DsCard)
            .border(1.dp, DsBorder, shape).padding(start = 12.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(DsAmberSoft),
            contentAlignment = Alignment.Center
        ) { DsIconView(DsIcon.Fees, DsAmber, size = 18.dp) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                formatPeriodLong(payment.period),
                color = DsInk,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 19.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(3.dp))
            Text(
                "${formatPaymentMethod(payment.method)} payment",
                color = DsBody,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(formatMoneyAmount(payment.amount), color = DsInk, fontSize = 15.sp, fontWeight = FontWeight.Bold, lineHeight = 21.sp)
    }
}

@Composable
internal fun DsFamilyFeesScreen(vm: ClassMateViewModel, modifier: Modifier = Modifier) {
    val student = vm.students.firstOrNull()
    val total = vm.payments.sumOf { it.amount }
    val count = vm.payments.size
    val latestPeriod = vm.payments.map { it.period }.filter { it.isNotBlank() }.maxOrNull()
    val detail = if (count == 0) {
        "No payments recorded yet"
    } else {
        buildString {
            append(pluralize(count, "payment", "payments"))
            if (latestPeriod != null) append(" · Latest ${formatPeriodLong(latestPeriod)}")
        }
    }
    val subtitle = listOfNotNull(
        student?.name?.trim()?.takeIf { it.isNotEmpty() },
        "Payment history"
    ).joinToString(" · ")
    val cardShape = RoundedCornerShape(18.dp)

    Column(modifier.fillMaxSize()) {
        DsFamilyHeader("Fees", subtitle, readOnly = true)
        Spacer(Modifier.height(24.dp))
        Box(
            Modifier.fillMaxWidth().heightIn(min = 140.dp).clip(cardShape).background(DsCard)
                .border(1.dp, DsBorder, cardShape)
        ) {
            Column(Modifier.align(Alignment.TopStart).padding(16.dp)) {
                Text("Total recorded payments", color = DsBody, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, lineHeight = 17.sp)
                Spacer(Modifier.height(5.dp))
                Text(formatMoneyAmount(total), color = DsInk, fontSize = 31.sp, fontWeight = FontWeight.Bold, lineHeight = 42.sp)
                Spacer(Modifier.height(14.dp))
                Text(detail, color = DsBody, fontSize = 12.sp, lineHeight = 17.sp)
            }
            Box(
                Modifier.align(Alignment.TopEnd).padding(top = 16.dp, end = 16.dp).size(44.dp)
                    .clip(RoundedCornerShape(14.dp)).background(DsAmberSoft),
                contentAlignment = Alignment.Center
            ) { DsIconView(DsIcon.Fees, DsAmber, size = 20.dp) }
        }
        Spacer(Modifier.height(22.dp))
        Text("Payment history", color = DsInk, fontSize = 15.sp, fontWeight = FontWeight.Bold, lineHeight = 21.sp)
        Spacer(Modifier.height(6.dp))
        LazyColumn(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            if (vm.payments.isEmpty()) {
                item {
                    DsFamilyEmpty("No payments recorded yet", "Payments recorded by your tutor will appear here.")
                }
            } else {
                items(vm.payments) { payment -> DsFamilyPaymentCard(payment) }
            }
            item {
                DsFamilyNote(
                    "Payments are entered by your tutor. Ask them if a payment looks missing.",
                    minHeight = 66.dp,
                    modifier = Modifier.padding(top = 22.dp)
                )
            }
        }
    }
}

@Composable
private fun DsInfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, color = DsBody, fontSize = 12.5.sp, lineHeight = 17.sp, modifier = Modifier.width(122.dp))
        Text(
            value,
            color = if (value == "Not added") DsMuted else DsInk,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.Medium,
            lineHeight = 19.sp,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
internal fun DsProfileScreen(vm: ClassMateViewModel, modifier: Modifier = Modifier) {
    val student = vm.students.firstOrNull()
    val initials = studentInitials(student?.name ?: vm.role)
    val classLine = classLineFor(vm, student)
    val accountType = when (vm.role) {
        "Parent" -> "Parent account"
        "Student" -> "Student account"
        else -> if (vm.role.isBlank()) "Student account" else "${vm.role} account"
    }
    val dob = student?.dateOfBirth?.trim()?.takeIf { it.isNotEmpty() }?.let { formatDob(it) } ?: "Not added"
    val address = student?.address?.trim()?.takeIf { it.isNotEmpty() } ?: "Not added"
    val guardian = student?.guardianName?.trim()?.takeIf { it.isNotEmpty() } ?: "Not added"
    val phone = phoneDisplay(student?.guardianPhone)
    val alternatePhone = phoneDisplay(student?.alternatePhone)
    val feeText = student?.monthlyFee?.takeIf { it > 0.0 }?.let { formatMoneyAmount(it) } ?: "Not set"
    val cardShape = RoundedCornerShape(18.dp)

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
        Text("Profile", color = DsInk, fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 32.sp)
        Spacer(Modifier.height(2.dp))
        Text("Your details on record", color = DsBody, fontSize = 12.5.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(20.dp))
        Row(
            Modifier.fillMaxWidth().heightIn(min = 124.dp).clip(cardShape).background(DsCard)
                .border(1.dp, DsBorder, cardShape).padding(horizontal = 16.dp, vertical = 20.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                Modifier.size(64.dp).clip(CircleShape).background(DsFamilyAvatar),
                contentAlignment = Alignment.Center
            ) {
                Text(initials, color = DsTeal, fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 27.sp)
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    student?.name ?: "Your profile",
                    color = DsInk,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 27.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(5.dp))
                Box(
                    Modifier.height(26.dp).clip(RoundedCornerShape(13.dp)).background(DsTealSoft)
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        classLine,
                        color = DsTeal,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(accountType, color = DsBody, fontSize = 12.sp, lineHeight = 16.sp)
            }
        }
        Spacer(Modifier.height(16.dp))
        Text("Personal details", color = DsInk, fontSize = 15.sp, fontWeight = FontWeight.Bold, lineHeight = 21.sp)
        Spacer(Modifier.height(6.dp))
        Column(
            Modifier.fillMaxWidth().heightIn(min = 120.dp).clip(cardShape).background(DsCard)
                .border(1.dp, DsBorder, cardShape).padding(horizontal = 16.dp, vertical = 16.dp)
        ) {
            DsInfoRow("Date of birth", dob)
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = DsBorder, thickness = 1.dp)
            Spacer(Modifier.height(14.dp))
            DsInfoRow("Address", address)
        }
        Spacer(Modifier.height(16.dp))
        Text("Guardian contact", color = DsInk, fontSize = 15.sp, fontWeight = FontWeight.Bold, lineHeight = 21.sp)
        Spacer(Modifier.height(6.dp))
        Column(
            Modifier.fillMaxWidth().heightIn(min = 148.dp).clip(cardShape).background(DsCard)
                .border(1.dp, DsBorder, cardShape).padding(horizontal = 16.dp, vertical = 16.dp)
        ) {
            DsInfoRow("Guardian", guardian)
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = DsBorder, thickness = 1.dp)
            Spacer(Modifier.height(14.dp))
            DsInfoRow("Phone", phone)
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = DsBorder, thickness = 1.dp)
            Spacer(Modifier.height(14.dp))
            DsInfoRow("Alternate phone", alternatePhone)
        }
        Spacer(Modifier.height(16.dp))
        Text("Fee plan", color = DsInk, fontSize = 15.sp, fontWeight = FontWeight.Bold, lineHeight = 21.sp)
        Spacer(Modifier.height(6.dp))
        Row(
            Modifier.fillMaxWidth().height(56.dp).clip(cardShape).background(DsCard)
                .border(1.dp, DsBorder, cardShape).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Monthly fee", color = DsBody, fontSize = 13.sp, fontWeight = FontWeight.Medium, lineHeight = 17.sp, modifier = Modifier.weight(1f))
            Text(
                feeText,
                color = if (feeText == "Not set") DsMuted else DsTeal,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 22.sp
            )
        }
        Spacer(Modifier.height(22.dp))
        Row(
            Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(RoundedCornerShape(14.dp))
                .clickable { vm.signOut() }.semantics { contentDescription = "Sign out" },
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            DsIconView(DsIcon.SignOut, DsRed, size = 17.dp)
            Spacer(Modifier.width(7.dp))
            Text("Sign out", color = DsRed, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, lineHeight = 19.sp)
        }
    }
}
