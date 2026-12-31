package `in`.classmate.app

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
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
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

internal val DsInk = Color(0xFF162B3D)
internal val DsTeal = Color(0xFF087E77)
internal val DsCanvas = Color(0xFFF8F7F0)
internal val DsGreen = Color(0xFF177245)
internal val DsRed = Color(0xFFB42318)
internal val DsAmber = Color(0xFFA15C07)
internal val DsCard = Color(0xFFFFFFFF)
internal val DsBody = Color(0xFF4D606A)
internal val DsMuted = Color(0xFF75858C)
internal val DsBorder = Color(0xFFE3E9E4)
internal val DsTrack = Color(0xFFEEF1EA)
internal val DsTealSoft = Color(0xFFE4F2F0)
internal val DsGreenSoft = Color(0xFFE7F3EC)
internal val DsAmberSoft = Color(0xFFFBF1DF)
internal val DsRedSoft = Color(0xFFFBEAE8)

internal enum class DsIcon { Dashboard, Classes, Students, Attendance, Fees, Home, Profile, SignOut, Plus, Search, Close, ChevronRight, Calendar, Clock, Back, UserPlus, Check, Lock }

@Composable
internal fun DsIconView(icon: DsIcon, tint: Color, modifier: Modifier = Modifier, size: Dp = 20.dp) {
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension
        val sw = s * 0.09f
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (icon) {
            DsIcon.Dashboard -> {
                val q = s * 0.32f
                val r = CornerRadius(s * 0.07f)
                drawRoundRect(tint, Offset(s * 0.12f, s * 0.12f), Size(q, q), r, style = stroke)
                drawRoundRect(tint, Offset(s * 0.56f, s * 0.12f), Size(q, q), r, style = stroke)
                drawRoundRect(tint, Offset(s * 0.12f, s * 0.56f), Size(q, q), r, style = stroke)
                drawRoundRect(tint, Offset(s * 0.56f, s * 0.56f), Size(q, q), r, style = stroke)
            }
            DsIcon.Classes -> {
                drawRoundRect(tint, Offset(s * 0.16f, s * 0.12f), Size(s * 0.68f, s * 0.76f), CornerRadius(s * 0.09f), style = stroke)
                drawLine(tint, Offset(s * 0.38f, s * 0.13f), Offset(s * 0.38f, s * 0.87f), sw, StrokeCap.Round)
                drawLine(tint, Offset(s * 0.50f, s * 0.36f), Offset(s * 0.70f, s * 0.36f), sw, StrokeCap.Round)
            }
            DsIcon.Students -> {
                drawCircle(tint, s * 0.14f, Offset(s * 0.35f, s * 0.32f), style = stroke)
                val body = Path().apply {
                    moveTo(s * 0.12f, s * 0.84f)
                    quadraticBezierTo(s * 0.35f, s * 0.52f, s * 0.58f, s * 0.84f)
                }
                drawPath(body, tint, style = stroke)
                drawCircle(tint, s * 0.10f, Offset(s * 0.69f, s * 0.38f), style = stroke)
                val body2 = Path().apply {
                    moveTo(s * 0.62f, s * 0.84f)
                    quadraticBezierTo(s * 0.76f, s * 0.62f, s * 0.90f, s * 0.84f)
                }
                drawPath(body2, tint, style = stroke)
            }
            DsIcon.Attendance -> {
                drawRoundRect(tint, Offset(s * 0.18f, s * 0.18f), Size(s * 0.64f, s * 0.68f), CornerRadius(s * 0.09f), style = stroke)
                drawRoundRect(tint, Offset(s * 0.35f, s * 0.10f), Size(s * 0.30f, s * 0.14f), CornerRadius(s * 0.05f), style = stroke)
                val check = Path().apply {
                    moveTo(s * 0.34f, s * 0.56f)
                    lineTo(s * 0.46f, s * 0.68f)
                    lineTo(s * 0.69f, s * 0.43f)
                }
                drawPath(check, tint, style = stroke)
            }
            DsIcon.Fees -> {
                drawRoundRect(tint, Offset(s * 0.12f, s * 0.25f), Size(s * 0.76f, s * 0.54f), CornerRadius(s * 0.10f), style = stroke)
                drawLine(tint, Offset(s * 0.13f, s * 0.43f), Offset(s * 0.87f, s * 0.43f), sw, StrokeCap.Round)
                drawLine(tint, Offset(s * 0.63f, s * 0.62f), Offset(s * 0.76f, s * 0.62f), sw, StrokeCap.Round)
            }
            DsIcon.Home -> {
                val roof = Path().apply {
                    moveTo(s * 0.13f, s * 0.46f)
                    lineTo(s * 0.5f, s * 0.14f)
                    lineTo(s * 0.87f, s * 0.46f)
                }
                drawPath(roof, tint, style = stroke)
                val walls = Path().apply {
                    moveTo(s * 0.23f, s * 0.44f)
                    lineTo(s * 0.23f, s * 0.84f)
                    lineTo(s * 0.77f, s * 0.84f)
                    lineTo(s * 0.77f, s * 0.44f)
                }
                drawPath(walls, tint, style = stroke)
            }
            DsIcon.Profile -> {
                drawCircle(tint, s * 0.17f, Offset(s * 0.5f, s * 0.31f), style = stroke)
                val body = Path().apply {
                    moveTo(s * 0.20f, s * 0.85f)
                    quadraticBezierTo(s * 0.5f, s * 0.50f, s * 0.80f, s * 0.85f)
                }
                drawPath(body, tint, style = stroke)
            }
            DsIcon.SignOut -> {
                drawLine(tint, Offset(s * 0.25f, s * 0.14f), Offset(s * 0.25f, s * 0.86f), sw, StrokeCap.Round)
                drawLine(tint, Offset(s * 0.44f, s * 0.5f), Offset(s * 0.84f, s * 0.5f), sw, StrokeCap.Round)
                val arrow = Path().apply {
                    moveTo(s * 0.66f, s * 0.32f)
                    lineTo(s * 0.84f, s * 0.5f)
                    lineTo(s * 0.66f, s * 0.68f)
                }
                drawPath(arrow, tint, style = stroke)
            }
            DsIcon.Plus -> {
                drawLine(tint, Offset(s * 0.5f, s * 0.18f), Offset(s * 0.5f, s * 0.82f), sw, StrokeCap.Round)
                drawLine(tint, Offset(s * 0.18f, s * 0.5f), Offset(s * 0.82f, s * 0.5f), sw, StrokeCap.Round)
            }
            DsIcon.Search -> {
                drawCircle(tint, s * 0.26f, Offset(s * 0.43f, s * 0.43f), style = Stroke(width = s * 0.10f))
                drawLine(tint, Offset(s * 0.63f, s * 0.63f), Offset(s * 0.86f, s * 0.86f), s * 0.11f, StrokeCap.Round)
            }
            DsIcon.Close -> {
                drawLine(tint, Offset(s * 0.25f, s * 0.25f), Offset(s * 0.75f, s * 0.75f), sw, StrokeCap.Round)
                drawLine(tint, Offset(s * 0.75f, s * 0.25f), Offset(s * 0.25f, s * 0.75f), sw, StrokeCap.Round)
            }
            DsIcon.ChevronRight -> {
                val path = Path().apply {
                    moveTo(s * 0.36f, s * 0.2f)
                    lineTo(s * 0.66f, s * 0.5f)
                    lineTo(s * 0.36f, s * 0.8f)
                }
                drawPath(path, tint, style = stroke)
            }
            DsIcon.Calendar -> {
                drawRoundRect(tint, Offset(s * 0.13f, s * 0.23f), Size(s * 0.74f, s * 0.64f), CornerRadius(s * 0.10f), style = stroke)
                drawLine(tint, Offset(s * 0.33f, s * 0.13f), Offset(s * 0.33f, s * 0.28f), sw, StrokeCap.Round)
                drawLine(tint, Offset(s * 0.67f, s * 0.13f), Offset(s * 0.67f, s * 0.28f), sw, StrokeCap.Round)
                drawLine(tint, Offset(s * 0.15f, s * 0.42f), Offset(s * 0.85f, s * 0.42f), sw, StrokeCap.Round)
            }
            DsIcon.Clock -> {
                drawCircle(tint, s * 0.35f, Offset(s * 0.5f, s * 0.5f), style = stroke)
                drawLine(tint, Offset(s * 0.5f, s * 0.5f), Offset(s * 0.5f, s * 0.3f), sw, StrokeCap.Round)
                drawLine(tint, Offset(s * 0.5f, s * 0.5f), Offset(s * 0.66f, s * 0.58f), sw, StrokeCap.Round)
            }
            DsIcon.Back -> {
                drawLine(tint, Offset(s * 0.82f, s * 0.5f), Offset(s * 0.2f, s * 0.5f), sw, StrokeCap.Round)
                val arrow = Path().apply {
                    moveTo(s * 0.42f, s * 0.28f)
                    lineTo(s * 0.2f, s * 0.5f)
                    lineTo(s * 0.42f, s * 0.72f)
                }
                drawPath(arrow, tint, style = stroke)
            }
            DsIcon.UserPlus -> {
                drawCircle(tint, s * 0.14f, Offset(s * 0.37f, s * 0.31f), style = stroke)
                val body = Path().apply {
                    moveTo(s * 0.13f, s * 0.84f)
                    quadraticBezierTo(s * 0.37f, s * 0.52f, s * 0.60f, s * 0.82f)
                }
                drawPath(body, tint, style = stroke)
                drawLine(tint, Offset(s * 0.76f, s * 0.32f), Offset(s * 0.76f, s * 0.66f), sw, StrokeCap.Round)
                drawLine(tint, Offset(s * 0.59f, s * 0.49f), Offset(s * 0.93f, s * 0.49f), sw, StrokeCap.Round)
            }
            DsIcon.Check -> {
                val path = Path().apply {
                    moveTo(s * 0.22f, s * 0.52f)
                    lineTo(s * 0.42f, s * 0.72f)
                    lineTo(s * 0.78f, s * 0.30f)
                }
                drawPath(path, tint, style = stroke)
            }
            DsIcon.Lock -> {
                drawRoundRect(tint, Offset(s * 0.22f, s * 0.45f), Size(s * 0.56f, s * 0.40f), CornerRadius(s * 0.09f), style = stroke)
                val shackle = Path().apply {
                    moveTo(s * 0.34f, s * 0.46f)
                    lineTo(s * 0.34f, s * 0.36f)
                    cubicTo(s * 0.34f, s * 0.12f, s * 0.66f, s * 0.12f, s * 0.66f, s * 0.36f)
                    lineTo(s * 0.66f, s * 0.46f)
                }
                drawPath(shackle, tint, style = stroke)
                drawCircle(tint, s * 0.05f, Offset(s * 0.5f, s * 0.65f))
            }
        }
    }
}

private fun navIcon(item: String): DsIcon = when (item) {
    "Dashboard" -> DsIcon.Dashboard
    "Classes" -> DsIcon.Classes
    "Students" -> DsIcon.Students
    "Attendance" -> DsIcon.Attendance
    "Fees" -> DsIcon.Fees
    "Home" -> DsIcon.Home
    else -> DsIcon.Profile
}

@Composable
internal fun DsBottomNav(items: List<String>, current: String, onSelect: (String) -> Unit) {
    Surface(color = DsCard, contentColor = DsInk) {
        Column {
            HorizontalDivider(color = DsBorder, thickness = 1.dp)
            Row(Modifier.fillMaxWidth().navigationBarsPadding().height(76.dp)) {
                items.forEach { item ->
                    val active = current == item
                    Column(
                        Modifier.weight(1f).fillMaxHeight().clickable { onSelect(item) }.semantics { contentDescription = item },
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            Modifier.width(44.dp).height(28.dp).clip(RoundedCornerShape(14.dp)).background(if (active) DsTealSoft else Color.Transparent),
                            contentAlignment = Alignment.Center
                        ) { DsIconView(navIcon(item), if (active) DsTeal else DsMuted, size = 22.dp) }
                        Spacer(Modifier.height(4.dp))
                        Text(item, color = if (active) DsTeal else DsBody, fontSize = 11.5.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
internal fun DsRoundIconButton(icon: DsIcon, description: String, onClick: () -> Unit, modifier: Modifier = Modifier, shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(14.dp)) {
    Box(
        modifier.size(44.dp).clip(shape).background(DsCard).border(1.dp, DsBorder, shape).clickable(onClick = onClick).semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) { DsIconView(icon, DsInk, size = 20.dp) }
}

@Composable
internal fun DsButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, height: Dp = 52.dp) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(height),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = DsTeal, contentColor = Color.White, disabledContainerColor = DsTeal.copy(alpha = 0.35f), disabledContentColor = Color.White),
        contentPadding = PaddingValues(0.dp)
    ) { Text(text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
internal fun DsFilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.height(44.dp).clip(RoundedCornerShape(14.dp)).background(if (selected) DsTealSoft else DsCard).border(1.dp, if (selected) DsTeal else DsBorder, RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, color = if (selected) DsTeal else DsBody, fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

@Composable
internal fun DsSkeletonBox(modifier: Modifier, alpha: Float, shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(8.dp)) {
    Box(modifier.clip(shape).background(DsTrack.copy(alpha = alpha)))
}

@Composable
internal fun DsSearchField(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier, placeholder: String = "Search students") {
    var focused by remember { mutableStateOf(false) }
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = TextStyle(color = DsInk, fontSize = 14.sp, fontWeight = FontWeight.Normal),
        cursorBrush = SolidColor(DsTeal),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Search),
        modifier = modifier.fillMaxWidth().height(48.dp).onFocusChanged { focused = it.isFocused },
        decorationBox = { inner ->
            Row(
                Modifier.fillMaxSize().background(DsCard, RoundedCornerShape(16.dp)).border(1.dp, if (focused) DsTeal else DsBorder, RoundedCornerShape(16.dp)).padding(start = 14.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DsIconView(DsIcon.Search, if (focused) DsTeal else DsMuted, size = 20.dp)
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) Text(placeholder, color = DsMuted, fontSize = 14.sp)
                    inner()
                }
                if (value.isNotEmpty()) {
                    Box(Modifier.size(44.dp).clip(CircleShape).clickable { onValueChange("") }.semantics { contentDescription = "Clear search" }, contentAlignment = Alignment.Center) {
                        Box(Modifier.size(22.dp).clip(CircleShape).background(DsTrack), contentAlignment = Alignment.Center) { DsIconView(DsIcon.Close, DsMuted, size = 14.dp) }
                    }
                }
            }
        }
    )
}

@Composable
internal fun DsDashboardScreen(vm: ClassMateViewModel, modifier: Modifier = Modifier) {
    if (vm.dataLoading && vm.students.isEmpty() && vm.classes.isEmpty()) {
        DsDashboardSkeleton(modifier)
        return
    }
    val subjects = vm.classes.flatMap { it.subjects.split(',', '/', '·', '&') }.map { it.trim() }.filter { it.isNotBlank() }.distinct()
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 24.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMM")), color = DsBody, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(3.dp))
                val hour = LocalTime.now().hour
                val greeting = if (hour < 12) "Good morning" else if (hour < 17) "Good afternoon" else "Good evening"
                Text(greeting, color = DsInk, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
            DsRoundIconButton(DsIcon.SignOut, "Sign out", onClick = { vm.signOut() }, shape = CircleShape)
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DsMetricCard(
                label = "Students",
                value = vm.students.size.toString(),
                foot = if (vm.classes.isEmpty()) "No classes yet" else "Across ${vm.classes.size} ${if (vm.classes.size == 1) "class" else "classes"}",
                modifier = Modifier.weight(1f)
            )
            DsMetricCard(
                label = "Classes",
                value = vm.classes.size.toString(),
                foot = if (subjects.isEmpty()) "No subjects yet" else "Across ${subjects.size} ${if (subjects.size == 1) "subject" else "subjects"}",
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(18.dp))
        Text("Quick actions", color = DsInk, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DsQuickAction("Attendance", DsIcon.Attendance, DsTealSoft, DsTeal, Modifier.weight(1f)) {
                vm.page = "Attendance"; vm.loadAttendance()
            }
            DsQuickAction("Record fee", DsIcon.Fees, DsAmberSoft, DsAmber, Modifier.weight(1f)) {
                vm.page = "Fees"; vm.loadPayments()
            }
            DsQuickAction("Add student", DsIcon.UserPlus, DsGreenSoft, DsGreen, Modifier.weight(1f)) {
                vm.page = "Students"; vm.loadStudents()
            }
        }
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Today's classes", color = DsInk, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Box(Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp)).clickable { vm.page = "Classes"; vm.loadClasses() }.padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
                Text("View all", color = DsTeal, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        if (vm.classes.isEmpty()) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(DsCard).padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("No classes yet", color = DsInk, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text("Add your first class to see it here.", color = DsBody, fontSize = 13.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(14.dp))
                DsButton("Add class", onClick = { vm.page = "Classes" }, height = 44.dp)
            }
        } else {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                vm.classes.take(3).forEach { classRecord ->
                    DsDashboardClassCard(classRecord, vm.students.count { it.classId == classRecord.id || (it.classId == null && it.className == classRecord.name) }) {
                        vm.page = "Classes"; vm.loadClasses()
                    }
                }
            }
        }
        if (vm.message.isNotBlank()) {
            Spacer(Modifier.height(14.dp))
            Text(vm.message, color = DsGreen, fontSize = 12.5.sp)
        }
    }
}

@Composable
private fun DsMetricCard(label: String, value: String, foot: String, modifier: Modifier = Modifier) {
    Column(modifier.height(112.dp).clip(RoundedCornerShape(18.dp)).background(DsCard).padding(16.dp)) {
        Text(label, color = DsBody, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(2.dp))
        Text(value, color = DsInk, fontSize = 28.sp, fontWeight = FontWeight.Bold, lineHeight = 32.sp)
        Spacer(Modifier.weight(1f))
        Text(foot, color = DsMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun DsQuickAction(label: String, icon: DsIcon, tileBg: Color, tint: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier.height(94.dp).clip(RoundedCornerShape(18.dp)).background(DsCard).clickable(onClick = onClick).padding(12.dp)
    ) {
        Box(Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(tileBg), contentAlignment = Alignment.Center) {
            DsIconView(icon, tint, size = 18.dp)
        }
        Spacer(Modifier.height(10.dp))
        Text(label, color = DsInk, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

private fun classTileLabel(classRecord: ClassRecord): String {
    val digits = Regex("\\d+").find(classRecord.name)?.value
    return digits?.take(3) ?: classRecord.name.trim().take(2).uppercase()
}

@Composable
private fun DsDashboardClassCard(classRecord: ClassRecord, studentCount: Int, onClick: () -> Unit) {
    val title = if (classRecord.subjects.isNotBlank()) "${classRecord.name} — ${classRecord.subjects}" else classRecord.name
    Row(
        Modifier.fillMaxWidth().height(84.dp).clip(RoundedCornerShape(18.dp)).background(DsCard).clickable(onClick = onClick).padding(start = 14.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(46.dp).clip(RoundedCornerShape(13.dp)).background(DsTealSoft), contentAlignment = Alignment.Center) {
            Text(classTileLabel(classRecord), color = DsTeal, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = DsInk, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text(classRecord.scheduleText.ifBlank { "Schedule not set" }, color = DsBody, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp))
            Text("$studentCount ${if (studentCount == 1) "student" else "students"}", color = DsMuted, fontSize = 11.5.sp, maxLines = 1)
        }
        Spacer(Modifier.width(8.dp))
        DsIconView(DsIcon.ChevronRight, DsMuted, size = 20.dp)
    }
}

@Composable
private fun DsDashboardSkeleton(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val alpha by transition.animateFloat(initialValue = 0.45f, targetValue = 0.95f, animationSpec = infiniteRepeatable(animation = tween(900), repeatMode = RepeatMode.Reverse), label = "skeleton-alpha")
    Column(modifier.fillMaxSize().padding(horizontal = 20.dp).padding(top = 12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                DsSkeletonBox(Modifier.width(126.dp).height(11.dp), alpha)
                Spacer(Modifier.height(8.dp))
                DsSkeletonBox(Modifier.width(188.dp).height(22.dp), alpha)
            }
            DsSkeletonBox(Modifier.size(44.dp), alpha, CircleShape)
        }
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(2) {
                Column(Modifier.weight(1f).height(112.dp).clip(RoundedCornerShape(18.dp)).background(DsCard).padding(16.dp)) {
                    DsSkeletonBox(Modifier.width(62.dp).height(10.dp), alpha)
                    Spacer(Modifier.height(8.dp))
                    DsSkeletonBox(Modifier.width(48.dp).height(26.dp), alpha)
                    Spacer(Modifier.weight(1f))
                    DsSkeletonBox(Modifier.width(100.dp).height(9.dp), alpha)
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("Quick actions", color = DsInk, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(3) {
                Column(Modifier.weight(1f).height(94.dp).clip(RoundedCornerShape(18.dp)).background(DsCard).padding(12.dp)) {
                    DsSkeletonBox(Modifier.size(34.dp), alpha)
                    Spacer(Modifier.height(10.dp))
                    DsSkeletonBox(Modifier.width(66.dp).height(10.dp), alpha)
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Text("Today's classes", color = DsInk, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(3) {
                Row(Modifier.fillMaxWidth().height(84.dp).clip(RoundedCornerShape(18.dp)).background(DsCard).padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    DsSkeletonBox(Modifier.size(46.dp), alpha)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        DsSkeletonBox(Modifier.width(158.dp).height(12.dp), alpha)
                        Spacer(Modifier.height(8.dp))
                        DsSkeletonBox(Modifier.width(94.dp).height(10.dp), alpha)
                        Spacer(Modifier.height(8.dp))
                        DsSkeletonBox(Modifier.width(66.dp).height(8.dp), alpha)
                    }
                }
            }
        }
    }
}

@Composable
internal fun DsEmptyClasses(onAddClass: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(46.dp))
        Box(Modifier.size(140.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxSize().clip(CircleShape).background(DsTealSoft))
            Box(
                Modifier.width(94.dp).height(76.dp).align(Alignment.Center).offset(x = (-8).dp, y = (-10).dp).graphicsLayer { rotationZ = -6f }.clip(RoundedCornerShape(14.dp)).background(DsCard).border(1.dp, DsBorder, RoundedCornerShape(14.dp))
            )
            Box(
                Modifier.width(104.dp).height(84.dp).align(Alignment.Center).offset(x = 6.dp, y = 4.dp).graphicsLayer { rotationZ = 3f }.clip(RoundedCornerShape(16.dp)).background(DsCard).border(1.dp, DsBorder, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    repeat(3) { index ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(if (index == 0) DsTeal else DsTrack))
                            Spacer(Modifier.width(7.dp))
                            Box(Modifier.height(5.dp).width(if (index == 1) 42.dp else 52.dp).clip(RoundedCornerShape(3.dp)).background(DsTrack))
                        }
                    }
                }
            }
            Box(Modifier.size(14.dp).align(Alignment.TopEnd).offset(x = (-12).dp, y = 18.dp).clip(CircleShape).background(Color(0xFFF3C776)))
            Box(Modifier.size(10.dp).align(Alignment.BottomStart).offset(x = 20.dp, y = (-16).dp).clip(CircleShape).background(DsTeal))
        }
        Spacer(Modifier.height(22.dp))
        Text("No classes yet", color = DsInk, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text("Add your first class to organize your students, attendance and fees.", color = DsBody, fontSize = 13.5.sp, lineHeight = 19.sp, textAlign = TextAlign.Center, modifier = Modifier.width(280.dp))
        Spacer(Modifier.height(18.dp))
        DsButton("Add class", onClick = onAddClass, modifier = Modifier.width(200.dp), height = 50.dp)
        Spacer(Modifier.height(12.dp))
        Text("You can edit class details at any time.", color = DsMuted, fontSize = 11.5.sp, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun DsEmptyStudentsSearch(query: String, onClear: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(120.dp).clip(CircleShape).background(DsTealSoft), contentAlignment = Alignment.Center) {
            DsIconView(DsIcon.Search, DsTeal, size = 44.dp)
        }
        Spacer(Modifier.height(24.dp))
        Text("No students found", color = DsInk, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text("No one matches “${query.trim()}”. Try a different name, class or guardian.", color = DsBody, fontSize = 13.5.sp, lineHeight = 19.sp, textAlign = TextAlign.Center, modifier = Modifier.width(270.dp))
        Spacer(Modifier.height(18.dp))
        DsButton("Clear search", onClick = onClear, modifier = Modifier.width(160.dp), height = 46.dp)
    }
}

internal fun studentInitials(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2)
    return if (parts.isEmpty()) "?" else parts.joinToString("") { it.first().uppercase() }
}

@Composable
internal fun DsAttendanceScreen(vm: ClassMateViewModel, modifier: Modifier = Modifier) {
    val students = vm.students.filter { vm.selectedClassId == null || it.classId == vm.selectedClassId || (it.classId == null && it.className == vm.classes.firstOrNull { c -> c.id == vm.selectedClassId }?.name) }
    val present = remember(vm.attendance, vm.students, vm.selectedClassId) {
        mutableStateMapOf<Long, Boolean>().apply {
            students.forEach { student -> put(student.id, vm.attendance.firstOrNull { it.studentId == student.id }?.present ?: true) }
        }
    }
    val presentCount = students.count { present[it.id] ?: true }
    val absentCount = students.size - presentCount
    val selectedClass = vm.classes.firstOrNull { it.id == vm.selectedClassId }
    val today = LocalDate.now()
    val formatter = DateTimeFormatter.ofPattern("d MMM")

    Column(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().weight(1f)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text("Attendance", color = DsInk, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(3.dp))
                        Text(today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")), color = DsBody, fontSize = 12.sp)
                    }
                    if (vm.role == "Tutor") {
                        Row(
                            Modifier.height(36.dp).clip(RoundedCornerShape(18.dp)).background(DsCard).border(1.dp, DsBorder, RoundedCornerShape(18.dp)).padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            DsIconView(DsIcon.Calendar, DsTeal, size = 17.dp)
                            Spacer(Modifier.width(6.dp))
                            Text(today.format(formatter), color = DsInk, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                if (vm.role == "Tutor") {
                    Spacer(Modifier.height(12.dp))
                    LazyRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(end = 4.dp)) {
                        items(vm.classes) { classRecord ->
                            DsFilterChip(
                                label = classRecord.name,
                                selected = vm.selectedClassId == classRecord.id,
                                onClick = { vm.selectedClassId = classRecord.id; vm.loadAttendance() }
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Column(
                        Modifier.fillMaxWidth().heightIn(min = 88.dp).clip(RoundedCornerShape(18.dp)).background(DsCard).padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                val classLine = selectedClass?.let { "${it.name}${if (it.subjects.isNotBlank()) " · ${it.subjects}" else ""}" } ?: "All classes"
                                Text(classLine, color = DsBody, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(2.dp))
                                Text("$presentCount present · $absentCount absent", color = DsInk, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            }
                            Box(
                                Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp)).clickable(enabled = students.isNotEmpty()) { students.forEach { present[it.id] = true } }.padding(horizontal = 6.dp),
                                contentAlignment = Alignment.Center
                            ) { Text("Mark all present", color = if (students.isEmpty()) DsMuted else DsTeal, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                        }
                        Spacer(Modifier.height(8.dp))
                        if (students.isEmpty()) {
                            Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(DsTrack))
                        } else {
                            Row(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(DsTrack)) {
                                if (presentCount > 0) Box(Modifier.weight(presentCount.toFloat()).fillMaxHeight().background(DsGreen))
                                if (absentCount > 0) Box(Modifier.weight(absentCount.toFloat()).fillMaxHeight().background(DsRed.copy(alpha = 0.75f)))
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
            if (vm.role == "Tutor") {
                if (students.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
                        Text(if (vm.classes.isEmpty()) "Add a class and students to mark attendance." else "No students in this class yet.", color = DsBody, fontSize = 13.sp, textAlign = TextAlign.Center)
                    }
                } else {
                    LazyColumn(
                        Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(students, key = { it.id }) { student ->
                            val isPresent = present[student.id] ?: true
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 62.dp).clip(RoundedCornerShape(18.dp)).background(DsCard).padding(start = 10.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(Modifier.size(34.dp).clip(CircleShape).background(DsTealSoft), contentAlignment = Alignment.Center) {
                                    Text(studentInitials(student.name), color = DsTeal, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(student.name, color = DsInk, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Spacer(Modifier.height(2.dp))
                                    Text(student.className ?: "No class", color = DsBody, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Spacer(Modifier.width(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    DsAttendanceToggle("P", "Present for ${student.name}", isPresent, DsGreen) { present[student.id] = true }
                                    DsAttendanceToggle("A", "Absent for ${student.name}", !isPresent, DsRed) { present[student.id] = false }
                                }
                            }
                        }
                        item { Spacer(Modifier.height(4.dp)) }
                    }
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(vm.attendance) { row ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 62.dp).clip(RoundedCornerShape(18.dp)).background(DsCard).padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(34.dp).clip(CircleShape).background(DsTealSoft), contentAlignment = Alignment.Center) {
                                Text(studentInitials(row.name ?: row.subject), color = DsTeal, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(row.name ?: row.subject, color = DsInk, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(2.dp))
                                Text(row.subject, color = DsBody, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Box(
                                Modifier.clip(RoundedCornerShape(10.dp)).background(if (row.present) DsGreenSoft else DsRedSoft).padding(horizontal = 10.dp, vertical = 5.dp)
                            ) { Text(if (row.present) "Present" else "Absent", color = if (row.present) DsGreen else DsRed, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                }
            }
        }
        if (vm.role == "Tutor") {
            Column(Modifier.fillMaxWidth().background(DsCanvas)) {
                HorizontalDivider(color = DsBorder, thickness = 1.dp)
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 14.dp, bottom = 16.dp)) {
                    DsButton(
                        text = "Save attendance",
                        onClick = { vm.saveTodayAttendance(present) },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = vm.selectedClassId != null && students.isNotEmpty()
                    )
                    if (vm.message.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(vm.message, color = DsGreen, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

@Composable
private fun DsAttendanceToggle(label: String, description: String, selected: Boolean, color: Color, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(12.dp))
            .background(if (selected) color else DsCard)
            .border(1.dp, if (selected) color else color.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) { Text(label, color = if (selected) Color.White else color, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
}
