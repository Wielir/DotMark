package ru.dotmark.app.domain

import ru.dotmark.app.data.api.DiaryEvent

data class EventDiffResult(
    val shouldSeedOnly: Boolean,
    val newEvents: List<DiaryEvent>
)

object NotificationDiff {
    fun computeNewEvents(existingSeenKeys: Set<String>, fetchedEvents: List<DiaryEvent>): EventDiffResult {
        if (existingSeenKeys.isEmpty()) {
            return EventDiffResult(shouldSeedOnly = true, newEvents = emptyList())
        }
        val unseen = fetchedEvents.filter { it.key !in existingSeenKeys }
        return EventDiffResult(shouldSeedOnly = false, newEvents = unseen)
    }
}
