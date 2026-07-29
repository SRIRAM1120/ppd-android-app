package com.example.siramapp.data

import android.content.Context
import android.net.Uri
import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.SetOptions
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The single Firebase boundary for user data. Every path is rooted at the authenticated UID.
 * Firestore's built-in persistence keeps pending writes while offline and replays idempotent
 * document sets when connectivity returns.
 */
class FirebaseService {
    private val app = FirebaseApp.getInstance()
    private val auth = FirebaseAuth.getInstance(app)
    private val db = FirebaseFirestore.getInstance(app)
    private val storage = FirebaseStorage.getInstance(app)
    private val analyzer = LocalDocumentAnalyzer()

    fun getCurrentUser() = auth.currentUser

    fun addAuthStateListener(onChanged: (String?) -> Unit): FirebaseAuth.AuthStateListener {
        val listener = FirebaseAuth.AuthStateListener { current ->
            val uid = current.currentUser?.uid
            Log.i(TAG, "Authentication state changed; projectId=${app.options.projectId}, uid=${uid ?: "signed-out"}")
            onChanged(uid)
        }
        auth.addAuthStateListener(listener)
        return listener
    }

    fun removeAuthStateListener(listener: FirebaseAuth.AuthStateListener) {
        auth.removeAuthStateListener(listener)
    }

    suspend fun login(email: String, password: String): Result<Unit> = runCatching {
        auth.signInWithEmailAndPassword(email.trim(), password).await()
    }

    suspend fun loginWithGoogle(idToken: String): Result<Unit> = runCatching {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        val user = auth.signInWithCredential(credential).await().user ?: error(NO_USER)
        db.collection(USERS).document(user.uid).set(
            mapOf(
                "id" to user.uid,
                "userId" to user.uid,
                "email" to user.email.orEmpty(),
                "fullName" to user.displayName.orEmpty(),
                "sourcePlatform" to ANDROID,
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        ).addOnFailureListener { error ->
            Log.e(TAG, "Google profile synchronization failed for uid=${user.uid}", error)
        }
    }

    suspend fun signUp(
        email: String,
        password: String,
        profile: UserProfile
    ): Result<Unit> = runCatching {
        val result = auth.createUserWithEmailAndPassword(email.trim(), password).await()
        val user = result.user ?: error(NO_USER)
        user.updateProfile(
            UserProfileChangeRequest.Builder().setDisplayName(profile.fullName.trim()).build()
        ).await()
        db.collection(USERS).document(user.uid).set(
            mapOf(
                "id" to user.uid,
                "userId" to user.uid,
                "email" to email.trim(),
                "fullName" to profile.fullName.trim(),
                "role" to profile.role.trim(),
                "organization" to profile.organization.trim(),
                "country" to profile.country.trim(),
                "emailAlerts" to profile.emailAlerts,
                "sourcePlatform" to ANDROID,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        ).await()
    }

    fun logout() = auth.signOut()

    suspend fun sendPasswordReset(email: String): Result<Unit> = runCatching {
        auth.sendPasswordResetEmail(normalizedAuthEmail(email)).await()
    }

    suspend fun sendPasswordReset(): Result<Unit> = runCatching {
        sendPasswordReset(requireUser().email ?: error("No email address is attached to this account."))
            .getOrThrow()
    }

    suspend fun getUserProfile(): Result<UserProfile> = runCatching {
        val user = requireUser()
        val profile = db.collection(USERS).document(user.uid).get().await()
        val settings = settings(user.uid).get().await()
        UserProfile(
            fullName = profile.getString("fullName").orEmpty().ifBlank { user.displayName.orEmpty() },
            role = profile.getString("role").orEmpty(),
            organization = profile.getString("organization").orEmpty(),
            country = profile.getString("country").orEmpty(),
            email = user.email.orEmpty(),
            emailAlerts = settings.getBoolean("emailAlerts")
                ?: profile.getBoolean("emailAlerts")
                ?: true
        )
    }

    suspend fun saveUserProfile(profile: UserProfile): Result<Unit> = runCatching {
        val user = requireUser()
        user.updateProfile(
            UserProfileChangeRequest.Builder().setDisplayName(profile.fullName.trim()).build()
        ).await()
        val common = mapOf(
            "id" to user.uid,
            "userId" to user.uid,
            "sourcePlatform" to ANDROID,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection(USERS).document(user.uid).set(
            common + mapOf(
                "fullName" to profile.fullName.trim(),
                "role" to profile.role.trim(),
                "organization" to profile.organization.trim(),
                "country" to profile.country.trim(),
                "email" to user.email.orEmpty()
            ),
            SetOptions.merge()
        ).await()
        settings(user.uid).set(
            common + mapOf(
                "id" to "preferences",
                "emailAlerts" to profile.emailAlerts
            ),
            SetOptions.merge()
        ).await()
        recordUsage(user.uid, "settings_updated", "preferences")
    }

    suspend fun getAnalyticsRuns(): Result<List<AnalyticsRun>> = runCatching {
        val user = requireUser()
        logRequest("GET", analyses(user.uid).path, user.uid)
        val nestedResult = runCatching { analyses(user.uid).get().await().documents }
        val sharedResult = runCatching { sharedRuns(user.uid).get().await().documents }
        if (nestedResult.isFailure && sharedResult.isFailure) {
            throw sharedResult.exceptionOrNull()
                ?: nestedResult.exceptionOrNull()
                ?: error("Firebase synchronization failed.")
        }
        val nested = nestedResult.getOrDefault(emptyList())
        val shared = sharedResult.getOrDefault(emptyList())
        (nested + shared)
            .map(::analyticsRunFrom)
            .distinctBy(AnalyticsRun::id)
            .sortedByDescending(AnalyticsRun::updatedAt)
    }

    /**
     * Registers the realtime source of truth. The caller must invoke remove() from DisposableEffect.
     */
    fun listenToAnalyses(
        onChanged: (List<AnalyticsRun>, Boolean) -> Unit,
        onError: (String) -> Unit
    ): ListenerRegistration {
        val user = auth.currentUser
        if (user == null) {
            onError(NO_USER)
            return ListenerRegistration { }
        }
        val nestedQuery = analyses(user.uid)
        val sharedQuery = sharedRuns(user.uid)
        val snapshots = mutableMapOf<String, List<DocumentSnapshot>>()
        val pendingWrites = mutableMapOf<String, Boolean>()
        val failedSources = mutableSetOf<String>()

        fun publish() {
            val runs = snapshots.values.flatten()
                .map(::analyticsRunFrom)
                // Prefer the shared web-compatible record when both paths contain the same run.
                .distinctBy(AnalyticsRun::id)
                .sortedByDescending(AnalyticsRun::updatedAt)
            onChanged(runs, pendingWrites.values.any { it })
        }

        fun listen(key: String, path: com.google.firebase.firestore.Query): ListenerRegistration {
            logRequest("LISTEN", path.toString(), user.uid)
            return path.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
                if (error != null) {
                    logFailure("LISTEN", key, user.uid, error)
                    failedSources += key
                    if (failedSources.size == 2) onError(firebaseMessage(error))
                    return@addSnapshotListener
                }
                failedSources -= key
                snapshots[key] = snapshot?.documents.orEmpty()
                pendingWrites[key] = snapshot?.metadata?.hasPendingWrites() == true
                publish()
            }
        }

        val sharedRegistration = listen("runs", sharedQuery)
        val nestedRegistration = listen(nestedQuery.path, nestedQuery)
        return ListenerRegistration {
            sharedRegistration.remove()
            nestedRegistration.remove()
        }
    }

    fun listenToUserProfile(
        onChanged: (UserProfile) -> Unit,
        onError: (String) -> Unit
    ): ListenerRegistration {
        val user = auth.currentUser ?: return missingUserListener(onError)
        val path = db.collection(USERS).document(user.uid)
        logRequest("LISTEN", path.path, user.uid)
        return path.addSnapshotListener { snapshot, error ->
            if (error != null) {
                logFailure("LISTEN", path.path, user.uid, error)
                onError(firebaseMessage(error))
                return@addSnapshotListener
            }
            val doc = snapshot ?: return@addSnapshotListener
            onChanged(
                UserProfile(
                    fullName = doc.getString("fullName").orEmpty().ifBlank { user.displayName.orEmpty() },
                    role = doc.getString("role").orEmpty(),
                    organization = doc.getString("organization").orEmpty(),
                    country = doc.getString("country").orEmpty(),
                    email = user.email.orEmpty(),
                    emailAlerts = doc.getBoolean("emailAlerts") ?: true
                )
            )
        }
    }

    fun listenToPreferences(
        onChanged: (Boolean) -> Unit,
        onError: (String) -> Unit
    ): ListenerRegistration {
        val user = auth.currentUser ?: return missingUserListener(onError)
        val path = settings(user.uid)
        logRequest("LISTEN", path.path, user.uid)
        return path.addSnapshotListener { snapshot, error ->
            if (error != null) {
                logFailure("LISTEN", path.path, user.uid, error)
                onError(firebaseMessage(error))
                return@addSnapshotListener
            }
            snapshot?.getBoolean("emailAlerts")?.let(onChanged)
        }
    }

    fun listenToDatasets(
        onChanged: (List<SyncedDataset>) -> Unit,
        onError: (String) -> Unit
    ): ListenerRegistration = listenToCollection("datasets", onError) { documents ->
        onChanged(documents.map { doc ->
            SyncedDataset(
                id = doc.getString("id") ?: doc.id,
                fileName = doc.getString("fileName").orEmpty(),
                contentType = doc.getString("contentType").orEmpty(),
                storagePath = doc.getString("storagePath").orEmpty(),
                status = doc.getString("syncStatus") ?: doc.getString("status").orEmpty(),
                updatedAt = timestampMillis(doc, "updatedAt", "createdAt")
            )
        }.sortedByDescending(SyncedDataset::updatedAt))
    }

    fun listenToUsage(
        onChanged: (List<UsageRecord>) -> Unit,
        onError: (String) -> Unit
    ): ListenerRegistration = listenToCollection("usage", onError) { documents ->
        onChanged(documents.map { doc ->
            UsageRecord(
                id = doc.getString("id") ?: doc.id,
                action = doc.getString("action").orEmpty(),
                targetId = doc.getString("targetId").orEmpty(),
                updatedAt = timestampMillis(doc, "updatedAt", "createdAt")
            )
        }.sortedByDescending(UsageRecord::updatedAt))
    }

    fun listenToReports(
        onChanged: (List<SyncedReport>) -> Unit,
        onError: (String) -> Unit
    ): ListenerRegistration = listenToCollection("reports", onError) { documents ->
        onChanged(documents.map { doc ->
            SyncedReport(
                id = doc.getString("id") ?: doc.id,
                analysisId = doc.getString("analysisId").orEmpty(),
                reportType = doc.getString("reportType")
                    ?: doc.getString("attribute")
                    ?: "Laboratory report",
                fileName = doc.getString("fileName").orEmpty(),
                storagePath = doc.getString("storagePath").orEmpty(),
                status = doc.getString("finalStatus")
                    ?: doc.getString("sourceStatus")
                    ?: doc.getString("syncStatus")
                    ?: doc.getString("status").orEmpty(),
                sourcePlatform = doc.getString("sourcePlatform").orEmpty(),
                updatedAt = timestampMillis(doc, "updatedAt", "createdAt", "analysisDate")
            )
        }.sortedByDescending(SyncedReport::updatedAt))
    }

    suspend fun getStorageDownloadUri(storagePath: String): Result<Uri> = runCatching {
        val user = requireUser()
        val requiredPrefix = "users/${user.uid}/"
        require(storagePath.startsWith(requiredPrefix)) { "The file is outside the signed-in user's storage path." }
        Log.i(TAG, "Storage GET; projectId=${app.options.projectId}, uid=${user.uid}, path=$storagePath")
        storage.reference.child(storagePath).downloadUrl.await()
    }.onFailure { error ->
        val uid = auth.currentUser?.uid ?: "signed-out"
        Log.e(TAG, "Storage GET failed; projectId=${app.options.projectId}, uid=$uid, path=$storagePath, code=${error::class.java.simpleName}, message=${error.message}", error)
    }

    suspend fun analyzeDocument(
        context: Context,
        document: SelectedDocument,
        analyte: String,
        organization: String,
        onProgress: (Int) -> Unit
    ): Result<AnalyticsRun> = runCatching {
        val user = requireUser()
        val uid = user.uid
        val datasetId = document.syncId
        val analysisId = "analysis-$datasetId"
        val safeName = safeFileName(document.fileName)
        val storagePath = "users/$uid/datasets/$datasetId/$safeName"

        onProgress(5)
        val parsed = analyzer.analyze(context, document) { progress ->
            onProgress(5 + (progress * 75 / 100))
        }

        onProgress(82)
        val uploadSucceeded = runCatching {
            uploadFile(document.uri, storagePath, document.contentType)
        }.onFailure { error ->
            // The structured analysis is useful on both clients even when the optional
            // original-file upload is unavailable. Do not block Firestore synchronization.
            Log.w(TAG, "Original file upload skipped; continuing structured sync", error)
        }.isSuccess
        val datasetPayload = commonRecord(uid, datasetId) + mapOf(
            "fileName" to safeName,
            "contentType" to document.contentType,
            "sizeBytes" to document.sizeBytes,
            "storagePath" to if (uploadSucceeded) storagePath else "",
            "syncStatus" to if (uploadSucceeded) "synced" else "metadata_only"
        )
        runCatching {
            datasets(uid).document(datasetId).set(datasetPayload, SetOptions.merge()).await()
            recordUsage(uid, "dataset_uploaded", datasetId)
        }.onFailure { error ->
            Log.w(TAG, "Optional dataset metadata synchronization skipped", error)
        }

        onProgress(90)
        val now = System.currentTimeMillis()
        val run = AnalyticsRun(
            id = analysisId,
            userId = uid,
            reportType = parsed.reportType.ifBlank {
                analyte.trim().ifBlank { "Laboratory Analysis" }
            },
            date = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(now)),
            createdAt = now,
            updatedAt = now,
            analysisSummary = parsed.summary,
            findings = parsed.findings,
            recommendations = parsed.recommendations,
            metrics = parsed.metrics,
            fileName = safeName
        )
        val payload = run.toFirestoreAnalysisMap() + commonRecord(uid, analysisId) + mapOf(
            "datasetId" to datasetId,
            "organization" to organization.trim(),
            "status" to "completed",
            "syncStatus" to "synced"
        )
        // The shared web path is the source of truth. A denied legacy nested path must
        // never roll back or prevent the cross-platform record.
        db.collection(RUNS).document(analysisId)
            .set(payload, SetOptions.merge())
            .await()
        runCatching {
            val webPayload = run.toWebAnalysisMap() + mapOf(
                "createdAt" to FieldValue.serverTimestamp()
            )
            analyses(uid).document(analysisId).set(webPayload, SetOptions.merge()).await()
            recordUsage(uid, "analysis_completed", analysisId)
        }.onFailure { error ->
            Log.w(TAG, "Legacy Android analysis mirror skipped", error)
        }
        onProgress(100)
        Log.i(TAG, "Synchronized analysis path=users/$uid/analyses/$analysisId")
        run
    }.recoverCatching { error ->
        Log.e(TAG, "Dataset/analysis synchronization failed; uid=${auth.currentUser?.uid ?: "none"}", error)
        if (error is DocumentAnalysisException) throw error
        throw DocumentAnalysisException(
            AnalysisFailureDetails(
                userMessage = firebaseMessage(error),
                technicalDetails = "uid=${auth.currentUser?.uid ?: "signed-out"}\n" +
                    "exception=${error::class.java.name}\nmessage=${error.message.orEmpty()}"
            ),
            error
        )
    }

    suspend fun uploadGeneratedReport(
        uri: Uri,
        run: AnalyticsRun,
        fileName: String
    ): Result<Unit> = runCatching {
        val user = requireUser()
        val reportId = "report-${run.id}"
        val safeName = safeFileName(fileName)
        val path = "users/${user.uid}/reports/$reportId/$safeName"
        uploadFile(uri, path, "application/pdf")
        reports(user.uid).document(reportId).set(
            commonRecord(user.uid, reportId) + mapOf(
                "analysisId" to run.id,
                "fileName" to safeName,
                "contentType" to "application/pdf",
                "storagePath" to path,
                "syncStatus" to "synced"
            ),
            SetOptions.merge()
        ).await()
        recordUsage(user.uid, "report_generated", reportId)
    }

    private suspend fun uploadFile(uri: Uri, path: String, contentType: String) {
        val metadata = StorageMetadata.Builder().setContentType(contentType).build()
        storage.reference.child(path).putFile(uri, metadata).await()
    }

    private suspend fun recordUsage(uid: String, action: String, targetId: String) {
        val id = "$action-$targetId"
        usage(uid).document(id).set(
            commonRecord(uid, id) + mapOf("action" to action, "targetId" to targetId),
            SetOptions.merge()
        ).await()
    }

    private fun analyticsRunFrom(doc: DocumentSnapshot): AnalyticsRun {
        val created = millis(doc.get("createdAt"))
        val updated = millis(doc.get("updatedAt")).takeIf { it > 0 } ?: created
        return AnalyticsRun(
            id = doc.getString("id") ?: doc.id,
            userId = doc.getString("userId").orEmpty(),
            reportType = doc.getString("reportType") ?: doc.getString("analyte") ?: "Laboratory Analysis",
            date = doc.getString("date").orEmpty().ifBlank {
                if (created > 0) SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
                    .format(Date(created)) else ""
            },
            createdAt = created,
            updatedAt = updated,
            sourcePlatform = doc.getString("sourcePlatform") ?: ANDROID,
            syncStatus = if (doc.metadata.hasPendingWrites()) "syncing" else "synced",
            analysisSummary = doc.getString("analysisSummary")
                ?: doc.getString("aiSummary")
                ?: doc.getString("summary")
                ?: "",
            findings = stringList(doc.get("findings") ?: doc.get("aiFindings")),
            recommendations = stringList(doc.get("recommendations")),
            metrics = metricsFrom(doc),
            analysisError = doc.getString("analysisError").orEmpty(),
            fileName = doc.getString("fileName")
                ?: doc.getString("documentName")
                ?: doc.getString("originalFileName")
                ?: ""
        )
    }

    private fun metricsFrom(doc: DocumentSnapshot): List<ExtractedMetric> {
        val metrics = doc.get("metrics")
        val map = metrics as? Map<*, *>
        if (map != null) return map.values.mapNotNull {
            extractedMetricFromFirestoreMap(it as? Map<*, *> ?: return@mapNotNull null)
        }
        val list = metrics as? List<*>
        if (list != null) return list.mapNotNull {
            extractedMetricFromFirestoreMap(it as? Map<*, *> ?: return@mapNotNull null)
        }
        return (doc.get("extractedMetrics") as? List<*>)?.mapNotNull {
            extractedMetricFromFirestoreMap(it as? Map<*, *> ?: return@mapNotNull null)
        }.orEmpty()
    }

    private fun commonRecord(uid: String, id: String): Map<String, Any> = mapOf(
        "id" to id,
        "userId" to uid,
        "sourcePlatform" to ANDROID,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun analyses(uid: String) = db.collection(USERS).document(uid).collection("analyses")
    private fun sharedRuns(uid: String) =
        db.collection(RUNS).whereEqualTo("userId", uid)
    private fun datasets(uid: String) = db.collection(USERS).document(uid).collection("datasets")
    private fun reports(uid: String) = db.collection(USERS).document(uid).collection("reports")
    private fun usage(uid: String) = db.collection(USERS).document(uid).collection("usage")
    private fun settings(uid: String) =
        db.collection(USERS).document(uid).collection("settings").document("preferences")

    private fun requireUser() = auth.currentUser ?: error(NO_USER)

    private fun firebaseMessage(error: Throwable): String = when {
        auth.currentUser == null -> NO_USER
        error is FirebaseFirestoreException &&
            error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "Firebase denied access. Publish the repository Firestore rules and try again."
        else -> error.localizedMessage ?: "Firebase synchronization failed. Please try again."
    }

    private fun safeFileName(name: String): String =
        name.substringAfterLast('/').replace(Regex("[^A-Za-z0-9._-]"), "_").take(120)
            .ifBlank { "document" }

    private fun millis(value: Any?): Long = when (value) {
        is Timestamp -> value.toDate().time
        is Number -> value.toLong()
        else -> 0L
    }

    private fun timestampMillis(doc: DocumentSnapshot, vararg fields: String): Long =
        fields.firstNotNullOfOrNull { field ->
            millis(doc.get(field)).takeIf { it > 0L }
        } ?: 0L

    private fun listenToCollection(
        collection: String,
        onError: (String) -> Unit,
        onChanged: (List<DocumentSnapshot>) -> Unit
    ): ListenerRegistration {
        val user = auth.currentUser ?: return missingUserListener(onError)
        val query = db.collection(USERS).document(user.uid).collection(collection)
        logRequest("LISTEN", query.path, user.uid)
        return query.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            if (error != null) {
                logFailure("LISTEN", query.path, user.uid, error)
                onError(firebaseMessage(error))
                return@addSnapshotListener
            }
            onChanged(snapshot?.documents.orEmpty())
        }
    }

    private fun missingUserListener(onError: (String) -> Unit): ListenerRegistration {
        onError(NO_USER)
        return ListenerRegistration { }
    }

    private fun logRequest(operation: String, path: String, uid: String) {
        Log.i(TAG, "$operation; projectId=${app.options.projectId}, uid=$uid, path=$path")
    }

    private fun logFailure(
        operation: String,
        path: String,
        uid: String,
        error: FirebaseFirestoreException
    ) {
        Log.e(
            TAG,
            "$operation failed; projectId=${app.options.projectId}, uid=$uid, path=$path, code=${error.code}, message=${error.message}",
            error
        )
    }

    private fun stringList(value: Any?): List<String> =
        (value as? List<*>)?.mapNotNull { it as? String }.orEmpty()

    private companion object {
        const val TAG = "BiasLabFirebase"
        const val USERS = "users"
        const val RUNS = "runs"
        const val ANDROID = "android"
        const val NO_USER = "Please sign in before using this feature."
    }
}

internal fun normalizedAuthEmail(email: String): String {
    val normalized = email.trim()
    require(normalized.isNotBlank()) { "Enter your email address first." }
    require('@' in normalized && '.' in normalized.substringAfter('@', "")) {
        "Enter a valid email address."
    }
    return normalized
}
