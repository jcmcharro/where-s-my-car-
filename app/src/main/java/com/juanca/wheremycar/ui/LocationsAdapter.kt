package com.juanca.wheremycar.ui

import android.text.format.DateUtils
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.juanca.wheremycar.R
import com.juanca.wheremycar.data.DisconnectionEvent
import com.juanca.wheremycar.databinding.ItemLocationBinding
import java.text.DateFormat
import java.util.Date

/**
 * Lista de ubicaciones guardadas de una radio, de la más reciente a la más
 * antigua. Al pulsar una entrada se abre Google Maps en esa posición.
 */
class LocationsAdapter(
    private val onClick: (DisconnectionEvent) -> Unit,
) : RecyclerView.Adapter<LocationsAdapter.ViewHolder>() {

    private var items: List<DisconnectionEvent> = emptyList()

    fun submit(newItems: List<DisconnectionEvent>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemLocationBinding.inflate(
            LayoutInflater.from(parent.context), parent, false,
        )
        return ViewHolder(binding)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(items[position])
    }

    inner class ViewHolder(private val binding: ItemLocationBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(item: DisconnectionEvent) {
            val context = binding.root.context
            binding.tvWhen.text = context.getString(
                R.string.location_when,
                DateUtils.getRelativeTimeSpanString(
                    item.timestamp, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS,
                ),
                DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                    .format(Date(item.timestamp)),
            )
            val lat = item.latitude
            val lng = item.longitude
            binding.tvCoords.text = when {
                lat != null && lng != null -> String.format("%.5f, %.5f", lat, lng)
                item.recovered -> context.getString(R.string.location_recovered)
                else -> context.getString(R.string.no_position_saved)
            }
            binding.root.setOnClickListener { onClick(item) }
        }
    }
}
