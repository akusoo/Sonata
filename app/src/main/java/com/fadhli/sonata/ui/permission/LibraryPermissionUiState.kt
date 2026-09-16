package com.fadhli.sonata.ui.permission

/**
 * State of the runtime permission gate in front of the library. [MainActivity]
 * shows the real library (Phase 1's next roadmap item) only once this is
 * [Granted]; otherwise it shows [LibraryPermissionScreen] for one of the
 * [NotGranted] variants.
 */
sealed interface LibraryPermissionUiState {

    /** Permission granted — safe to show the library. */
    data object Granted : LibraryPermissionUiState

    /**
     * Not granted, in one of three distinguishable reasons. Grouped under
     * one sealed type so [LibraryPermissionScreen] can require a
     * [NotGranted] argument and the compiler rules out accidentally handing
     * it [Granted].
     */
    sealed interface NotGranted : LibraryPermissionUiState {

        /**
         * Never asked yet, or asked once and the OS doesn't require an
         * explanation before re-prompting — same copy either way, since
         * neither is a hard block. Tapping "Allow access" here should go
         * straight to the system dialog.
         */
        data object NotRequested : NotGranted

        /**
         * Denied at least once; `shouldShowRequestPermissionRationale` is
         * true, meaning the OS wants an explanation shown before
         * re-prompting.
         */
        data object RationaleNeeded : NotGranted

        /**
         * Denied enough times (or "don't ask again" was checked) that the
         * OS won't show the system dialog again — only Settings can grant
         * it now.
         */
        data object PermanentlyDenied : NotGranted
    }

    companion object {
        /**
         * Maps the two OS-reported signals plus our own persisted
         * [hasRequestedBefore] flag (see [PermissionRequestTracker] — the OS
         * alone can't distinguish "never asked" from "permanently denied",
         * both report `shouldShowRationale = false`) to a UI state.
         */
        fun resolve(
            granted: Boolean,
            shouldShowRationale: Boolean,
            hasRequestedBefore: Boolean,
        ): LibraryPermissionUiState = when {
            granted -> Granted
            shouldShowRationale -> NotGranted.RationaleNeeded
            hasRequestedBefore -> NotGranted.PermanentlyDenied
            else -> NotGranted.NotRequested
        }
    }
}
