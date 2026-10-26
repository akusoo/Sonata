package com.fadhli.sonata.ui.playlist

import android.content.res.Resources
import com.fadhli.sonata.R

/**
 * The snackbar text for one [M3uMessage] (i55-b). The counts use plurals; [Resources] is the only Android
 * type here, and it is passed in by the caller (MainActivity), so nothing in `ui/` reaches for a context.
 */
internal fun M3uMessage.text(resources: Resources): String = when (this) {
    is M3uMessage.Imported -> resources.getQuantityString(R.plurals.m3u_imported, songCount, songCount, playlistName)
    is M3uMessage.Exported -> resources.getQuantityString(R.plurals.m3u_exported, songCount, songCount)
    M3uMessage.PlaylistEmpty -> resources.getString(R.string.m3u_playlist_empty)
    M3uMessage.ExportFailed -> resources.getString(R.string.m3u_export_failed)
    M3uMessage.ImportFailed -> resources.getString(R.string.m3u_import_failed)
}
