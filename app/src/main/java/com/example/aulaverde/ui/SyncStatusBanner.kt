package com.example.aulaverde.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SyncStatusBanner(
    pendientes: Int,
    enRevision: Int,
    isConnected: Boolean
) {

    if (pendientes == 0) return

    val requiereRevision = enRevision > 0

    val fondo = if (requiereRevision) {
        Color(0xFFFFF3CD)
    } else {
        Color(0xFFE3F2FD)
    }

    val contenido = if (requiereRevision) {
        Color(0xFF856404)
    } else {
        Color(0xFF1565C0)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(fondo)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {

        Icon(
            imageVector = if (requiereRevision) {
                Icons.Default.Warning
            } else {
                Icons.Default.Sync
            },
            contentDescription = null,
            tint = contenido
        )

        Spacer(
            modifier = Modifier.width(10.dp)
        )

        Column {

            Text(
                text = "Cursos pendientes: $pendientes",
                color = contenido,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )

            Text(
                text = when {

                    requiereRevision ->
                        "$enRevision curso(s) pendientes de confirmación"

                    !isConnected ->
                        "Se sincronizarán al recuperar Internet"

                    else ->
                        "Esperando sincronización con el servidor"
                },
                color = contenido,
                fontSize = 12.sp
            )
        }
    }
}