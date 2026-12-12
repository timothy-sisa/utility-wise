package com.timothysisa.utilitywise

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import com.timothysisa.utilitywise.data.UtilityRepository
import com.timothysisa.utilitywise.model.Reading
import com.timothysisa.utilitywise.ui.addreading.AddReadingRoute
import com.timothysisa.utilitywise.ui.theme.UtilityWiseTheme
import com.timothysisa.utilitywise.ui.theme.enableLightEdgeToEdge

class AddReadingActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val readingId = readingIdFrom(intent)
        val readingToEdit = readingId?.let(UtilityRepository::getReadingById)
        if (readingId != null && readingToEdit == null) {
            Toast.makeText(this, R.string.add_reading_not_found, Toast.LENGTH_SHORT).show()
            cancel()
            return
        }
        enableLightEdgeToEdge()
        setContent {
            UtilityWiseTheme {
                AddReadingRoute(
                    readingToEdit = readingToEdit,
                    onSave = { reading -> saveReading(reading, readingToEdit) },
                    onDeleteClick = {
                        readingToEdit?.let {
                            UtilityRepository.deleteReading(it.id)
                            lifecycleScope.launch(Dispatchers.IO) { it.photoUri?.let { p -> File(p).delete() } }
                        }
                        cancel() // Nothing was saved, so no "Reading saved" message.
                    },
                    onBackClick = ::cancel
                )
            }
        }
    }

    private fun saveReading(reading: Reading, old: Reading?) = lifecycleScope.launch {
        // A saved photo is a plain path; anything else is a temporary camera or picker address.
        val saved = withContext(Dispatchers.IO) {
            val source = reading.photoUri
            val path = if (source == null || source == old?.photoUri) source else copyPhoto(source)
            // The old file is useless once the photo was removed or replaced.
            old?.photoUri?.takeIf { it != path }?.let { File(it).delete() }
            path
        }
        val toSave = reading.copy(photoUri = saved)
        if (old != null) UtilityRepository.updateReading(toSave) else UtilityRepository.addReading(toSave)
        setResult(RESULT_OK, Intent().putExtra(EXTRA_READING_ID, reading.id))
        finish()
    }

    // Copies the image into app storage. Returns null if it cannot be read.
    private fun copyPhoto(source: String): String? = runCatching {
        val file = File(File(filesDir, "photos").apply { mkdirs() }, "${UUID.randomUUID()}.jpg")
        contentResolver.openInputStream(Uri.parse(source))!!.use { input -> file.outputStream().use { input.copyTo(it) } }
        file.absolutePath
    }.getOrNull()

    private fun cancel() {
        setResult(RESULT_CANCELED)
        finish()
    }

    companion object {
        const val EXTRA_READING_ID = "com.timothysisa.utilitywise.extra.READING_ID"

        /**
         * Creates an intent that opens the reading form: empty when [readingId] is null,
         * otherwise filled in with that reading for editing.
         */
        fun newIntent(context: Context, readingId: Long? = null): Intent =
            Intent(context, AddReadingActivity::class.java).apply {
                readingId?.let { putExtra(EXTRA_READING_ID, it) }
            }

        /** Returns the reading id carried by [intent], or null if it has none. */
        fun readingIdFrom(intent: Intent?): Long? =
            // getLongExtra needs a default, so hasExtra tells a missing id apart from that default.
            intent?.takeIf { it.hasExtra(EXTRA_READING_ID) }?.getLongExtra(EXTRA_READING_ID, 0L)
    }
}
