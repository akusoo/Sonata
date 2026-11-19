package com.fadhli.sonata.ui.library

import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import org.junit.Test

/** The date at the right of the "On this day" label (PLibrary board): day unpadded, then the English three-letter month. */
class OnThisDayDateLabelTest {

    @Test
    fun `day comes first, unpadded, then the month`() {
        assertThat(onThisDayDateLabel(LocalDate.of(2026, 11, 16))).isEqualTo("16 Nov")
        assertThat(onThisDayDateLabel(LocalDate.of(2026, 3, 5))).isEqualTo("5 Mar")
    }

    @Test
    fun `every month is its English three-letter abbreviation`() {
        val labels = (1..12).map { onThisDayDateLabel(LocalDate.of(2026, it, 1)) }
        assertThat(labels).containsExactly(
            "1 Jan", "1 Feb", "1 Mar", "1 Apr", "1 May", "1 Jun",
            "1 Jul", "1 Aug", "1 Sep", "1 Oct", "1 Nov", "1 Dec",
        ).inOrder()
    }
}
