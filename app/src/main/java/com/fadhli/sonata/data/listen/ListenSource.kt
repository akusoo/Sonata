package com.fadhli.sonata.data.listen

/**
 * Why a play instance started. Stored in `listens.source` as its [name] so a backup file stays readable.
 *
 *  - [USER]: the user tapped that track (`PlaybackController.playQueue(..., countAsUserPick = true)`, `replayTrack`).
 *  - [SMART_SHUFFLE]: an item added by smart shuffle's top-up.
 *  - [QUEUE]: everything else (auto-advance, play all, shuffle, skip, notification/headset controls).
 */
enum class ListenSource {
    USER,
    SMART_SHUFFLE,
    QUEUE,
    ;

    companion object {
        /** An unknown or missing stored value reads back as [QUEUE], so a newer build's values never break this one. */
        fun fromStored(value: String?): ListenSource = entries.firstOrNull { it.name == value } ?: QUEUE
    }
}
