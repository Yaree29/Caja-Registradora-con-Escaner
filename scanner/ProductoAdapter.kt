package com.example.scanner

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.recyclerview.widget.RecyclerView

class ProductoAdapter(
    private val listaProductos: MutableList<Productos>,
    private val listener: OnProductoEliminadoListener
): RecyclerView.Adapter<ProductoAdapter.ViewHolder>() {

    var modoEdicion = false

    //Interfaz que comunica con la Activity
    interface OnProductoEliminadoListener {
        fun onProductoEliminado()
    }

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val nombre: TextView = view.findViewById(R.id.tvNombreItem)
        val precio: TextView = view.findViewById(R.id.tvPrecioItem)
        val btnEliminar: ImageView = view.findViewById(R.id.btnEliminarProducto)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_producto, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val producto = listaProductos[position]
        holder.nombre.text = producto.nombre
        holder.precio.text = String.format("$%.2f", producto.precio)

        holder.btnEliminar.visibility = if (modoEdicion) View.VISIBLE else View.GONE

        holder.btnEliminar.setOnClickListener {
            AlertDialog.Builder(holder.itemView.context)
                .setTitle("Eliminar producto")
                .setMessage("¿Estás seguro que quieres eliminar este producto?")
                .setPositiveButton("Sí") { dialog, _ ->
                    eliminarProducto(position)
                    dialog.dismiss()
                }
                .setNegativeButton("Cancelar") { dialog, _ ->
                    dialog.dismiss()
                }
                .show()
        }
    }

    private fun eliminarProducto(position: Int) {
        listaProductos.removeAt(position)
        notifyItemRemoved(position)
        notifyItemRangeChanged(position, listaProductos.size)
        listener.onProductoEliminado()
    }

    override fun getItemCount(): Int = listaProductos.size
}
