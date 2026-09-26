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
            sharingScope = backgroundScope,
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
            sharingScope = backgroundScope,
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
    fun `unregisters the content observer once the last subscriber has gone`() = runTest {
        stubResolver()
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val repository = MediaLibraryRepository(
            context = context,
            ioDispatcher = dispatcher,
            observerHandler = observerHandler,
            sharingScope = backgroundScope,
        )

        repository.tracks().test {
            awaitItem()
            cancelAndIgnoreRemainingEvents()
        }
        testScheduler.advanceTimeBy(6_000)
        testScheduler.runCurrent()

        verify { resolver.unregisterContentObserver(observerSlot.captured) }
    }

    // ---- one shared query for every subscriber

    private fun sharedRepository(scope: kotlinx.coroutines.CoroutineScope, dispatcher: kotlinx.coroutines.CoroutineDispatcher) =
        MediaLibraryRepository(
            context = context,
            ioDispatcher = dispatcher,
            observerHandler = observerHandler,
            sharingScope = scope,
        )

    @Test
    fun `several subscribers share one query and one observer`() = runTest {
        stubResolver()
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val repository = sharedRepository(backgroundScope, dispatcher)

        repository.tracks().test {
            awaitItem()
            repository.tracks().test {
                awaitItem()
                repository.albums().test {
                    awaitItem()
                    cancelAndIgnoreRemainingEvents()
                }
                cancelAndIgnoreRemainingEvents()
            }
            cancelAndIgnoreRemainingEvents()
        }

        verify(exactly = 1) { resolver.query(any(), any(), any(), any(), any()) }
        verify(exactly = 1) { resolver.registerContentObserver(any(), any(), any()) }
    }

    @Test
    fun `a late subscriber gets the current list without a new query`() = runTest {
        stubResolver()
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val repository = sharedRepository(backgroundScope, dispatcher)

        repository.tracks().test {
            awaitItem()
            // A second subscriber while the first is still active: served from the replay.
            repository.tracks().test {
                assertThat(awaitItem()).isEmpty()
                cancelAndIgnoreRemainingEvents()
            }
            cancelAndIgnoreRemainingEvents()
        }

        verify(exactly = 1) { resolver.query(any(), any(), any(), any(), any()) }
    }

    @Test
    fun `one MediaStore change re-queries once for all subscribers`() = runTest {
        stubResolver()
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val repository = sharedRepository(backgroundScope, dispatcher)

        repository.tracks().test {
            awaitItem()
            repository.tracks().test {
                awaitItem()
                observerSlot.captured.onChange(false)
                awaitItem()
                cancelAndIgnoreRemainingEvents()
            }
            awaitItem()
            cancelAndIgnoreRemainingEvents()
        }

        verify(exactly = 2) { resolver.query(any(), any(), any(), any(), any()) }
    }

    @Test
    fun `the observer stays registered for a grace period after the last subscriber leaves`() = runTest {
        stubResolver()
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val repository = sharedRepository(backgroundScope, dispatcher)

        repository.tracks().test {
            awaitItem()
            cancelAndIgnoreRemainingEvents()
        }
        testScheduler.advanceTimeBy(4_000)
        verify(exactly = 0) { resolver.unregisterContentObserver(any()) }

        testScheduler.advanceTimeBy(2_000)
        testScheduler.runCurrent()
        verify(exactly = 1) { resolver.unregisterContentObserver(observerSlot.captured) }
    }

    @Test
    fun `resubscribing after the grace period queries fresh and does not replay the old list`() = runTest {
        stubResolver()
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val repository = sharedRepository(backgroundScope, dispatcher)

        repository.tracks().test {
            awaitItem()
            cancelAndIgnoreRemainingEvents()
        }
        testScheduler.advanceTimeBy(6_000)
        testScheduler.runCurrent()

        repository.tracks().test {
            awaitItem()
            cancelAndIgnoreRemainingEvents()
        }

        verify(exactly = 2) { resolver.query(any(), any(), any(), any(), any()) }
    }
}
