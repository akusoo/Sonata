package com.fadhli.sonata.data.library

import android.content.ContentResolver
import android.content.Context
import android.database.ContentObserver
import android.database.Cursor
import android.net.Uri
import android.os.Handler
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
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
@OptIn(ExperimentalCoroutinesApi::class)
class MediaLibraryRepositoryFlowTest {

    private val resolver = mockk<ContentResolver>()
    private val context = mockk<Context> {
        every { contentResolver } returns resolver
    }
    private val emptyCursor = mockk<Cursor> {
        every { moveToNext() } returns false
        every { close() } just Runs
        // TrackColumns resolves every projected column's index in its
        // constructor, before the moveToNext loop even starts — real
        // cursors support this on zero rows (column structure isn't
        // row-count-dependent), so the mock needs to too.
        every { getColumnIndexOrThrow(any()) } returns 0
    }
    private val observerSlot = slot<ContentObserver>()

    // Real Handler construction needs a real Looper, which (like most
    // android.jar stub methods) throws "not mocked" on the plain JVM unit
    // test classpath — inject a mock instead of exercising
    // MediaLibraryRepository's default `Handler(Looper.getMainLooper())`.
    private val observerHandler = mockk<Handler>(relaxed = true)

    @Before
    fun stubMediaStoreUriConstant() {
        // MediaStore.Audio.Media's static init eagerly builds
        // EXTERNAL_CONTENT_URI via a real Uri.parse(...) call the moment
        // anything in that class is first touched — repository.tracks() and
        // this file's own TRACK_PROJECTION reference both do. Uri.parse()
        // throws "not mocked" on the plain JVM unit test classpath, and
        // since a class that fails to initialize stays permanently broken
        // for the rest of this JVM/test-worker run, this needs stubbing
        // before *anything* touches MediaStore, not just before our own
        // ContentResolver/ContentObserver stubs.
        mockkStatic(Uri::class)
        every { Uri.parse(any()) } returns mockk(relaxed = true)
    }

    @After
    fun unstubMediaStoreUriConstant() {
        unmockkStatic(Uri::class)
    }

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
        val repository = MediaLibraryRepository(
            context = context,
            ioDispatcher = UnconfinedTestDispatcher(testScheduler),
            observerHandler = observerHandler,
        )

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
        val repository = MediaLibraryRepository(
            context = context,
            ioDispatcher = UnconfinedTestDispatcher(testScheduler),
            observerHandler = observerHandler,
        )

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
        val repository = MediaLibraryRepository(
            context = context,
            ioDispatcher = UnconfinedTestDispatcher(testScheduler),
            observerHandler = observerHandler,
        )

        repository.tracks().test {
            awaitItem()
            cancelAndIgnoreRemainingEvents()
        }

        verify { resolver.unregisterContentObserver(observerSlot.captured) }
    }
}
