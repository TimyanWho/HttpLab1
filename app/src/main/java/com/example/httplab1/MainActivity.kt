package com.example.httplab1

import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.httplab1.databinding.ActivityMainBinding
import com.example.httplab1.network.HttpStatusException
import com.example.httplab1.network.PostsApi
import com.example.httplab1.ui.PostAdapter
import kotlinx.coroutines.launch
import java.io.IOException

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private val postsAdapter = PostAdapter()
    private var requestInProgress = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.recyclerPosts.layoutManager = LinearLayoutManager(this)
        binding.recyclerPosts.adapter = postsAdapter
        binding.btnLoad.setOnClickListener { loadPosts() }

        loadPosts()
    }

    private fun loadPosts() {
        if (requestInProgress) return

        requestInProgress = true
        setLoading(true)
        binding.tvStatus.text = getString(R.string.loading)
        binding.tvCount.text = getString(R.string.count_waiting)
        binding.tvEmpty.visibility = View.GONE

        lifecycleScope.launch {
            val startedAt = SystemClock.elapsedRealtime()

            try {
                val result = PostsApi.getPosts()
                val elapsed = SystemClock.elapsedRealtime() - startedAt

                postsAdapter.submitList(result.posts)
                binding.tvStatus.text = getString(
                    R.string.http_status,
                    result.code,
                    result.message,
                    elapsed
                )
                binding.tvCount.text = getString(R.string.post_count, result.posts.size)
                binding.tvEmpty.visibility =
                    if (result.posts.isEmpty()) View.VISIBLE else View.GONE

                Log.d("HTTP_LAB", "HTTP ${result.code} ${result.message}")
                Log.d("HTTP_LAB", "Получено записей: ${result.posts.size}")
                result.posts.forEach { Log.d("HTTP_LAB", "${it.id}: ${it.title}") }

            } catch (e: HttpStatusException) {
                postsAdapter.submitList(emptyList())
                binding.tvStatus.text = getString(
                    R.string.http_error,
                    e.statusCode,
                    e.statusMessage
                )
                binding.tvCount.text = getString(R.string.count_unavailable)
                binding.tvEmpty.text = getString(R.string.http_error_body, e.responseBody.take(300))
                binding.tvEmpty.visibility = View.VISIBLE
                Log.e("HTTP_LAB", "HTTP ${e.statusCode}: ${e.responseBody}")

            } catch (e: IOException) {
                postsAdapter.submitList(emptyList())
                binding.tvStatus.text = getString(R.string.network_error, e.message ?: "")
                binding.tvCount.text = getString(R.string.count_unavailable)
                binding.tvEmpty.text = getString(R.string.network_error_hint)
                binding.tvEmpty.visibility = View.VISIBLE
                Log.e("HTTP_LAB", "Ошибка сети", e)

            } catch (e: Exception) {
                postsAdapter.submitList(emptyList())
                binding.tvStatus.text = getString(R.string.unexpected_error, e.message ?: "")
                binding.tvCount.text = getString(R.string.count_unavailable)
                binding.tvEmpty.text = getString(R.string.unexpected_error_hint)
                binding.tvEmpty.visibility = View.VISIBLE
                Log.e("HTTP_LAB", "Непредвиденная ошибка", e)

            } finally {
                requestInProgress = false
                setLoading(false)
            }
        }
    }

    private fun setLoading(isLoading: Boolean) {
        binding.progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
        binding.btnLoad.isEnabled = !isLoading
        binding.btnLoad.text = getString(
            if (isLoading) R.string.loading_button else R.string.load_button
        )
    }
}
