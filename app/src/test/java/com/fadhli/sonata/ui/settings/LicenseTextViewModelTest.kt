package com.fadhli.sonata.ui.settings

import com.fadhli.sonata.MainDispatcherRule
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

/**
 * The license text sub-screen's ViewModel (i15-b): starts Loading, reads the raw resource for a known key
 * through the injected reader (off the main dispatcher in production), and reports Missing for an unknown key
 * without reading anything. Written first (TDD).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LicenseTextViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun initialState_isLoading() {
        val viewModel = LicenseTextViewModel(
            licenseKey = "apache_2_0",
            readRaw = { "APACHE" },
            ioDispatcher = mainDispatcherRule.dispatcher,
        )
        assertThat(viewModel.uiState.value).isEqualTo(LicenseTextUiState.Loading)
    }

    @Test
    fun knownKey_readsItsRawResource_andLoadsTheText() = runTest {
        val requested = mutableListOf<Int>()
        val viewModel = LicenseTextViewModel(
            licenseKey = "ofl_1_1",
            readRaw = { id ->
                requested += id
                "OFL TEXT"
            },
            ioDispatcher = mainDispatcherRule.dispatcher,
        )
        advanceUntilIdle()

        assertThat(requested).containsExactly(OpenSourceLicenses.licenseTextResId("ofl_1_1"))
        assertThat(viewModel.uiState.value).isEqualTo(LicenseTextUiState.Loaded("OFL TEXT"))
    }

    @Test
    fun unknownKey_isMissing_andNothingIsRead() = runTest {
        var reads = 0
        val viewModel = LicenseTextViewModel(
            licenseKey = "no_such_license",
            readRaw = {
                reads++
                "should not be read"
            },
            ioDispatcher = mainDispatcherRule.dispatcher,
        )
        advanceUntilIdle()

        assertThat(viewModel.uiState.value).isEqualTo(LicenseTextUiState.Missing)
        assertThat(reads).isEqualTo(0)
    }
}
