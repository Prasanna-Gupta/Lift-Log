package com.asur.gymapp.progress

import com.asur.gymapp.core.MainDispatcherTest
import com.asur.gymapp.core.ProgressPhotoRow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TestTimeSource

class ProgressPhotosViewModelTest : MainDispatcherTest() {

    private fun photo(id: String, date: String = "2026-12-01") = ProgressPhotoRow(id = id, storage_path = "u1/$id.jpg", date = date)

    private inner class Fake {
        val photos = mutableListOf(photo("p1"), photo("p2", "2026-11-01"))
        var signCalls = 0
        var signedPaths = mutableListOf<Collection<String>>()
        var failFetch = false
        var failUpload = false
        var failDelete = false
        val clock = TestTimeSource()

        fun vm() = ProgressPhotosViewModel(
            fetchPhotos = { if (failFetch) throw IllegalStateException("offline") else photos.toList() },
            signUrls = { paths -> signCalls++; signedPaths += paths; paths.associateWith { "https://signed/$it?v=$signCalls" } },
            fetchWeights = { listOf(LocalDate(2026, 12, 1) to 75.0) },
            upload = { _, ext ->
                if (failUpload) throw IllegalStateException("offline")
                photo("new", "2026-12-20").copy(storage_path = "u1/new.$ext").also { photos += it }
            },
            delete = { if (failDelete) throw IllegalStateException("offline") else photos.remove(it) },
            timeSource = clock,
        )
    }

    @Test
    fun loadsPhotosUrlsAndWeights() = runVmTest {
        val fake = Fake()
        val vm = fake.vm()
        advanceUntilIdle()
        val state = vm.uiState.value
        assertFalse(state.loading)
        assertEquals(2, state.photos.size)
        assertEquals(2, state.months.size)
        assertEquals(1, state.weightHistory.size)
        assertNotNull(state.urlFor(photo("p1")))
        assertEquals(1, fake.signCalls)
    }

    @Test
    fun revisitCostsNoRequestsWhileUrlsAreFresh() = runVmTest {
        val fake = Fake()
        val vm = fake.vm()
        advanceUntilIdle()
        fake.clock += 30.minutes
        vm.onShown()
        advanceUntilIdle()
        assertEquals(1, fake.signCalls)
    }

    @Test
    fun revisitNearExpiryReSignsTheUrls() = runVmTest {
        val fake = Fake()
        val vm = fake.vm()
        advanceUntilIdle()
        fake.clock += 51.minutes
        vm.onShown()
        advanceUntilIdle()
        assertEquals(2, fake.signCalls)
        assertEquals("https://signed/u1/p1.jpg?v=2", vm.uiState.value.urlFor(photo("p1")))
    }

    @Test
    fun failedLoadIsRetriedOnTheNextVisit() = runVmTest {
        val fake = Fake().apply { failFetch = true }
        val vm = fake.vm()
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.loadError)
        fake.failFetch = false
        vm.onShown()
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.photos.size)
    }

    @Test
    fun uploadAddsThePhotoAndSignsOnlyThatOne() = runVmTest {
        val fake = Fake()
        val vm = fake.vm()
        advanceUntilIdle()
        vm.onPhotoPicked(ByteArray(3), "jpg")
        advanceUntilIdle()
        assertFalse(vm.uiState.value.uploading)
        assertEquals(3, vm.uiState.value.photos.size)
        assertEquals(listOf("u1/new.jpg"), fake.signedPaths.last().toList())
        assertNotNull(vm.uiState.value.urls["u1/new.jpg"])
    }

    @Test
    fun failedUploadSaysSo() = runVmTest {
        val fake = Fake().apply { failUpload = true }
        val vm = fake.vm()
        advanceUntilIdle()
        vm.onPhotoPicked(ByteArray(3), "jpg")
        advanceUntilIdle()
        assertFalse(vm.uiState.value.uploading)
        assertNotNull(vm.uiState.value.actionError)
        assertEquals(2, vm.uiState.value.photos.size)
    }

    @Test
    fun deleteRemovesAtOnceAndAFailureBringsItBack() = runVmTest {
        val fake = Fake()
        val vm = fake.vm()
        advanceUntilIdle()
        vm.onDeleteConfirmed(photo("p1"))
        assertEquals(listOf("p2"), vm.uiState.value.photos.map { it.id })
        advanceUntilIdle()
        assertEquals(listOf("p2"), vm.uiState.value.photos.map { it.id })

        fake.failDelete = true
        vm.onDeleteConfirmed(photo("p2"))
        advanceUntilIdle()
        assertEquals(listOf("p2"), vm.uiState.value.photos.map { it.id })
        assertNotNull(vm.uiState.value.actionError)
    }
}
