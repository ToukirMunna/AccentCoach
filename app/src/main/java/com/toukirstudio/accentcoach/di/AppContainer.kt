package com.toukirstudio.accentcoach.di

import android.content.Context
import androidx.room.Room
import com.toukirstudio.accentcoach.data.audio.AudioDecoder
import com.toukirstudio.accentcoach.data.audio.AudioPlayer
import com.toukirstudio.accentcoach.data.audio.AudioRecorder
import com.toukirstudio.accentcoach.data.audio.ClipFileStore
import com.toukirstudio.accentcoach.data.audio.ClipImporterImpl
import com.toukirstudio.accentcoach.data.audio.GeminiClipGenerator
import com.toukirstudio.accentcoach.data.audio.PracticeAudioGatewayImpl
import com.toukirstudio.accentcoach.data.local.AppDatabase
import com.toukirstudio.accentcoach.data.local.MIGRATION_1_2
import com.toukirstudio.accentcoach.data.local.MIGRATION_2_3
import com.toukirstudio.accentcoach.data.local.MIGRATION_3_4
import com.toukirstudio.accentcoach.data.local.dao.AppConfigDao
import com.toukirstudio.accentcoach.data.local.dao.AttemptDao
import com.toukirstudio.accentcoach.data.local.dao.ClipDao
import com.toukirstudio.accentcoach.data.preferences.ThemePreferences
import com.toukirstudio.accentcoach.data.preferences.ThemePreferencesImpl
import com.toukirstudio.accentcoach.data.remote.gemini.GeminiCritiqueClient
import com.toukirstudio.accentcoach.data.remote.gemini.GeminiDrillClient
import com.toukirstudio.accentcoach.data.remote.gemini.GeminiLiveAudioClient
import com.toukirstudio.accentcoach.data.repository.AttemptRepositoryImpl
import com.toukirstudio.accentcoach.data.repository.ClipRepositoryImpl
import com.toukirstudio.accentcoach.domain.model.AcousticTelemetry
import com.toukirstudio.accentcoach.domain.model.WeakArea
import com.toukirstudio.accentcoach.domain.repository.AccentCritiqueGateway
import com.toukirstudio.accentcoach.domain.repository.AttemptRepository
import com.toukirstudio.accentcoach.domain.repository.ClipImporter
import com.toukirstudio.accentcoach.domain.repository.ClipRepository
import com.toukirstudio.accentcoach.domain.repository.PracticeAudioGateway
import com.toukirstudio.accentcoach.domain.repository.TtsClipGenerator
import com.toukirstudio.accentcoach.domain.repository.WeakPointDrillGateway
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Manual dependency injection container.
 * Zero reflection, zero overhead, instant compilation.
 */
class AppContainer(private val context: Context) {

    // === Dispatchers ===
    val dispatchers: DispatcherProvider by lazy { DefaultDispatcherProvider() }

    // === Database ===
    val database: AppDatabase by lazy {
        Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "app_database"
        )
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
            .build()
    }

    // === DAOs ===
    val appConfigDao: AppConfigDao by lazy { database.appConfigDao() }
    val clipDao: ClipDao by lazy { database.clipDao() }
    val attemptDao: AttemptDao by lazy { database.attemptDao() }

    // === Preferences ===
    val themePreferences: ThemePreferences by lazy {
        ThemePreferencesImpl(context, dispatchers)
    }

    // === Repositories ===
    val clipRepository: ClipRepository by lazy {
        ClipRepositoryImpl(clipDao, attemptDao, dispatchers)
    }

    val attemptRepository: AttemptRepository by lazy {
        AttemptRepositoryImpl(attemptDao, dispatchers)
    }

    // === Offline Audio I/O ===
    val clipFileStore: ClipFileStore by lazy { ClipFileStore(context, dispatchers) }
    val audioDecoder: AudioDecoder by lazy { AudioDecoder(context, dispatchers) }
    val audioRecorder: AudioRecorder by lazy { AudioRecorder(dispatchers) }
    val audioPlayer: AudioPlayer by lazy { AudioPlayer() }

    val clipImporter: ClipImporter by lazy {
        ClipImporterImpl(audioDecoder, clipFileStore, clipRepository, dispatchers)
    }

    val practiceAudioGateway: PracticeAudioGateway by lazy {
        PracticeAudioGatewayImpl(audioPlayer, audioRecorder, clipFileStore)
    }

    // === Gemini Live TTS, Audio Critique & Drill Generator ===
    val geminiLiveAudioClient: GeminiLiveAudioClient by lazy { GeminiLiveAudioClient() }
    val geminiCritiqueClient: GeminiCritiqueClient by lazy { GeminiCritiqueClient() }
    val geminiDrillClient: GeminiDrillClient by lazy { GeminiDrillClient() }

    val accentCritiqueGateway: AccentCritiqueGateway by lazy {
        object : AccentCritiqueGateway {
            override suspend fun critique(
                refPath: String,
                userPath: String,
                transcript: String,
                telemetry: AcousticTelemetry?
            ) = withContext(dispatchers.io) {
                val refBytes = File(refPath).readBytes()
                val userBytes = File(userPath).readBytes()
                val keyOverride = themePreferences.geminiApiKeyOverride.first()
                geminiCritiqueClient.critique(refBytes, userBytes, transcript, telemetry, keyOverride)
            }
        }
    }

    val weakPointDrillGateway: WeakPointDrillGateway by lazy {
        object : WeakPointDrillGateway {
            override suspend fun generateDrillText(area: WeakArea, recentExamples: List<String>) =
                withContext(dispatchers.io) {
                    val keyOverride = themePreferences.geminiApiKeyOverride.first()
                    geminiDrillClient.generateDrillSentence(area, recentExamples, keyOverride)
                }
        }
    }

    val ttsClipGenerator: TtsClipGenerator by lazy {
        GeminiClipGenerator(
            geminiClient = geminiLiveAudioClient,
            themePreferences = themePreferences,
            fileStore = clipFileStore,
            clipRepository = clipRepository,
            dispatchers = dispatchers
        )
    }
}
