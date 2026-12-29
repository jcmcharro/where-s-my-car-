package com.juanca.wheremycar

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream

/**
 * Fotos opcionales de cada radio (v0.3.6), en archivos privados bajo
 * `filesDir/photos`: la original reescalada y enderezada (`<id>.jpg`, ≤1600 px,
 * JPEG 85) y su miniatura (`<id>_thumb.jpg`, ≤160 px). No hace falta BD: la foto
 * vive y muere con la radio (id = clave ajena y estable), y [delete] la quita
 * junto con ella.
 *
 * La miniatura se decodifica en el bind del adapter sin librería de imágenes: un
 * JPEG de 160 px cuesta unos pocos ms y aquí solo hay UNA imagen por fila; meter
 * Glide/Coil para eso sería lastre. La cámara escribe en
 * `cacheDir/captures/capture.jpg` (FileProvider vía `xml/file_paths`) y desde ahí
 * se normaliza: la carpeta `photos` solo contiene JPEG nuestros.
 *
 * IMPORTAR = copiar la fuente a un .in en cache, luego decodificar DESDE ESE
 * fichero: [ExifInterface] necesita un stream seekable (un InputStream de
 * galería no lo es) y aquí se decodifica dos veces (bounds + real). La
 * orientación EXIF se APLICA con Matrix y luego se reescribe el JPEG: así la
 * foto de cámara (que se guarda acostada) se ve derecha en todas partes y no
 * depende de que el visor respete el TAG.
 */
object ParkingPhotos {

    private const val MAX_FULL = 1600
    private const val MAX_THUMB = 160

    fun photoFile(context: Context, radioId: Long): File =
        File(photosDir(context), "$radioId.jpg")

    fun thumbFile(context: Context, radioId: Long): File =
        File(photosDir(context), "${radioId}_thumb.jpg")

    /** Fichero único donde la cámara escribe la foto (se sobreescribe cada vez). */
    fun captureFile(context: Context): File {
        val dir = File(context.cacheDir, "captures").apply { mkdirs() }
        return File(dir, "capture.jpg").apply { delete() }
    }

    fun delete(context: Context, radioId: Long) {
        photoFile(context, radioId).delete()
        thumbFile(context, radioId).delete()
    }

    /** Importa la foto recién hecha por la cámara. Devuelve false si no hay imagen válida. */
    fun importFromFile(context: Context, radioId: Long, source: File): Boolean {
        if (!source.exists()) return false
        return import(context, radioId, copyToStaging(context, source.inputStream()) != null)
    }

    /** Importa una imagen de la galería (URI concedido por el selector). */
    fun importFromUri(context: Context, radioId: Long, uri: Uri): Boolean {
        val stream = runCatching { context.contentResolver.openInputStream(uri) }.getOrNull()
            ?: return false
        return import(context, radioId, copyToStaging(context, stream) != null)
    }

    /** Miniatura ya recortada para la tarjeta (null si la radio no tiene foto). */
    fun loadThumb(context: Context, radioId: Long): Bitmap? =
        loadScaled(context, thumbFile(context, radioId), MAX_THUMB)

    /** Carga la original reescalada (≤maxDim px) y enderezada, para la pantalla grande. */
    fun loadScaled(context: Context, file: File, maxDim: Int): Bitmap? {
        if (!file.exists()) return null
        val bitmap = decodeScaled({ FileInputStream(file) }, maxDim) ?: return null
        return applyExifRotation(bitmap, ExifInterface(file.path))
    }

    /**
     * Normaliza la fuente ya copiada en `staging.in`: decodifica reescalada,
     * aplica la rotación EXIF, escribe el JPEG final en un `.tmp` y lo RENOMBRA
     * al destino — una importación a medias (permiso revocado, imagen corrupta,
     * disco lleno) no destruye la foto anterior. Llamable solo en IO.
     */
    private fun import(context: Context, radioId: Long, staged: Boolean): Boolean {
        val staging = stagingFile(context)
        if (!staged) {
            staging.delete()
            return false
        }
        return try {
            val bitmap = decodeScaled({ FileInputStream(staging) }, MAX_FULL)
            if (bitmap == null) {
                false
            } else {
                val upright = applyExifRotation(bitmap, ExifInterface(staging.path))
                val tmp = File(photosDir(context), "$radioId.jpg.tmp")
                val ok = writeJpeg(upright, tmp, 85) &&
                    tmp.renameTo(photoFile(context, radioId))
                if (!ok) tmp.delete()
                if (ok) writeThumb(upright, thumbFile(context, radioId))
                if (upright !== bitmap) bitmap.recycle()
                upright.recycle()
                ok
            }
        } catch (e: IOException) {
            false
        } finally {
            staging.delete()
        }
    }

    private fun writeThumb(source: Bitmap, target: File): Boolean {
        val s = MAX_THUMB.toFloat() / maxOf(source.width, source.height)
        val small = if (s < 1f) {
            Bitmap.createScaledBitmap(
                source,
                (source.width * s).toInt().coerceAtLeast(1),
                (source.height * s).toInt().coerceAtLeast(1),
                true,
            )
        } else source
        val ok = writeJpeg(small, target, 80)
        if (small !== source) small.recycle()
        return ok
    }

    private fun copyToStaging(context: Context, stream: InputStream): File? = try {
        val staging = stagingFile(context)
        stream.use { input -> FileOutputStream(staging).use { input.copyTo(it) } }
        staging
    } catch (e: IOException) {
        null
    }

    /** Decodifica con reescalado: la foto original completa nunca entra entera en RAM. */
    private fun decodeScaled(openStream: () -> InputStream?, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        openStream()?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val w = bounds.outWidth
        val h = bounds.outHeight
        if (w <= 0 || h <= 0) return null
        var sample = 1
        while (maxOf(w, h) / sample > maxDim * 2) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return openStream()?.use { BitmapFactory.decodeStream(it, null, opts) }
    }

    /**
     * Endereza según TAG_ORIENTATION (los 8 valores EXIF). Si el TAG dice 1 o no
     * está, devuelve el mismo bitmap sin copiar.
     */
    private fun applyExifRotation(bitmap: Bitmap, exif: ExifInterface): Bitmap {
        val orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.preScale(-1f, 1f)
                matrix.postRotate(270f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.preScale(-1f, 1f)
                matrix.postRotate(90f)
            }
            else -> return bitmap
        }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }

    private fun writeJpeg(bitmap: Bitmap, target: File, quality: Int): Boolean = try {
        FileOutputStream(target).use { out -> bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out) }
    } catch (e: IOException) {
        false
    }

    private fun photosDir(context: Context): File =
        File(context.filesDir, "photos").apply { mkdirs() }

    /** Getter PURO: el borrado lo hacen `copyToStaging` (trunca) y el `finally` de `import`. */
    private fun stagingFile(context: Context): File =
        File(context.cacheDir, "staging.in")
}
