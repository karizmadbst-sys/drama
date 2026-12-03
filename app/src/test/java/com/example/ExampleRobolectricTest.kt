package com.example

import android.content.Context
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.stringsFor
import com.example.data.demo.DemoDramaCatalog
import com.example.data.demo.DemoUserLibraryRepository
import com.example.domain.model.DramaCategory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `app name matches Drama Maghreb`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Drama Maghreb", appName)
  }

  @Test
  fun `languages map to expected RTL and LTR layout directions`() {
    assertEquals(LayoutDirection.Rtl, AppLanguage.DARIJA.layoutDirection)
    assertEquals(LayoutDirection.Rtl, AppLanguage.ARABIC.layoutDirection)
    assertEquals(LayoutDirection.Ltr, AppLanguage.FRENCH.layoutDirection)

    assertEquals("الرئيسية", stringsFor(AppLanguage.DARIJA).navHome)
    assertEquals("الرئيسية", stringsFor(AppLanguage.ARABIC).navHome)
    assertEquals("Accueil", stringsFor(AppLanguage.FRENCH).navHome)
  }

  @Test
  fun `demo catalog is empty so no fake dramas or test media appear`() {
    assertTrue(DemoDramaCatalog.dramas.isEmpty())
    assertTrue(DemoDramaCatalog.initialFavorites.isEmpty())
    assertTrue(DemoDramaCatalog.initialWatchProgress.isEmpty())
    assertEquals(5, DramaCategory.entries.size)
  }

  @Test
  fun `library repository toggles favorites accurately`() = runTest {
    val repo = DemoUserLibraryRepository()
    val targetId = "tangier_noir"
    assertFalse(targetId in repo.observeFavoriteIds().first())
    repo.toggleFavorite(targetId)
    assertTrue(targetId in repo.observeFavoriteIds().first())
    repo.toggleFavorite(targetId)
    assertFalse(targetId in repo.observeFavoriteIds().first())
  }
}
