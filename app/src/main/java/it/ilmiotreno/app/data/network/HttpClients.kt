package it.ilmiotreno.app.data.network

import android.content.Context
import okhttp3.Cache
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Client OkHttp condiviso: HTTP/2, timeout allineati alla PWA, cache disco 10 MB.
 * Gli endpoint live (cerca/andamento) devono usare [CacheControl.FORCE_NETWORK] /
 * `Cache-Control: no-store` oppure la cache in-memory di [ViaggiatrenoApi].
 */
object HttpClients {

    const val USER_AGENT: String =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36"

    const val ACCEPT: String = "application/json,text/plain,*/*"

    private const val CACHE_DIR_NAME = "http_cache"
    private const val CACHE_MAX_BYTES = 10L * 1024L * 1024L

    fun create(context: Context): OkHttpClient {
        val cacheDir = File(context.cacheDir, CACHE_DIR_NAME)
        if (!cacheDir.exists()) {
            cacheDir.mkdirs()
        }
        return OkHttpClient.Builder()
            .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            .cache(Cache(cacheDir, CACHE_MAX_BYTES))
            .addInterceptor(headersInterceptor())
            .build()
    }

    private fun headersInterceptor(): Interceptor = Interceptor { chain ->
        val request = chain.request().newBuilder()
            .header("User-Agent", USER_AGENT)
            .header("Accept", ACCEPT)
            .build()
        chain.proceed(request)
    }
}
