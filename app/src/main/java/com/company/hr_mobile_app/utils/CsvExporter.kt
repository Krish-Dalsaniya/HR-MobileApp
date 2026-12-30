package com.company.hr_mobile_app.utils

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

object CsvExporter {
    fun exportCsvFile(
        context: Context,
        filename: String,
        csvContent: String,
    ): String {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(filename, csvContent))

        val dir = context.externalCacheDir ?: context.cacheDir
        val file = File(dir, filename)
        val bomContent = "\uFEFF$csvContent"
        file.writeText(bomContent, Charsets.UTF_8)

        try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Export $filename")
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        } catch (_: Exception) {
        }

        return "Exported to ${file.absolutePath} (also copied to clipboard)"
    }
}
