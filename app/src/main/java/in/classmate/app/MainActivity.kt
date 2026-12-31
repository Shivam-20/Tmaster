package `in`.classmate.app

import android.os.Bundle
import android.app.Application
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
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
import org.json.JSONObject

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
    var username by mutableStateOf("")
    var password by mutableStateOf("")
    var role by mutableStateOf(tokenStore.readRole() ?: "Tutor")
    var token by mutableStateOf(tokenStore.read())
    var page by mutableStateOf(if (role == "Tutor") "Dashboard" else "Home")
    var students by mutableStateOf<List<Student>>(emptyList())
    var classes by mutableStateOf<List<ClassRecord>>(emptyList())
    var attendance by mutableStateOf<List<AttendanceRecord>>(emptyList())
    var payments by mutableStateOf<List<PaymentRecord>>(emptyList())
    var selectedClassId by mutableStateOf<Long?>(null)
    var message by mutableStateOf("")
    var dataLoading by mutableStateOf(false)
    var classFormOpen by mutableStateOf(false)
    var editingClass by mutableStateOf<ClassRecord?>(null)
    var studentFormOpen by mutableStateOf(false)
    var editingStudent by mutableStateOf<Student?>(null)
    private var pendingLoads = 0
    private fun beginLoad() { pendingLoads += 1; dataLoading = true }
    private fun endLoad() { pendingLoads = (pendingLoads - 1).coerceAtLeast(0); dataLoading = pendingLoads > 0 }
    private val api = Api.client
    private fun bearer() = "Bearer ${token.orEmpty()}"
    private fun errorText(error: Exception, fallback: String): String {
        if (error is retrofit2.HttpException) {
            val body = runCatching { error.response()?.errorBody()?.string() }.getOrNull()
            val serverMessage = runCatching { JSONObject(body.orEmpty()).optString("error") }.getOrNull()
            if (!serverMessage.isNullOrBlank()) return serverMessage
        }
        return error.message ?: fallback
    }

    fun requestCode() = viewModelScope.launch {
        try { api.requestOtp(OtpRequest(phone, role.lowercase())); message = "Code sent if this account is registered." }
        catch (e: Exception) { message = errorText(e, "Could not request a code.") }
    }
    private fun applySession(result: AuthResponse) {
        val label = result.account.role.replaceFirstChar { it.uppercase() }
        role = label
        token = result.token
        tokenStore.write(result.token, label)
        page = if (label == "Tutor") "Dashboard" else "Home"
        message = ""
        loadStudents(); loadClasses(); loadAttendance(); loadPayments()
    }
    fun signIn() = viewModelScope.launch {
        try { applySession(api.verifyOtp(VerifyRequest(phone, role.lowercase(), otp))) }
        catch (e: Exception) { message = errorText(e, "Sign-in failed.") }
    }
    fun signInWithPassword() = viewModelScope.launch {
        try { applySession(api.login(LoginRequest(username.trim(), password))) }
        catch (e: Exception) { message = errorText(e, "Sign-in failed.") }
    }
    fun loadStudents() = viewModelScope.launch {
        beginLoad()
        try { students = api.students(bearer()) }
        catch (e: Exception) { message = errorText(e, "Could not load students.") }
        finally { endLoad() }
    }
    fun loadClasses() = viewModelScope.launch {
        beginLoad()
        try {
            classes = api.classes(bearer())
            if (selectedClassId == null || classes.none { it.id == selectedClassId }) selectedClassId = classes.firstOrNull()?.id
        } catch (e: Exception) { message = errorText(e, "Could not load classes.") }
        finally { endLoad() }
    }
    fun loadAttendance() = viewModelScope.launch {
        beginLoad()
        try { attendance = api.attendance(bearer(), if (role == "Tutor") LocalDate.now().toString() else null, if (role == "Tutor") selectedClassId else null) }
        catch (e: Exception) { message = errorText(e, "Could not load attendance.") }
        finally { endLoad() }
    }
    fun loadPayments() = viewModelScope.launch {
        beginLoad()
        try { payments = api.payments(bearer()) }
        catch (e: Exception) { message = errorText(e, "Could not load fees.") }
        finally { endLoad() }
    }
    fun signOut() { tokenStore.clear(); token = null; page = "Dashboard"; message = ""; classFormOpen = false; studentFormOpen = false; editingClass = null; editingStudent = null }
    fun saveClass(id: Long?, input: ClassInput, onDone: (Boolean) -> Unit = {}) = viewModelScope.launch {
        try {
            if (id == null) api.addClass(bearer(), input) else api.updateClass(bearer(), id, input)
            loadClasses(); message = if (id == null) "Class added." else "Class updated."; onDone(true)
        } catch (e: Exception) { message = errorText(e, "Could not save class."); onDone(false) }
    }
    fun saveStudent(id: Long?, input: StudentInput, onDone: (Boolean) -> Unit = {}) = viewModelScope.launch {
        try {
            if (id == null) api.addStudent(bearer(), input) else api.updateStudent(bearer(), id, input)
            loadStudents(); message = if (id == null) "Student added." else "Student updated."; onDone(true)
        } catch (e: Exception) { message = errorText(e, "Could not save student."); onDone(false) }
    }
    fun saveTodayAttendance(present: Map<Long, Boolean>) = viewModelScope.launch {
        val classId = selectedClassId ?: return@launch
        try { api.saveAttendance(bearer(), AttendanceSave(classId, LocalDate.now().toString(), records = present.map { AttendanceRow(it.key, it.value) })); loadAttendance(); message = "Attendance saved." }
        catch (e: Exception) { message = errorText(e, "Could not save attendance.") }
    }
    fun addPayment(
        studentId: Long,
        amount: Double,
        method: String = "cash",
        period: String = YearMonth.now().toString(),
        onDone: (Boolean) -> Unit = {}
    ) = viewModelScope.launch {
        try {
            api.addPayment(bearer(), PaymentCreate(studentId, period, amount, method.lowercase()))
            loadPayments(); message = "Payment recorded."; onDone(true)
        } catch (e: Exception) {
            message = errorText(e, "Could not record payment."); onDone(false)
        }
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
    var usePassword by remember { mutableStateOf(true) }
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        Text("▤  ClassMate", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Ink)
        Spacer(Modifier.height(8.dp)); Text("A calmer way to run your tuition centre.", color = Ink.copy(alpha = .65f))
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = usePassword, onClick = { usePassword = true; vm.message = "" }, label = { Text("Password") })
            FilterChip(selected = !usePassword, onClick = { usePassword = false; vm.message = "" }, label = { Text("OTP code") })
        }
        if (usePassword) {
            OutlinedTextField(vm.username, { vm.username = it.filterNot(Char::isWhitespace).take(40) }, label = { Text("Username") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 14.dp))
            OutlinedTextField(vm.password, { vm.password = it.take(128) }, label = { Text("Password") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
            Button(onClick = { vm.signInWithPassword() }, enabled = vm.username.isNotBlank() && vm.password.isNotEmpty(), modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) { Text("Sign in") }
        } else {
            Spacer(Modifier.height(6.dp)); Text("Continue as", fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 12.dp)) {
                listOf("Tutor", "Student", "Parent").forEach { item -> FilterChip(selected = vm.role == item, onClick = { vm.role = item }, label = { Text(item) }) }
            }
            OutlinedTextField(vm.phone, { vm.phone = it.filter(Char::isDigit).take(10) }, label = { Text("Registered mobile") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            if (codeRequested) OutlinedTextField(vm.otp, { vm.otp = it.filter(Char::isDigit).take(6) }, label = { Text("6-digit code") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
            Button(onClick = { if (codeRequested) vm.signIn() else { vm.requestCode(); codeRequested = true } }, modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) { Text(if (codeRequested) "Verify and continue" else "Send sign-in code") }
        }
        if (vm.message.isNotBlank()) Text(vm.message, color = Teal, modifier = Modifier.padding(top = 12.dp))
    }
}

@Composable
private fun AppShell(vm: ClassMateViewModel) {
    LaunchedEffect(vm.token) { if (vm.token != null) { vm.loadStudents(); vm.loadClasses(); vm.loadAttendance(); vm.loadPayments() } }
    val items = if (vm.role == "Tutor") listOf("Dashboard", "Classes", "Students", "Attendance", "Fees") else listOf("Home", "Attendance", "Fees", "Profile")
    val formOpen = vm.classFormOpen || vm.studentFormOpen
    Scaffold(
        containerColor = DsCanvas,
        bottomBar = {
            if (!formOpen) {
                DsBottomNav(items, vm.page) { item ->
                    vm.page = item
                    when (item) {
                        "Classes" -> vm.loadClasses()
                        "Students" -> vm.loadStudents()
                        "Attendance" -> vm.loadAttendance()
                        "Fees" -> vm.loadPayments()
                        "Profile" -> vm.loadStudents()
                    }
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                vm.classFormOpen -> DsClassFormScreen(vm, vm.editingClass)
                vm.studentFormOpen -> DsStudentFormScreen(vm, vm.editingStudent)
                vm.page == "Dashboard" -> DsDashboardScreen(vm, Modifier.fillMaxSize())
                vm.page == "Attendance" -> if (vm.role == "Tutor") {
                    DsAttendanceScreen(vm, Modifier.fillMaxSize())
                } else {
                    DsFamilyAttendanceScreen(vm, Modifier.fillMaxSize().padding(horizontal = 20.dp).padding(top = 12.dp))
                }
                else -> Column(Modifier.fillMaxSize().padding(horizontal = 20.dp).padding(top = 12.dp)) {
                    when (vm.page) {
                        "Classes" -> DsClassesScreen(vm)
                        "Students" -> DsStudentsScreen(vm)
                        "Fees" -> if (vm.role == "Tutor") DsFeesScreen(vm) else DsFamilyFeesScreen(vm)
                        "Profile" -> DsProfileScreen(vm)
                        "Home" -> DsFamilyHomeScreen(vm)
                        else -> DsDashboardScreen(vm, Modifier.fillMaxSize())
                    }
                }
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
            Row {
                TextButton(onClick = { vm.page = "Classes" }) { Text("Open classes") }
                TextButton(onClick = { vm.page = "Students" }) { Text("Open students") }
            }
        }
    }
    if (vm.message.isNotBlank()) Text(vm.message, color = Teal, modifier = Modifier.padding(top = 12.dp))
}

@Composable
private fun ClassesPage(vm: ClassMateViewModel) {
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ClassRecord?>(null) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Classes", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Ink)
                if (vm.classes.isNotEmpty()) Text("${vm.classes.size} ${if (vm.classes.size == 1) "class" else "classes"}", style = MaterialTheme.typography.bodySmall, color = Ink.copy(alpha = .6f))
            }
            DsRoundIconButton(DsIcon.Plus, "Add class", onClick = { editing = null; showForm = true })
        }
        Spacer(Modifier.height(12.dp))
        if (vm.classes.isEmpty()) {
            DsEmptyClasses { editing = null; showForm = true }
        } else {
            LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 12.dp)) {
                items(vm.classes) { classRecord ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        modifier = Modifier.fillMaxWidth().clickable { editing = classRecord; showForm = true }
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(classRecord.name, fontWeight = FontWeight.SemiBold)
                                    if (classRecord.subjects.isNotBlank()) Text(classRecord.subjects, color = Ink.copy(alpha = .6f))
                                    if (classRecord.scheduleText.isNotBlank()) Text(classRecord.scheduleText, color = Ink.copy(alpha = .6f))
                                }
                                Spacer(Modifier.width(8.dp))
                                Text("₹${classRecord.monthlyFee.asAmount()}", color = Teal, fontWeight = FontWeight.Bold)
                            }
                            TextButton(onClick = { editing = classRecord; showForm = true }, contentPadding = PaddingValues(0.dp)) { Text("Edit class") }
                        }
                    }
                }
            }
        }
        if (vm.message.isNotBlank()) Text(vm.message, color = Teal, modifier = Modifier.padding(top = 8.dp))
    }
    if (showForm) ClassFormDialog(editing, { showForm = false }) { input -> vm.saveClass(editing?.id, input) }
}

@Composable
private fun ClassFormDialog(initial: ClassRecord?, onDismiss: () -> Unit, onSave: (ClassInput) -> Unit) {
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var subjects by remember(initial) { mutableStateOf(initial?.subjects ?: "") }
    var schedule by remember(initial) { mutableStateOf(initial?.scheduleText ?: "") }
    var fee by remember(initial) { mutableStateOf(initial?.monthlyFee?.asAmount() ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add class" else "Edit class") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Class name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(subjects, { subjects = it }, label = { Text("Subjects") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(schedule, { schedule = it }, label = { Text("Schedule days and times") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(fee, { fee = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Monthly fee (₹)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && fee.toDoubleOrNull() != null,
                onClick = {
                    val amount = fee.toDoubleOrNull()
                    if (name.isNotBlank() && amount != null) {
                        onSave(ClassInput(name.trim(), subjects.trim(), schedule.trim(), amount))
                        onDismiss()
                    }
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun StudentsPage(vm: ClassMateViewModel) {
    var query by remember { mutableStateOf("") }
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Student?>(null) }
    val filtered = vm.students.filter { student ->
        query.isBlank() || listOf(student.name, student.className.orEmpty(), student.guardianName.orEmpty(), student.guardianPhone.orEmpty())
            .any { it.contains(query.trim(), ignoreCase = true) }
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Students", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Ink)
                if (vm.students.isNotEmpty()) Text("${vm.students.size} students · ${vm.classes.size} classes", style = MaterialTheme.typography.bodySmall, color = Ink.copy(alpha = .6f))
            }
            if (vm.role == "Tutor") DsRoundIconButton(DsIcon.Plus, "Add student", onClick = { editing = null; showForm = true })
        }
        Spacer(Modifier.height(10.dp))
        DsSearchField(query, { query = it })
        Spacer(Modifier.height(12.dp))
        if (vm.students.isEmpty()) {
            Text("No student records yet. Add students from the tutor account.", color = Ink.copy(alpha = .65f), modifier = Modifier.padding(top = 24.dp))
        } else if (filtered.isEmpty()) {
            DsEmptyStudentsSearch(query) { query = "" }
        } else {
            LazyColumn(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 12.dp)) {
                items(filtered) { s ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        modifier = Modifier.fillMaxWidth().clickable { editing = s; showForm = true }
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(s.name, fontWeight = FontWeight.SemiBold)
                                    Text(s.className ?: "No class", color = Ink.copy(alpha = .6f))
                                }
                                Spacer(Modifier.width(8.dp))
                                Text("₹${s.monthlyFee.asAmount()}", color = Teal, fontWeight = FontWeight.Bold)
                            }
                            val guardian = listOfNotNull(s.guardianName?.takeIf { it.isNotBlank() }, s.guardianPhone?.takeIf { it.isNotBlank() }).joinToString(" · ")
                            if (guardian.isNotBlank()) Text("Guardian: $guardian", color = Ink.copy(alpha = .6f), modifier = Modifier.padding(top = 4.dp))
                            TextButton(onClick = { editing = s; showForm = true }, contentPadding = PaddingValues(0.dp)) { Text("Edit profile") }
                        }
                    }
                }
            }
        }
        if (vm.message.isNotBlank()) Text(vm.message, color = Teal, modifier = Modifier.padding(top = 8.dp))
    }
    if (showForm) StudentFormDialog(vm, editing) { showForm = false }
}

@Composable
private fun StudentFormDialog(vm: ClassMateViewModel, initial: Student?, onDismiss: () -> Unit) {
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var classId by remember(initial) { mutableStateOf(initial?.classId) }
    var fee by remember(initial) { mutableStateOf(initial?.monthlyFee?.asAmount() ?: "") }
    var guardianName by remember(initial) { mutableStateOf(initial?.guardianName ?: "") }
    var guardianPhone by remember(initial) { mutableStateOf(initial?.guardianPhone ?: "") }
    var alternatePhone by remember(initial) { mutableStateOf(initial?.alternatePhone ?: "") }
    var dateOfBirth by remember(initial) { mutableStateOf(initial?.dateOfBirth ?: "") }
    var address by remember(initial) { mutableStateOf(initial?.address ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add student" else "Edit student") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Student name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Class", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { FilterChip(selected = classId == null, onClick = { classId = null }, label = { Text("No class") }) }
                    items(vm.classes) { classRecord ->
                        FilterChip(selected = classId == classRecord.id, onClick = { classId = classRecord.id }, label = { Text(classRecord.name) })
                    }
                }
                OutlinedTextField(fee, { fee = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Monthly fee (₹)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(guardianName, { guardianName = it }, label = { Text("Guardian name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(guardianPhone, { guardianPhone = it.filter(Char::isDigit).take(10) }, label = { Text("Guardian phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(alternatePhone, { alternatePhone = it.filter(Char::isDigit).take(10) }, label = { Text("Alternate phone") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(dateOfBirth, { dateOfBirth = it.filter { c -> c.isDigit() || c == '-' }.take(10) }, label = { Text("Date of birth (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(address, { address = it }, label = { Text("Address") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && fee.toDoubleOrNull() != null,
                onClick = {
                    val amount = fee.toDoubleOrNull()
                    if (name.isNotBlank() && amount != null) {
                        vm.saveStudent(
                            initial?.id,
                            StudentInput(
                                name = name.trim(),
                                classId = classId,
                                monthlyFee = amount,
                                guardianName = guardianName.trim(),
                                guardianPhone = guardianPhone,
                                alternatePhone = alternatePhone,
                                dateOfBirth = dateOfBirth.trim(),
                                address = address.trim()
                            )
                        )
                        onDismiss()
                    }
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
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
private fun ProfilePage(vm: ClassMateViewModel) {
    val student = vm.students.firstOrNull()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Profile", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Ink, modifier = Modifier.weight(1f))
        DsRoundIconButton(DsIcon.SignOut, "Sign out", onClick = { vm.signOut() })
    }
    Spacer(Modifier.height(12.dp))
    if (student == null) {
        Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
            Text("Your student profile will appear here once your tutor links your account.", Modifier.padding(18.dp), color = Ink.copy(alpha = .7f))
        }
    } else {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(student.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Ink)
                        Text(student.className ?: "No class assigned", color = Ink.copy(alpha = .65f))
                        ProfileLine("Date of birth", student.dateOfBirth)
                        ProfileLine("Address", student.address)
                        ProfileLine("Monthly fee", "₹${student.monthlyFee.asAmount()}")
                    }
                }
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Guardian contact", fontWeight = FontWeight.Bold, color = Ink)
                        ProfileLine("Guardian", student.guardianName)
                        ProfileLine("Phone", student.guardianPhone)
                        ProfileLine("Alternate phone", student.alternatePhone)
                    }
                }
            }
        }
    }
    if (vm.message.isNotBlank()) Text(vm.message, color = Teal, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun ProfileLine(label: String, value: String?) {
    if (!value.isNullOrBlank()) {
        Row(Modifier.fillMaxWidth()) {
            Text(label, color = Ink.copy(alpha = .6f), modifier = Modifier.width(120.dp))
            Text(value, fontWeight = FontWeight.Medium, color = Ink, modifier = Modifier.weight(1f))
        }
    }
}

private fun Double.asAmount(): String = if (this % 1.0 == 0.0) this.toLong().toString() else this.toString()
