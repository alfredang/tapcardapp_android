package com.tertiaryinfotech.tapcard.model

import kotlinx.serialization.Serializable

/**
 * A to-do — the Android twin of the web CRM's Task model, synced to the
 * backend. The Planner shows tasks as **Opportunities**: what to pursue, with
 * whom ([contactId]), how important ([priority]) and under which topics
 * ([tags], comma-separated).
 *
 * [priority] and [tags] are nullable on the wire: older servers and older
 * rows leave them out or send null, which reads as MEDIUM / no tags.
 */
@Serializable
data class Task(
    val id: String = "",
    val title: String = "",
    val type: String = "FOLLOW_UP", // FOLLOW_UP | REMINDER | MEETING
    val status: String = "TODO",    // TODO | IN_PROGRESS | DONE
    val dueAt: String? = null,      // ISO-8601 instant, or null
    val contactId: String? = null,
    val priority: String? = null,   // LOW | MEDIUM | HIGH
    val tags: String? = null,       // "Training, Copilot"
    val createdAt: String = "",
) {
    val isDone: Boolean get() = status == "DONE"

    /** HIGH, MEDIUM or LOW; anything else reads as MEDIUM. */
    val priorityLevel: String
        get() = priority?.trim()?.uppercase()?.takeIf { it in Opportunities.priorities } ?: "MEDIUM"

    val tagList: List<String> get() = ContactTags.parse(tags.orEmpty())

    fun withTags(list: List<String>): Task = copy(tags = ContactTags.join(list))

    fun hasTag(tag: String): Boolean = tagList.any { it.equals(tag, ignoreCase = true) }
}

/** Opportunity helpers shared by the Planner and the contact form. */
object Opportunities {
    val priorities = listOf("HIGH", "MEDIUM", "LOW")

    /** Topic tags offered before any are in use (same as iOS `CRMTask.defaultTags`). */
    val defaultTags = listOf("Training", "Project", "Proposal", "Consulting", "Partnership")

    fun priorityLabel(p: String): String = p.lowercase().replaceFirstChar(Char::uppercase)

    private fun rank(p: String) = when (p) {
        "HIGH" -> 0
        "MEDIUM" -> 1
        else -> 2
    }

    /** Open first, then priority (high first), then due soonest (none last), then newest. */
    fun sorted(tasks: List<Task>): List<Task> = tasks.sortedWith(
        compareBy<Task>({ it.isDone }, { rank(it.priorityLevel) }, { it.dueAt.isNullOrBlank() }, { it.dueAt.orEmpty() })
            .thenByDescending { it.createdAt },
    )

    /** The default tags plus every tag used on an opportunity, without repeats (case ignored). */
    fun tags(tasks: List<Task>): List<String> {
        val out = mutableListOf<String>()
        (defaultTags + tasks.flatMap { it.tagList }).forEach { t ->
            if (out.none { it.equals(t, ignoreCase = true) }) out += t
        }
        return out
    }
}

/** Task type options offered in the editor. */
val TaskTypes = listOf("FOLLOW_UP", "REMINDER", "MEETING")

/** "FOLLOW_UP" -> "Follow up". */
fun taskTypeLabel(type: String): String =
    type.split("_").joinToString(" ") { it.lowercase().replaceFirstChar(Char::uppercase) }
