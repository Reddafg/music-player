package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Pulse Music", appName)
  }

  @Test
  fun `parse synced lrc lyrics`() {
    val lrc = "[00:12.50]First line\n[01:05.00]Second line"
    val parsed = com.example.data.local.MediaStoreAudioScanner.parseLyricsText(1L, lrc, "Test")
    assertEquals(true, parsed.isSynced)
    assertEquals(2, parsed.lines.size)
    assertEquals(12500L, parsed.lines[0].timestampMs)
    assertEquals("First line", parsed.lines[0].text)
    assertEquals(65000L, parsed.lines[1].timestampMs)
  }
}
