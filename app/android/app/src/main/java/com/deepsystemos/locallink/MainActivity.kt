/* Copyright 2026. Licensed under the Apache License, Version 2.0 */
package com.deepsystemos.locallink

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import okhttp3.*
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {
    private val client = OkHttpClient.Builder()
        .readTimeout(0, TimeUnit.MILLISECONDS).build()
    private var ws: WebSocket? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val messages = remember { mutableStateListOf<String>() }
            var serverUrl by remember { mutableStateOf("192.168.1.73:8787") }
            var input by remember { mutableStateOf("") }
            var connected by remember { mutableStateOf(false) }

            val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
                uri?.let { uploadFile(it, serverUrl) { name -> messages.add("Yo envié archivo: $name") } }
            }

            fun connect() {
                val req = Request.Builder().url("ws://$serverUrl/ws").build()
                ws = client.newWebSocket(req, object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) {
                        connected = true; messages.add("Conectado a $serverUrl")
                    }
                    override fun onMessage(webSocket: WebSocket, text: String) {
                        messages.add("PC: $text")
                    }
                    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                        connected = false; messages.add("Error: ${t.message}")
                    }
                    override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                        connected = false
                    }
                })
            }

            Scaffold { pad ->
                Column(Modifier.padding(pad).padding(16.dp)) {
                    Text("LocalLink", style = MaterialTheme.typography.headlineMedium)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(serverUrl, { serverUrl = it }, label = { Text("IP:puerto del PC") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Row {
                        Button(onClick = { connect() }) { Text(if (connected) "Reconectar" else "Conectar") }
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = { filePicker.launch("*/*") }) { Text("Enviar archivo") }
                    }
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(Modifier.weight(1f)) { items(messages) { Text(it) } }
                    Row {
                        OutlinedTextField(input, { input = it }, modifier = Modifier.weight(1f), label = { Text("Mensaje") })
                        Button(onClick = {
                            ws?.send(input); messages.add("Yo: $input"); input = ""
                        }) { Text("Enviar") }
                    }
                }
            }
        }
    }

    private fun uploadFile(uri: Uri, serverUrl: String, onDone: (String) -> Unit) {
        val stream = contentResolver.openInputStream(uri) ?: return
        val bytes = stream.readBytes()
        val name = "archivo_${System.currentTimeMillis()}"
        val body = MultipartBody.Builder().setType(MultipartBody.FORM)
            .addFormDataPart("file", name, RequestBody.create(null, bytes)).build()
        val req = Request.Builder().url("http://$serverUrl/upload").post(body).build()
        client.newCall(req).enqueue(object : Callback {
            override fun onFailure(call: Call, e: java.io.IOException) {}
            override fun onResponse(call: Call, response: Response) { onDone(name) }
        })
    }
}
