package com.example.aulaverde.api

import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

object RetrofitClient {

    private const val BASE_URL =
        "https://aulaverdebackend.onrender.com/"

    private val activandoServidor = AtomicBoolean(false)

    private val client = OkHttpClient.Builder()
        .connectTimeout(180, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(180, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val retrofit = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .client(client)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    val apiService: ApiService =
        retrofit.create(ApiService::class.java)

    val apiSinReintentos: ApiService = retrofit.newBuilder()
        .client(
            client.newBuilder()
                .retryOnConnectionFailure(false)
                .followRedirects(false)
                .followSslRedirects(false)
                .build()
        )
        .build()
        .create(ApiService::class.java)

    val documentoApi: DocumentoApi =
        retrofit.create(DocumentoApi::class.java)

    fun activarServidor() {

        if (!activandoServidor.compareAndSet(false, true)) return

        val request = Request.Builder()
            .url(BASE_URL)
            .head()
            .build()

        client.newCall(request).enqueue(object : Callback {

            override fun onFailure(call: Call, e: IOException) {
                activandoServidor.set(false)
            }

            override fun onResponse(call: Call, response: Response) {
                response.close()
                activandoServidor.set(false)
            }
        })
    }
}