package com.example.data

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okhttp3.ResponseBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Url
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class DriveFileListResponse(
    @Json(name = "files") val files: List<DriveFileDto> = emptyList(),
    @Json(name = "nextPageToken") val nextPageToken: String? = null
)

@JsonClass(generateAdapter = true)
data class DriveFileDto(
    @Json(name = "id") val id: String,
    @Json(name = "name") val name: String,
    @Json(name = "mimeType") val mimeType: String? = null,
    @Json(name = "size") val size: String? = null,
    @Json(name = "modifiedTime") val modifiedTime: String? = null,
    @Json(name = "parents") val parents: List<String>? = null
)

@JsonClass(generateAdapter = true)
data class DriveCreateFolderBody(
    @Json(name = "name") val name: String,
    @Json(name = "mimeType") val mimeType: String = "application/vnd.google-apps.folder",
    @Json(name = "parents") val parents: List<String>? = null
)

@JsonClass(generateAdapter = true)
data class DriveUserInfoDto(
    @Json(name = "email") val email: String? = null,
    @Json(name = "name") val name: String? = null
)

interface GoogleDriveApi {

    @GET("drive/v3/files")
    suspend fun listFiles(
        @Header("Authorization") authorization: String,
        @Query("q") query: String,
        @Query("fields") fields: String = "files(id,name,mimeType,size,modifiedTime,parents),nextPageToken",
        @Query("orderBy") orderBy: String = "modifiedTime desc",
        @Query("pageSize") pageSize: Int = 200,
        @Query("supportsAllDrives") supportsAllDrives: Boolean = true,
        @Query("includeItemsFromAllDrives") includeItemsFromAllDrives: Boolean = true
    ): Response<DriveFileListResponse>

    @GET("drive/v3/files/{fileId}")
    suspend fun getFileMetadata(
        @Header("Authorization") authorization: String,
        @Path("fileId") fileId: String,
        @Query("fields") fields: String = "id,name,mimeType,size,modifiedTime,parents",
        @Query("supportsAllDrives") supportsAllDrives: Boolean = true
    ): Response<DriveFileDto>

    @GET("drive/v3/files/{fileId}?alt=media")
    suspend fun downloadFileContent(
        @Header("Authorization") authorization: String,
        @Path("fileId") fileId: String,
        @Query("supportsAllDrives") supportsAllDrives: Boolean = true
    ): Response<ResponseBody>

    @POST("drive/v3/files")
    suspend fun createFolder(
        @Header("Authorization") authorization: String,
        @Body body: DriveCreateFolderBody,
        @Query("fields") fields: String = "id,name,mimeType,modifiedTime,parents",
        @Query("supportsAllDrives") supportsAllDrives: Boolean = true
    ): Response<DriveFileDto>

    @POST("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart&fields=id,name,mimeType,size,modifiedTime,parents&supportsAllDrives=true")
    suspend fun createFileMultipart(
        @Header("Authorization") authorization: String,
        @Body multipartRelatedBody: RequestBody
    ): Response<DriveFileDto>

    @PATCH("https://www.googleapis.com/upload/drive/v3/files/{fileId}?uploadType=media&fields=id,name,mimeType,size,modifiedTime,parents&supportsAllDrives=true")
    suspend fun updateFileMedia(
        @Header("Authorization") authorization: String,
        @Path("fileId") fileId: String,
        @Body body: RequestBody
    ): Response<DriveFileDto>

    @GET
    suspend fun getUserInfo(
        @Url url: String = "https://www.googleapis.com/oauth2/v3/userinfo",
        @Header("Authorization") authorization: String
    ): Response<DriveUserInfoDto>

    companion object {
        fun create(): GoogleDriveApi {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
            val client = OkHttpClient.Builder()
                .addInterceptor(logging)
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .build()

            return Retrofit.Builder()
                .baseUrl("https://www.googleapis.com/")
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create())
                .build()
                .create(GoogleDriveApi::class.java)
        }
    }
}
