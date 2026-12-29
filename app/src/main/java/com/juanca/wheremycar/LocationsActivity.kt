package com.juanca.wheremycar

import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.juanca.wheremycar.data.DisconnectionEvent
import com.juanca.wheremycar.databinding.ActivityLocationsBinding
import com.juanca.wheremycar.ui.LocationsAdapter
import com.juanca.wheremycar.ui.padForSystemBars
import kotlinx.coroutines.launch

/**
 * Lista de ubicaciones guardadas de una radio (las desconexiones registradas
 * por [com.juanca.wheremycar.bluetooth.ParkingWatchService]), de la más
 * reciente a la más antigua. Al pulsar una ubicación se abre Google Maps con
 * un marcador para que el usuario decida si arranca la navegación.
 */
class LocationsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLocationsBinding
    private val viewModel: MainViewModel by lazy {
        ViewModelProvider(this)[MainViewModel::class.java]
    }
    private lateinit var adapter: LocationsAdapter

    private lateinit var address: String
    private lateinit var radioName: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLocationsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.padForSystemBars() // target 35+: borde a borde obligatorio

        address = intent.getStringExtra(EXTRA_ADDRESS).orEmpty()
        radioName = intent.getStringExtra(EXTRA_NAME).orEmpty()
        binding.tvTitle.text = radioName

        adapter = LocationsAdapter { event -> openInMaps(event) }
        binding.recycler.layoutManager = LinearLayoutManager(this)
        binding.recycler.adapter = adapter

        lifecycleScope.launch {
            viewModel.eventsFor(address).collect { events ->
                adapter.submit(events)
                binding.tvEmpty.visibility =
                    if (events.isEmpty()) View.VISIBLE else View.GONE
            }
        }
    }

    private fun openInMaps(event: DisconnectionEvent) {
        val lat = event.latitude
        val lng = event.longitude
        if (lat == null || lng == null) {
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.no_position_title)
                .setMessage(
                    if (event.recovered) R.string.recovered_explained else R.string.no_position_saved,
                )
                .setPositiveButton(android.R.string.ok, null)
                .show()
            return
        }
        LocationMaps.open(this, lat, lng)
    }

    companion object {
        const val EXTRA_ADDRESS = "extra_address"
        const val EXTRA_NAME = "extra_name"
    }
}
