package com.example.scanner
import android.annotation.SuppressLint
import kotlinx.serialization.Serializable
import kotlinx.serialization.Contextual

@SuppressLint("UnsafeOptInUsageError")
@Serializable
data class Productos (
    @Contextual
    val id: String,
    val nombre: String,
    val descripcion: String?,
    val precio: Double,
    val cantidad: Int?,
    @Contextual
    val codigos_barra_id: String
)