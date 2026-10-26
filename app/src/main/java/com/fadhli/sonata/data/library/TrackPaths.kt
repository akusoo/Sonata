package com.fadhli.sonata.data.library

/**
 * The absolute path an exported `.m3u` line carries for one track (i55-a). STUB: contract only.
 *
 * A non-blank [dataPath] (MediaStore `DATA`) wins unchanged. Otherwise the path is built from the emulated
 * storage volume, the track's [folder] (relative, trailing slash, "" for the root) and its [fileName].
 */
internal fun absoluteExportPath(dataPath: String, folder: String, fileName: String): String =
    TODO("i55-a: absoluteExportPath not implemented yet")
