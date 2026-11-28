package com.economize.pos

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.economize.pos.feature.updates.*
import java.io.File
import java.util.UUID
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class UpdateNoticeTest {
    @get:Rule val ui = createComposeRule()

    @Test fun updateCanBePostponedAndUsesOfficialDownload() {
        val release = ReleaseInfo(3, "1.2")
        var postponed = false
        ui.setContent { UpdateNotice(release) { postponed = true } }
        ui.onNodeWithText("Economize 1.2 está disponible").assertExists()
        ui.onNodeWithText("Actualizar").assertHasClickAction()
        ui.onNodeWithText("Más tarde").performClick()
        ui.runOnIdle { assertTrue(postponed) }
        assertEquals("https://github.com/21JSS/Economize/releases/download/v1.2/Economize.apk", release.downloadUrl)
    }

    @Test fun comparesCodesCachesChecksAndRemembersPostponement() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        val file = File(context.cacheDir, "${UUID.randomUUID()}.preferences_pb")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val store = PreferenceDataStoreFactory.create(scope = scope) { file }
        var now = 10 * DAY
        var requests = 0
        var latest = ReleaseInfo(BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME)
        fun repository() = UpdateRepository(store, { requests++; latest }, { now })
        try {
            assertNull(repository().check())
            latest = ReleaseInfo(BuildConfig.VERSION_CODE + 1, "1.2")
            assertNull(repository().check())
            assertEquals(1, requests)
            now += DAY
            assertEquals(latest, repository().check())
            repository().postpone(latest.versionCode)
            assertNull(repository().check())
            now += DAY
            assertEquals(latest, repository().check())
            assertEquals(3, requests)
        } finally {
            scope.coroutineContext[Job]?.cancelAndJoin()
            file.delete()
        }
        Unit
    }
}
