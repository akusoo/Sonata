package com.fadhli.sonata.data.listen

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * [ListenSource] is stored as its enum name so a backup stays readable. An unknown or missing
 * stored value reads back as QUEUE, so a newer build's source values never break an older one.
 */
class ListenSourceTest {

    @Test
    fun `each stored name reads back as its own source`() {
        ListenSource.entries.forEach { source ->
            assertThat(ListenSource.fromStored(source.name)).isEqualTo(source)
        }
    }

    @Test
    fun `USER and SMART_SHUFFLE read back as themselves`() {
        assertThat(ListenSource.fromStored("USER")).isEqualTo(ListenSource.USER)
        assertThat(ListenSource.fromStored("SMART_SHUFFLE")).isEqualTo(ListenSource.SMART_SHUFFLE)
    }

    @Test
    fun `an unknown stored value reads back as QUEUE`() {
        assertThat(ListenSource.fromStored("SOMETHING_NEWER")).isEqualTo(ListenSource.QUEUE)
    }

    @Test
    fun `a null stored value reads back as QUEUE`() {
        assertThat(ListenSource.fromStored(null)).isEqualTo(ListenSource.QUEUE)
    }
}
