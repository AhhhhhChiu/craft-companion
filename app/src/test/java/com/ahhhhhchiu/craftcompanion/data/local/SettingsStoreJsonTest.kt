package com.ahhhhhchiu.craftcompanion.data.local

import com.ahhhhhchiu.craftcompanion.data.api.CraftConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsStoreJsonTest {

    @Test
    fun exportAndImport_roundTripPreservesNormalizedValues() {
        val original = CraftConfig(
            baseUrl = "https://connect.craft.do/links/demo/api/v1/ ",
            token = " pdk_example_token ",
            inboxDocId = " doc-inbox-001 "
        )
        val exported = SettingsStore.exportJson(original)
        val imported = SettingsStore.importJson(exported).getOrThrow()

        assertEquals("https://connect.craft.do/links/demo/api/v1", imported.baseUrl)
        assertEquals("pdk_example_token", imported.token)
        assertEquals("doc-inbox-001", imported.inboxDocId)
    }

    @Test
    fun import_missingBaseUrl_fails() {
        val result = SettingsStore.importJson("""{"token":"abc","inboxDocId":"123"}""")
        assertTrue(result.isFailure)
    }

    @Test
    fun defaultStartTab_fromKeyFallsBackToInbox() {
        assertEquals(DefaultStartTab.INBOX, DefaultStartTab.fromKey("inbox"))
        assertEquals(DefaultStartTab.DOCS, DefaultStartTab.fromKey("docs"))
        assertEquals(DefaultStartTab.INBOX, DefaultStartTab.fromKey(null))
        assertEquals(DefaultStartTab.INBOX, DefaultStartTab.fromKey("unknown"))
        assertEquals(0, DefaultStartTab.INBOX.tabIndex)
        assertEquals(1, DefaultStartTab.DOCS.tabIndex)
    }
}
