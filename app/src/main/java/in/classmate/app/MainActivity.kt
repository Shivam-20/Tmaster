package `in`.classmate.app

import android.os.Bundle
import android.app.Application
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

private val Ink = Color(0xFF162B3D)
private val Teal = Color(0xFF087E77)
private val Canvas = Color(0xFFF8F7F0)
private val PresentGreen = Color(0xFF177245)
private val AbsentRed = Color(0xFFB42318)
private val CardWhite = Color(0xFFFFFFFF)
private val BodyText = Color(0xFF4D606A)
private val MutedText = Color(0xFF75858C)
private val LineBorder = Color(0xFFE3E9E4)
private val Track = Color(0xFFEEF1EA)
private val TealSoft = Color(0xFFE4F2F0)
private val SeafoamSoft = Color(0xFFE7F3EC)
private val CoralSoft = Color(0xFFFBEAE8)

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
    var authError by mutableStateOf("")
    var authFieldError by mutableStateOf("")
    var authInfo by mutableStateOf("")
    var authLoading by mutableStateOf(false)
    var codeSent by mutableStateOf(false)
    var otpSentCount by mutableIntStateOf(0)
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

    fun clearAuthFeedback() { authError = ""; authFieldError = ""; authInfo = "" }
    fun resetCodeFlow() { codeSent = false; otp = ""; otpSentCount = 0; clearAuthFeedback() }
    fun requestCode() = viewModelScope.launch {
        clearAuthFeedback()
        if (phone.length != 10) { authFieldError = "Enter a valid 10-digit mobile number."; return@launch }
        authLoading = true
        try {
            api.requestOtp(OtpRequest(phone, role.lowercase()))
            codeSent = true
            otpSentCount += 1
            authInfo = "Code sent to +91 ${formatMobile(phone)}."
        } catch (e: Exception) {
            if (e is retrofit2.HttpException && e.code() == 429) authError = errorText(e, "Wait before requesting another code.")
            else authError = errorText(e, "Could not request a code.")
        } finally { authLoading = false }
    }
    private fun applySession(result: AuthResponse) {
        val label = result.account.role.replaceFirstChar { it.uppercase() }
        role = label
        token = result.token
        tokenStore.write(result.token, label)
        page = if (label == "Tutor") "Dashboard" else "Home"
        message = ""
        authLoading = false
        otp = ""
        codeSent = false
        otpSentCount = 0
        clearAuthFeedback()
        loadStudents(); loadClasses(); loadAttendance(); loadPayments()
    }
    fun signIn() = viewModelScope.launch {
        clearAuthFeedback()
        if (otp.length != 6) { authFieldError = "Enter the 6-digit code."; return@launch }
        authLoading = true
        try { applySession(api.verifyOtp(VerifyRequest(phone, role.lowercase(), otp))) }
        catch (e: Exception) {
            if (e is retrofit2.HttpException && e.code() == 401) {
                authError = "That code is invalid or expired. Request a new code and try again."
                authFieldError = "Code is invalid or expired."
            } else authError = errorText(e, "Sign-in failed.")
        } finally { authLoading = false }
    }
    fun signInWithPassword() = viewModelScope.launch {
        if (username.isBlank() || password.isEmpty()) return@launch
        clearAuthFeedback()
        authLoading = true
        try { applySession(api.login(LoginRequest(username.trim(), password))) }
        catch (e: Exception) {
            if (e is retrofit2.HttpException && e.code() == 401) {
                authError = "That username and password don't match. Check both and try again."
                authFieldError = "Incorrect password. Try again or use an OTP code."
            } else if (e is java.io.IOException) authError = "We couldn't reach ClassMate. Check your connection and try again."
            else authError = errorText(e, "Sign-in failed.")
        } finally { authLoading = false }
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
    var usePassword by remember { mutableStateOf(true) }
    var showPassword by remember { mutableStateOf(false) }
    var resendSeconds by remember { mutableIntStateOf(0) }
    var expirySeconds by remember { mutableIntStateOf(0) }

    LaunchedEffect(vm.otpSentCount) {
        if (vm.otpSentCount > 0) { resendSeconds = 45; expirySeconds = 300 }
    }
    LaunchedEffect(vm.codeSent) {
        if (!vm.codeSent) { resendSeconds = 0; expirySeconds = 0 }
    }
    LaunchedEffect(resendSeconds) {
        if (resendSeconds > 0) { delay(1000); resendSeconds -= 1 }
    }
    LaunchedEffect(expirySeconds) {
        if (expirySeconds > 0) { delay(1000); expirySeconds -= 1 }
    }

    Column(
        Modifier.fillMaxSize().background(Canvas)
            .statusBarsPadding().navigationBarsPadding().imePadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 28.dp, end = 28.dp, top = 28.dp, bottom = 24.dp)
    ) {
        if (usePassword) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(56.dp).clip(RoundedCornerShape(18.dp)).background(Teal), contentAlignment = Alignment.Center) {
                    GlyphIcon(Glyph.Brand, Color.White, size = 28.dp)
                }
                Spacer(Modifier.width(16.dp))
                Text("ClassMate", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Ink)
            }
            Spacer(Modifier.height(10.dp))
            Text("A calmer way to run your tuition centre.", color = BodyText, fontSize = 14.sp)
        } else {
            Text("ClassMate", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Ink, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }

        Spacer(Modifier.height(32.dp))
        SignInMethodSwitch(usePassword, onSelect = { usePassword = it; vm.clearAuthFeedback() })

        if (vm.authError.isNotBlank()) {
            Spacer(Modifier.height(16.dp))
            AuthErrorBanner(vm.authError)
            Spacer(Modifier.height(16.dp))
        } else {
            Spacer(Modifier.height(24.dp))
        }

        if (usePassword) {
            AuthTextField(
                label = "Username",
                value = vm.username,
                onValueChange = { vm.username = it.filterNot(Char::isWhitespace).take(40); vm.clearAuthFeedback() },
                leading = Glyph.User,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next)
            )
            Spacer(Modifier.height(16.dp))
            AuthTextField(
                label = "Password",
                value = vm.password,
                onValueChange = { vm.password = it.take(128); vm.clearAuthFeedback() },
                leading = Glyph.Lock,
                trailing = {
                    Box(
                        Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).clickable { showPassword = !showPassword },
                        contentAlignment = Alignment.Center
                    ) { GlyphIcon(if (showPassword) Glyph.EyeOff else Glyph.Eye, if (vm.authFieldError.isNotBlank()) AbsentRed else MutedText, size = 20.dp) }
                },
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                isError = vm.authFieldError.isNotBlank(),
                helper = if (vm.authFieldError.isNotBlank()) vm.authFieldError else "Use your ClassMate username, not your mobile number.",
                helperIsError = vm.authFieldError.isNotBlank(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done)
            )
            Spacer(Modifier.height(24.dp))
            AppPrimaryButton(
                text = "Sign in",
                onClick = { vm.signInWithPassword() },
                enabled = vm.username.isNotBlank() && vm.password.isNotEmpty(),
                loading = vm.authLoading
            )
            Spacer(Modifier.height(4.dp))
            if (vm.authError.isNotBlank()) {
                CenterLink("Sign in with a one-time code instead") { usePassword = false; vm.clearAuthFeedback() }
            } else {
                Text(
                    "Having trouble signing in? Contact your centre admin.",
                    Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    color = MutedText, fontSize = 12.sp, lineHeight = 17.sp, textAlign = TextAlign.Center
                )
            }
        } else {
            Text("Continue as", color = BodyText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            RoleRow(vm.role, enabled = !vm.codeSent) { vm.role = it; vm.clearAuthFeedback() }
            Spacer(Modifier.height(16.dp))
            val phoneError = !vm.codeSent && vm.authFieldError.isNotBlank()
            AuthTextField(
                label = "Registered mobile",
                value = vm.phone,
                onValueChange = { vm.phone = it.filter(Char::isDigit).take(10); vm.clearAuthFeedback() },
                prefix = "+91",
                enabled = !vm.codeSent,
                isError = phoneError,
                helper = if (phoneError) vm.authFieldError else "We'll text a 6-digit code to this number.",
                helperIsError = phoneError,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done)
            )
            Spacer(Modifier.height(20.dp))
            if (!vm.codeSent) {
                AppPrimaryButton(
                    text = "Send sign-in code",
                    onClick = { vm.requestCode() },
                    enabled = vm.phone.length == 10,
                    loading = vm.authLoading
                )
            } else {
                Text("6-digit code", color = BodyText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                OtpBoxes(
                    value = vm.otp,
                    isError = vm.authFieldError.isNotBlank(),
                    onValueChange = { vm.otp = it.filter(Char::isDigit).take(6); vm.clearAuthFeedback() }
                )
                Spacer(Modifier.height(7.dp))
                if (vm.authFieldError.isNotBlank()) {
                    Text(vm.authFieldError, color = AbsentRed, fontSize = 11.5.sp, lineHeight = 15.sp)
                } else if (expirySeconds > 0) {
                    val minutes = expirySeconds / 60
                    val seconds = expirySeconds % 60
                    Text("Code expires in $minutes:${seconds.toString().padStart(2, '0')}.", color = MutedText, fontSize = 11.5.sp)
                } else {
                    Text("Code expired. Request a new code.", color = AbsentRed, fontSize = 11.5.sp)
                }
                Spacer(Modifier.height(20.dp))
                AppPrimaryButton(
                    text = "Verify & continue",
                    onClick = { vm.signIn() },
                    enabled = vm.otp.length == 6,
                    loading = vm.authLoading
                )
                Spacer(Modifier.height(4.dp))
                CenterLink("Change number") { vm.resetCodeFlow() }
                Spacer(Modifier.height(8.dp))
                if (vm.authInfo.isNotBlank()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(18.dp).clip(RoundedCornerShape(9.dp)).background(SeafoamSoft), contentAlignment = Alignment.Center) {
                            Text("✓", color = PresentGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(vm.authInfo, color = PresentGreen, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                    }
                    Spacer(Modifier.height(8.dp))
                }
                val canResend = resendSeconds == 0 && !vm.authLoading
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp)).clickable(enabled = canResend) { vm.requestCode() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (resendSeconds > 0) "Didn't receive it? Resend code in 0:${resendSeconds.toString().padStart(2, '0')}" else "Didn't receive it? Resend code",
                        color = if (resendSeconds == 0) Teal else MutedText,
                        fontSize = 12.sp, fontWeight = if (resendSeconds == 0) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }

        Spacer(Modifier.height(28.dp))
        PrivacyNote()
    }
}

private enum class Glyph { User, Lock, Eye, EyeOff, Alert, Brand }

@Composable
private fun GlyphIcon(glyph: Glyph, tint: Color, modifier: Modifier = Modifier, size: Dp = 20.dp) {
    Canvas(modifier.size(size)) {
        val s = this.size.minDimension
        val strokeWidth = s * 0.095f
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (glyph) {
            Glyph.User -> {
                drawCircle(tint, radius = s * 0.17f, center = Offset(s * 0.5f, s * 0.30f), style = stroke)
                val body = Path().apply {
                    moveTo(s * 0.20f, s * 0.84f)
                    quadraticBezierTo(s * 0.5f, s * 0.50f, s * 0.80f, s * 0.84f)
                }
                drawPath(body, tint, style = stroke)
            }
            Glyph.Lock -> {
                drawRoundRect(tint, topLeft = Offset(s * 0.22f, s * 0.45f), size = Size(s * 0.56f, s * 0.40f), cornerRadius = CornerRadius(s * 0.10f), style = stroke)
                val shackle = Path().apply {
                    moveTo(s * 0.34f, s * 0.46f)
                    lineTo(s * 0.34f, s * 0.36f)
                    cubicTo(s * 0.34f, s * 0.12f, s * 0.66f, s * 0.12f, s * 0.66f, s * 0.36f)
                    lineTo(s * 0.66f, s * 0.46f)
                }
                drawPath(shackle, tint, style = stroke)
                drawCircle(tint, radius = s * 0.055f, center = Offset(s * 0.5f, s * 0.65f))
            }
            Glyph.Eye, Glyph.EyeOff -> {
                val eye = Path().apply {
                    moveTo(s * 0.10f, s * 0.5f)
                    cubicTo(s * 0.30f, s * 0.22f, s * 0.70f, s * 0.22f, s * 0.90f, s * 0.5f)
                    cubicTo(s * 0.70f, s * 0.78f, s * 0.30f, s * 0.78f, s * 0.10f, s * 0.5f)
                }
                drawPath(eye, tint, style = stroke)
                drawCircle(tint, radius = s * 0.14f, center = Offset(s * 0.5f, s * 0.5f), style = stroke)
                if (glyph == Glyph.EyeOff) drawLine(tint, Offset(s * 0.18f, s * 0.18f), Offset(s * 0.82f, s * 0.82f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
            }
            Glyph.Alert -> {
                drawCircle(tint, radius = s * 0.42f, center = Offset(s * 0.5f, s * 0.5f), style = stroke)
                drawLine(tint, Offset(s * 0.5f, s * 0.28f), Offset(s * 0.5f, s * 0.54f), strokeWidth = strokeWidth, cap = StrokeCap.Round)
                drawCircle(tint, radius = s * 0.045f, center = Offset(s * 0.5f, s * 0.72f))
            }
            Glyph.Brand -> {
                val c = CornerRadius(s * 0.06f)
                val q = s * 0.36f
                drawRoundRect(tint, topLeft = Offset(s * 0.08f, s * 0.08f), size = Size(q, q), cornerRadius = c)
                drawRoundRect(tint, topLeft = Offset(s * 0.56f, s * 0.08f), size = Size(q, q), cornerRadius = c)
                drawRoundRect(tint, topLeft = Offset(s * 0.08f, s * 0.56f), size = Size(q, q), cornerRadius = c)
                drawRoundRect(tint, topLeft = Offset(s * 0.56f, s * 0.56f), size = Size(q, q), cornerRadius = c)
            }
        }
    }
}

@Composable
private fun SignInMethodSwitch(usePassword: Boolean, onSelect: (Boolean) -> Unit) {
    Box(Modifier.fillMaxWidth().height(48.dp).clip(RoundedCornerShape(16.dp)).background(Track).padding(2.dp)) {
        Row(Modifier.fillMaxSize()) {
            listOf(true to "Password", false to "OTP code").forEach { (password, label) ->
                val selected = usePassword == password
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(14.dp))
                        .background(if (selected) CardWhite else Color.Transparent)
                        .then(if (selected) Modifier.border(1.dp, LineBorder, RoundedCornerShape(14.dp)) else Modifier)
                        .clickable { onSelect(password) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, fontSize = 13.5.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, color = if (selected) Teal else BodyText)
                }
            }
        }
    }
}

@Composable
private fun AuthErrorBanner(body: String) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(CoralSoft).padding(14.dp), verticalAlignment = Alignment.Top) {
        GlyphIcon(Glyph.Alert, AbsentRed, size = 20.dp)
        Spacer(Modifier.width(12.dp))
        Column {
            Text("We couldn't sign you in", color = AbsentRed, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(3.dp))
            Text(body, color = Ink, fontSize = 13.sp, lineHeight = 18.sp)
        }
    }
}

@Composable
private fun AuthTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    leading: Glyph? = null,
    trailing: (@Composable () -> Unit)? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    isError: Boolean = false,
    helper: String? = null,
    helperIsError: Boolean = false,
    enabled: Boolean = true,
    prefix: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    var focused by remember { mutableStateOf(false) }
    Column(modifier) {
        Text(label, color = BodyText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = true,
            textStyle = TextStyle(color = if (enabled) Ink else MutedText, fontSize = 15.sp),
            cursorBrush = SolidColor(Teal),
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            modifier = Modifier.fillMaxWidth().height(52.dp).onFocusChanged { focused = it.isFocused },
            decorationBox = { inner ->
                Row(
                    Modifier.fillMaxSize()
                        .background(if (enabled) CardWhite else Track, RoundedCornerShape(16.dp))
                        .border(1.dp, when { isError -> AbsentRed; focused -> Teal; else -> LineBorder }, RoundedCornerShape(16.dp))
                        .padding(start = 16.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (leading != null) {
                        GlyphIcon(leading, if (isError) AbsentRed else MutedText, size = 19.dp)
                        Spacer(Modifier.width(10.dp))
                    }
                    if (prefix != null) {
                        Text(prefix, color = BodyText, fontSize = 15.sp)
                        Spacer(Modifier.width(6.dp))
                    }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) { inner() }
                    if (trailing != null) trailing()
                }
            }
        )
        if (helper != null) {
            Spacer(Modifier.height(5.dp))
            Text(helper, color = if (helperIsError) AbsentRed else MutedText, fontSize = 11.5.sp, lineHeight = 15.sp)
        }
    }
}

@Composable
private fun OtpBoxes(value: String, onValueChange: (String) -> Unit, isError: Boolean) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
    Box(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(6) { index ->
                val digit = value.getOrNull(index)?.toString().orEmpty()
                val active = index == value.length && value.length < 6 && !isError
                Box(
                    Modifier.weight(1f).height(54.dp)
                        .background(CardWhite, RoundedCornerShape(14.dp))
                        .border(1.dp, when { isError -> AbsentRed; active -> Teal; else -> LineBorder }, RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) { Text(digit, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Ink) }
            }
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(color = Color.Transparent, fontSize = 1.sp),
            cursorBrush = SolidColor(Color.Transparent),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.matchParentSize().focusRequester(focusRequester)
        )
    }
}

@Composable
private fun RoleRow(role: String, enabled: Boolean, onSelect: (String) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("Tutor", "Student", "Parent").forEach { item ->
            val selected = role == item
            Box(
                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(14.dp))
                    .background(if (selected) TealSoft else CardWhite)
                    .border(1.dp, if (selected) Teal else LineBorder, RoundedCornerShape(14.dp))
                    .clickable(enabled = enabled) { onSelect(item) },
                contentAlignment = Alignment.Center
            ) {
                Text(item, color = if (selected) Teal else BodyText, fontSize = 13.5.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
            }
        }
    }
}

@Composable
private fun AppPrimaryButton(text: String, onClick: () -> Unit, enabled: Boolean, loading: Boolean = false, modifier: Modifier = Modifier) {
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Teal,
            contentColor = Color.White,
            disabledContainerColor = Teal.copy(alpha = 0.35f),
            disabledContentColor = Color.White
        ),
        contentPadding = PaddingValues(0.dp)
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
            Spacer(Modifier.width(10.dp))
        }
        Text(text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun CenterLink(text: String, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Teal, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}

@Composable
private fun PrivacyNote() {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(TealSoft).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlyphIcon(Glyph.Lock, Teal, size = 20.dp)
        Spacer(Modifier.width(12.dp))
        Text("Only you and your centre can see your records.", color = Ink, fontSize = 12.5.sp, lineHeight = 17.sp)
    }
}

private fun formatMobile(phone: String): String = if (phone.length == 10) "${phone.take(5)} ${phone.drop(5)}" else phone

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
