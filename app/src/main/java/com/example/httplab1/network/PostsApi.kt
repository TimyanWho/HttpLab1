package com.example.httplab1.network

import com.example.httplab1.data.Post
import com.google.gson.Gson
import com.google.gson.JsonParseException
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

data class PostsResponse(
    val code: Int,
    val message: String,
    val posts: List<Post>
)

class HttpStatusException(
    val statusCode: Int,
    val statusMessage: String,
    val responseBody: String
) : Exception("HTTP $statusCode $statusMessage")

object PostsApi {
    private const val POSTS_URL =
        "https://jsonplaceholder.typicode.com/posts?_limit=20"

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .build()

    private val gson = Gson()
    private val postsType = object : TypeToken<List<Post>>() {}.type

    suspend fun getPosts(): PostsResponse = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(POSTS_URL)
            .header("Accept", "application/json")
            .header("User-Agent", "HttpLab1-Android")
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            val responseText = response.body?.string().orEmpty()

            if (!response.isSuccessful) {
                throw HttpStatusException(
                    statusCode = response.code,
                    statusMessage = response.message,
                    responseBody = responseText
                )
            }

            val posts: List<Post> = try {
                gson.fromJson<List<Post>>(responseText, postsType) ?: emptyList()
            } catch (e: JsonParseException) {
                throw IOException("Не удалось разобрать JSON-ответ", e)
            }

            PostsResponse(
                code = response.code,
                message = response.message,
                posts = posts
            )
        }
    }
}
