package com.juanca.wheremycar

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.juanca.wheremycar.databinding.ActivityPhotoViewBinding
import com.juanca.wheremycar.databinding.DialogListBinding
import com.juanca.wheremycar.ui.padForSystemBars
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Foto de una radio en grande (v0.3.6). La abre la miniatura de la tarjeta.
 * Desde aquí se puede CAMBIAR (cámara o galería) o BORRAR, que es lo que pidió
 * el usuario: el diálogo de acciones sale al tocar la propia foto, para no
 * robar sitio a la imagen.
 *
 * Cámara: `ACTION_IMAGE_CAPTURE` con `EXTRA_OUTPUT` apuntando a una URI del
 * FileProvider (sin URI el truco del thumbnail interno solo devuelve un JPEG de
 * ~160 px y, además, muchas cámaras se niegan o escriben donde quieren). Se
 * escribe en `cacheDir/captures/capture.jpg` y, al volver, se NORMALIZA a
 * `filesDir/photos/<id>.jpg` (≤1600 px) + miniatura — así la carpeta de fotos
 * solo contiene JPEG nuestros y la original de la cámara no se queda comiendo
 * espacio en cache.
 */
class PhotoViewActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPhotoViewBinding

    private var radioId: Long = -1
    private lateinit var radioName: String
    private var photoExists = false

    private var pendingCapture: File? = null

    private val takePicture =
        registerForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
            val capture = pendingCapture ?: return@registerForActivityResult
            pendingCapture = null
            if (!saved || !capture.exists()) {
                capture.delete()
                return@registerForActivityResult
            }
            importAndRefresh { ParkingPhotos.importFromFile(this, radioId, capture) }
        }

    private val pickImage =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri == null) return@registerForActivityResult
            importAndRefresh { ParkingPhotos.importFromUri(this, radioId, uri) }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPhotoViewBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.padForSystemBars() // target 35+: borde a borde obligatorio

        radioId = intent.getLongExtra(EXTRA_RADIO_ID, -1)
        radioName = intent.getStringExtra(EXTRA_NAME).orEmpty()
        binding.tvTitle.text = radioName

        if (radioId <= 0) {
            finish()
            return
        }

        // Sin foto la imagen se oculta (si no, quedaría un cuadrado de color con
        // un cochecito minúsculo en medio, malgastando la pantalla).
        binding.ivPhoto.setOnClickListener { showPhotoActions() }
        binding.btnAdd.setOnClickListener { showPhotoActions() }

        refresh()
    }

    private fun refresh() {
        val full = ParkingPhotos.photoFile(this, radioId)
        photoExists = full.exists()
        if (!photoExists) {
            binding.ivPhoto.visibility = View.GONE
            binding.tvPlaceholder.visibility = View.VISIBLE
            binding.btnAdd.setText(R.string.photo_take)
            return
        }
        binding.tvPlaceholder.visibility = View.GONE
        binding.btnAdd.setText(R.string.photo_change)
        binding.ivPhoto.visibility = View.VISIBLE
        binding.ivPhoto.contentDescription = getString(R.string.photo_open_named, radioName)
        // Decodificar una foto de varios MP en el hilo de UI reabriría ANR: la
        // pantalla se pinta vacía un instante y la imagen entra cuando está lista.
        val maxDim = resources.displayMetrics.widthPixels * 2
        lifecycleScope.launch {
            val bitmap = withContext(Dispatchers.IO) { ParkingPhotos.loadScaled(this@PhotoViewActivity, full, maxDim) }
            when {
                bitmap != null -> binding.ivPhoto.setImageBitmap(bitmap)
                photoExists -> {
                    // JPEG ilegible (copia interrumpida, etc.): borrar lo huérfano
                    // para que la tarjeta vuelva a su coche de color.
                    ParkingPhotos.delete(this@PhotoViewActivity, radioId)
                    photoExists = false
                    binding.ivPhoto.visibility = View.GONE
                    binding.tvPlaceholder.visibility = View.VISIBLE
                    binding.btnAdd.setText(R.string.photo_take)
                }
            }
        }
    }

    /** Cambiar o borrar: el diálogo de acciones (tocar la foto, o el botón). */
    private fun showPhotoActions() {
        val actions: MutableList<Pair<String, () -> Unit>> = if (photoExists) {
            mutableListOf(
                getString(R.string.photo_change_camera) to { startCamera() },
                getString(R.string.photo_change_gallery) to { pickImage.launch("image/*") },
                getString(R.string.photo_delete) to { confirmDelete() },
            )
        } else {
            // SIN foto: el botón «Hacer una foto» TAMBIÉN ofrece la galería — si
            // no, la primera foto solo podría hacerse con la cámara, y el pedido
            // del usuario era «cámara o galería» desde el principio.
            mutableListOf(
                getString(R.string.photo_change_camera) to { startCamera() },
                getString(R.string.photo_change_gallery) to { pickImage.launch("image/*") },
            )
        }
        // setItems del builder NO pinta en el Blackview (heredado de v0.3.5):
        // ListView propio con setView, como el resto de diálogos de la app.
        val actionsBinding = DialogListBinding.inflate(layoutInflater)
        actionsBinding.list.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_list_item_1,
            actions.map { it.first },
        )
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.photo_actions)
            .setView(actionsBinding.root)
            .setNegativeButton(R.string.cancel, null)
            .create()
            .apply {
                actionsBinding.list.setOnItemClickListener { _, _, position, _ ->
                    dismiss()
                    actions[position].second()
                }
                show()
            }
    }

    private fun startCamera() {
        val capture = ParkingPhotos.captureFile(this)
        val uri = FileProvider.getUriForFile(this, "$packageName.photos", capture)
        pendingCapture = capture
        takePicture.launch(uri)
    }

    private fun confirmDelete() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.photo_delete_title)
            .setMessage(getString(R.string.photo_delete_message, radioName))
            .setPositiveButton(R.string.remove) { _, _ ->
                ParkingPhotos.delete(this, radioId)
                refresh()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    /** Importa en IO y re-pinta; un aviso si la imagen no era válida. */
    private fun importAndRefresh(import: suspend () -> Boolean) {
        lifecycleScope.launch {
            val ok = withContext(Dispatchers.IO) { import() }
            if (ok) refresh() else showInvalidImage()
        }
    }

    private fun showInvalidImage() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.photo_invalid_title)
            .setMessage(R.string.photo_invalid_message)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    companion object {
        const val EXTRA_RADIO_ID = "extra_radio_id"
        const val EXTRA_NAME = "extra_name"

        fun intent(context: Context, radioId: Long, name: String): Intent =
            Intent(context, PhotoViewActivity::class.java)
                .putExtra(EXTRA_RADIO_ID, radioId)
                .putExtra(EXTRA_NAME, name)
    }
}
