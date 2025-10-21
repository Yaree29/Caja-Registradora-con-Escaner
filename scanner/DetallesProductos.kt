package com.example.scanner

import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.util.Log
import android.view.View
import com.journeyapps.barcodescanner.DecoratedBarcodeView
import android.graphics.pdf.PdfDocument
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Environment
import java.io.File
import java.io.FileOutputStream

class DetallesProductos : AppCompatActivity(), ProductoAdapter.OnProductoEliminadoListener{

    private lateinit var rvProductos: RecyclerView
    private lateinit var tvTotalPrecio: TextView
    private lateinit var tvSubtotal: TextView
    private lateinit var tvImpuesto: TextView
    private lateinit var btnProcesarPago: Button
    private lateinit var btnEditar: Button
    private lateinit var btnConfirmarCambios: Button
    private lateinit var barcodeView: DecoratedBarcodeView

    private var productoId: String? = null
    private var cantidadActual: Int = 0
    private val listaProductos = mutableListOf<Productos>()
    private lateinit var adapter: ProductoAdapter


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detalle_producto)

        rvProductos = findViewById(R.id.rvProductos)
        tvTotalPrecio = findViewById(R.id.tvTotalPrecio)
        tvSubtotal = findViewById(R.id.tvSubtotal)
        tvImpuesto = findViewById(R.id.tvImpuesto)
        btnProcesarPago = findViewById(R.id.btnProcesarPago)
        btnEditar = findViewById(R.id.btnEditarLista)
        btnConfirmarCambios = findViewById(R.id.btnConfirmarCambios)



        //Configuración del RecyclerView y el adaptador
        adapter = ProductoAdapter(listaProductos, this)
        rvProductos.layoutManager = LinearLayoutManager(this)
        rvProductos.adapter = adapter


        val codigoBarra = intent.getStringExtra("codigo_barra")
        if (codigoBarra != null) {
            obtenerProductoPorCodigo(codigoBarra)
        }

        //Inicia el escáner
        barcodeView = findViewById(R.id.contenedorScanner)
        barcodeView.decodeContinuous { result ->
            val codigo = result.text
            runOnUiThread {
                obtenerProductoPorCodigo(codigo)
            }
        }

        btnProcesarPago.setOnClickListener {
            procesarCompra()
        }

        btnEditar.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Confirmar acción")
                .setMessage("Esta acción es importante. ¿Deseas habilitar la edición para eliminar productos?")
                .setPositiveButton("Confirmar") { dialog, _ ->
                    permitirEdicion()
                    dialog.dismiss()
                }
                .setNegativeButton("Cancelar") { dialog, _ ->
                    dialog.dismiss()
                }
                .show()
        }

        btnConfirmarCambios.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Confirmar cambios")
                .setMessage("¿Estás seguro que quieres guardar los cambios realizados?")
                .setPositiveButton("Sí") { dialog, _ ->
                    adapter.modoEdicion = false
                    adapter.notifyDataSetChanged()
                    btnConfirmarCambios.visibility = View.GONE
                    Toast.makeText(this, "Cambios guardados", Toast.LENGTH_SHORT).show()
                    dialog.dismiss()
                }
                .setNegativeButton("Cancelar") { dialog, _ ->
                    dialog.dismiss()
                }
                .show()
        }
    }

    override fun onProductoEliminado() {
        // Cuando el adaptador notifica la eliminación, llamamos a actualizarTotal()
        actualizarTotal()
    }

    override fun onPause() {
        super.onPause()
        barcodeView.pause()
    }

    override fun onResume() {
        super.onResume()
        barcodeView.resume()
    }

    ///FUNCIONES////
    private fun obtenerProductoPorCodigo(codigo: String) {
        val codigoLimpio = codigo.trim()
        Log.d("SCANNER_DEBUG", "Código escaneado limpio: $codigoLimpio")
        Toast.makeText(this@DetallesProductos, "Código escaneado: $codigoLimpio", Toast.LENGTH_SHORT).show()

        lifecycleScope.launch {
             try {
                 val supabase = Conexion.client

                 //mostrar todos los códigos en BD
                 val todosCodigos = supabase.from("codigo_barra")
                     .select(columns = Columns.list("id", "codigo_barra"))
                     .decodeList<Barcode>()

                 Log.d("SCANNER_DEBUG", "Códigos en BD: ${todosCodigos.map { it.codigo_barra }}")

                 //Buscar ID usando eq
                 val codigoList = supabase.from("codigo_barra")
                     .select(columns = Columns.list("id", "codigo_barra")) {
                         filter {
                             eq("codigo_barra", codigoLimpio)
                             //iliker codigo limpio
                         }
                     }
                     .decodeList<Barcode>()

                 if (codigoList.isEmpty()) {
                     withContext(Dispatchers.Main) {
                         Toast.makeText(
                             this@DetallesProductos,
                             "Código no encontrado en la base de datos",
                             Toast.LENGTH_SHORT
                         ).show()
                     }
                     Log.d("SCANNER_DEBUG", "No se encontró el código: $codigoLimpio")
                     return@launch
                 }

                 val codigoObj = codigoList.first()
                 Log.d("SCANNER_DEBUG", "ID del código encontrado: ${codigoObj.id} - Código: ${codigoObj.codigo_barra}")

                 //Buscar producto asociado
                 val productoList = supabase.from("producto")
                     .select() {
                         filter {
                             eq("codigos_barra_id", codigoObj.id)
                         }
                     }
                     .decodeList<Productos>()

                 if (productoList.isEmpty()) {
                     withContext(Dispatchers.Main) {
                         Toast.makeText(
                             this@DetallesProductos,
                             "No se encontró producto asociado al código",
                             Toast.LENGTH_SHORT
                         ).show()
                     }
                     Log.d("SCANNER_DEBUG", "Código encontrado pero sin producto asociado: ${codigoObj.id}")
                     return@launch
                 }

                 val productoResponse = productoList.first()
                 productoId = productoResponse.id
                 cantidadActual = productoResponse.cantidad ?: 0

                 withContext(Dispatchers.Main) {
                     listaProductos.add(productoResponse)
                     adapter.notifyDataSetChanged()
                     actualizarTotal()
                 }

             } catch (e: Exception) {
                 withContext(Dispatchers.Main) {
                     Toast.makeText(
                         this@DetallesProductos,
                         "Error al buscar producto: ${e.message}",
                         Toast.LENGTH_SHORT
                     ).show()
                     Log.e("SCANNER_DEBUG", "Excepción: ${e.message}", e)
                 }
             }
         }
    }


    private fun procesarCompra() {
        if (listaProductos.isEmpty()) {
            Toast.makeText(this, "No hay productos en lista para procesar.", Toast.LENGTH_SHORT).show()
            return
        }

        lifecycleScope.launch {
            try {
                val supabase = Conexion.client

                // Agrupar productos por ID para contar cuántas veces aparecen
                val productosAgrupados = listaProductos.groupingBy { it.id }.eachCount()

                for ((idProducto, cantidadVendida) in productosAgrupados) {
                    // Buscar producto actual en BD para obtener la cantidad real antes de actualizar
                    val productoBD = supabase.from("producto")
                        .select() {
                            filter { eq("id", idProducto) }
                        }
                        .decodeSingle<Productos>()

                    val cantidadActual = productoBD.cantidad ?: 0
                    val nuevaCantidad = cantidadActual - cantidadVendida

                    //Evitar que quede negativo
                    val cantidadFinal = if (nuevaCantidad < 0) 0 else nuevaCantidad

                    //Actualizar en la base de datos
                    supabase.from("producto")
                        .update(mapOf("cantidad" to cantidadFinal)) {
                            filter { eq("id", idProducto) }
                        }
                }

                withContext(Dispatchers.Main) {
                    Toast.makeText(this@DetallesProductos, "Compra procesada correctamente.", Toast.LENGTH_SHORT).show()
                    Log.d("PROCESAR_COMPRA", "Stock actualizado correctamente en la base de datos.")

                    val subtotal = listaProductos.sumOf { it.precio }
                    val impuesto = subtotal * 0.07
                    val total = subtotal + impuesto

                    //generar factura
                    generarFacturaPDF(listaProductos, subtotal, impuesto, total)

                    //Limpia la lista y actualiza total
                    listaProductos.clear()
                    adapter.notifyDataSetChanged()
                    actualizarTotal()
                }

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@DetallesProductos, "Error al procesar compra: ${e.message}", Toast.LENGTH_SHORT).show()
                    Log.e("PROCESAR_COMPRA", "Error al procesar: ${e.message}", e)
                }
            }
        }
    }

    private fun generarFacturaPDF(productos: List<Productos>, subtotal: Double, impuesto: Double, total: Double) {
        val pdfDocument = PdfDocument()
        val paint = Paint()
        val titlePaint = Paint()

        val pageInfo = PdfDocument.PageInfo.Builder(300, 600, 1).create()
        val page = pdfDocument.startPage(pageInfo)
        val canvas = page.canvas

        //Encabezado
        titlePaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        titlePaint.textSize = 18f
        canvas.drawText("Volumen Brutal", 80f, 30f, titlePaint)

        paint.textSize = 12f
        var yPosition = 60f

        //Lista de productos
        for (producto in productos) {
            canvas.drawText("${producto.nombre} - $${"%.2f".format(producto.precio)}", 10f, yPosition, paint)
            yPosition += 20f
        }

        //Línea separadora
        canvas.drawLine(10f, yPosition, 280f, yPosition, paint)
        yPosition += 20f

        //Totales
        canvas.drawText("Subtotal: $${"%.2f".format(subtotal)}", 10f, yPosition, paint)
        yPosition += 20f
        canvas.drawText("Impuesto (7%): $${"%.2f".format(impuesto)}", 10f, yPosition, paint)
        yPosition += 20f
        canvas.drawText("Total: $${"%.2f".format(total)}", 10f, yPosition, paint)
        yPosition += 40f

        //Mensaje final
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
        canvas.drawText("¡Gracias por tu compra!", 60f, yPosition, paint)

        pdfDocument.finishPage(page)

        //Guardar archivo
        val file = File(getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), "factura_${System.currentTimeMillis()}.pdf")

        try {
            pdfDocument.writeTo(FileOutputStream(file))
            Toast.makeText(this, "Factura generada en: ${file.absolutePath}", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "Error al generar PDF: ${e.message}", Toast.LENGTH_SHORT).show()
        }
        pdfDocument.close()
    }


    private fun permitirEdicion() {
        Toast.makeText(this, "Modo edición activado", Toast.LENGTH_SHORT).show()

        //adaptador
        adapter.modoEdicion = true
        //notificar al adaptador
        adapter.notifyDataSetChanged()
        btnConfirmarCambios.visibility = View.VISIBLE
    }

    //Actualizar total despues de eliminar un producto
    private fun actualizarTotal() {
        val subtotal = listaProductos.sumOf { it.precio }
        val impuesto = subtotal * 0.07
        val total = subtotal + impuesto

        tvSubtotal.text = "Subtotal: $${"%.2f".format(subtotal)}"
        tvImpuesto.text = "Impuesto (7%): $${"%.2f".format(impuesto)}"
        tvTotalPrecio.text = "Total: $${"%.2f".format(total)}"
    }
}