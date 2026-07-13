package sk.alfi.alfinotes.sync

import okhttp3.Interceptor
import okhttp3.OkHttpClient
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

data class CaptureTaskRequest(val text: String, val source: String = "android")
data class CaptureNoteRequest(val title: String? = null, val text: String, val source: String = "android")
data class CaptureShareRequest(
    val title: String? = null,
    val text: String? = null,
    val url: String? = null,
    val mimeType: String? = null,
    val source: String = "android-share",
)

data class CaptureResponse(val ok: Boolean, val path: String)
data class TasksResponse(val tasks: List<String>)

interface SyncApi {
    @GET("tasks")
    suspend fun tasks(): TasksResponse

    @POST("capture/task")
    suspend fun captureTask(@Body request: CaptureTaskRequest): CaptureResponse

    @POST("capture/note")
    suspend fun captureNote(@Body request: CaptureNoteRequest): CaptureResponse

    @POST("capture/share")
    suspend fun captureShare(@Body request: CaptureShareRequest): CaptureResponse

    companion object {
        fun create(baseUrl: String, token: String): SyncApi {
            val auth = Interceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("Authorization", "Bearer $token")
                    .build()
                chain.proceed(request)
            }
            val client = OkHttpClient.Builder().addInterceptor(auth).build()
            val moshi = Moshi.Builder()
                .add(KotlinJsonAdapterFactory())
                .build()
            return Retrofit.Builder()
                .baseUrl(baseUrl)
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(SyncApi::class.java)
        }
    }
}
