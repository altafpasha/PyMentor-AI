package com.pymentor.ai.core.storage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.pyMentorDataStore: DataStore<Preferences> by preferencesDataStore(name = "pymentor_prefs")

data class UserPreferencesSnapshot(
    // Editor & existing core prefs
    val autoPairEnabled: Boolean = true,
    val editorFontSizeSp: Int = 14,
    val tabSize: Int = 4,
    val autoIndentEnabled: Boolean = true,
    val showLineNumbers: Boolean = true,
    val syntaxHighlighting: Boolean = true,
    val wordWrap: Boolean = false,
    val selectedModelId: String? = null,
    val selectedModelName: String? = null,
    val lastOpenedProjectId: String = "default",
    val lastOpenedFilePath: String = "main.py",
    val preferredTutorMode: String = "LEARN",
    val activeTaskId: String? = null,
    val currentLessonId: String = "L01",
    val currentLessonStep: Int = 0,
    val completedLessonIds: Set<String> = emptySet(),
    // Profile
    val userName: String = "",
    val avatarId: String = "TERMINAL",
    val skillLevel: String = "Beginner",
    val learningGoal: String = "Master Python Basics",
    // Learning Preferences
    val dailyGoalMinutes: Int = 15,
    val dailyGoalXp: Int = 50,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 20,
    val reminderMinute: Int = 0,
    val explanationDepth: String = "Balanced",
    val hintDifficulty: String = "Progressive",
    val autoAdvanceLessons: Boolean = false,
    val showExamples: Boolean = true,
    val practiceDifficulty: String = "Adaptive",
    // AI Mentor
    val voiceEnabled: Boolean = true,
    val autoPlaySpeech: Boolean = false,
    val speechSpeed: Float = 1.0f,
    val speechPitch: Float = 1.0f,
    val voiceLanguage: String = "en",
    val selectedSttModelId: String = "moonshine-tiny-en-quantized",
    val selectedTtsModelId: String = "piper-lessac-low-int8",
    val pushToTalk: Boolean = false,
    val continuousVoiceMode: Boolean = false,
    val autoStopAfterSilence: Boolean = true,
    val interruptAiEnabled: Boolean = true,
    val spokenAnswerLength: String = "Concise",
    val useSystemVoiceFallback: Boolean = true,
    val responseLength: String = "Concise",
    val aiPersonalization: Boolean = true,
    val proactiveSuggestions: Boolean = true,
    // Appearance
    val themeMode: String = "DARK",
    val accentColorKey: String = "ORANGE",
    val textScale: Float = 1.0f,
    // Notifications
    val missionRemindersEnabled: Boolean = true,
    val streakRemindersEnabled: Boolean = true,
    // Onboarding
    val onboardingCompleted: Boolean = false,
    val unlockVoiceBannerDismissed: Boolean = false
)

class UserPreferencesStore(private val context: Context) {

    private object Keys {
        val AUTO_PAIR = booleanPreferencesKey("auto_pair_enabled")
        val FONT_SIZE = intPreferencesKey("editor_font_size_sp")
        val TAB_SIZE = intPreferencesKey("tab_size")
        val AUTO_INDENT = booleanPreferencesKey("auto_indent_enabled")
        val SHOW_LINE_NUMBERS = booleanPreferencesKey("show_line_numbers")
        val SYNTAX_HIGHLIGHTING = booleanPreferencesKey("syntax_highlighting")
        val WORD_WRAP = booleanPreferencesKey("word_wrap")
        val SELECTED_MODEL_ID = stringPreferencesKey("selected_model_id")
        val SELECTED_MODEL_NAME = stringPreferencesKey("selected_model_name")
        val LAST_PROJECT_ID = stringPreferencesKey("last_opened_project_id")
        val LAST_FILE_PATH = stringPreferencesKey("last_opened_file_path")
        val PREFERRED_TUTOR_MODE = stringPreferencesKey("preferred_tutor_mode")
        val ACTIVE_TASK_ID = stringPreferencesKey("active_task_id")
        val CURRENT_LESSON_ID = stringPreferencesKey("current_lesson_id")
        val CURRENT_LESSON_STEP = intPreferencesKey("current_lesson_step")
        val COMPLETED_LESSONS = stringSetPreferencesKey("completed_lesson_ids")

        val USER_NAME = stringPreferencesKey("user_name")
        val AVATAR_ID = stringPreferencesKey("avatar_id")
        val SKILL_LEVEL = stringPreferencesKey("skill_level")
        val LEARNING_GOAL = stringPreferencesKey("learning_goal")

        val DAILY_GOAL_MINUTES = intPreferencesKey("daily_goal_minutes")
        val DAILY_GOAL_XP = intPreferencesKey("daily_goal_xp")
        val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        val EXPLANATION_DEPTH = stringPreferencesKey("explanation_depth")
        val HINT_DIFFICULTY = stringPreferencesKey("hint_difficulty")
        val AUTO_ADVANCE_LESSONS = booleanPreferencesKey("auto_advance_lessons")
        val SHOW_EXAMPLES = booleanPreferencesKey("show_examples")
        val PRACTICE_DIFFICULTY = stringPreferencesKey("practice_difficulty")

        val VOICE_ENABLED = booleanPreferencesKey("voice_enabled")
        val AUTO_PLAY_SPEECH = booleanPreferencesKey("auto_play_speech")
        val SPEECH_SPEED = floatPreferencesKey("speech_speed")
        val SPEECH_PITCH = floatPreferencesKey("speech_pitch")
        val VOICE_LANGUAGE = stringPreferencesKey("voice_language")
        val SELECTED_STT_MODEL_ID = stringPreferencesKey("selected_stt_model_id")
        val SELECTED_TTS_MODEL_ID = stringPreferencesKey("selected_tts_model_id")
        val PUSH_TO_TALK = booleanPreferencesKey("push_to_talk")
        val CONTINUOUS_VOICE_MODE = booleanPreferencesKey("continuous_voice_mode")
        val AUTO_STOP_AFTER_SILENCE = booleanPreferencesKey("auto_stop_after_silence")
        val INTERRUPT_AI_ENABLED = booleanPreferencesKey("interrupt_ai_enabled")
        val SPOKEN_ANSWER_LENGTH = stringPreferencesKey("spoken_answer_length")
        val USE_SYSTEM_VOICE_FALLBACK = booleanPreferencesKey("use_system_voice_fallback")
        val RESPONSE_LENGTH = stringPreferencesKey("response_length")
        val AI_PERSONALIZATION = booleanPreferencesKey("ai_personalization")
        val PROACTIVE_SUGGESTIONS = booleanPreferencesKey("proactive_suggestions")

        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_COLOR_KEY = stringPreferencesKey("accent_color_key")
        val TEXT_SCALE = floatPreferencesKey("text_scale")

        val MISSION_REMINDERS = booleanPreferencesKey("mission_reminders_enabled")
        val STREAK_REMINDERS = booleanPreferencesKey("streak_reminders_enabled")

        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val UNLOCK_VOICE_DISMISSED = booleanPreferencesKey("unlock_voice_banner_dismissed")
    }

    val preferencesFlow: Flow<UserPreferencesSnapshot> = context.pyMentorDataStore.data.map { prefs ->
        UserPreferencesSnapshot(
            autoPairEnabled = prefs[Keys.AUTO_PAIR] ?: true,
            editorFontSizeSp = prefs[Keys.FONT_SIZE] ?: 14,
            tabSize = prefs[Keys.TAB_SIZE] ?: 4,
            autoIndentEnabled = prefs[Keys.AUTO_INDENT] ?: true,
            showLineNumbers = prefs[Keys.SHOW_LINE_NUMBERS] ?: true,
            syntaxHighlighting = prefs[Keys.SYNTAX_HIGHLIGHTING] ?: true,
            wordWrap = prefs[Keys.WORD_WRAP] ?: false,
            selectedModelId = prefs[Keys.SELECTED_MODEL_ID],
            selectedModelName = prefs[Keys.SELECTED_MODEL_NAME],
            lastOpenedProjectId = prefs[Keys.LAST_PROJECT_ID] ?: "default",
            lastOpenedFilePath = prefs[Keys.LAST_FILE_PATH] ?: "main.py",
            preferredTutorMode = prefs[Keys.PREFERRED_TUTOR_MODE] ?: "LEARN",
            activeTaskId = prefs[Keys.ACTIVE_TASK_ID],
            currentLessonId = prefs[Keys.CURRENT_LESSON_ID] ?: "L01",
            currentLessonStep = prefs[Keys.CURRENT_LESSON_STEP] ?: 0,
            completedLessonIds = prefs[Keys.COMPLETED_LESSONS] ?: emptySet(),
            userName = prefs[Keys.USER_NAME] ?: "",
            avatarId = prefs[Keys.AVATAR_ID] ?: "TERMINAL",
            skillLevel = prefs[Keys.SKILL_LEVEL] ?: "Beginner",
            learningGoal = prefs[Keys.LEARNING_GOAL] ?: "Master Python Basics",
            dailyGoalMinutes = prefs[Keys.DAILY_GOAL_MINUTES] ?: 15,
            dailyGoalXp = prefs[Keys.DAILY_GOAL_XP] ?: 50,
            reminderEnabled = prefs[Keys.REMINDER_ENABLED] ?: false,
            reminderHour = prefs[Keys.REMINDER_HOUR] ?: 20,
            reminderMinute = prefs[Keys.REMINDER_MINUTE] ?: 0,
            explanationDepth = prefs[Keys.EXPLANATION_DEPTH] ?: "Balanced",
            hintDifficulty = prefs[Keys.HINT_DIFFICULTY] ?: "Progressive",
            autoAdvanceLessons = prefs[Keys.AUTO_ADVANCE_LESSONS] ?: false,
            showExamples = prefs[Keys.SHOW_EXAMPLES] ?: true,
            practiceDifficulty = prefs[Keys.PRACTICE_DIFFICULTY] ?: "Adaptive",
            voiceEnabled = prefs[Keys.VOICE_ENABLED] ?: true,
            autoPlaySpeech = prefs[Keys.AUTO_PLAY_SPEECH] ?: false,
            speechSpeed = prefs[Keys.SPEECH_SPEED] ?: 1.0f,
            speechPitch = prefs[Keys.SPEECH_PITCH] ?: 1.0f,
            voiceLanguage = prefs[Keys.VOICE_LANGUAGE] ?: "en",
            selectedSttModelId = prefs[Keys.SELECTED_STT_MODEL_ID] ?: "moonshine-tiny-en-quantized",
            selectedTtsModelId = prefs[Keys.SELECTED_TTS_MODEL_ID] ?: "piper-lessac-low-int8",
            pushToTalk = prefs[Keys.PUSH_TO_TALK] ?: false,
            continuousVoiceMode = prefs[Keys.CONTINUOUS_VOICE_MODE] ?: false,
            autoStopAfterSilence = prefs[Keys.AUTO_STOP_AFTER_SILENCE] ?: true,
            interruptAiEnabled = prefs[Keys.INTERRUPT_AI_ENABLED] ?: true,
            spokenAnswerLength = prefs[Keys.SPOKEN_ANSWER_LENGTH] ?: "Concise",
            useSystemVoiceFallback = prefs[Keys.USE_SYSTEM_VOICE_FALLBACK] ?: true,
            responseLength = prefs[Keys.RESPONSE_LENGTH] ?: "Concise",
            aiPersonalization = prefs[Keys.AI_PERSONALIZATION] ?: true,
            proactiveSuggestions = prefs[Keys.PROACTIVE_SUGGESTIONS] ?: true,
            themeMode = prefs[Keys.THEME_MODE] ?: "DARK",
            accentColorKey = prefs[Keys.ACCENT_COLOR_KEY] ?: "ORANGE",
            textScale = prefs[Keys.TEXT_SCALE] ?: 1.0f,
            missionRemindersEnabled = prefs[Keys.MISSION_REMINDERS] ?: true,
            streakRemindersEnabled = prefs[Keys.STREAK_REMINDERS] ?: true,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            unlockVoiceBannerDismissed = prefs[Keys.UNLOCK_VOICE_DISMISSED] ?: false
        )
    }

    suspend fun getSnapshot(): UserPreferencesSnapshot = preferencesFlow.first()

    suspend fun updateSettings(transform: (UserPreferencesSnapshot) -> UserPreferencesSnapshot) {
        val current = getSnapshot()
        val next = transform(current)
        context.pyMentorDataStore.edit { prefs ->
            prefs[Keys.AUTO_PAIR] = next.autoPairEnabled
            prefs[Keys.FONT_SIZE] = next.editorFontSizeSp
            prefs[Keys.TAB_SIZE] = next.tabSize
            prefs[Keys.AUTO_INDENT] = next.autoIndentEnabled
            prefs[Keys.SHOW_LINE_NUMBERS] = next.showLineNumbers
            prefs[Keys.SYNTAX_HIGHLIGHTING] = next.syntaxHighlighting
            prefs[Keys.WORD_WRAP] = next.wordWrap
            prefs[Keys.USER_NAME] = next.userName
            prefs[Keys.AVATAR_ID] = next.avatarId
            prefs[Keys.SKILL_LEVEL] = next.skillLevel
            prefs[Keys.LEARNING_GOAL] = next.learningGoal
            prefs[Keys.DAILY_GOAL_MINUTES] = next.dailyGoalMinutes
            prefs[Keys.DAILY_GOAL_XP] = next.dailyGoalXp
            prefs[Keys.REMINDER_ENABLED] = next.reminderEnabled
            prefs[Keys.REMINDER_HOUR] = next.reminderHour
            prefs[Keys.REMINDER_MINUTE] = next.reminderMinute
            prefs[Keys.EXPLANATION_DEPTH] = next.explanationDepth
            prefs[Keys.HINT_DIFFICULTY] = next.hintDifficulty
            prefs[Keys.AUTO_ADVANCE_LESSONS] = next.autoAdvanceLessons
            prefs[Keys.SHOW_EXAMPLES] = next.showExamples
            prefs[Keys.PRACTICE_DIFFICULTY] = next.practiceDifficulty
            prefs[Keys.VOICE_ENABLED] = next.voiceEnabled
            prefs[Keys.AUTO_PLAY_SPEECH] = next.autoPlaySpeech
            prefs[Keys.SPEECH_SPEED] = next.speechSpeed
            prefs[Keys.SPEECH_PITCH] = next.speechPitch
            prefs[Keys.VOICE_LANGUAGE] = next.voiceLanguage
            prefs[Keys.SELECTED_STT_MODEL_ID] = next.selectedSttModelId
            prefs[Keys.SELECTED_TTS_MODEL_ID] = next.selectedTtsModelId
            prefs[Keys.PUSH_TO_TALK] = next.pushToTalk
            prefs[Keys.CONTINUOUS_VOICE_MODE] = next.continuousVoiceMode
            prefs[Keys.AUTO_STOP_AFTER_SILENCE] = next.autoStopAfterSilence
            prefs[Keys.INTERRUPT_AI_ENABLED] = next.interruptAiEnabled
            prefs[Keys.SPOKEN_ANSWER_LENGTH] = next.spokenAnswerLength
            prefs[Keys.USE_SYSTEM_VOICE_FALLBACK] = next.useSystemVoiceFallback
            prefs[Keys.RESPONSE_LENGTH] = next.responseLength
            prefs[Keys.AI_PERSONALIZATION] = next.aiPersonalization
            prefs[Keys.PROACTIVE_SUGGESTIONS] = next.proactiveSuggestions
            prefs[Keys.THEME_MODE] = next.themeMode
            prefs[Keys.ACCENT_COLOR_KEY] = next.accentColorKey
            prefs[Keys.TEXT_SCALE] = next.textScale
            prefs[Keys.MISSION_REMINDERS] = next.missionRemindersEnabled
            prefs[Keys.STREAK_REMINDERS] = next.streakRemindersEnabled
            prefs[Keys.ONBOARDING_COMPLETED] = next.onboardingCompleted
            prefs[Keys.UNLOCK_VOICE_DISMISSED] = next.unlockVoiceBannerDismissed
        }
    }

    suspend fun setSelectedModel(modelId: String?, modelName: String?) {
        context.pyMentorDataStore.edit { prefs ->
            if (modelId == null) prefs.remove(Keys.SELECTED_MODEL_ID) else prefs[Keys.SELECTED_MODEL_ID] = modelId
            if (modelName == null) prefs.remove(Keys.SELECTED_MODEL_NAME) else prefs[Keys.SELECTED_MODEL_NAME] = modelName
        }
    }

    suspend fun setAutoPairEnabled(enabled: Boolean) {
        context.pyMentorDataStore.edit { prefs -> prefs[Keys.AUTO_PAIR] = enabled }
    }

    suspend fun setLastOpenedProjectAndFile(projectId: String, filePath: String) {
        context.pyMentorDataStore.edit { prefs ->
            prefs[Keys.LAST_PROJECT_ID] = projectId
            prefs[Keys.LAST_FILE_PATH] = filePath
        }
    }

    suspend fun setPreferredTutorMode(modeName: String) {
        context.pyMentorDataStore.edit { prefs -> prefs[Keys.PREFERRED_TUTOR_MODE] = modeName }
    }

    suspend fun setActiveTaskId(taskId: String) {
        context.pyMentorDataStore.edit { prefs -> prefs[Keys.ACTIVE_TASK_ID] = taskId }
    }

    suspend fun setCurrentLessonId(lessonId: String) {
        context.pyMentorDataStore.edit { prefs ->
            if (prefs[Keys.CURRENT_LESSON_ID] != lessonId) {
                prefs[Keys.CURRENT_LESSON_ID] = lessonId
                prefs[Keys.CURRENT_LESSON_STEP] = 0
            }
        }
    }

    suspend fun setCurrentLessonStep(lessonId: String, stepIndex: Int) {
        context.pyMentorDataStore.edit { prefs ->
            prefs[Keys.CURRENT_LESSON_ID] = lessonId
            prefs[Keys.CURRENT_LESSON_STEP] = stepIndex.coerceIn(0, 4)
        }
    }

    suspend fun markLessonCompleted(lessonId: String, nextLessonId: String?) {
        context.pyMentorDataStore.edit { prefs ->
            val current = prefs[Keys.COMPLETED_LESSONS] ?: emptySet()
            prefs[Keys.COMPLETED_LESSONS] = current + lessonId
            if (nextLessonId != null) {
                prefs[Keys.CURRENT_LESSON_ID] = nextLessonId
                prefs[Keys.CURRENT_LESSON_STEP] = 0
            }
        }
    }

    suspend fun clearLearningProgress() {
        context.pyMentorDataStore.edit { prefs ->
            prefs[Keys.COMPLETED_LESSONS] = emptySet()
            prefs[Keys.CURRENT_LESSON_ID] = "L01"
            prefs[Keys.CURRENT_LESSON_STEP] = 0
            prefs.remove(Keys.ACTIVE_TASK_ID)
        }
    }
}
