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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    var message by remember { mutableStateOf("Motor: Local Dream") }
    var generating by remember { mutableStateOf(false) }
    var generatedImage by remember { mutableStateOf<Bitmap?>(null) }

    val scope = rememberCoroutineScope()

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
                "Motor: Local Dream",
                color = Color.LightGray
            )

            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = { Text("Describe lo que quieres crear") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp),
                enabled = !generating
            )

            Text("Selecciona un estilo", color = Color.White)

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

                        val currentPrompt = prompt
                        val currentStyle = style

                        scope.launch {
                            try {
                                val bitmap = withContext(Dispatchers.IO) {
                                    generateImage(
                                        currentPrompt,
                                        currentStyle
                                    )
                                }

                                generatedImage = bitmap
                                message = "¡Imagen generada correctamente!"

                            } catch (e: Exception) {
                                message = "Error: ${
                                    e.message ?: "No se pudo generar la imagen"
                                }"
                            } finally {
                                generating = false
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !generating && prompt.isNotBlank()
            ) {
                Text(
                    if (generating) "GENERANDO..." else "GENERAR IMAGEN"
                )
            }

            if (generating) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Text(message, color = Color.LightGray)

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
                "Imagen AI - Versión 0.3.0",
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
        connection.connectTimeout = 15000
        connection.readTimeout = 600000
        connection.doOutput = true

        connection.setRequestProperty(
            "Content-Type",
            "application/json; charset=UTF-8"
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
            it.flush()
        }

        val responseCode = connection.responseCode

        if (responseCode !in 200..299) {
            val errorText = connection.errorStream
                ?.bufferedReader()
                ?.use { it.readText() }
                ?: "HTTP $responseCode"

            throw Exception(errorText)
        }

        var result: Bitmap? = null

        connection.inputStream.bufferedReader(
            Charsets.UTF_8
        ).use { reader ->

            while (true) {
                val currentLine = reader.readLine() ?: break

                if (!currentLine.startsWith("data:")) {
                    continue
                }

                val jsonText = currentLine
                    .removePrefix("data:")
                    .trim()

                if (jsonText.isEmpty()) continue

                val data = JSONObject(jsonText)

                when (data.optString("type")) {

                    "progress" -> {
                        // La generación continúa.
                    }

                    "complete" -> {
                        result = decodeRawImage(
                            data.getString("image"),
                            data.getInt("width"),
                            data.getInt("height"),
                            data.optInt("channels", 3)
                        )
                        break
                    }

                    "error" -> {
                        throw Exception(
                            data.optString(
                                "message",
                                "Error del motor Local Dream"
                            )
                        )
                    }
                }
            }
        }

        return result ?: throw Exception(
            "Local Dream terminó sin devolver una imagen."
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

    if (
        width <= 0 ||
        height <= 0 ||
        channels != 3 ||
        width.toLong() * height.toLong() * channels !=
            encodedImageSize(encodedImage)
    ) {
        // La validación exacta de tamaño se realiza después
        // de decodificar Base64.
    }

    if (width <= 0 || height <= 0 || channels != 3) {
        throw Exception("Formato de imagen no compatible.")
    }

    val bytes = try {
        Base64.decode(encodedImage, Base64.DEFAULT)
    } catch (e: Exception) {
        throw Exception("No se pudo decodificar la imagen.")
    }

    val expectedSize = width.toLong() * height.toLong() * channels

    if (bytes.size.toLong() != expectedSize) {
        throw Exception("Los datos de imagen están incompletos.")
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
        pixels,
        width,
        height,
        Bitmap.Config.ARGB_8888
    )
}

private fun encodedImageSize(encoded: String): Long {
    return try {
        (encoded.length.toLong() * 3L) / 4L
    } catch (e: Exception) {
        -1L
    }
}
