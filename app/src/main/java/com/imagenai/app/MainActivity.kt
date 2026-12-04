
package com.imagenai.app

import android.graphics.Bitmap
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import android.util.Base64

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            ImagenAI()
        }
    }
}

@Composable
fun ImagenAI() {
    var prompt by remember { mutableStateOf("") }
    var style by remember { mutableStateOf("Realista") }
    var message by remember {
        mutableStateOf("Motor: Local Dream")
    }
    var generating by remember { mutableStateOf(false) }
    var generatedImage by remember {
        mutableStateOf<Bitmap?>(null)
    }

    val background = Color(0xFF10111A)
    val purple = Color(0xFF9B7BFF)

    MaterialTheme(
        colorScheme = darkColorScheme(primary = purple)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(background)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                "IMAGEN AI",
                color = purple,
                fontSize = 17.sp
            )

            Text(
                "Crea imágenes con IA",
                color = Color.White,
                fontSize = 27.sp
            )

            Text(
                "Motor conectado: Local Dream",
                color = Color.LightGray
            )

            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = {
                    Text("Describe lo que quieres crear")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
            )

            Text(
                "Selecciona un estilo",
                color = Color.White
            )

            listOf(
                "Realista",
                "Anime",
                "Artístico",
                "3D",
                "Fantasía"
            ).forEach { option ->
                FilterChip(
                    selected = style == option,
                    onClick = { style = option },
                    label = { Text(option) },
                    enabled = !generating
                )
            }

            Button(
                onClick = {
                    if (prompt.isBlank()) {
                        message = "Escribe una descripción primero."
                    } else {
                        generating = true
                        generatedImage = null
                        message = "Conectando con Local Dream..."

                        Thread {
                            try {
                                val result = generateImage(
                                    prompt = prompt,
                                    style = style
                                )

                                runOnUiThread {
                                    generatedImage = result
                                    message = "¡Imagen generada correctamente!"
                                    generating = false
                                }
                            } catch (e: Exception) {
                                runOnUiThread {
                                    message =
                                        "Error: ${e.message ?: "No se pudo generar la imagen"}"
                                    generating = false
                                }
                            }
                        }.start()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !generating && prompt.isNotBlank()
            ) {
                Text(
                    if (generating) {
                        "GENERANDO..."
                    } else {
                        "GENERAR IMAGEN"
                    }
                )
            }

            if (generating) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Text(
                message,
                color = Color.LightGray
            )

            generatedImage?.let { bitmap ->
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Imagen generada por IA",
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 500.dp),
                    contentScale = ContentScale.Fit
                )
            }

            HorizontalDivider()

            Text(
                "Mi galería",
                color = Color.White,
                fontSize = 22.sp
            )

            Text(
                if (generatedImage != null) {
                    "Última imagen generada arriba."
                } else {
                    "Aquí aparecerán tus imágenes."
                },
                color = Color.Gray
            )

            Text(
                "Imagen AI - Versión 0.2.0",
                color = Color.Gray,
                fontSize = 12.sp
            )
        }
    }
}

private fun generateImage(
    prompt: String,
    style: String
): Bitmap {

    val connection = URL(
        "http://127.0.0.1:8081/generate"
    ).openConnection() as HttpURLConnection

    try {
        connection.requestMethod = "POST"
        connection.connectTimeout = 10000
        connection.readTimeout = 600000
        connection.doOutput = true

        connection.setRequestProperty(
            "Content-Type",
            "application/json"
        )

        connection.setRequestProperty(
            "Accept",
            "text/event-stream"
        )

        val request = JSONObject().apply {
            put(
                "prompt",
                "$prompt, $style style, high quality, detailed"
            )
            put("negative_prompt", "")
            put("steps", 20)
            put("cfg", 7.5)
            put("scheduler", "dpm")
            put("size", 512)
        }

        connection.outputStream.bufferedWriter(
            Charsets.UTF_8
        ).use {
            it.write(request.toString())
        }

        val responseCode = connection.responseCode

        if (responseCode !in 200..299) {
            val errorText = connection.errorStream
                ?.bufferedReader()
                ?.use { it.readText() }
                ?: "HTTP $responseCode"

            throw Exception(errorText)
        }

        val reader = BufferedReader(
            InputStreamReader(connection.inputStream)
        )

        var result: Bitmap? = null

        reader.use { input ->
            var line: String?

            while (input.readLine().also {
                    line = it
                } != null) {

                val currentLine = line ?: continue

                if (currentLine.startsWith("data:")) {
                    val jsonText = currentLine
                        .removePrefix("data:")
                        .trim()

                    if (jsonText.isEmpty()) continue

                    val data = JSONObject(jsonText)

                    when (data.optString("type")) {

                        "progress" -> {
                            // El motor continúa generando.
                        }

                        "complete" -> {
                            val encodedImage =
                                data.getString("image")

                            val width =
                                data.getInt("width")

                            val height =
                                data.getInt("height")

                            val channels =
                                data.optInt("channels", 3)

                            result = decodeRawImage(
                                encodedImage,
                                width,
                                height,
                                channels
                            )

                            break
                        }

                        "error" -> {
                            throw Exception(
                                data.optString(
                                    "message",
                                    "Error del motor IA"
                                )
                            )
                        }
                    }
                }
            }
        }

        return result ?: throw Exception(
            "El motor no devolvió una imagen. Verificá que Local Dream siga abierto y el modelo esté cargado."
        )

    } finally {
        connection.disconnect()
    }
}

private fun decodeRawImage(
    encodedImage: String,
    width: Int,
    height: Int,
    channels: Int
): Bitmap {

    if (width <= 0 || height <= 0 ||
        channels != 3
    ) {
        throw Exception("Formato de imagen no compatible.")
    }

    val bytes = Base64.decode(
        encodedImage,
        Base64.DEFAULT
    )

    val expectedSize = width * height * channels

    if (bytes.size != expectedSize) {
        throw Exception(
            "Los datos de imagen están incompletos."
        )
    }

    val pixels = IntArray(width * height)

    for (i in pixels.indices) {
        val offset = i * 3

        val red = bytes[offset].toInt() and 0xFF
        val green = bytes[offset + 1].toInt() and 0xFF
        val blue = bytes[offset + 2].toInt() and 0xFF

        pixels[i] = android.graphics.Color.rgb(
            red,
            green,
            blue
        )
    }

    return Bitmap.createBitmap(
        width,
        height,
        Bitmap.Config.ARGB_8888
    ).apply {
        setPixels(
            pixels,
            0,
            width,
            0,
            0,
            width,
            height
        )
    }
}
