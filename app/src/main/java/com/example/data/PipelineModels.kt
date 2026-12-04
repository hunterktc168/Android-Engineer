package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ProjectType(val key: String, val label: String) {
    APP("app", "App"),
    VILLA("villa", "Villa"),
    STARTUP("startup", "Startup"),
    CUSTOM("custom", "Custom");

    companion object {
        fun fromKey(raw: String?): ProjectType =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: CUSTOM
    }
}

enum class ProjectStatus(val key: String, val label: String) {
    ACTIVE("active", "Active"),
    PAUSED("paused", "Paused"),
    COMPLETED("completed", "Completed");

    companion object {
        fun fromKey(raw: String?): ProjectStatus =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: ACTIVE
    }
}

enum class LogKind(val key: String, val label: String) {
    DECISION("decision", "Decision"),
    ASSUMPTION("assumption", "Assumption"),
    QUESTION("question", "Open Question"),
    CHANGE("change", "Change Rebuild");

    companion object {
        fun fromKey(raw: String?): LogKind =
            entries.firstOrNull { it.key.equals(raw, ignoreCase = true) } ?: DECISION
    }
}

@Keep
@IgnoreExtraProperties
data class Project(
    @DocumentId val id: String = "",
    val name: String = "",
    val projectType: String = ProjectType.APP.key,
    val location: String = "",
    val budget: String = "",
    val timeline: String = "",
    val builder: String = "",
    val currentGate: Int = 1,
    val status: String = ProjectStatus.ACTIVE.key,
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val memberNames: Map<String, String> = emptyMap(),
    val lastInviteCode: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun typeEnum(): ProjectType = ProjectType.fromKey(projectType)
    fun statusEnum(): ProjectStatus = ProjectStatus.fromKey(status)
}

@Keep
@IgnoreExtraProperties
data class DeliverableItem(
    val id: String = "",
    val title: String = "",
    val done: Boolean = false,
    val notes: String = "",
    val updatedBy: String = ""
) {
    fun toMap(): Map<String, Any> = mapOf(
        "id" to id,
        "title" to title,
        "done" to done,
        "notes" to notes,
        "updatedBy" to updatedBy
    )
}

@Keep
@IgnoreExtraProperties
data class Gate(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val ownerId: String = "",
    val gateIndex: Int = 1,
    val title: String = "",
    val exitRule: String = "",
    val deliverables: List<DeliverableItem> = emptyList(),
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProjectLog(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val ownerId: String = "",
    val gateIndex: Int = 1,
    val kind: String = LogKind.DECISION.key,
    val title: String = "",
    val detail: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun kindEnum(): LogKind = LogKind.fromKey(kind)
}

@Keep
@IgnoreExtraProperties
data class HandoffSnapshot(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val ownerId: String = "",
    val gateIndex: Int = 1,
    val summaryText: String = "",
    val nextAction: String = "",
    val createdByUid: String = "",
    val createdByName: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Invite(
    @DocumentId val id: String = "",
    val projectId: String = "",
    val projectName: String = "",
    val ownerId: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class GateAuditResult(
    val gateIndex: Int,
    val gateTitle: String,
    val passed: Boolean,
    val completedCount: Int,
    val totalCount: Int,
    val missingDeliverables: List<DeliverableItem>
)
