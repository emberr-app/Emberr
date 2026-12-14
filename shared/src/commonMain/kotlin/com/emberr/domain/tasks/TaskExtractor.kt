package com.emberr.domain.tasks

interface TaskExtractor {
    fun extractTasks(transcript: String): List<ParsedTask>
}