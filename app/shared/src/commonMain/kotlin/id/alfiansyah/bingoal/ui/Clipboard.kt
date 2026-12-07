package id.alfiansyah.bingoal.ui

import androidx.compose.ui.platform.ClipEntry

/** A clipboard entry holding [text]; each platform builds it its own way. */
expect fun plainText(text: String): ClipEntry
