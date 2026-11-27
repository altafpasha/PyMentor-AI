package com.pymentor.ai.core.storage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.pyMentorDataStore: DataStore<Preferences> by preferencesDataStore(name = "pymentor_prefs")

data class UserPreferencesSnapshot(
    val autoPairEnabled: Boolean = true,
    val editorFontSizeSp: Int = 14,
    val tabSize: Int = 4,
    val autoIndentEnabled: Boolean = true,
    val selectedModelId: String? = null,
    val selectedModelName: String? = null,
    val lastOpenedProjectId: String = "default",
    val lastOpenedFilePath: String = "main.py",
    val preferredTutorMode: String = "LEARN",
    val activeTaskId: String? = null,
    val currentLessonId: String = "L01",
    val completedLessonIds: Set<String> = emptySet()
)

class UserPreferencesStore(private val context: Context) {

    private object Keys {
        val AUTO_PAIR = booleanPreferencesKey("auto_pair_enabled")
        val FONT_SIZE = intPreferencesKey("editor_font_size_sp")
        val TAB_SIZE = intPreferencesKey("tab_size")
        val AUTO_INDENT = booleanPreferencesKey("auto_indent_enabled")
        val SELECTED_MODEL_ID = stringPreferencesKey("selected_model_id")
        val SELECTED_MODEL_NAME = stringPreferencesKey("selected_model_name")
        val LAST_PROJECT_ID = stringPreferencesKey("last_opened_project_id")
        val LAST_FILE_PATH = stringPreferencesKey("last_opened_file_path")
        val PREFERRED_TUTOR_MODE = stringPreferencesKey("preferred_tutor_mode")
        val ACTIVE_TASK_ID = stringPreferencesKey("active_task_id")
        val CURRENT_LESSON_ID = stringPreferencesKey("current_lesson_id")
        val COMPLETED_LESSONS = stringSetPreferencesKey("completed_lesson_ids")
    }

    val preferencesFlow: Flow<UserPreferencesSnapshot> = context.pyMentorDataStore.data.map { prefs ->
        UserPreferencesSnapshot(
            autoPairEnabled = prefs[Keys.AUTO_PAIR] ?: true,
            editorFontSizeSp = prefs[Keys.FONT_SIZE] ?: 14,
            tabSize = prefs[Keys.TAB_SIZE] ?: 4,
            autoIndentEnabled = prefs[Keys.AUTO_INDENT] ?: true,
            selectedModelId = prefs[Keys.SELECTED_MODEL_ID],
            selectedModelName = prefs[Keys.SELECTED_MODEL_NAME],
            lastOpenedProjectId = prefs[Keys.LAST_PROJECT_ID] ?: "default",
            lastOpenedFilePath = prefs[Keys.LAST_FILE_PATH] ?: "main.py",
            preferredTutorMode = prefs[Keys.PREFERRED_TUTOR_MODE] ?: "LEARN",
            activeTaskId = prefs[Keys.ACTIVE_TASK_ID],
            currentLessonId = prefs[Keys.CURRENT_LESSON_ID] ?: "L01",
            completedLessonIds = prefs[Keys.COMPLETED_LESSONS] ?: emptySet()
        )
    }

    suspend fun getSnapshot(): UserPreferencesSnapshot = preferencesFlow.first()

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
        context.pyMentorDataStore.edit { prefs -> prefs[Keys.CURRENT_LESSON_ID] = lessonId }
    }

    suspend fun markLessonCompleted(lessonId: String, nextLessonId: String?) {
        context.pyMentorDataStore.edit { prefs ->
            val current = prefs[Keys.COMPLETED_LESSONS] ?: emptySet()
            prefs[Keys.COMPLETED_LESSONS] = current + lessonId
            if (nextLessonId != null) {
                prefs[Keys.CURRENT_LESSON_ID] = nextLessonId
            }
        }
    }
}
