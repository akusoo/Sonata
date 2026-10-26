package com.fadhli.sonata.ui.playlist

/**
 * One-shot snackbar messages from [M3uViewModel] (i55-b). Plain data, no Android resources: the UI maps each
 * message to a string resource, using plurals for the counts.
 *
 * CONTRACT STUB: the shape is the contract; the implementer may add fields only if the tests still hold.
 */
sealed interface M3uMessage {

    /** "imported N songs into <name>". [songCount] is the number of tracks saved, [playlistName] the saved name. */
    data class Imported(val songCount: Int, val playlistName: String) : M3uMessage

    /** "exported N songs". */
    data class Exported(val songCount: Int) : M3uMessage

    /** "playlist is empty": export asked for a playlist with no songs on the phone. No file is requested. */
    data object PlaylistEmpty : M3uMessage

    /** "couldn't save the file": the export could not be built or written. */
    data object ExportFailed : M3uMessage

    /** "couldn't import the file": the picked file could not be read, or the save failed. */
    data object ImportFailed : M3uMessage
}
