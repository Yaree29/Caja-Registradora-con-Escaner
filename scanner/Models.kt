package com.example.scanner
import android.annotation.SuppressLint
import kotlinx.serialization.Contextual
import kotlinx.serialization.Serializable

@SuppressLint("UnsafeOptInUsageError")
@Serializable
data class Barcode(
    @Contextual
    val id: String,
    val codigo_barra: String
)