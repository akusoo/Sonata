package com.fadhli.sonata.data.library

/** The primary shared-storage volume, where a track lies when MediaStore gives no absolute path. */
private const val EMULATED_STORAGE_ROOT = "/storage/emulated/0/"

/**
 * The absolute path an exported `.m3u` line carries for one track (i55-a).
 *
 * A non-blank [dataPath] (MediaStore `DATA`) wins unchanged. Otherwise the path is built from the emulated
 * storage volume, the track's [folder] (relative, trailing slash, "" for the root) and its [fileName].
 */
internal fun absoluteExportPath(dataPath: String, folder: String, fileName: String): String =
    if (dataPath.isNotBlank()) dataPath else EMULATED_STORAGE_ROOT + folder + fileName
