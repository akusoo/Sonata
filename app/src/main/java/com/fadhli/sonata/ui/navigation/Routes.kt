package com.fadhli.sonata.ui.navigation

import com.fadhli.sonata.ui.collection.AutoCollection

/** Navigation destinations reachable once the library permission is granted. */
internal const val ROUTE_LIBRARY = "library"
internal const val ROUTE_NOW_PLAYING = "nowPlaying"
internal const val ROUTE_PLAYLISTS = "playlists"
internal const val ROUTE_PLAYLIST_DETAIL_PATTERN = "playlistDetail/{playlistId}"
internal const val ROUTE_PLAYLIST_DETAIL_PREFIX = "playlistDetail/"
internal const val ROUTE_SEARCH = "search"
internal const val ROUTE_QUEUE = "queue"
internal const val ROUTE_SETTINGS = "settings"
internal const val ROUTE_LICENSES = "licenses"
internal const val ROUTE_LICENSE_TEXT_PATTERN = "licenseText/{licenseKey}"
internal const val ROUTE_LICENSE_TEXT_PREFIX = "licenseText/"
internal const val ROUTE_EXCLUDED_FOLDERS = "excludedFolders"
internal const val ROUTE_STATS = "stats"

internal const val ROUTE_ALBUM_DETAIL_PATTERN = "albumDetail/{albumId}"
internal const val ROUTE_ALBUM_DETAIL_PREFIX = "albumDetail/"
internal const val ROUTE_ARTIST_DETAIL_PATTERN = "artistDetail/{artistId}"
internal const val ROUTE_ARTIST_DETAIL_PREFIX = "artistDetail/"
internal const val ROUTE_GENRE_DETAIL_PATTERN = "genreDetail/{genreId}"
internal const val ROUTE_GENRE_DETAIL_PREFIX = "genreDetail/"
internal const val ROUTE_FOLDER_DETAIL_PATTERN = "folderDetail/{folderId}"
internal const val ROUTE_FOLDER_DETAIL_PREFIX = "folderDetail/"
internal const val ROUTE_AUTO_COLLECTION_PATTERN = "autoCollection/{kind}"
internal const val ROUTE_AUTO_COLLECTION_PREFIX = "autoCollection/"

internal fun playlistDetailRoute(playlistId: Long) = "$ROUTE_PLAYLIST_DETAIL_PREFIX$playlistId"

/** STUB (i53-a contract, tests-first): not implemented yet. Builds `autoCollection/{routeKey}`. */
internal fun autoCollectionRoute(kind: AutoCollection): String =
    TODO("i53-a: autoCollectionRoute is not implemented yet")

internal fun licenseTextRoute(licenseKey: String): String = "$ROUTE_LICENSE_TEXT_PREFIX$licenseKey"

internal fun albumDetailRoute(albumId: Long): String = "$ROUTE_ALBUM_DETAIL_PREFIX$albumId"

internal fun artistDetailRoute(artistId: Long): String = "$ROUTE_ARTIST_DETAIL_PREFIX$artistId"

internal fun genreDetailRoute(genreId: Long): String = "$ROUTE_GENRE_DETAIL_PREFIX$genreId"

internal fun folderDetailRoute(folderId: Long): String = "$ROUTE_FOLDER_DETAIL_PREFIX$folderId"
