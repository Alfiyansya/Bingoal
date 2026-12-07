package id.alfiansyah.bingoal.ui

import android.content.ClipData
import androidx.compose.ui.platform.ClipEntry

actual fun plainText(text: String): ClipEntry = ClipEntry(ClipData.newPlainText(text, text))
