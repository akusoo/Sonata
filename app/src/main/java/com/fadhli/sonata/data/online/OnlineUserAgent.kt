package com.fadhli.sonata.data.online

/**
 * The User-Agent on every online request, `Sonata/<versionName> ( https://github.com/akusoo )`. MusicBrainz asks for a
 * contact in the User-Agent; this is the public profile URL, never an email address.
 */
fun onlineUserAgent(versionName: String): String = "Sonata/$versionName ( https://github.com/akusoo )"
