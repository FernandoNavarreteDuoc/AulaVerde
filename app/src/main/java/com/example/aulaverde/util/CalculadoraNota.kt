package com.example.aulaverde.util

import kotlin.math.roundToInt

object CalculadoraNota {

    fun calcular(
        puntaje: Int,
        puntajeMaximo: Int,
        exigencia: Int = 60
    ): Double {

        require(puntajeMaximo > 0)
        require(puntaje in 0..puntajeMaximo)
        require(exigencia in 1..99)

        val porcentaje = puntaje.toDouble() / puntajeMaximo
        val corte = exigencia / 100.0

        val nota = if (porcentaje <= corte) {
            1.0 + 3.0 * porcentaje / corte
        } else {
            4.0 + 3.0 * (porcentaje - corte) / (1.0 - corte)
        }

        return (nota * 10).roundToInt() / 10.0
    }
}