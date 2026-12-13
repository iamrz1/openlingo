package dev.openlingo.shared.ai

import dev.openlingo.shared.FAKE_PROVIDER
import dev.openlingo.shared.FakeKeyStore
import dev.openlingo.shared.FakeModelCache
import dev.openlingo.shared.FakeProvider
import dev.openlingo.shared.FakeSettings
import dev.openlingo.shared.catalog
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ModelCatalogTest {
    private val a = AiModel("model-a", "Model A")
    private val b = AiModel("model-b", "Model B")

    @Test
    fun refreshLoadsTheLiveListAndCachesIt() = runTest {
        val provider = FakeProvider().apply { models = listOf(a, b) }
        val cache = FakeModelCache()
        val catalog = catalog(provider, cache = cache)

        catalog.refresh()

        val state = catalog.state.value
        assertEquals(listOf(a, b), state.models)
        assertFalse(state.loading)
        assertNull(state.error)
        assertEquals(listOf(a, b), cache.lists[FAKE_PROVIDER])
    }

    @Test
    fun refreshChoosesTheProvidersDefaultWhenNothingIsChosen() = runTest {
        val provider = FakeProvider().apply { models = listOf(b, a) }
        val settings = FakeSettings(model = null)
        val catalog = catalog(provider, settings = settings)

        catalog.refresh()

        assertEquals("model-b", catalog.state.value.selectedId)
        assertEquals("model-b", settings.selectedModel(FAKE_PROVIDER))
        assertNull(catalog.state.value.notice)
    }

    @Test
    fun refreshKeepsAChoiceThatIsStillListed() = runTest {
        val provider = FakeProvider().apply { models = listOf(a, b) }
        val catalog = catalog(provider, settings = FakeSettings(model = "model-b"))

        catalog.refresh()

        assertEquals("model-b", catalog.state.value.selectedId)
    }

    @Test
    fun refreshSwitchesAndExplainsWhenTheChosenModelIsGone() = runTest {
        val provider = FakeProvider().apply { models = listOf(a) }
        val settings = FakeSettings(model = "retired-model")
        val catalog = catalog(provider, settings = settings)

        catalog.refresh()

        val state = catalog.state.value
        assertEquals("model-a", state.selectedId)
        assertEquals("model-a", settings.selectedModel(FAKE_PROVIDER))
        assertTrue(state.notice.orEmpty().contains("retired-model"))
    }

    @Test
    fun aFailedRefreshKeepsTheLastKnownList() = runTest {
        val provider = FakeProvider().apply { models = listOf(a, b) }
        val cache = FakeModelCache().apply { lists[FAKE_PROVIDER] = listOf(a, b) }
        val catalog = catalog(provider, cache = cache)
        catalog.restore()
        provider.listFailure = AiException(AiFailure.Offline, "No connection.")

        catalog.refresh()

        val state = catalog.state.value
        assertEquals(listOf(a, b), state.models)
        assertEquals("No connection.", state.error)
        assertFalse(state.loading)
    }

    @Test
    fun withoutAKeyItSaysSoAndDoesNotCallTheProvider() = runTest {
        val provider = FakeProvider()
        val catalog = catalog(provider, keys = FakeKeyStore(key = null))

        catalog.refresh()

        assertEquals(0, provider.listCalls)
        assertTrue(catalog.state.value.error.orEmpty().contains("Settings"))
    }

    @Test
    fun anEmptyListIsAnErrorAndKeepsTheOldOne() = runTest {
        val provider = FakeProvider().apply { models = emptyList() }
        val cache = FakeModelCache().apply { lists[FAKE_PROVIDER] = listOf(a) }
        val catalog = catalog(provider, cache = cache)
        catalog.restore()

        catalog.refresh()

        assertEquals(listOf(a), catalog.state.value.models)
        assertNotNull(catalog.state.value.error)
        assertEquals(listOf(a), cache.lists[FAKE_PROVIDER])
    }

    @Test
    fun selectSavesTheChoice() = runTest {
        val settings = FakeSettings()
        val catalog = catalog(FakeProvider(), settings = settings)

        catalog.select("model-b")

        assertEquals("model-b", catalog.state.value.selectedId)
        assertEquals("model-b", settings.selectedModel(FAKE_PROVIDER))
    }

    @Test
    fun restoreWorksOffline() = runTest {
        val provider = FakeProvider()
        val cache = FakeModelCache().apply { lists[FAKE_PROVIDER] = listOf(a, b) }
        val catalog = catalog(provider, settings = FakeSettings(model = "model-b"), cache = cache)

        catalog.restore()

        val state = catalog.state.value
        assertEquals("Fake AI", state.providerName)
        assertEquals(listOf(a, b), state.models)
        assertEquals(b, state.selected)
        assertEquals(0, provider.listCalls)
    }

    @Test
    fun selectedFallsBackToTheBareIdWhenTheListIsNotLoaded() = runTest {
        val catalog = catalog(FakeProvider(), settings = FakeSettings(model = "model-x"))

        catalog.restore()

        assertEquals(AiModel("model-x", "model-x"), catalog.state.value.selected)
    }

    @Test
    fun resolveReturnsTheChosenModelWithoutTheNetwork() = runTest {
        val provider = FakeProvider()
        val catalog = catalog(provider, settings = FakeSettings(model = "model-b"))

        assertEquals("model-b", catalog.resolveModelId())
        assertEquals(0, provider.listCalls)
    }

    @Test
    fun resolveLoadsTheListWhenNothingIsChosen() = runTest {
        val provider = FakeProvider().apply { models = listOf(a, b) }
        val catalog = catalog(provider, settings = FakeSettings(model = null))

        assertEquals("model-a", catalog.resolveModelId())
        assertEquals(1, provider.listCalls)
    }

    @Test
    fun resolveFailsClearlyWhenNoModelCanBeFound() = runTest {
        val provider = FakeProvider().apply { listFailure = AiException(AiFailure.Offline, "No connection.") }
        val catalog = catalog(provider, settings = FakeSettings(model = null))

        val e = assertFailsWith<AiException> { catalog.resolveModelId() }

        assertEquals(AiFailure.ModelUnavailable, e.reason)
    }
}
