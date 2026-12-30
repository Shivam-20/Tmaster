package `in`.classmate.app

import com.google.gson.annotations.SerializedName
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query

data class OtpRequest(val phone: String, val role: String)
data class VerifyRequest(val phone: String, val role: String, val code: String)
data class AuthResponse(val token: String, val account: Account)
data class Account(val id: Long, val name: String, val role: String)
data class Student(val id: Long, val name: String, @SerializedName("class_name") val className: String?, @SerializedName("class_id") val classId: Long? = null)
data class ClassRecord(val id: Long, val name: String, val subjects: String, @SerializedName("schedule_text") val scheduleText: String, @SerializedName("monthly_fee") val monthlyFee: Double)
data class AttendanceRecord(@SerializedName("student_id") val studentId: Long, val name: String?, val present: Boolean, val subject: String)
data class PaymentRecord(val id: Long, @SerializedName("student_id") val studentId: Long, @SerializedName("student_name") val studentName: String, val period: String, val amount: Double, val method: String)
data class StudentCreate(val name: String, val classId: Long?, val monthlyFee: Double)
data class AttendanceRow(val studentId: Long, val present: Boolean)
data class AttendanceSave(val classId: Long, val date: String, val subject: String = "All subjects", val records: List<AttendanceRow>)
data class PaymentCreate(val studentId: Long, val period: String, val amount: Double, val method: String)

interface ClassMateApi {
    @POST("api/v1/auth/request-otp") suspend fun requestOtp(@Body request: OtpRequest)
    @POST("api/v1/auth/verify-otp") suspend fun verifyOtp(@Body request: VerifyRequest): AuthResponse
    @GET("api/v1/students") suspend fun students(@Header("Authorization") token: String): List<Student>
    @GET("api/v1/classes") suspend fun classes(@Header("Authorization") token: String): List<ClassRecord>
    @GET("api/v1/attendance") suspend fun attendance(@Header("Authorization") token: String, @Query("date") date: String? = null, @Query("classId") classId: Long? = null): List<AttendanceRecord>
    @GET("api/v1/payments") suspend fun payments(@Header("Authorization") token: String): List<PaymentRecord>
    @POST("api/v1/students") suspend fun addStudent(@Header("Authorization") token: String, @Body request: StudentCreate)
    @POST("api/v1/attendance") suspend fun saveAttendance(@Header("Authorization") token: String, @Body request: AttendanceSave)
    @POST("api/v1/payments") suspend fun addPayment(@Header("Authorization") token: String, @Body request: PaymentCreate)
}

object Api {
    val client: ClassMateApi by lazy {
        Retrofit.Builder().baseUrl(BuildConfig.API_BASE_URL)
            .client(OkHttpClient.Builder().build())
            .addConverterFactory(GsonConverterFactory.create()).build()
            .create(ClassMateApi::class.java)
    }
}
