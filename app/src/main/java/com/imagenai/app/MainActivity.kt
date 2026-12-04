
package com.imagenai.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
    var message by remember { mutableStateOf("Describe tu imagen") }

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
            verticalArrangement = Arrangement.spacedBy(18.dp)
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
                "Transforma tus ideas en imágenes.",
                color = Color.LightGray
            )

            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                label = { Text("Describe lo que quieres crear") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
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
                    label = { Text(option) }
                )
            }

            Button(
                onClick = {
                    message = if (prompt.isBlank()) {
                        "Escribe una descripción primero."
                    } else {
                        "Solicitud preparada. Falta conectar el motor de IA."
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("GENERAR IMAGEN")
            }

            Text(message, color = Color.LightGray)

            HorizontalDivider()

            Text(
                "Mi galería",
                color = Color.White,
                fontSize = 22.sp
            )

            Text(
                "Aquí aparecerán tus imágenes.",
                color = Color.Gray
            )

            Text(
                "Imagen AI - Versión 0.1.0",
                color = Color.Gray,
                fontSize = 12.sp
            )
        }
    }
}
