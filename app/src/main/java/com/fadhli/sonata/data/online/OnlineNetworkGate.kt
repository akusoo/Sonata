package com.fadhli.sonata.data.online

/**
 * The one network gate. Allowed = [enabled] AND [networkAvailable] AND (NOT [wifiOnly] OR [networkUnmetered]).
 * Checked before every request, not once per queue run.
 */
fun onlineRequestsAllowed(
    enabled: Boolean,
    wifiOnly: Boolean,
    networkAvailable: Boolean,
    networkUnmetered: Boolean,
): Boolean = enabled && networkAvailable && (!wifiOnly || networkUnmetered)
