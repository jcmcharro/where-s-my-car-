package com.juanca.wheremycar.ui

import android.graphics.PorterDuff
import android.text.format.DateUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.juanca.wheremycar.CarColors
import com.juanca.wheremycar.ParkingPhotos
import com.juanca.wheremycar.R
import com.juanca.wheremycar.data.RadioWithLast
import com.juanca.wheremycar.databinding.ItemRadioBinding

class RadioAdapter(
    private val onClick: (RadioWithLast) -> Unit,
    private val onLongClick: (RadioWithLast) -> Unit,
    private val onPhotoClick: (RadioWithLast) -> Unit,
) : RecyclerView.Adapter<RadioAdapter.ViewHolder>() {

    private var items: List<RadioWithLast> = emptyList()

    /** Direcciones con la bola verde encendida (radio conectada ahora mismo). */
    private var connected: Set<String> = emptySet()

    fun submit(newItems: List<RadioWithLast>, connected: Set<String>) {
        items = newItems
        this.connected = connected
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemRadioBinding.inflate(
            LayoutInflater.from(parent.context), parent, false,
        )
        return ViewHolder(binding)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(items[position])
    }

    inner class ViewHolder(private val binding: ItemRadioBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(item: RadioWithLast) {
            val context = binding.root.context
            binding.dotConnected.visibility =
                if (item.radio.address in connected) View.VISIBLE else View.GONE
            binding.tvName.text = item.radio.name
            binding.tvAddress.text = item.radio.address
            binding.tvLast.text = item.lastDisconnection?.let { ts ->
                context.getString(
                    R.string.last_disconnection,
                    DateUtils.getRelativeTimeSpanString(
                        ts, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS,
                    ),
                )
            } ?: context.getString(R.string.no_disconnection_yet)
            bindPhoto(item)
            binding.root.setOnClickListener { onClick(item) }
            binding.root.setOnLongClickListener {
                onLongClick(item)
                true
            }
            binding.ivPhoto.setOnClickListener { onPhotoClick(item) }
        }

        /**
         * v0.3.6: miniatura de la foto del coche a la derecha (o coche de color
         * si no tiene). La miniatura son ~160 px: se decodifica en el bind sin
         * librería (una sola imagen por fila). El placeholder es la misma
         * silueta del icono de notificación, plana y TEÑIDA con el color fijo de
         * la radio (CarColors): cada coche de la lista se distingue de golpe.
         */
        private fun bindPhoto(item: RadioWithLast) {
            val context = binding.root.context
            val thumb = ParkingPhotos.loadThumb(context, item.radio.id)
            if (thumb != null) {
                binding.ivPhoto.setImageBitmap(thumb)
                binding.ivPhoto.clearColorFilter()
                binding.ivPhoto.contentDescription =
                    context.getString(R.string.photo_open_named, item.radio.name)
            } else {
                // SRC_IN sobre la silueta negra: sale del color asignado. El marco
                // (photo_frame) se queda neutro: el fondo translúcido ya recorta la
                // miniatura y teñirlo ensuciaría el tinte del coche.
                binding.ivPhoto.setImageResource(R.drawable.ic_car_flat)
                binding.ivPhoto.setColorFilter(
                    CarColors.colorFor(context, item.radio.id),
                    PorterDuff.Mode.SRC_IN,
                )
                binding.ivPhoto.contentDescription =
                    context.getString(R.string.photo_add_named, item.radio.name)
            }
        }
    }
}
