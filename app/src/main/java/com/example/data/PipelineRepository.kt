package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

class PipelineRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun requireDisplayName(): String =
        auth.currentUser?.displayName?.trim()?.take(80)?.ifBlank { null }
            ?: auth.currentUser?.email?.substringBefore("@")?.take(80)?.ifBlank { null }
            ?: "Teammate"

    fun observeProjects(uid: String): Flow<List<Project>> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "projects"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Project::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeProject(projectId: String, uid: String): Flow<Project?> = flow {
        require(projectId.isNotBlank() && uid.isNotBlank()) { "Project ID and UID must not be blank" }
        val path = "projects/$projectId"
        emitAll(
            db.collection("projects").document(projectId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        Project::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeGates(projectId: String, uid: String): Flow<List<Gate>> = flow {
        require(projectId.isNotBlank() && uid.isNotBlank())
        val path = "projects/$projectId/gates"
        emitAll(
            db.collection("projects").document(projectId).collection("gates")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Gate::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.gateIndex }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeLogs(projectId: String, uid: String): Flow<List<ProjectLog>> = flow {
        require(projectId.isNotBlank() && uid.isNotBlank())
        val path = "projects/$projectId/logs"
        emitAll(
            db.collection("projects").document(projectId).collection("logs")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ProjectLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeHandoffs(projectId: String, uid: String): Flow<List<HandoffSnapshot>> = flow {
        require(projectId.isNotBlank() && uid.isNotBlank())
        val path = "projects/$projectId/handoffs"
        emitAll(
            db.collection("projects").document(projectId).collection("handoffs")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        HandoffSnapshot::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun createProjectWithIntake(
        name: String,
        projectType: ProjectType,
        location: String,
        budget: String,
        timeline: String,
        builder: String
    ): Result<String> {
        var docPath = "projects"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(80)
            val cleanLocation = location.trim().take(120)
            val cleanBudget = budget.trim().take(60)
            val cleanTimeline = timeline.trim().take(60)
            val cleanBuilder = builder.trim().take(80)

            require(cleanName.isNotEmpty()) { "Project name is required" }
            require(cleanLocation.isNotEmpty()) { "Location or target market is required" }
            require(cleanBudget.isNotEmpty()) { "Budget is required" }
            require(cleanTimeline.isNotEmpty()) { "Timeline is required" }
            require(cleanBuilder.isNotEmpty()) { "Builder or team info is required" }

            val projectRef = db.collection("projects").document()
            val projectId = projectRef.id
            docPath = projectRef.path

            val displayName = requireDisplayName()
            val batch = db.batch()

            val projectPayload = mapOf(
                "name" to cleanName,
                "projectType" to projectType.key,
                "location" to cleanLocation,
                "budget" to cleanBudget,
                "timeline" to cleanTimeline,
                "builder" to cleanBuilder,
                "currentGate" to 1,
                "status" to ProjectStatus.ACTIVE.key,
                "ownerId" to uid,
                "memberUids" to listOf(uid),
                "memberNames" to mapOf(uid to displayName),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(projectRef, projectPayload)

            val blueprints = GateTemplates.blueprintsFor(projectType)
            for (bp in blueprints) {
                val gateRef = projectRef.collection("gates").document("gate_${bp.gateIndex}")
                val deliverables = bp.defaultDeliverables.mapIndexed { idx, title ->
                    DeliverableItem(
                        id = "d_${bp.gateIndex}_${idx + 1}",
                        title = title.take(100),
                        done = false,
                        notes = "",
                        updatedBy = ""
                    ).toMap()
                }
                val gatePayload = mapOf(
                    "projectId" to projectId,
                    "ownerId" to uid,
                    "gateIndex" to bp.gateIndex,
                    "title" to bp.title.take(60),
                    "exitRule" to bp.exitRule.take(200),
                    "deliverables" to deliverables,
                    "memberUids" to listOf(uid),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(gateRef, gatePayload)
            }

            batch.commit().await()
            Result.success(projectId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleDeliverable(
        projectId: String,
        gate: Gate,
        deliverableId: String,
        updatedNotes: String? = null
    ): Result<Unit> {
        val docPath = "projects/$projectId/gates/gate_${gate.gateIndex}"
        return try {
            requireUserId()
            require(projectId.isNotBlank() && deliverableId.isNotBlank())
            val actor = requireDisplayName()
            val updatedList = gate.deliverables.map { item ->
                if (item.id == deliverableId) {
                    val nextDone = if (updatedNotes != null) item.done else !item.done
                    item.copy(
                        done = nextDone,
                        notes = (updatedNotes ?: item.notes).trim().take(240),
                        updatedBy = actor
                    )
                } else item
            }

            db.collection("projects").document(projectId)
                .collection("gates").document("gate_${gate.gateIndex}")
                .update(
                    mapOf(
                        "deliverables" to updatedList.map { it.toMap() },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addDeliverable(
        projectId: String,
        gate: Gate,
        title: String
    ): Result<Unit> {
        val docPath = "projects/$projectId/gates/gate_${gate.gateIndex}"
        return try {
            requireUserId()
            val cleanTitle = title.trim().take(100)
            require(cleanTitle.isNotEmpty()) { "Deliverable title is required" }
            require(gate.deliverables.size < 15) { "Maximum 15 deliverables per gate" }
            val actor = requireDisplayName()
            val newItem = DeliverableItem(
                id = "d_${gate.gateIndex}_${System.currentTimeMillis()}",
                title = cleanTitle,
                done = false,
                notes = "",
                updatedBy = actor
            )
            val updatedList = gate.deliverables + newItem
            db.collection("projects").document(projectId)
                .collection("gates").document("gate_${gate.gateIndex}")
                .update(
                    mapOf(
                        "deliverables" to updatedList.map { it.toMap() },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun advanceGate(project: Project, gate: Gate): Result<Unit> {
        val docPath = "projects/${project.id}"
        return try {
            val uid = requireUserId()
            require(project.statusEnum() != ProjectStatus.COMPLETED) { "Project is already completed" }
            val audit = GateTemplates.auditGate(gate)
            require(audit.passed) {
                "Gate ${gate.gateIndex} incomplete: ${audit.missingDeliverables.joinToString { it.title }}"
            }
            val nextGate = (project.currentGate + 1).coerceAtMost(5)
            val nextStatus = if (project.currentGate >= 5) {
                ProjectStatus.COMPLETED.key
            } else {
                ProjectStatus.ACTIVE.key
            }
            val actor = requireDisplayName()

            val batch = db.batch()
            val projRef = db.collection("projects").document(project.id)
            batch.update(
                projRef,
                mapOf(
                    "currentGate" to nextGate,
                    "status" to nextStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val logRef = projRef.collection("logs").document()
            val logTitle = if (project.currentGate >= 5) {
                "Gate 5 passed — Project completed"
            } else {
                "Advanced from Gate ${project.currentGate} to Gate $nextGate"
            }
            batch.set(
                logRef,
                mapOf(
                    "projectId" to project.id,
                    "ownerId" to project.ownerId,
                    "gateIndex" to project.currentGate,
                    "kind" to LogKind.DECISION.key,
                    "title" to logTitle,
                    "detail" to "All ${audit.totalCount} exit deliverables verified by $actor.",
                    "authorUid" to uid,
                    "authorName" to actor,
                    "memberUids" to project.memberUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addLog(
        project: Project,
        gateIndex: Int,
        kind: LogKind,
        title: String,
        detail: String
    ): Result<Unit> {
        val docPath = "projects/${project.id}/logs"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            val cleanDetail = detail.trim().take(1500)
            require(cleanTitle.isNotEmpty()) { "Title is required" }
            require(gateIndex in 1..5) { "Gate index must be 1..5" }

            val actor = requireDisplayName()
            db.collection("projects").document(project.id).collection("logs").document()
                .set(
                    mapOf(
                        "projectId" to project.id,
                        "ownerId" to project.ownerId,
                        "gateIndex" to gateIndex,
                        "kind" to kind.key,
                        "title" to cleanTitle,
                        "detail" to cleanDetail,
                        "authorUid" to uid,
                        "authorName" to actor,
                        "memberUids" to project.memberUids,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncMemberUidsOnLogsAndHandoffs(
        project: Project,
        logs: List<ProjectLog>,
        handoffs: List<HandoffSnapshot>
    ): Result<Unit> {
        val docPath = "projects/${project.id}"
        return try {
            val uid = requireUserId()
            if (uid !in project.memberUids) return Result.success(Unit)
            val targetMembers = project.memberUids
            val staleLogs = logs.filter { it.memberUids != targetMembers && uid in it.memberUids }
            val staleHandoffs = handoffs.filter { it.memberUids != targetMembers && uid in it.memberUids }
            if (staleLogs.isEmpty() && staleHandoffs.isEmpty()) return Result.success(Unit)

            val batch = db.batch()
            val projRef = db.collection("projects").document(project.id)
            staleLogs.take(100).forEach { log ->
                batch.update(
                    projRef.collection("logs").document(log.id),
                    mapOf(
                        "memberUids" to targetMembers,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            staleHandoffs.take(100).forEach { handoff ->
                batch.update(
                    projRef.collection("handoffs").document(handoff.id),
                    mapOf("memberUids" to targetMembers)
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createInviteCode(project: Project): Result<String> {
        var docPath = "invites"
        return try {
            val uid = requireUserId()
            require(uid == project.ownerId) { "Only the project owner can generate invite codes" }
            val code = generateInviteCode()
            docPath = "invites/$code"
            db.collection("invites").document(code)
                .set(
                    mapOf(
                        "projectId" to project.id,
                        "projectName" to project.name.take(80),
                        "ownerId" to uid,
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinProjectByInvite(rawCode: String): Result<String> {
        val code = rawCode.trim().uppercase()
        var docPath = "invites/$code"
        return try {
            val uid = requireUserId()
            require(code.length >= 6 && code.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) {
                "Enter a valid 6+ character invite code"
            }
            val inviteSnap = db.collection("invites").document(code).get().await()
            val invite = inviteSnap.toObject(
                Invite::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: throw IllegalStateException("Invite code not found")

            require(invite.active) { "This invite code is no longer active" }
            val projectId = invite.projectId
            docPath = "projects/$projectId"
            val actorName = requireDisplayName()

            val batch = db.batch()
            val projRef = db.collection("projects").document(projectId)
            batch.update(
                projRef,
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "memberNames.$uid" to actorName,
                    "lastInviteCode" to code,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            for (gateIdx in 1..5) {
                batch.update(
                    projRef.collection("gates").document("gate_$gateIdx"),
                    mapOf(
                        "memberUids" to FieldValue.arrayUnion(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(projectId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveHandoffSnapshot(
        project: Project,
        gates: List<Gate>,
        logs: List<ProjectLog>,
        nextAction: String
    ): Result<String> {
        val docPath = "projects/${project.id}/handoffs"
        return try {
            val uid = requireUserId()
            val actor = requireDisplayName()
            val cleanNext = nextAction.trim().take(300)
                .ifBlank { "Audit current gate deliverables and confirm exit criteria." }
            val summary = GateTemplates.buildHandoffBlock(project, gates, logs, cleanNext)
            db.collection("projects").document(project.id).collection("handoffs").document()
                .set(
                    mapOf(
                        "projectId" to project.id,
                        "ownerId" to project.ownerId,
                        "gateIndex" to project.currentGate,
                        "summaryText" to summary,
                        "nextAction" to cleanNext,
                        "createdByUid" to uid,
                        "createdByName" to actor,
                        "memberUids" to project.memberUids,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(summary)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProject(projectId: String): Result<Unit> {
        val docPath = "projects/$projectId"
        return try {
            val uid = requireUserId()
            val projRef = db.collection("projects").document(projectId)
            val gates = projRef.collection("gates").whereArrayContains("memberUids", uid).get().await()
            val logs = projRef.collection("logs").whereArrayContains("memberUids", uid).get().await()
            val handoffs = projRef.collection("handoffs").whereArrayContains("memberUids", uid).get().await()

            val batch = db.batch()
            gates.documents.forEach { batch.delete(it.reference) }
            logs.documents.forEach { batch.delete(it.reference) }
            handoffs.documents.forEach { batch.delete(it.reference) }
            batch.delete(projRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        uid: String,
        operationType: OperationType,
        path: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    private fun generateInviteCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val random = SecureRandom()
        return buildString(8) {
            repeat(8) { append(chars[random.nextInt(chars.length)]) }
        }
    }
}
