package com.example.scanner

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.journeyapps.barcodescanner.BarcodeCallback
import com.journeyapps.barcodescanner.BarcodeResult
import com.journeyapps.barcodescanner.DecoratedBarcodeView

class Scanner : AppCompatActivity() {
    private lateinit var barcodeView: DecoratedBarcodeView
    private var ultimoCodigo: String? = null
    private var tiempoUltimoScan = 0L
    private val codigosRecientes = mutableMapOf<String, Long>()
    private val TIEMPO_REPETICION_MS = 5000L

    private val cameraPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) iniciarEscaneo()
        else {
            Toast.makeText(this, "Permiso de cámara denegado", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        checkCameraPermission()
    }

    private fun checkCameraPermission() {
        when {
            ContextCompat.checkSelfPermission(
                this, Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED -> iniciarEscaneo()
            else -> cameraPermission.launch(Manifest.permission.CAMERA)
        }
    }

    private fun iniciarEscaneo() {
        barcodeView = DecoratedBarcodeView(this)
        setContentView(barcodeView)

        //escaneo continuo
        barcodeView.decodeContinuous(callback)
        barcodeView.resume()
    }

    private val callback = BarcodeCallback { result: BarcodeResult? ->
        val codigo = result?.text ?: return@BarcodeCallback
        val ahora = System.currentTimeMillis()

        //Verifica si el código fue escaneado hace menos de 5 segundos
        val ultimoTiempo = codigosRecientes[codigo]
        if (ultimoTiempo != null && ahora - ultimoTiempo < TIEMPO_REPETICION_MS) {
            return@BarcodeCallback //Ignorar lectura duplicada reciente
        }

        codigosRecientes[codigo] = ahora

        //Limpiar
        codigosRecientes.entries.removeIf { ahora - it.value > TIEMPO_REPETICION_MS }

        enviarCodigoADetalles(codigo)
    }

    //Funcion para leer mas productos de manera continua sin cerrarse
    private fun enviarCodigoADetalles(codigo: String) {
        val intent = Intent(this, DetallesProductos::class.java)
        intent.putExtra("codigo_barra", codigo)
        startActivity(intent)
    }

    override fun onPause() {
        super.onPause()
        barcodeView.pause()
    }

    override fun onResume() {
        super.onResume()
        barcodeView.resume()
    }

    override fun onDestroy() {
        super.onDestroy()
        barcodeView.pause()
    }
}
