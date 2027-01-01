package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AiLanguageMode
import com.example.data.ai.AiRepository
import com.example.data.ai.AiStreamEvent
import com.example.data.ai.ChatMessageInput
import com.example.data.ai.FirebaseAiLogicSlotProvider
import com.example.data.ai.PreviewSampleProvider
import com.example.data.ai.ProviderStatus
import com.example.data.ai.VyroxBackendProvider
import com.example.data.ai.VyroxFoundationModelProvider
import com.example.data.local.LocalRepository
import com.example.data.local.MessageEntity
import com.example.data.local.NoteEntity
import com.example.data.local.VyroxDatabase
import com.example.data.local.VyroxPreferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VyroxRobolectricTest {

  private lateinit var context: Context
  private lateinit var db: VyroxDatabase
  private lateinit var localRepo: LocalRepository
  private lateinit var prefs: VyroxPreferences

  @Before
  fun setup() {
    context = ApplicationProvider.getApplicationContext()
    db = Room.inMemoryDatabaseBuilder(context, VyroxDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    localRepo = LocalRepository(db.vyroxDao())
    prefs = VyroxPreferences(context)
    prefs.backendBaseUrl = ""
    prefs.selectedProviderId = PreviewSampleProvider.PROVIDER_ID
  }

  @After
  fun tearDown() {
    db.close()
  }

  @Test
  fun `app identity resources match VYROX AI`() {
    assertEquals("VYROX AI", context.getString(R.string.app_name))
    assertEquals("BEYOND ORDINARY AI", context.getString(R.string.brand_tagline))
  }

  @Test
  fun `modular provider registry exposes honest adapter statuses`() {
    val repo = AiRepository(preferences = prefs, isOnlineProvider = { true })
    val map = repo.getProviders().associate { it.descriptor.id to it.descriptor }

    assertEquals(4, map.size)
    assertEquals(ProviderStatus.PREVIEW_ONLY, map[PreviewSampleProvider.PROVIDER_ID]?.status)
    assertEquals(ProviderStatus.NEEDS_CONFIGURATION, map[VyroxBackendProvider.PROVIDER_ID]?.status)
    assertEquals(ProviderStatus.NEEDS_CONFIGURATION, map[FirebaseAiLogicSlotProvider.PROVIDER_ID]?.status)
    assertEquals(ProviderStatus.NOT_TRAINED, map[VyroxFoundationModelProvider.PROVIDER_ID]?.status)
  }

  @Test
  fun `backend adapter refuses empty URL and stays unverified until health check`() = runTest {
    val provider = VyroxBackendProvider(baseUrlProvider = { "" })
    val events = provider.streamChat(
      messages = listOf(ChatMessageInput("user", "Hello")),
      languageMode = AiLanguageMode.ENGLISH,
    ).toList()

    val error = events.filterIsInstance<AiStreamEvent.Error>().firstOrNull()
    assertTrue("Expected configuration error when backend URL is blank", error?.isConfigurationError == true)
    val health = provider.checkHealth()
    assertFalse(health.isReachable)

    val unverified = VyroxBackendProvider(baseUrlProvider = { "https://example.invalid" })
    assertEquals(ProviderStatus.NEEDS_CONFIGURATION, unverified.descriptor.status)
  }

  @Test
  fun `offline guard blocks cloud providers when device is offline`() = runTest {
    prefs.backendBaseUrl = "https://example.invalid"
    prefs.selectedProviderId = VyroxBackendProvider.PROVIDER_ID
    val repo = AiRepository(preferences = prefs, isOnlineProvider = { false })

    val events = repo.streamChat(
      messages = listOf(ChatMessageInput("user", "Check cloud")),
      languageMode = AiLanguageMode.ENGLISH,
    ).toList()

    val error = events.filterIsInstance<AiStreamEvent.Error>().firstOrNull()
    assertTrue("Expected offline error message", error?.message?.contains("offline", ignoreCase = true) == true)
  }

  @Test
  fun `sample preview streams clearly labeled multilingual output`() = runTest {
    val provider = PreviewSampleProvider()
    val hindiEvents = provider.streamChat(
      messages = listOf(ChatMessageInput("user", "नमस्ते, मुझे AI समझाइए")),
      languageMode = AiLanguageMode.AUTO,
    ).toList()

    val completed = hindiEvents.filterIsInstance<AiStreamEvent.Completed>().first()
    assertTrue(completed.isSamplePreview)
    assertTrue(completed.fullText.contains("सैंपल प्रीव्यू"))
  }

  @Test
  fun `vyrox foundation model reports not trained yet`() = runTest {
    val fm = VyroxFoundationModelProvider()
    val events = fm.streamChat(
      messages = listOf(ChatMessageInput("user", "Test")),
      languageMode = AiLanguageMode.ENGLISH,
    ).toList()
    val err = events.filterIsInstance<AiStreamEvent.Error>().first()
    assertTrue(err.message.contains("not been trained", ignoreCase = true))
  }

  @Test
  fun `offline Room storage persists conversations messages and notes`() = runTest {
    val conv = localRepo.createConversation("Offline Test Chat", "HINGLISH", PreviewSampleProvider.PROVIDER_ID)
    localRepo.insertMessage(
      MessageEntity(conversationId = conv.id, role = "user", content = "Mujhe notes chahiye")
    )
    localRepo.insertMessage(
      MessageEntity(
        conversationId = conv.id,
        role = "assistant",
        content = "Saved locally",
        providerLabel = "Sample Preview",
        isSamplePreview = true,
      )
    )

    val list = localRepo.observeConversations().first()
    assertEquals(1, list.size)
    assertEquals(2, list.first().messageCount)

    val note = NoteEntity(title = "Architecture Note", content = "Keep API keys server-side", category = "Backend")
    localRepo.saveNote(note)
    val notes = localRepo.observeNotes("API keys").first()
    assertEquals(1, notes.size)

    localRepo.togglePinNote(notes.first())
    assertTrue(localRepo.observeNotes().first().first().isPinned)

    localRepo.deleteNote(note.id)
    assertTrue(localRepo.observeNotes().first().isEmpty())

    localRepo.deleteConversation(conv.id)
    assertTrue(localRepo.observeConversations().first().isEmpty())
  }
}
