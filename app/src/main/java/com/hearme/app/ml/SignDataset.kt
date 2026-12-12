package com.hearme.app.ml

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/**
 * Training data collected in the app (Sign tab > "Collect training data").
 * Each row: label, then the 378 [SignFeatures.sequence] numbers. Nothing else (no images, no
 * video) is stored. Share the CSV to a computer and run tools/sign_training/train_sign_model.py.
 */
class SignDataset(private val context: Context) {
    private val file: File get() = File(File(context.filesDir, "datasets").apply { mkdirs() }, FILE_NAME)

    @Synchronized
    fun add(label: String, features: FloatArray) {
        require(features.size == SignFeatures.SEQUENCE_SIZE)
        val clean = label.trim().lowercase().replace(Regex("[^a-z0-9_ ]"), "").replace(' ', '_')
        require(clean.isNotEmpty())
        val f = file
        if (!f.exists() || f.length() == 0L) {
            f.writeText("label," + (0 until SignFeatures.SEQUENCE_SIZE).joinToString(",") { "f$it" } + "\n")
        }
        f.appendText(clean + "," + features.joinToString(",") { "%.5f".format(java.util.Locale.US, it) } + "\n")
    }

    /** Examples per label. */
    @Synchronized
    fun counts(): Map<String, Int> {
        val f = file
        if (!f.exists()) return emptyMap()
        return f.readLines().drop(1).mapNotNull { it.substringBefore(',', "").takeIf { l -> l.isNotEmpty() } }
            .groupingBy { it }.eachCount().toSortedMap()
    }

    @Synchronized
    fun clear() { file.delete() }

    /** Share sheet for the CSV (email, Drive, WhatsApp...). Null if there is no data yet. */
    fun shareIntent(): Intent? {
        val f = file
        if (!f.exists() || f.length() == 0L) return null
        val uri: Uri = FileProvider.getUriForFile(context, context.packageName + ".files", f)
        return Intent(Intent.ACTION_SEND)
            .setType("text/csv")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    companion object {
        const val FILE_NAME = "sign_dataset.csv"
    }
}
