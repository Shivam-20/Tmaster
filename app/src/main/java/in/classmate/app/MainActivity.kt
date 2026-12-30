package `in`.classmate.app

import android.os.Bundle
import android.app.Application
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.launch

private val Ink = Color(0xFF162B3D)
private val Teal = Color(0xFF087E77)
private val Canvas = Color(0xFFF8F7F0)
private val PresentGreen = Color(0xFF177245)
private val AbsentRed = Color(0xFFB42318)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme(colorScheme = lightColorScheme(primary = Teal, background = Canvas, onBackground = Ink)) { ClassMateApp() } }
    }
}

class ClassMateViewModel(application: Application) : AndroidViewModel(application) {
    private val tokenStore = TokenStore(application)
    var phone by mutableStateOf("")
    var otp by mutableStateOf("")
    var role by mutableStateOf(tokenStore.readRole() ?: "Tutor")
    var token by mutableStateOf(tokenStore.read())
    var page by mutableStateOf(if (role == "Tutor") "Dashboard" else "Home")
    var students by mutableStateOf<List<Student>>(emptyList())
    var classes by mutableStateOf<List<ClassRecord>>(emptyList())
    var attendance by mutableStateOf<List<AttendanceRecord>>(emptyList())
    var payments by mutableStateOf<List<PaymentRecord>>(emptyList())
    var selectedClassId by mutableStateOf<Long?>(null)
    var message by mutableStateOf("")
    private val api = Api.client

    fun requestCode() = viewModelScope.launch {
        try { api.requestOtp(OtpRequest(phone, role.lowercase())); message = "Code sent if this account is registered." }
        catch (e: Exception) { message = e.message ?: "Could not request a code." }
    }
    fun signIn() = viewModelScope.launch {
        try {
            val result = api.verifyOtp(VerifyRequest(phone, role.lowercase(), otp))
            token = result.token; tokenStore.write(result.token, role); page = if (role == "Tutor") "Dashboard" else "Home"; loadStudents(); loadClasses(); loadAttendance(); loadPayments()
        } catch (e: Exception) { message = e.message ?: "Sign-in failed." }
    }
    fun loadStudents() = viewModelScope.launch {
        try { students = api.students("Bearer ${token.orEmpty()}") }
        catch (e: Exception) { message = e.message ?: "Could not load students." }
    }
    fun loadClasses() = viewModelScope.launch { try { classes = api.classes("Bearer ${token.orEmpty()}"); if (selectedClassId == null) selectedClassId = classes.firstOrNull()?.id } catch (e: Exception) { message = e.message ?: "Could not load classes." } }
    fun loadAttendance() = viewModelScope.launch { try { attendance = api.attendance("Bearer ${token.orEmpty()}", if (role == "Tutor") LocalDate.now().toString() else null, if (role == "Tutor") selectedClassId else null) } catch (e: Exception) { message = e.message ?: "Could not load attendance." } }
    fun loadPayments() = viewModelScope.launch { try { payments = api.payments("Bearer ${token.orEmpty()}") } catch (e: Exception) { message = e.message ?: "Could not load fees." } }
    fun signOut() { tokenStore.clear(); token = null; page = "Dashboard" }
    fun addStudent(name: String, fee: Double) = viewModelScope.launch {
        try { api.addStudent("Bearer ${token.orEmpty()}", StudentCreate(name.trim(), selectedClassId, fee)); loadStudents(); message = "Student added." }
        catch (e: Exception) { message = e.message ?: "Could not add student." }
    }
    fun saveTodayAttendance(present: Map<Long, Boolean>) = viewModelScope.launch {
        val classId = selectedClassId ?: return@launch
        try { api.saveAttendance("Bearer ${token.orEmpty()}", AttendanceSave(classId, LocalDate.now().toString(), records = present.map { AttendanceRow(it.key, it.value) })); loadAttendance(); message = "Attendance saved." }
        catch (e: Exception) { message = e.message ?: "Could not save attendance." }
    }
    fun addPayment(studentId: Long, amount: Double) = viewModelScope.launch {
        try { api.addPayment("Bearer ${token.orEmpty()}", PaymentCreate(studentId, YearMonth.now().toString(), amount, "cash")); loadPayments(); message = "Payment recorded." }
        catch (e: Exception) { message = e.message ?: "Could not record payment." }
    }
}

@Composable
private fun ClassMateApp(vm: ClassMateViewModel = viewModel()) {
    Surface(Modifier.fillMaxSize(), color = Canvas) {
        if (vm.token == null) SignIn(vm) else AppShell(vm)
    }
}

@Composable
private fun SignIn(vm: ClassMateViewModel) {
    var codeRequested by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        Text("▤  ClassMate", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Ink)
        Spacer(Modifier.height(8.dp)); Text("A calmer way to run your tuition centre.", color = Ink.copy(alpha = .65f))
        Spacer(Modifier.height(28.dp)); Text("Continue as", fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 12.dp)) {
            listOf("Tutor", "Student", "Parent").forEach { item -> FilterChip(selected = vm.role == item, onClick = { vm.role = item }, label = { Text(item) }) }
        }
        OutlinedTextField(vm.phone, { vm.phone = it.filter(Char::isDigit).take(10) }, label = { Text("Registered mobile") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        if (codeRequested) OutlinedTextField(vm.otp, { vm.otp = it.filter(Char::isDigit).take(6) }, label = { Text("6-digit code") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
        Button(onClick = { if (codeRequested) vm.signIn() else { vm.requestCode(); codeRequested = true } }, modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) { Text(if (codeRequested) "Verify and continue" else "Send sign-in code") }
        if (vm.message.isNotBlank()) Text(vm.message, color = Teal, modifier = Modifier.padding(top = 12.dp))
    }
}

@Composable
private fun AppShell(vm: ClassMateViewModel) {
    LaunchedEffect(vm.token) { if (vm.token != null) { vm.loadStudents(); vm.loadClasses(); vm.loadAttendance(); vm.loadPayments() } }
    Scaffold(bottomBar = {
        NavigationBar {
            val items = if (vm.role == "Tutor") listOf("Dashboard", "Students", "Attendance", "Fees") else listOf("Home", "Attendance", "Fees", "Profile")
            items.forEach { item ->
                NavigationBarItem(selected = vm.page == item, onClick = { vm.page = item; when (item) { "Students" -> vm.loadStudents(); "Attendance" -> vm.loadAttendance(); "Fees" -> vm.loadPayments() } }, icon = {}, label = { Text(item) })
            }
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("ClassMate", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Ink)
                Spacer(Modifier.weight(1f)); TextButton(onClick = { vm.signOut() }) { Text("Sign out") }
            }
            when (vm.page) {
                "Students" -> StudentsPage(vm)
                "Attendance" -> AttendancePage(vm)
                "Fees" -> FeesPage(vm)
                "Profile" -> SimplePage("Profile", "Your linked student account and tutor contact details will appear here.")
                "Home" -> FamilyHome(vm)
                else -> DashboardPage(vm)
            }
        }
    }
}

@Composable
private fun DashboardPage(vm: ClassMateViewModel) {
    Text("Good day", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
    Text("Your centre at a glance", color = Ink.copy(alpha = .6f))
    Spacer(Modifier.height(18.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MetricCard("Students", vm.students.size.toString(), Modifier.weight(1f))
        MetricCard("Classes", vm.classes.size.toString(), Modifier.weight(1f))
    }
    Spacer(Modifier.height(16.dp))
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(18.dp)) {
            Text("Get started", fontWeight = FontWeight.Bold)
            Text("Your classes, attendance and fee records are loaded from your ClassMate cloud account.", modifier = Modifier.padding(top = 8.dp), color = Ink.copy(alpha = .65f))
            TextButton(onClick = { vm.page = "Students" }) { Text("Open students") }
        }
    }
    if (vm.message.isNotBlank()) Text(vm.message, color = Teal, modifier = Modifier.padding(top = 12.dp))
}

@Composable
private fun StudentsPage(vm: ClassMateViewModel) {
    var showAdd by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var fee by remember { mutableStateOf("0") }
    Text("Students", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
    if (vm.role == "Tutor") TextButton(onClick = { showAdd = true }) { Text("＋ Add student") }
    Spacer(Modifier.height(12.dp))
    if (vm.students.isEmpty()) Text("No student records yet. Add students from the tutor account.", color = Ink.copy(alpha = .65f))
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(vm.students) { s -> Card(colors = CardDefaults.cardColors(containerColor = Color.White)) { Column(Modifier.padding(16.dp)) { Text(s.name, fontWeight = FontWeight.SemiBold); Text(s.className ?: "No class", color = Ink.copy(alpha = .6f)) } } }
    }
    if (showAdd) AlertDialog(onDismissRequest = { showAdd = false }, title = { Text("Add student") }, text = { Column { OutlinedTextField(name, { name = it }, label = { Text("Student name") }); OutlinedTextField(fee, { fee = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Monthly fee") }) } }, confirmButton = { TextButton(onClick = { val amount = fee.toDoubleOrNull(); if (name.isNotBlank() && amount != null) { vm.addStudent(name, amount); showAdd = false; name = "" } }) { Text("Save") } }, dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } })
    if (vm.message.isNotBlank()) Text(vm.message, color = Teal)
}

@Composable
private fun AttendancePage(vm: ClassMateViewModel) {
    val present = remember(vm.attendance, vm.students, vm.selectedClassId) {
        mutableStateMapOf<Long, Boolean>().apply {
            vm.students.filter { vm.selectedClassId == null || it.classId == vm.selectedClassId }
                .forEach { student -> put(student.id, vm.attendance.firstOrNull { it.studentId == student.id }?.present ?: true) }
        }
    }
    Column(Modifier.fillMaxSize()) {
    Text("Attendance", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
    if (vm.role == "Tutor") {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(end = 4.dp)
        ) {
            items(vm.classes) { classRecord ->
                FilterChip(
                    selected = vm.selectedClassId == classRecord.id,
                    onClick = { vm.selectedClassId = classRecord.id; vm.loadAttendance() },
                    label = { Text(classRecord.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }
        }
        Text(
            "Today · ${LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy"))}",
            color = Ink.copy(alpha = .65f),
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 6.dp)
        )
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
        if (vm.role == "Tutor") items(vm.students.filter { vm.selectedClassId == null || it.classId == vm.selectedClassId }) { student ->
            val isPresent = present[student.id] ?: true
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        student.name,
                        Modifier.weight(1f),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AttendanceMarkButton("P", "Present for ${student.name}", isPresent, PresentGreen) { present[student.id] = true }
                        AttendanceMarkButton("A", "Absent for ${student.name}", !isPresent, AbsentRed) { present[student.id] = false }
                    }
                }
            }
        } else items(vm.attendance) { row ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(row.name ?: row.subject, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(row.subject, color = Ink.copy(alpha = .6f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(
                        if (row.present) "Present" else "Absent",
                        color = if (row.present) PresentGreen else AbsentRed,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
    if (vm.role == "Tutor") {
        Button(onClick = { vm.saveTodayAttendance(present) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Save attendance") }
    }
    if (vm.message.isNotBlank()) Text(vm.message, color = Teal, modifier = Modifier.padding(top = 6.dp))
    }
}
@Composable
private fun AttendanceMarkButton(label: String, description: String, selected: Boolean, color: Color, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.width(42.dp).height(38.dp).semantics { contentDescription = description },
        shape = RoundedCornerShape(11.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) color else Color.White,
            contentColor = if (selected) Color.White else color
        ),
        border = BorderStroke(1.dp, color.copy(alpha = if (selected) 1f else .45f)),
        contentPadding = PaddingValues(0.dp)
    ) {
        Text(label, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun FeesPage(vm: ClassMateViewModel) {
    var showPayment by remember { mutableStateOf(false) }
    var amount by remember { mutableStateOf("") }
    var studentId by remember { mutableStateOf<Long?>(null) }
    Text("Fees", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
    if (vm.role == "Tutor") TextButton(onClick = { studentId = vm.students.firstOrNull()?.id; showPayment = true }) { Text("＋ Record payment") }
    Spacer(Modifier.height(12.dp))
    if (vm.payments.isEmpty()) Text("No payments have been recorded yet.", color = Ink.copy(alpha = .65f))
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(vm.payments) { row -> Card(colors = CardDefaults.cardColors(containerColor = Color.White)) { Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(row.studentName, fontWeight = FontWeight.SemiBold); Text("${row.period} · ${row.method.uppercase()}", color = Ink.copy(alpha = .6f)) }; Text("₹${row.amount.toLong()}", color = Teal, fontWeight = FontWeight.Bold) } } }
    }
    if (showPayment) AlertDialog(onDismissRequest = { showPayment = false }, title = { Text("Record payment") }, text = { Column { vm.students.forEach { s -> FilterChip(selected = studentId == s.id, onClick = { studentId = s.id }, label = { Text(s.name) }) }; OutlinedTextField(amount, { amount = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Amount (₹)") }) } }, confirmButton = { TextButton(onClick = { val value = amount.toDoubleOrNull(); if (studentId != null && value != null && value > 0) { vm.addPayment(studentId!!, value); showPayment = false } }) { Text("Save") } }, dismissButton = { TextButton(onClick = { showPayment = false }) { Text("Cancel") } })
    if (vm.message.isNotBlank()) Text(vm.message, color = Teal)
}

@Composable
private fun FamilyHome(vm: ClassMateViewModel) {
    Text("Welcome", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp)); Text("Your learning records, attendance and fee history.", color = Ink.copy(alpha = .65f))
    Spacer(Modifier.height(16.dp)); MetricCard("Marked sessions", vm.attendance.size.toString())
    Spacer(Modifier.height(12.dp)); MetricCard("Payments recorded", vm.payments.size.toString())
}

@Composable
private fun MetricCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) { Column(Modifier.padding(16.dp)) { Text(label, color = Ink.copy(alpha = .6f)); Text(value, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Teal) } }
}

@Composable
private fun SimplePage(title: String, description: String) {
    Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(12.dp))
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) { Text(description, Modifier.padding(18.dp), color = Ink.copy(alpha = .7f)) }
}
