package com.juanca.wheremycar

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.juanca.wheremycar.bluetooth.ConnectionStatus
import com.juanca.wheremycar.bluetooth.ParkingWatchService
import com.juanca.wheremycar.data.AppDatabase
import com.juanca.wheremycar.data.RadioWithLast
import com.juanca.wheremycar.databinding.ActivityMainBinding
import com.juanca.wheremycar.databinding.DialogBondedBinding
import com.juanca.wheremycar.databinding.DialogCheckBinding
import com.juanca.wheremycar.databinding.DialogListBinding
import com.juanca.wheremycar.databinding.DialogNameBinding
import com.juanca.wheremycar.location.CurrentLocationProvider
import com.juanca.wheremycar.ui.RadioAdapter
import com.juanca.wheremycar.ui.padForSystemBars
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val viewModel: MainViewModel by lazy {
        ViewModelProvider(this)[MainViewModel::class.java]
    }
    private lateinit var adapter: RadioAdapter

    // El resultado no se usa tal cual: al volver del sistema se re-evalúa el
    // one-shot de «siempre permitido» (obligatorio pedirlo en una segunda ronda)
    // y se reasegura el servicio vigilante (v0.4.3: ensureService no arranca sin
    // BLUETOOTH_CONNECT; al concederse, la vigilancia debe empezar enseguida).
    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            ParkingWatchService.ensureService(this)
            maybeShowBackgroundLocationDialog()
        }

    /** Diálogo informativo propio visible (batería / «siempre permitido»): no apilar dos. */
    private var infoDialog: androidx.appcompat.app.AlertDialog? = null

    /**
     * ACL en vivo mientras la pantalla está visible (tarea 1): enciende/apaga
     * la bola verde y reordena la lista al momento. El servicio vigilante tiene
     * su propio receiver para el registro en segundo plano; los broadcasts ACL
     * son protegidos y multireceptor, pueden coexistir.
     */
    private val aclReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val device =
                intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE) ?: return
            when (intent.action) {
                BluetoothDevice.ACTION_ACL_CONNECTED -> viewModel.onAclConnected(device.address)
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> viewModel.onAclDisconnected(device.address)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.padForSystemBars() // target 35+: borde a borde obligatorio

        adapter = RadioAdapter(
            onClick = ::openLocations,
            onLongClick = ::confirmRemove,
            onPhotoClick = ::openPhoto,
        )
        binding.recycler.layoutManager = LinearLayoutManager(this)
        binding.recycler.adapter = adapter

        binding.btnOptions.setOnClickListener { showOptionsDialog() }

        lifecycleScope.launch {
            // Orden dinámico (tarea 1): la radio conectada arriba; estable, el
            // resto conserva el orden de la base de datos.
            combine(viewModel.radios, viewModel.connected) { radios, connected ->
                radios.sortedWith(compareByDescending { it.radio.address in connected }) to connected
            }.collect { (ordered, connected) ->
                adapter.submit(ordered, connected)
                binding.tvEmpty.visibility = if (ordered.isEmpty()) View.VISIBLE else View.GONE
            }
        }

        // El aviso de divulgación de segundo plano (v0.4.2) debe verse ANTES de
        // pedir CUALQUIER permiso de ubicación, incluido el de primer plano.
        // checkPermissions() NO se llama aquí: lo lanza el propio aviso al
        // conceder (ver maybeShowLocationDisclosure).
        // Servicio vigilante (tarea 4): mantiene la app viva para registrar
        // desconexiones con la app cerrada.
        ParkingWatchService.ensureService(this)
        maybeShowBatteryDialog()
    }
    /**
     * Repintado al volver (v0.3.6): tras añadir/cambiar/borrar la foto en
     * PhotoViewActivity no hay cambio en la BD que dispare el Flow, así que la
     * miniatura se refresca aquí. notifyDataSetChanged solo vuelve a enlazar las
     * filas ya cargadas (los thumbnails de 160 px se decodifican en el bind).
     */
    override fun onResume() {
        super.onResume()
        if (this::adapter.isInitialized) adapter.notifyDataSetChanged()
    }

    override fun onStart() {
        super.onStart()
        ContextCompat.registerReceiver(
            this,
            aclReceiver,
            IntentFilter().apply {
                addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
                addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            },
            // Broadcast protegido enviado por el stack de Bluetooth (otro uid):
            // RECEIVER_EXPORTED es obligatorio o Android 11+ no lo entrega.
            ContextCompat.RECEIVER_EXPORTED,
        )
        // Foto del estado actual: los ACL ya ocurridos antes de abrir la app no
        // los vio nadie. También reanima la bola tras conceder permisos (el
        // sistema reanuda la activity → onStart vuelve a correr). La misma foto
        // alimenta la reconciliación de desconexiones perdidas por force-stop
        // (ver MainViewModel.recoverLostDisconnections).
        lifecycleScope.launch(Dispatchers.IO) {
            val snapshot = ConnectionStatus.connectedAddressesOrNull(this@MainActivity)
            viewModel.onConnectedSnapshot(snapshot.orEmpty())
            viewModel.recoverLostDisconnections(snapshot)
        }
    }

    override fun onStop() {
        runCatching { unregisterReceiver(aclReceiver) }
        super.onStop()
    }

    /**
     * «Opciones» (v0.3.5): lista con los cuatro accesos (Comprobar / Añadir radio /
     * Idioma / Ayuda). Mismo patrón que el resto de diálogos: setView con ListView
     * propio (setItems del builder no pinta en el Blackview). El de Idioma recrea
     * la activity al elegir → el diálogo se descarta solo.
     */
    private fun showOptionsDialog() {
        val items: List<Pair<String, () -> Unit>> = listOf(
            getString(R.string.check) to { showSettingsDialog() },
            getString(R.string.add_radio) to { showBondedDialog() },
            getString(R.string.language) to { LanguageDialog.show(this) },
            getString(R.string.help) to { startActivity(Intent(this, HelpActivity::class.java)) },
        )
        val optionsBinding = DialogListBinding.inflate(layoutInflater)
        optionsBinding.list.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_list_item_1,
            items.map { it.first },
        )
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.options)
            .setView(optionsBinding.root)
            .setNeutralButton(R.string.close, null)
            .create()
            .apply {
                optionsBinding.list.setOnItemClickListener { _, _, position, _ ->
                    dismiss()
                    items[position].second()
                }
                show()
            }
    }

    /**
     * «Comprobar»: lista con el estado (✅/❌) calculado AL ABRIR de cada ajuste
     * crítico para registrar desconexiones con la app cerrada; tocar un ítem
     * lleva a la pantalla exacta de Ajustes que lo arregla. Diálogo repetible:
     * al volver de Ajustes se reabre y refleja el cambio.
     */
    private fun showSettingsDialog() {
        lifecycleScope.launch {
            val hasRadios = withContext(Dispatchers.IO) {
                AppDatabase.get(this@MainActivity).markedRadioDao().count() > 0
            }
            buildCheckDialog(hasRadios)
        }
    }

    /** Construye y muestra el diálogo de comprobación (en el hilo principal). */
    private fun buildCheckDialog(hasRadios: Boolean) {
        val pm = getSystemService(POWER_SERVICE) as android.os.PowerManager
        val lm = getSystemService(LOCATION_SERVICE) as android.location.LocationManager
        val notificationsOk = androidx.core.app.NotificationManagerCompat
            .from(this).areNotificationsEnabled()
        val serviceRunning = ParkingWatchService.running
        // Sin radios el servicio parado es el estado normal (auto-stop): no es un fallo.

        // Cada ítem: texto con su estado + acción al tocarlo (null = informativo).
        data class Row(val text: String, val open: (() -> Unit)?)
        val rows = listOf(
            Row(
                getString(
                    R.string.check_battery,
                    if (pm.isIgnoringBatteryOptimizations(packageName)) "✅" else "❌",
                ),
                { openSettings(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS) },
            ),
            Row(
                getString(
                    R.string.check_location_switch,
                    if (lm.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER) ||
                        lm.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER)
                    ) "✅" else "❌",
                ),
                { openSettings(android.provider.Settings.ACTION_LOCATION_SOURCE_SETTINGS) },
            ),
            Row(
                getString(
                    R.string.check_location_perm,
                    if (CurrentLocationProvider(this).hasLocationPermission()) "✅" else "❌",
                ),
                {
                    openSettings(
                        android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        android.net.Uri.parse("package:$packageName"),
                    )
                },
            ),
            Row(
                getString(
                    R.string.check_background_perm,
                    if (CurrentLocationProvider(this).hasBackgroundPermission()) "✅" else "❌",
                ),
                {
                    // Con primer plano ya concedido, el sistema entiende la petición
                    // directa («Permitir todo el tiempo?»); sin él, la deniega y no
                    // queda más que la pantalla de permisos de la app.
                    if (CurrentLocationProvider(this).hasLocationPermission()) {
                        permissionLauncher.launch(
                            arrayOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                        )
                    } else {
                        openSettings(
                            android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            android.net.Uri.parse("package:$packageName"),
                        )
                    }
                },
            ),
            Row(
                getString(R.string.check_notifications, if (notificationsOk) "✅" else "❌"),
                {
                    openSettings(
                        android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS,
                        null,
                    )
                },
            ),
            // v0.4.3: sin «Dispositivos cercanos» (BLUETOOTH_CONNECT en API 31+)
            // el servicio vigilante NO puede arrancar en Android 14+ (FGS
            // CONNECTED_DEVICE lo exige); se pide directamente desde aquí.
            Row(
                getString(
                    R.string.check_bt_connect,
                    if (MainActivity.bluetoothListPermissionGranted(this)) "✅" else "❌",
                ),
                { requestBluetoothListPermission() },
            ),
            when {
                serviceRunning -> Row(getString(R.string.check_service_ok, "✅"), null)
                !hasRadios -> Row(getString(R.string.check_service_noradios), null)
                else -> Row(
                    getString(R.string.check_service_dead, "❌"),
                    { ParkingWatchService.ensureService(this) },
                )
            },
        )

        // setView con ListView propio: setItems del builder NO pinta en el Blackview
        // (el listPanel no llega a existir en la jerarquía — verificado con
        // uiautomator dump). Mismo patrón que el diálogo de dispositivos.
        val checkBinding = DialogCheckBinding.inflate(layoutInflater)
        checkBinding.tvCheckHint.text = getString(R.string.check_message, "✅", "❌")
        checkBinding.checkList.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_list_item_1,
            rows.map { it.text },
        )
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.check_title)
            .setView(checkBinding.root)
            .setNeutralButton(R.string.close, null)
            .create()
            .apply {
                checkBinding.checkList.setOnItemClickListener { _, _, position, _ ->
                    dismiss()
                    rows[position].open?.invoke()
                }
                show()
            }
    }

    /** Abre una pantalla de Ajustes; si esta ROM no la tiene, la de la app. */
    private fun openSettings(action: String, data: android.net.Uri? = null) {
        val intent = Intent(action, data).apply {
            if (action == android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS) {
                putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, packageName)
            }
        }
        runCatching { startActivity(intent) }.onFailure {
            runCatching {
                startActivity(
                    Intent(
                        android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        android.net.Uri.parse("package:$packageName"),
                    )
                )
            }
        }
    }

    /**
     * Una sola vez: explica que hay que eximir la app de la optimización de
     * batería (los fabricantes, p. ej. Blackview, matan los procesos en segundo
     * plano y con ellos se pierden desconexiones) y lleva a los ajustes.
     */
    private fun maybeShowBatteryDialog() {
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        if (prefs.getBoolean(KEY_BATTERY_PROMPTED, false)) {
            maybeShowBackgroundLocationDialog()
            return
        }
        prefs.edit().putBoolean(KEY_BATTERY_PROMPTED, true).apply()

        val after = { maybeShowBackgroundLocationDialog() }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.battery_dialog_title)
            .setMessage(R.string.battery_dialog_message)
            .setPositiveButton(R.string.battery_dialog_open) { _, _ ->
                try {
                    startActivity(Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                } catch (e: Exception) {
                    // Sin pantalla de optimización en este terminal: el usuario
                    // puede ignorarlo, la ayuda explica la ruta manual.
                }
                after()
            }
            .setNegativeButton(R.string.cancel) { _, _ -> after() }
            .show()
    }

    /**
     * Aviso de divulgación destacado (v0.4.2, Help 9799150): se muestra ANTES de
     * pedir CUALQUIER permiso de ubicación, incluido el de primer plano. Si el
     * usuario no lo acepta («Ahora no»), NO se pide ningún permiso de ubicación
     * en esa sesión; el aviso reaparece la próxima vez que se abra la app.
     *
     * Una sola vez por instalación (KEY_BG_PROMPTED): si ya se concedió o se
     * rechazó conscientemente, no se vuelve a interromper.
     */
    private fun maybeShowBackgroundLocationDialog() {
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        if (prefs.getBoolean(KEY_BG_PROMPTED, false)) return
        // No apilar: si aún hay un informativo abierto, se reintentará al cerrarse.
        if (infoDialog?.isShowing == true) return
        val provider = CurrentLocationProvider(this)
        if (provider.hasBackgroundPermission()) return

        // El aviso precede SIEMPRE al permiso (Help 9799150). Al conceder:
        //  - si falta la ubicación de primer plano → se lanza ESA primera ronda
        //    (REQUIRED_PERMISSIONS); al volver (permissionLauncher) este método
        //    se relanza y, con el primer plano ya concedido, se pide el de
        //    segundo plano (el sistema lo ignora en la primera ronda).
        //  - si ya se tiene el primer plano → se marca KEY_BG_PROMPTED y se pide
        //    ACCESS_BACKGROUND_LOCATION directamente.
        // «Ahora no» no pide nada y no marca nada: el aviso volverá la próxima
        // vez que se abra la app.
        infoDialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.bg_location_title)
            .setMessage(R.string.bg_location_message)
            .setPositiveButton(R.string.bg_location_allow) { _, _ ->
                if (provider.hasLocationPermission()) {
                    prefs.edit().putBoolean(KEY_BG_PROMPTED, true).apply()
                    permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION))
                } else {
                    val missing = REQUIRED_PERMISSIONS.filter {
                        ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
                    }
                    permissionLauncher.launch(missing.toTypedArray())
                }
            }
            .setNegativeButton(R.string.not_now, null)
            .setOnDismissListener { if (infoDialog === it) infoDialog = null }
            .show()
    }

    /** Pide el permiso de lista de dispositivos (BLUETOOTH_CONNECT en API 31+, BLUETOOTH en ≤30). */
    private fun requestBluetoothListPermission() {
        permissionLauncher.launch(arrayOf(bluetoothPermission()))
    }

    /**
     * Diálogo con los dispositivos de tu Bluetooth (la lista que ves en
     * Ajustes → Bluetooth). Al tocar uno se pide el nombre de la radio
     * (por defecto, el nombre del dispositivo) y se añade a la lista.
     */
    @SuppressLint("MissingPermission") // El permiso se comprueba antes con bluetoothListPermissionGranted.
    private fun showBondedDialog() {
        // En API 31+ se necesita BLUETOOTH_CONNECT; en ≤30 basta BLUETOOTH.
        if (!bluetoothListPermissionGranted(this)) {
            requestBluetoothListPermission()
            return
        }

        val dialogBinding = DialogBondedBinding.inflate(layoutInflater)
        val bondedAdapter = ArrayAdapter<String>(this, android.R.layout.simple_list_item_1)
        val devices = mutableListOf<Pair<String, String>>()

        val adapter = (getSystemService(BLUETOOTH_SERVICE) as? android.bluetooth.BluetoothManager)?.adapter
        val bonded = adapter?.bondedDevices?.toList().orEmpty()
        for (device in bonded) {
            val name = device.name?.takeIf { it.isNotBlank() } ?: device.address
            devices.add(name to device.address)
        }

        bondedAdapter.addAll(devices.map { it.first })
        dialogBinding.bondedList.adapter = bondedAdapter
        dialogBinding.tvBondedStatus.text = getString(
            if (devices.isEmpty()) R.string.bonded_empty else R.string.bonded_status,
        )

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.add_radio)
            .setView(dialogBinding.root)
            .setNeutralButton(R.string.cancel, null)
            .create()

        dialogBinding.bondedList.setOnItemClickListener { _, _, position, _ ->
            val (name, address) = devices[position]
            dialog.dismiss()
            showNameDialog(name, address)
        }

        dialog.show()
    }

    /** Pide el nombre de la radio; por defecto el nombre del dispositivo. */
    private fun showNameDialog(defaultName: String, address: String) {
        val nameBinding = DialogNameBinding.inflate(layoutInflater)
        nameBinding.etName.setText(defaultName)
        nameBinding.etName.setSelection(defaultName.length)

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.name_radio_title)
            .setMessage(getString(R.string.name_radio_message, defaultName))
            .setView(nameBinding.root)
            .setPositiveButton(R.string.add) { _, _ ->
                val name = nameBinding.etName.text.toString().trim()
                if (name.isNotEmpty()) {
                    viewModel.addRadio(name, address)
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    /** Long-press: diálogo de confirmación para eliminar la radio y sus ubicaciones. */
    private fun confirmRemove(item: RadioWithLast) {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.remove_radio_title)
            .setMessage(getString(R.string.remove_radio_message, item.radio.name))
            .setPositiveButton(R.string.remove) { _, _ -> viewModel.removeRadio(item.radio) }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    /** Tap simple: lista de ubicaciones guardadas de la radio. */
    private fun openLocations(item: RadioWithLast) {
        startActivity(
            Intent(this, LocationsActivity::class.java)
                .putExtra(LocationsActivity.EXTRA_ADDRESS, item.radio.address)
                .putExtra(LocationsActivity.EXTRA_NAME, item.radio.name),
        )
    }

    /**
     * Toque en la miniatura de la tarjeta (v0.3.6): foto en grande (o pantalla
     * para ponerla). Al Volver la lista se repinta sola: la miniatura se recarga
     * en el bind y el flujo Flow de la BD sigue vivo.
     */
    private fun openPhoto(item: RadioWithLast) {
        startActivity(PhotoViewActivity.intent(this, item.radio.id, item.radio.name))
    }

    companion object {
        /** Prefs compartidas con [ConnectionMarks] (marcas de radio conectada). */
        const val PREFS = "wheremycar_prefs"
        private const val KEY_BATTERY_PROMPTED = "battery_prompted"
        private const val KEY_BG_PROMPTED = "bg_location_prompted"

        private val REQUIRED_PERMISSIONS = buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            // Los fabricantes (Blackview) pueden degradar COARSE a «solo en
            // primer plano»; se pide explícitamente para que conste en el
            // runtime y el diálogo «Comprobar» la tenga en cuenta.
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_CONNECT)
            }
            // Aviso de «ubicación guardada» (tarea 5): solo a partir de 13.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        private fun bluetoothPermission() =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Manifest.permission.BLUETOOTH_CONNECT
            } else {
                @Suppress("DEPRECATION")
                Manifest.permission.BLUETOOTH
            }

        fun bluetoothListPermissionGranted(context: android.content.Context): Boolean =
            ContextCompat.checkSelfPermission(context, bluetoothPermission()) ==
                PackageManager.PERMISSION_GRANTED
    }
}
