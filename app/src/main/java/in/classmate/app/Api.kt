package `in`.classmate.app

import com.google.gson.GsonBuilder
import com.google.gson.annotations.SerializedName
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

data class LoginRequest(val username: String, val password: String)
data class OtpRequest(val phone: String, val role: String)
data class VerifyRequest(val phone: String, val role: String, val code: String)
data class AuthResponse(val token: String, val account: Account)
data class Account(val id: Long, val name: String, val role: String)
data class Student(
    val id: Long,
    val name: String,
    @SerializedName("class_name") val className: String?,
    @SerializedName("class_id") val classId: Long? = null,
    @SerializedName("date_of_birth") val dateOfBirth: String? = null,
    val address: String? = null,
    @SerializedName("guardian_name") val guardianName: String? = null,
    @SerializedName("guardian_phone") val guardianPhone: String? = null,
    @SerializedName("alternate_phone") val alternatePhone: String? = null,
    @SerializedName("monthly_fee") val monthlyFee: Double = 0.0,
)
data class ClassRecord(
    val id: Long,
    val name: String,
    val subjects: String,
    @SerializedName("schedule_text") val scheduleText: String,
    @SerializedName("monthly_fee") val monthlyFee: Double,
)
data class ClassInput(
    val name: String,
    val subjects: String,
    @SerializedName("scheduleText") val scheduleText: String,
    @SerializedName("monthlyFee") val monthlyFee: Double,
)
data class StudentInput(
    val name: String,
    val classId: Long?,
    @SerializedName("monthlyFee") val monthlyFee: Double,
    @SerializedName("guardianName") val guardianName: String = "",
    @SerializedName("guardianPhone") val guardianPhone: String = "",
    @SerializedName("alternatePhone") val alternatePhone: String = "",
    @SerializedName("dateOfBirth") val dateOfBirth: String = "",
    val address: String = "",
)
data class AttendanceRecord(@SerializedName("student_id") val studentId: Long, val name: String?, val present: Boolean, val subject: String)
data class PaymentRecord(val id: Long, @SerializedName("student_id") val studentId: Long, @SerializedName("student_name") val studentName: String, val period: String, val amount: Double, val method: String)
data class AttendanceRow(val studentId: Long, val present: Boolean)
data class AttendanceSave(val classId: Long, val date: String, val subject: String = "All subjects", val records: List<AttendanceRow>)
data class PaymentCreate(val studentId: Long, val period: String, val amount: Double, val method: String)

interface ClassMateApi {
    @POST("api/v1/auth/login") suspend fun login(@Body request: LoginRequest): AuthResponse
    @POST("api/v1/auth/request-otp") suspend fun requestOtp(@Body request: OtpRequest)
    @POST("api/v1/auth/verify-otp") suspend fun verifyOtp(@Body request: VerifyRequest): AuthResponse
    @GET("api/v1/students") suspend fun students(@Header("Authorization") token: String, @Query("q") query: String? = null, @Query("classId") classId: Long? = null): List<Student>
    @GET("api/v1/students/{id}") suspend fun student(@Header("Authorization") token: String, @Path("id") id: Long): Student
    @GET("api/v1/classes") suspend fun classes(@Header("Authorization") token: String): List<ClassRecord>
    @GET("api/v1/attendance") suspend fun attendance(@Header("Authorization") token: String, @Query("date") date: String? = null, @Query("classId") classId: Long? = null): List<AttendanceRecord>
    @GET("api/v1/payments") suspend fun payments(@Header("Authorization") token: String): List<PaymentRecord>
    @POST("api/v1/classes") suspend fun addClass(@Header("Authorization") token: String, @Body request: ClassInput)
    @PUT("api/v1/classes/{id}") suspend fun updateClass(@Header("Authorization") token: String, @Path("id") id: Long, @Body request: ClassInput)
    @POST("api/v1/students") suspend fun addStudent(@Header("Authorization") token: String, @Body request: StudentInput)
    @PUT("api/v1/students/{id}") suspend fun updateStudent(@Header("Authorization") token: String, @Path("id") id: Long, @Body request: StudentInput)
    @POST("api/v1/attendance") suspend fun saveAttendance(@Header("Authorization") token: String, @Body request: AttendanceSave)
    @POST("api/v1/payments") suspend fun addPayment(@Header("Authorization") token: String, @Body request: PaymentCreate)
}

object Api {
    const val BASE_URL = "https://br-bitter-mud-bosdyohp-classmateapi.compute.c-11.us-east-2.aws.neon.tech/"

    private val effectiveBaseUrl: String
        get() = BuildConfig.API_BASE_URL.ifBlank { BASE_URL }

    val client: ClassMateApi by lazy {
        Retrofit.Builder().baseUrl(effectiveBaseUrl)
            .client(OkHttpClient.Builder().build())
            .addConverterFactory(GsonConverterFactory.create(GsonBuilder().serializeNulls().create()))
            .build()
            .create(ClassMateApi::class.java)
    }
}
