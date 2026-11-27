package com.pymentor.ai.voice.pipeline

enum class LocalVoiceCommand {
    OPEN_LEARN,
    OPEN_CODE,
    OPEN_TASKS,
    OPEN_HOME,
    STOP_SPEAKING,
    REPEAT_LAST,
    NEXT_LESSON,
    GO_BACK,
    EXPLAIN_LESSON
}

object LocalVoiceCommandRouter {

    fun match(transcript: String): LocalVoiceCommand? {
        val norm = transcript
            .trim()
            .lowercase()
            .replace(Regex("[.!?,]+$"), "")
            .replace(Regex("\\s+"), " ")

        if (norm.isEmpty()) return null

        return when (norm) {
            "open learn", "go to learn", "show lessons", "open lessons" -> LocalVoiceCommand.OPEN_LEARN
            "open code", "open ide", "open editor", "go to code" -> LocalVoiceCommand.OPEN_CODE
            "open tasks", "open exercises", "go to tasks" -> LocalVoiceCommand.OPEN_TASKS
            "open home", "go home", "go to home" -> LocalVoiceCommand.OPEN_HOME
            "stop speaking", "stop talking", "be quiet", "quiet", "silence" -> LocalVoiceCommand.STOP_SPEAKING
            "repeat that", "say that again", "repeat", "repeat please" -> LocalVoiceCommand.REPEAT_LAST
            "next lesson", "go to next lesson" -> LocalVoiceCommand.NEXT_LESSON
            "go back", "back" -> LocalVoiceCommand.GO_BACK
            "explain my lesson", "explain this lesson" -> LocalVoiceCommand.EXPLAIN_LESSON
            else -> null
        }
    }
}
