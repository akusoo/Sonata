package com.fadhli.sonata.data.library

import android.content.ContentResolver
import android.content.Context
import android.database.ContentObserver
import android.database.Cursor
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * Covers [MediaLibraryRepository.tracks]'s plumbing: initial query on
 * subscribe, re-query when the [ContentObserver] fires, and observer
 * cleanup when the flow is cancelled.
 *
 * The cursor used here always has zero rows, so these tests never exercise
 * cursor-row -> Track mapping (that's [MediaLibraryRepositoryMappingTest]) —
 * they only verify the ContentResolver/ContentObserver interactions, which
 * is the part genuine MediaStore behavior can't stand in for without a real
 * device (there's no Robolectric in this project's test stack, so the real
 * MediaStore/ContentResolver query semantics — e.g. exactly which rows a
 * given selection returns on a given OS version — still need manual/
 * instrumented verification).
 */
class MediaLibraryRepositoryFlowTest {

    private val resolver = mockk<ContentResolver>()
    private val context = mockk<Context> {
        every { contentResolver } returns resolver
    }
    private val emptyCursor = mockk<Cursor> {
        every { moveToNext() } returns false
        every { close() } just Runs
    }
    private val observerSlot = slot<ContentObserver>()

    private fun stubResolver() {
        every {
            resolver.query(any(), any(), any(), any(), any())
        } returns emptyCursor
        every {
            resolver.registerContentObserver(any(), any(), capture(observerSlot))
        } just Runs
        every { resolver.unregisterContentObserver(any()) } just Runs
    }

    @Test
    fun `emits an initial track list on subscribe`() = runTest {
        stubResolver()
        val repository = MediaLibraryRepository(context, ioDispatcher = UnconfinedTestDispatcher(testScheduler))

        repository.tracks().test {
            assertThat(awaitItem()).isEmpty()
            cancelAndIgnoreRemainingEvents()
        }

        verify(exactly = 1) {
            resolver.query(any(), any(), any(), null, any())
        }
    }

    @Test
    fun `registers a content observer that triggers a re-query`() = runTest {
        stubResolver()
        val repository = MediaLibraryRepository(context, ioDispatcher = UnconfinedTestDispatcher(testScheduler))

        repository.tracks().test {
            assertThat(awaitItem()).isEmpty() // initial query

            observerSlot.captured.onChange(false)
            assertThat(awaitItem()).isEmpty() // re-query triggered by the observer

            cancelAndIgnoreRemainingEvents()
        }

        verify(exactly = 2) { resolver.query(any(), any(), any(), any(), any()) }
        verify { resolver.registerContentObserver(any(), true, observerSlot.captured) }
    }

    @Test
    fun `unregisters the content observer when the flow is cancelled`() = runTest {
        stubResolver()
        val repository = MediaLibraryRepository(context, ioDispatcher = UnconfinedTestDispatcher(testScheduler))

        repository.tracks().test {
            awaitItem()
            cancelAndIgnoreRemainingEvents()
        }

        verify { resolver.unregisterContentObserver(observerSlot.captured) }
    }
}
