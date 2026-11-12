package com.fadhli.sonata.data.online

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** [onlineUserAgent] (i116-a, decision 3): sent on every online request, never carries an email address. */
class OnlineUserAgentTest {

    @Test
    fun `user agent names the app, its version and the public profile, exactly`() {
        assertThat(onlineUserAgent("1.4.0")).isEqualTo("Sonata/1.4.0 ( https://github.com/akusoo )")
    }

    @Test
    fun `the version is taken as given, pre-release suffix included`() {
        assertThat(onlineUserAgent("2.0.0-beta")).isEqualTo("Sonata/2.0.0-beta ( https://github.com/akusoo )")
    }

    @Test
    fun `user agent carries no email address`() {
        assertThat(onlineUserAgent("1.4.0")).doesNotContain("@")
    }
}
