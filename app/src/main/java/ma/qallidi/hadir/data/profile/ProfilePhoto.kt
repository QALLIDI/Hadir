package ma.qallidi.hadir.data.profile

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Profile photo kept in app-private storage only (DAT §5); never uploaded or backed up unencrypted. */
@Singleton
class ProfilePhoto @Inject constructor(@ApplicationContext private val context: Context) {

    private val file get() = File(context.filesDir, "profile.jpg")
    private val _photo = MutableStateFlow<Bitmap?>(null)
    val photo: StateFlow<Bitmap?> = _photo.asStateFlow()
    private var loaded = false

    suspend fun load() {
        if (loaded) return
        loaded = true
        _photo.value = withContext(Dispatchers.IO) { if (file.exists()) BitmapFactory.decodeFile(file.path) else null }
    }

    /** Copies the picked image as a 512 px square JPEG. */
    suspend fun set(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= SIZE) sample *= 2
            val src = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: return@withContext false
            val side = minOf(src.width, src.height)
            val square = Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
            val out = Bitmap.createScaledBitmap(square, SIZE, SIZE, true)
            file.outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            _photo.value = out
            true
        } catch (e: Exception) {
            false
        }
    }

    suspend fun clear() = withContext(Dispatchers.IO) {
        file.delete()
        _photo.value = null
    }

    private companion object {
        const val SIZE = 512
    }
}
