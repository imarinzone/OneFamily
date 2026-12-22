package com.example.data.repository

import android.content.Context
import com.example.data.local.LocalAccountDataStore
import com.example.data.local.LocalAccountSessionManager
import com.example.data.model.CategoryBudget
import com.example.data.model.ExpenseTransaction
import com.example.data.model.FinancialAccount
import com.example.data.model.Household
import com.example.data.model.HouseholdCodeIndex
import com.example.data.model.RawSmsMessage
import com.example.data.model.UserProfile
import com.example.data.selfhost.SelfHostFirebaseProvider
import com.example.data.sms.ScannedRawSmsItem
import com.example.data.sms.SmsCandidate
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import com.ritesh.parser.core.TransactionType
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

class OneFamilyRepository(
    private val dbProvider: () -> FirebaseFirestore,
    private val allowLocalMode: Boolean = true
) {

    private var appContext: Context? = null

    fun getAppContext(): Context? = appContext

    constructor(db: FirebaseFirestore) : this({ db }, allowLocalMode = false)

    constructor(context: Context) : this({
        SelfHostFirebaseProvider.getFirestore(context.applicationContext)
    }, allowLocalMode = true) {
        appContext = context.applicationContext
        SelfHostFirebaseProvider.ensureInitialized(context.applicationContext)
        LocalAccountSessionManager.ensureInitialized(context.applicationContext)
        LocalAccountDataStore.ensureInitialized(context.applicationContext)
    }

    private val db: FirebaseFirestore
        get() = dbProvider()

    private val currentFirebaseUser
        get() = runCatching { SelfHostFirebaseProvider.getAuth(appContext).currentUser }.getOrNull()

    fun isLocalModePublic(userIdHint: String? = null): Boolean = isLocalMode(userIdHint)

    private fun isLocalMode(userIdHint: String? = null): Boolean {
        if (!allowLocalMode) return false
        if (userIdHint != null) {
            if (userIdHint.startsWith("local_user_")) return true
            if (currentFirebaseUser != null && currentFirebaseUser?.uid == userIdHint) return false
        }
        if (currentFirebaseUser != null) return false
        return LocalAccountSessionManager.getCurrentUser() != null
    }

    private fun requireLocalUserId(): String {
        return LocalAccountSessionManager.getCurrentUser()?.uid
            ?: throw IllegalStateException("No active local or Google user session.")
    }

    private fun requireUserId(): String {
        return currentFirebaseUser?.uid
            ?: LocalAccountSessionManager.getCurrentUser()?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    // --- USER PROFILE ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> {
        if (isLocalMode(userId)) {
            return LocalAccountDataStore.observeUserProfile(userId)
        }
        val path = "users/$userId"
        return db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.also {
                        LocalAccountDataStore.cacheRemoteUserProfile(it)
                    }
                } else {
                    null
                }
            }
            .catch { error ->
                logAndRethrow(error, OperationType.GET, path)
            }
    }

    suspend fun getUserProfileOnce(): UserProfile? {
        if (isLocalMode()) {
            val uid = LocalAccountSessionManager.getCurrentUser()?.uid ?: return null
            return LocalAccountDataStore.getUserProfileOnce(uid)
        }
        val uid = currentFirebaseUser?.uid ?: return null
        return runCatching {
            val snap = withTimeoutOrNull(4_000L) {
                db.collection("users").document(uid).get().await()
            }
            if (snap != null && snap.exists()) {
                snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.also {
                    LocalAccountDataStore.cacheRemoteUserProfile(it)
                }
            } else {
                LocalAccountDataStore.getUserProfileOnce(uid)
            }
        }.getOrNull() ?: LocalAccountDataStore.getUserProfileOnce(uid)
    }

    suspend fun getHouseholdOnce(householdId: String): Household? {
        if (householdId.isBlank()) return null
        if (isLocalMode() || householdId.startsWith("local_")) {
            return LocalAccountDataStore.getHouseholdOnce(householdId)
        }
        return runCatching {
            val snap = withTimeoutOrNull(4_000L) {
                db.collection("households").document(householdId).get().await()
            }
            if (snap != null && snap.exists()) {
                snap.toObject(Household::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.also {
                    LocalAccountDataStore.cacheRemoteHousehold(it, currentFirebaseUser?.uid)
                }
            } else {
                LocalAccountDataStore.getHouseholdOnce(householdId)
            }
        }.getOrNull() ?: LocalAccountDataStore.getHouseholdOnce(householdId)
    }

    suspend fun ensureUserProfile(
        displayName: String,
        email: String,
        photoUrl: String = ""
    ): Result<UserProfile> = runCatching {
        if (isLocalMode()) {
            val uid = requireLocalUserId()
            return@runCatching LocalAccountDataStore.ensureUserProfile(uid, displayName, email, photoUrl)
        }
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid)
        try {
            val existing = withTimeoutOrNull(4_000L) { docRef.get().await() }
            if (existing == null) {
                // Firestore read timed out (offline or degraded connectivity): return local fallback
                // immediately without wiping local state or blocking SMS sync.
                LocalAccountDataStore.ensureUserProfile(
                    uid = uid,
                    displayName = displayName.ifBlank { "Family Member" },
                    email = email,
                    photoUrl = photoUrl
                )
            } else if (existing.exists()) {
                val loaded = existing.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(id = uid, uid = uid, displayName = displayName, email = email)
                LocalAccountDataStore.cacheRemoteUserProfile(loaded)
                loaded
            } else {
                // Confirmed brand-new Firestore user document (first-time login or re-login after deletion)
                val wasReset = appContext?.let { ctx ->
                    LocalAccountSessionManager.prepareUserLoginAfterAuth(ctx, uid, email)
                } ?: false
                if (wasReset) {
                    LocalAccountDataStore.deleteAllUserData(uid, email)
                }
                val payload = mapOf(
                    "uid" to uid,
                    "email" to email.take(200),
                    "displayName" to displayName.ifBlank { "Family Member" }.take(100),
                    "photoUrl" to photoUrl.take(500),
                    "activeHouseholdId" to "",
                    "personalMonthlyBudget" to 0.0,
                    "currencySymbol" to "₹",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                // Enqueue write in Firestore persistence cache immediately; bound server ACK wait so UI/SMS sync never hangs offline
                val setTask = docRef.set(payload)
                withTimeoutOrNull(4_000L) { setTask.await() }
                LocalAccountDataStore.ensureUserProfile(
                    uid = uid,
                    displayName = displayName.ifBlank { "Family Member" },
                    email = email,
                    photoUrl = photoUrl
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            throw e
        }
    }

    suspend fun updatePersonalBudgetSettings(
        personalMonthlyBudget: Double,
        currencySymbol: String
    ): Result<Unit> = runCatching {
        if (isLocalMode()) {
            val uid = requireLocalUserId()
            LocalAccountDataStore.updatePersonalBudgetSettings(uid, personalMonthlyBudget, currencySymbol)
            return@runCatching
        }
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid)
        try {
            docRef.update(
                mapOf(
                    "personalMonthlyBudget" to personalMonthlyBudget.coerceAtLeast(0.0),
                    "currencySymbol" to currencySymbol.trim().ifBlank { "₹" }.take(10),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    suspend fun updatePreferredCurrency(
        currencySymbol: String,
        household: Household?
    ): Result<Unit> = runCatching {
        val cleanCurrency = currencySymbol.trim().ifBlank { "₹" }.take(10)
        if (isLocalMode()) {
            val uid = requireLocalUserId()
            LocalAccountDataStore.updatePreferredCurrency(uid, cleanCurrency, household)
            return@runCatching
        }
        val uid = requireUserId()
        val userDocRef = db.collection("users").document(uid)
        try {
            userDocRef.update(
                mapOf(
                    "currencySymbol" to cleanCurrency,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (household != null && household.id.isNotBlank()) {
                db.collection("households").document(household.id).update(
                    mapOf(
                        "currencySymbol" to cleanCurrency,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, userDocRef.path)
            throw e
        }
    }

    suspend fun updateUserDisplayName(
        newDisplayName: String,
        household: Household?
    ): Result<Unit> = runCatching {
        val cleanName = newDisplayName.trim().ifBlank {
            throw IllegalArgumentException("Name cannot be empty.")
        }.take(100)

        if (isLocalMode()) {
            val uid = requireLocalUserId()
            LocalAccountDataStore.updateUserDisplayName(uid, cleanName, household)
            return@runCatching
        }

        val uid = requireUserId()
        val userDocRef = db.collection("users").document(uid)
        try {
            userDocRef.update(
                mapOf(
                    "displayName" to cleanName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (household != null && household.id.isNotBlank()) {
                val updatedNames = household.memberNames.toMutableMap().apply {
                    put(uid, cleanName)
                }
                db.collection("households").document(household.id).update(
                    mapOf(
                        "memberNames" to updatedNames,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, userDocRef.path)
            throw e
        }
    }

    // --- HOUSEHOLD CREATION, LINKING & INVITES ---

    fun observeHousehold(householdId: String): Flow<Household?> {
        if (isLocalMode() || householdId.startsWith("local_")) {
            return LocalAccountDataStore.observeHousehold(householdId)
        }
        val path = "households/$householdId"
        return db.collection("households").document(householdId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(Household::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.also {
                        LocalAccountDataStore.cacheRemoteHousehold(it, currentFirebaseUser?.uid)
                    }
                } else {
                    null
                }
            }
            .catch { error ->
                logAndRethrow(error, OperationType.GET, path)
            }
    }

    fun observeEmailInvitedHouseholds(userEmail: String): Flow<List<Household>> {
        if (isLocalMode()) {
            return LocalAccountDataStore.observeEmailInvitedHouseholds(userEmail)
        }
        val normalizedEmail = userEmail.trim().lowercase()
        val path = "households"
        return db.collection("households")
            .whereArrayContains("invitedEmails", normalizedEmail)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Household::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logAndRethrow(error, OperationType.LIST, path)
            }
    }

    suspend fun createHousehold(
        name: String,
        monthlyBudgetLimit: Double,
        currencySymbol: String = "₹",
        userDisplayName: String,
        userEmail: String
    ): Result<Household> = runCatching {
        if (isLocalMode()) {
            val uid = requireLocalUserId()
            return@runCatching LocalAccountDataStore.createHousehold(
                uid = uid,
                name = name,
                monthlyBudgetLimit = monthlyBudgetLimit,
                currencySymbol = currencySymbol,
                userDisplayName = userDisplayName,
                userEmail = userEmail
            )
        }
        val uid = requireUserId()
        val joinCode = generateJoinCode()
        val householdRef = db.collection("households").document()
        val codeRef = db.collection("household_codes").document(joinCode)
        val userRef = db.collection("users").document(uid)

        val cleanName = name.trim().ifBlank { "Our Family Budget" }.take(100)
        val cleanUserName = userDisplayName.trim().ifBlank { "Member" }.take(100)
        val cleanEmail = userEmail.trim().lowercase().take(200)

        try {
            val householdPayload = mapOf(
                "name" to cleanName,
                "ownerUid" to uid,
                "joinCode" to joinCode,
                "memberUids" to listOf(uid),
                "memberNames" to mapOf(uid to cleanUserName),
                "memberEmails" to mapOf(uid to cleanEmail),
                "invitedEmails" to emptyList<String>(),
                "monthlyBudgetLimit" to monthlyBudgetLimit.coerceAtLeast(0.0),
                "currencySymbol" to currencySymbol.ifBlank { "₹" }.take(10),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            householdRef.set(householdPayload).await()

            val codePayload = mapOf(
                "joinCode" to joinCode,
                "householdId" to householdRef.id,
                "householdName" to cleanName,
                "ownerUid" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            codeRef.set(codePayload).await()

            userRef.update(
                mapOf(
                    "activeHouseholdId" to householdRef.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Household(
                id = householdRef.id,
                name = cleanName,
                ownerUid = uid,
                joinCode = joinCode,
                memberUids = listOf(uid),
                memberNames = mapOf(uid to cleanUserName),
                memberEmails = mapOf(uid to cleanEmail),
                monthlyBudgetLimit = monthlyBudgetLimit
            ).also { created ->
                LocalAccountDataStore.cacheRemoteHousehold(created, activeUid = uid)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, householdRef.path)
            throw e
        }
    }

    suspend fun joinHouseholdByCode(
        rawJoinCode: String,
        userDisplayName: String,
        userEmail: String
    ): Result<String> = runCatching {
        if (isLocalMode()) {
            val uid = requireLocalUserId()
            return@runCatching LocalAccountDataStore.joinHouseholdByCode(
                uid = uid,
                rawJoinCode = rawJoinCode,
                userDisplayName = userDisplayName,
                userEmail = userEmail
            )
        }
        val uid = requireUserId()
        val code = rawJoinCode.trim().uppercase()
        require(code.length in 4..12) { "Please enter a valid 6-character join code." }

        val codeRef = db.collection("household_codes").document(code)
        val codeSnap = try {
            codeRef.get().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, codeRef.path)
            throw e
        }

        if (!codeSnap.exists()) {
            throw IllegalArgumentException("No household found with code $code.")
        }

        val index = codeSnap.toObject(HouseholdCodeIndex::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?: throw IllegalArgumentException("Invalid household code record.")

        joinHouseholdById(
            householdId = index.householdId,
            userDisplayName = userDisplayName,
            userEmail = userEmail
        ).getOrThrow()
    }

    suspend fun joinHouseholdById(
        householdId: String,
        userDisplayName: String,
        userEmail: String
    ): Result<String> = runCatching {
        if (isLocalMode() || householdId.startsWith("local_")) {
            val uid = requireLocalUserId()
            return@runCatching LocalAccountDataStore.joinHouseholdById(
                uid = uid,
                householdId = householdId,
                userDisplayName = userDisplayName,
                userEmail = userEmail
            )
        }
        val uid = requireUserId()
        val householdRef = db.collection("households").document(householdId)
        try {
            val snap = householdRef.get().await()
            if (!snap.exists()) {
                throw IllegalArgumentException("Household no longer exists.")
            }
            val current = snap.toObject(Household::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: throw IllegalStateException("Could not parse household.")

            val updatedMembers = (current.memberUids + uid).distinct().take(20)
            val updatedNames = current.memberNames.toMutableMap().apply {
                put(uid, userDisplayName.ifBlank { "Family Member" }.take(100))
            }
            val normalizedEmail = userEmail.trim().lowercase()
            val updatedEmails = current.memberEmails.toMutableMap().apply {
                put(uid, normalizedEmail.take(200))
            }
            val updatedInvites = current.invitedEmails.filterNot { it.equals(normalizedEmail, ignoreCase = true) }

            if (uid !in current.memberUids) {
                householdRef.update(
                    mapOf(
                        "memberUids" to updatedMembers,
                        "memberNames" to updatedNames,
                        "memberEmails" to updatedEmails,
                        "invitedEmails" to updatedInvites,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            db.collection("users").document(uid).update(
                mapOf(
                    "activeHouseholdId" to householdId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            LocalAccountDataStore.cacheRemoteHousehold(
                household = current.copy(
                    memberUids = updatedMembers,
                    memberNames = updatedNames,
                    memberEmails = updatedEmails,
                    invitedEmails = updatedInvites
                ),
                activeUid = uid
            )

            householdId
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, householdRef.path)
            throw e
        }
    }

    suspend fun inviteMemberByEmail(
        household: Household,
        inviteeEmail: String
    ): Result<Unit> = runCatching {
        if (isLocalMode() || household.id.startsWith("local_")) {
            LocalAccountDataStore.inviteMemberByEmail(household, inviteeEmail)
            return@runCatching
        }
        requireUserId()
        val normalized = inviteeEmail.trim().lowercase()
        require(normalized.contains("@") && normalized.length <= 200) { "Enter a valid email address." }

        val updatedInvites = (household.invitedEmails + normalized).distinct().take(20)
        val docRef = db.collection("households").document(household.id)
        try {
            docRef.update(
                mapOf(
                    "invitedEmails" to updatedInvites,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    suspend fun clearActiveHouseholdId(): Result<Unit> = runCatching {
        if (isLocalMode()) {
            val uid = requireLocalUserId()
            LocalAccountDataStore.clearActiveHouseholdId(uid)
            return@runCatching
        }
        val uid = requireUserId()
        val userRef = db.collection("users").document(uid)
        try {
            userRef.update(
                mapOf(
                    "activeHouseholdId" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            LocalAccountDataStore.clearActiveHouseholdId(uid)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, userRef.path)
            throw e
        }
    }

    suspend fun leaveHousehold(household: Household): Result<Unit> = runCatching {
        if (isLocalMode() || household.id.startsWith("local_")) {
            val uid = requireLocalUserId()
            LocalAccountDataStore.leaveHousehold(uid, household.id)
            return@runCatching
        }
        val uid = requireUserId()
        val householdRef = db.collection("households").document(household.id)
        val userRef = db.collection("users").document(uid)
        try {
            val snap = householdRef.get().await()
            if (snap.exists()) {
                val current = snap.toObject(Household::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: household
                if (uid in current.memberUids) {
                    val remainingMembers = current.memberUids.filter { it.isNotBlank() && it != uid }
                    if (remainingMembers.isEmpty()) {
                        if (current.joinCode.isNotBlank() && current.ownerUid == uid) {
                            runCatching {
                                db.collection("household_codes").document(current.joinCode).delete().await()
                            }
                        }
                        if (current.ownerUid == uid) {
                            householdRef.delete().await()
                        }
                    } else {
                        val newOwnerUid = if (current.ownerUid == uid) remainingMembers.first() else current.ownerUid
                        if (current.ownerUid == uid && current.joinCode.isNotBlank()) {
                            runCatching {
                                db.collection("household_codes").document(current.joinCode).update(
                                    mapOf(
                                        "ownerUid" to newOwnerUid,
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                ).await()
                            }
                        }
                        val updatedNames = current.memberNames.filterKeys { it != uid }
                        val updatedEmails = current.memberEmails.filterKeys { it != uid }
                        val removedEmail = current.memberEmails[uid].orEmpty()
                        val updatedInvites = if (removedEmail.isNotBlank()) {
                            current.invitedEmails.filterNot { it.equals(removedEmail, ignoreCase = true) }
                        } else {
                            current.invitedEmails
                        }
                        householdRef.update(
                            mapOf(
                                "ownerUid" to newOwnerUid,
                                "memberUids" to remainingMembers,
                                "memberNames" to updatedNames,
                                "memberEmails" to updatedEmails,
                                "invitedEmails" to updatedInvites,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }
            userRef.update(
                mapOf(
                    "activeHouseholdId" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            LocalAccountDataStore.leaveHousehold(uid, household.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, householdRef.path)
            throw e
        }
    }

    suspend fun removeMemberFromHousehold(
        household: Household,
        targetUid: String
    ): Result<Unit> = runCatching {
        if (isLocalMode() || household.id.startsWith("local_")) {
            val uid = requireLocalUserId()
            LocalAccountDataStore.removeMemberFromHousehold(uid, household.id, targetUid)
            return@runCatching
        }
        val uid = requireUserId()
        val householdRef = db.collection("households").document(household.id)
        try {
            val snap = householdRef.get().await()
            if (!snap.exists()) {
                throw IllegalArgumentException("Household no longer exists.")
            }
            val current = snap.toObject(Household::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: throw IllegalStateException("Could not parse household.")

            require(current.ownerUid == uid) { "Only the family owner can remove members." }
            require(targetUid != uid) { "Use Leave Family to remove yourself." }
            require(targetUid in current.memberUids) { "Member is no longer in this family." }

            val remainingMembers = current.memberUids.filter { it.isNotBlank() && it != targetUid }
            require(remainingMembers.isNotEmpty()) { "At least one member must remain in the family." }

            val updatedNames = current.memberNames.filterKeys { it != targetUid }
            val updatedEmails = current.memberEmails.filterKeys { it != targetUid }
            val removedEmail = current.memberEmails[targetUid].orEmpty()
            val updatedInvites = if (removedEmail.isNotBlank()) {
                current.invitedEmails.filterNot { it.equals(removedEmail, ignoreCase = true) }
            } else {
                current.invitedEmails
            }

            householdRef.update(
                mapOf(
                    "memberUids" to remainingMembers,
                    "memberNames" to updatedNames,
                    "memberEmails" to updatedEmails,
                    "invitedEmails" to updatedInvites,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, householdRef.path)
            throw e
        }
    }

    suspend fun updateHouseholdSettings(
        householdId: String,
        name: String,
        monthlyBudgetLimit: Double,
        currencySymbol: String? = null
    ): Result<Unit> = runCatching {
        if (isLocalMode() || householdId.startsWith("local_")) {
            LocalAccountDataStore.updateHouseholdSettings(householdId, name, monthlyBudgetLimit, currencySymbol)
            return@runCatching
        }
        requireUserId()
        val docRef = db.collection("households").document(householdId)
        try {
            val updates = mutableMapOf<String, Any>(
                "name" to name.trim().ifBlank { "Family Budget" }.take(100),
                "monthlyBudgetLimit" to monthlyBudgetLimit.coerceAtLeast(0.0),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!currencySymbol.isNullOrBlank()) {
                updates["currencySymbol"] = currencySymbol.trim().take(10)
            }
            docRef.update(updates).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    // --- EXPENSES (PERSONAL & HOUSEHOLD SHARED) ---

    fun observePersonalExpenses(userId: String): Flow<List<ExpenseTransaction>> {
        if (isLocalMode(userId)) {
            return LocalAccountDataStore.observePersonalExpenses(userId)
        }
        val path = "users/$userId/personal_expenses"
        return db.collection("users").document(userId).collection("personal_expenses")
            .snapshots()
            .map { snapshot ->
                val rawList = snapshot.documents.mapNotNull { doc ->
                    val parsed = doc.toObject(ExpenseTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    val explicitExcluded = doc.getBoolean("isExcludedFromExpense")
                    val normalized = if (parsed != null && explicitExcluded != null && parsed.isExcludedFromExpense != explicitExcluded) {
                        parsed.copy(isExcludedFromExpense = explicitExcluded)
                    } else {
                        parsed
                    }
                    normalized?.let { tx ->
                        val sanitized = LocalAccountDataStore.sanitizeUnbackedSmsTransaction(tx)
                        if (sanitized != tx && scrubbedLegacyAutoParsedIds.add(doc.reference.path)) {
                            CoroutineScope(Dispatchers.IO).launch {
                                runCatching {
                                    doc.reference.update(
                                        mapOf(
                                            "notes" to sanitized.notes,
                                            "smsSignature" to sanitized.smsSignature,
                                            "tags" to sanitized.tags,
                                            "updatedAt" to FieldValue.serverTimestamp()
                                        )
                                    ).await()
                                }
                            }
                        }
                        sanitized
                    }
                }.sortedByDescending { it.transactionDateMillis }
                LocalAccountDataStore.deduplicateSmsExpenses(rawList)
            }
            .catch { error ->
                logAndRethrow(error, OperationType.LIST, path)
            }
    }

    fun observeSharedExpenses(householdId: String, userId: String): Flow<List<ExpenseTransaction>> {
        if (isLocalMode(userId) || householdId.startsWith("local_")) {
            return LocalAccountDataStore.observeSharedExpenses(householdId)
        }
        val path = "households/$householdId/shared_expenses"
        return db.collection("households").document(householdId).collection("shared_expenses")
            .whereArrayContains("memberUids", userId)
            .snapshots()
            .map { snapshot ->
                val rawList = snapshot.documents.mapNotNull { doc ->
                    val parsed = doc.toObject(ExpenseTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    val explicitExcluded = doc.getBoolean("isExcludedFromExpense")
                    val normalized = if (parsed != null && explicitExcluded != null && parsed.isExcludedFromExpense != explicitExcluded) {
                        parsed.copy(isExcludedFromExpense = explicitExcluded)
                    } else {
                        parsed
                    }
                    normalized?.let { tx ->
                        val sanitized = LocalAccountDataStore.sanitizeUnbackedSmsTransaction(tx)
                        if (sanitized != tx && scrubbedLegacyAutoParsedIds.add(doc.reference.path)) {
                            CoroutineScope(Dispatchers.IO).launch {
                                runCatching {
                                    doc.reference.update(
                                        mapOf(
                                            "notes" to sanitized.notes,
                                            "smsSignature" to sanitized.smsSignature,
                                            "tags" to sanitized.tags,
                                            "updatedAt" to FieldValue.serverTimestamp()
                                        )
                                    ).await()
                                }
                            }
                        }
                        sanitized
                    }
                }.sortedByDescending { it.transactionDateMillis }
                LocalAccountDataStore.deduplicateSmsExpenses(rawList)
            }
            .catch { error ->
                logAndRethrow(error, OperationType.LIST, path)
            }
    }

    suspend fun addExpense(
        userName: String,
        household: Household?,
        title: String,
        amount: Double,
        type: String,
        category: String,
        accountName: String,
        paymentMode: String,
        tags: List<String>,
        notes: String,
        isShared: Boolean,
        smsSignature: String = "",
        linkedSmsSignatures: List<String> = emptyList(),
        rawSmsSender: String = "",
        rawSmsBody: String = "",
        rawSmsReceivedAtMillis: Long = 0L,
        linkedRawSmsMessages: List<String> = emptyList(),
        rawSmsBankName: String = "",
        referenceNumber: String = "",
        isExcludedFromExpense: Boolean = false,
        transactionDateMillis: Long = System.currentTimeMillis(),
        customDocId: String? = null,
        skipExistingSignatureScan: Boolean = false
    ): Result<String> = runCatching {
        if (isLocalMode()) {
            val uid = requireLocalUserId()
            return@runCatching LocalAccountDataStore.addExpense(
                uid = uid,
                userName = userName,
                household = household,
                title = title,
                amount = amount,
                type = type,
                category = category,
                accountName = accountName,
                paymentMode = paymentMode,
                tags = tags,
                notes = notes,
                isShared = isShared,
                smsSignature = smsSignature,
                rawSmsSender = rawSmsSender,
                rawSmsBody = rawSmsBody,
                rawSmsReceivedAtMillis = rawSmsReceivedAtMillis,
                linkedRawSmsMessages = linkedRawSmsMessages,
                referenceNumber = referenceNumber,
                isExcludedFromExpense = isExcludedFromExpense,
                transactionDateMillis = transactionDateMillis,
                customDocId = customDocId
            )
        }
        val writeBlock: suspend () -> String = writeBlock@{
            val uid = requireUserId()
            val effectiveShared = isShared && household != null
            val targetHouseholdId = if (effectiveShared) household!!.id else ""
            val memberUids = if (effectiveShared) {
                (household!!.memberUids + uid).distinct().take(20)
            } else {
                listOf(uid)
            }

            val collectionRef = if (effectiveShared) {
                db.collection("households").document(targetHouseholdId).collection("shared_expenses")
            } else {
                db.collection("users").document(uid).collection("personal_expenses")
            }

            val effectiveDocId = when {
                !customDocId.isNullOrBlank() -> customDocId
                smsSignature.isNotBlank() -> "sms_${smsSignature.removePrefix("sms_")}"
                else -> ""
            }

            if (smsSignature.isNotBlank() && !skipExistingSignatureScan) {
                val existingSigs = getAllExistingSmsSignatures(household?.id)
                val cleanSig = smsSignature.removePrefix("sms_")
                val rawBody = com.example.data.sms.SmsInboxReader.extractRawSmsBodyFromNotes(notes)
                val adjacentKeys = if (rawBody.isNotBlank()) {
                    com.example.data.sms.SmsInboxReader.buildSmsAdjacentContentKeys(rawBody, transactionDateMillis)
                } else {
                    emptyList()
                }
                if (smsSignature in existingSigs ||
                    cleanSig in existingSigs ||
                    adjacentKeys.any { it in existingSigs }
                ) {
                    return@writeBlock effectiveDocId.ifBlank { "sms_$cleanSig" }
                }
            }

            val docRef = if (effectiveDocId.isNotBlank()) {
                collectionRef.document(effectiveDocId)
            } else {
                collectionRef.document()
            }

            val cleanTags = ExpenseTransaction.sanitizeTags(tags)

            val cleanLinkedSigs = linkedSmsSignatures
                .map { it.trim().take(200) }
                .filter { it.isNotBlank() }
                .distinct()
                .take(20)

            val normalizedCategory = com.example.data.model.ExpenseCategories.normalizeCategory(category)
                .trim()
                .ifBlank { "Unknown" }
                .take(60)

            val cachedSmsRec = if (rawSmsBody.isBlank() && smsSignature.isNotBlank()) {
                LocalAccountDataStore.getSmsRecordBySignature(smsSignature)
            } else {
                null
            }
            val resolvedRawBody = rawSmsBody.trim().ifBlank { cachedSmsRec?.body.orEmpty() }.take(2000)
            val resolvedRawSender = rawSmsSender.trim()
                .ifBlank { cachedSmsRec?.sender.orEmpty() }
                .ifBlank { if (resolvedRawBody.isNotBlank()) "SMS" else "" }
                .take(100)
            val resolvedRawTs = when {
                rawSmsReceivedAtMillis > 0L -> rawSmsReceivedAtMillis
                cachedSmsRec != null && cachedSmsRec.timestamp > 0L -> cachedSmsRec.timestamp
                resolvedRawBody.isNotBlank() -> transactionDateMillis.coerceAtLeast(1L)
                else -> 0L
            }
            val cleanLinkedRawSms = linkedRawSmsMessages
                .map { it.trim().take(2200) }
                .filter { it.isNotBlank() }
                .distinct()
                .take(20)

            val payload = mapOf(
                "userId" to uid,
                "userName" to userName.ifBlank { "Me" }.take(100),
                "householdId" to targetHouseholdId,
                "title" to title.trim().ifBlank { normalizedCategory }.take(150),
                "amount" to amount.coerceAtLeast(0.01),
                "type" to if (type == "INCOME") "INCOME" else "EXPENSE",
                "category" to normalizedCategory,
                "accountName" to accountName.ifBlank { "Cash" }.take(100),
                "paymentMode" to if (paymentMode in setOf("UPI", "BANK", "CARD", "WALLET", "CASH")) paymentMode else "UPI",
                "tags" to cleanTags,
                "notes" to notes.trim().take(500),
                "visibility" to if (effectiveShared) "SHARED" else "PERSONAL",
                "smsSignature" to smsSignature.take(200),
                "linkedSmsSignatures" to cleanLinkedSigs,
                "rawSmsSender" to resolvedRawSender,
                "rawSmsBody" to resolvedRawBody,
                "rawSmsReceivedAtMillis" to resolvedRawTs,
                "linkedRawSmsMessages" to cleanLinkedRawSms,
                "referenceNumber" to referenceNumber.take(100),
                "isExcludedFromExpense" to isExcludedFromExpense,
                "transactionDateMillis" to transactionDateMillis.coerceAtLeast(1L),
                "memberUids" to memberUids,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            try {
                // Enqueue the write immediately into Firestore SDK offline persistence so active
                // snapshot listeners reflect the transaction right away, then await server ack.
                val commitTask = if (resolvedRawBody.isNotBlank()) {
                    val rawSmsDocId = buildRawSmsDocId(
                        signature = smsSignature.ifBlank { docRef.id },
                        sender = resolvedRawSender,
                        body = resolvedRawBody,
                        receivedAtMillis = resolvedRawTs.coerceAtLeast(1L)
                    )
                    val rawSmsRef = if (effectiveShared) {
                        db.collection("households").document(targetHouseholdId)
                            .collection("raw_sms").document(rawSmsDocId)
                    } else {
                        db.collection("users").document(uid)
                            .collection("raw_sms").document(rawSmsDocId)
                    }
                    val rawSmsPayload = buildRawSmsPayload(
                        uid = uid,
                        userName = userName,
                        householdId = targetHouseholdId,
                        smsSignature = smsSignature.ifBlank { rawSmsDocId },
                        sender = resolvedRawSender,
                        body = resolvedRawBody,
                        receivedAtMillis = resolvedRawTs.coerceAtLeast(1L),
                        linkedTransactionId = docRef.id,
                        smsCategory = "TRANSACTION",
                        bankName = rawSmsBankName.ifBlank { accountName },
                        isShared = effectiveShared,
                        memberUids = memberUids
                    )
                    val batch = db.batch()
                    batch.set(docRef, payload)
                    batch.set(rawSmsRef, rawSmsPayload)
                    batch.commit()
                } else {
                    docRef.set(payload)
                }
                if (skipExistingSignatureScan) {
                    withTimeoutOrNull(10_000L) { commitTask.await() }
                } else {
                    commitTask.await()
                }
                docRef.id
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, docRef.path)
                throw e
            }
        }

        if (smsSignature.isNotBlank()) {
            batchImportMutex.withLock { writeBlock() }
        } else {
            writeBlock()
        }
    }

    /**
     * Returns all existing SMS signatures, linked duplicate signatures, and adjacent SMS content keys
     * across both Personal and Shared Household collections so no SMS is ever imported twice.
     */
    suspend fun getAllExistingSmsSignatures(householdId: String? = null): Set<String> {
        if (isLocalMode()) {
            val uid = runCatching { requireLocalUserId() }.getOrDefault("")
            return if (uid.isNotBlank()) LocalAccountDataStore.getAllExistingSmsSignatures(uid) else emptySet()
        }
        val uid = runCatching { requireUserId() }.getOrDefault("")
        if (uid.isBlank()) return emptySet()

        val signatures = mutableSetOf<String>()
        fun extractDocSignatures(doc: DocumentSnapshot) {
            val primarySig = doc.getString("smsSignature").orEmpty()
            if (primarySig.isNotBlank()) {
                signatures.add(primarySig)
                signatures.add(primarySig.removePrefix("sms_"))
                LocalAccountDataStore.getSmsRecordBySignature(primarySig)?.let { rec ->
                    signatures.addAll(com.example.data.sms.SmsInboxReader.buildSmsAdjacentContentKeys(rec.body, rec.timestamp))
                }
            }
            if (primarySig.isNotBlank() || doc.id.startsWith("sms_")) {
                signatures.add(doc.id)
                signatures.add(doc.id.removePrefix("sms_"))
            }
            @Suppress("UNCHECKED_CAST")
            val linked = doc.get("linkedSmsSignatures") as? List<String>
            linked?.forEach { lSig ->
                if (lSig.isNotBlank()) {
                    signatures.add(lSig)
                    signatures.add(lSig.removePrefix("sms_"))
                    LocalAccountDataStore.getSmsRecordBySignature(lSig)?.let { rec ->
                        signatures.addAll(com.example.data.sms.SmsInboxReader.buildSmsAdjacentContentKeys(rec.body, rec.timestamp))
                    }
                }
            }
            val rawBody = doc.getString("rawSmsBody").orEmpty().trim()
                .ifBlank {
                    com.example.data.sms.SmsInboxReader.extractRawSmsBodyFromNotes(doc.getString("notes").orEmpty())
                }
            val txMillis = doc.getLong("rawSmsReceivedAtMillis")?.takeIf { it > 0L }
                ?: (doc.getLong("transactionDateMillis") ?: 0L)
            if (rawBody.isNotBlank() && txMillis > 0L) {
                signatures.addAll(com.example.data.sms.SmsInboxReader.buildSmsAdjacentContentKeys(rawBody, txMillis))
            }
        }

        // Only check actual Firestore collections in Firebase mode; never merge LocalAccountDataStore
        // here because real-time SMS caching writes locally before Firestore sync completes.
        runCatching {
            val pSnap = withTimeoutOrNull(4_000L) {
                db.collection("users").document(uid).collection("personal_expenses").get().await()
            }
            pSnap?.documents?.forEach(::extractDocSignatures)
        }

        val effectiveHhId = householdId?.takeIf { it.isNotBlank() }
            ?: runCatching { getUserProfileOnce()?.activeHouseholdId }.getOrNull().orEmpty()

        if (effectiveHhId.isNotBlank()) {
            runCatching {
                val sSnap = withTimeoutOrNull(4_000L) {
                    db.collection("households").document(effectiveHhId).collection("shared_expenses")
                        .whereArrayContains("memberUids", uid)
                        .get()
                        .await()
                }
                sSnap?.documents?.forEach(::extractDocSignatures)
            }
        }
        return signatures
    }

    /**
     * Batch-imports all newly discovered SMS transactions in chronological order (`timestamp`).
     * Defaults to Shared Household when a household is linked, as configured by the user.
     */
    suspend fun batchImportSmsCandidates(
        candidates: List<SmsCandidate>,
        userName: String,
        household: Household?,
        shareByDefault: Boolean = true,
        preloadedExistingSignatures: Set<String>? = null
    ): Result<Int> = runCatching {
        if (isLocalMode()) {
            val uid = requireLocalUserId()
            return@runCatching LocalAccountDataStore.batchImportSmsCandidates(
                uid = uid,
                candidates = candidates,
                userName = userName,
                household = household,
                shareByDefault = shareByDefault
            )
        }
        batchImportMutex.withLock {
            val uid = requireUserId()
            if (candidates.isEmpty()) return@withLock 0

            val effectiveShared = shareByDefault && household != null
            val targetHouseholdId = if (effectiveShared) household!!.id else ""
            val memberUids = if (effectiveShared) {
                (household!!.memberUids + uid).distinct().take(20)
            } else {
                listOf(uid)
            }

            val collectionRef = if (effectiveShared) {
                db.collection("households").document(targetHouseholdId).collection("shared_expenses")
            } else {
                db.collection("users").document(uid).collection("personal_expenses")
            }

            // Use preloaded Firestore signatures when supplied by pipelined SMS sync so parallel
            // batches do not re-download full collections on every chunk and never skip unsynced local SMS.
            val existingServerSignatures = if (preloadedExistingSignatures != null) {
                preloadedExistingSignatures.toMutableSet()
            } else {
                getAllExistingSmsSignatures(household?.id).toMutableSet()
            }
            val batchBodyTimestamps = mutableMapOf<String, MutableList<Long>>()
            val reservedInFlightKeys = mutableListOf<String>()

            // Sort oldest to newest and deduplicate by signature, adjacent SMS content keys, and sliding 10-minute body window
            val sortedCandidates = buildList {
                for (cand in candidates.sortedBy { it.parsed.timestamp }) {
                    val contentKey = com.example.data.sms.SmsInboxReader.buildSmsContentKey(
                        body = cand.parsed.smsBody,
                        timestamp = cand.parsed.timestamp
                    )
                    val adjacentKeys = com.example.data.sms.SmsInboxReader.buildSmsAdjacentContentKeys(
                        body = cand.parsed.smsBody,
                        timestamp = cand.parsed.timestamp
                    )
                    val rawSig = cand.id.removePrefix("sms_")
                    val normBody = com.example.data.sms.SmsInboxReader.normalizeSmsBody(cand.parsed.smsBody)
                    val txTypeStr = if (cand.parsed.type == TransactionType.INCOME) "INCOME" else "EXPENSE"
                    val refPart = cand.parsed.reference.orEmpty().trim().uppercase(java.util.Locale.US)
                    val bodyIdentityKey = if (normBody.length >= 15) {
                        "$txTypeStr|${String.format(java.util.Locale.US, "%.2f", cand.parsed.amount.toDouble())}|$refPart|$normBody"
                    } else {
                        ""
                    }

                    val seenInSlidingWindow = bodyIdentityKey.isNotEmpty() &&
                        batchBodyTimestamps[bodyIdentityKey]?.any { prevTs ->
                            kotlin.math.abs(cand.parsed.timestamp - prevTs) <= com.example.data.sms.SmsInboxReader.SLIDING_DEDUP_WINDOW_MS
                        } == true

                    val keysToClaim = (listOf(cand.id, rawSig, contentKey) + adjacentKeys).distinct()
                    if (!seenInSlidingWindow &&
                        keysToClaim.none { it in existingServerSignatures } &&
                        keysToClaim.none { it in inFlightSignatures }
                    ) {
                        inFlightSignatures.addAll(keysToClaim)
                        reservedInFlightKeys.addAll(keysToClaim)
                        existingServerSignatures.addAll(keysToClaim)
                        if (bodyIdentityKey.isNotEmpty()) {
                            batchBodyTimestamps.getOrPut(bodyIdentityKey) { mutableListOf() }.add(cand.parsed.timestamp)
                        }
                        add(cand)
                    }
                }
            }
            if (sortedCandidates.isEmpty()) return@withLock 0

            var importedCount = 0
            val accountsToUpsert = mutableMapOf<String, SmsCandidate>()

            val rawSmsCollectionRef = if (effectiveShared) {
                db.collection("households").document(targetHouseholdId).collection("raw_sms")
            } else {
                db.collection("users").document(uid).collection("raw_sms")
            }

            try {
                // Chunk by 175 candidates so each batch writes at most 350 docs (175 expenses + 175 raw_sms <= 500 limit)
                for (chunk in sortedCandidates.chunked(175)) {
                    val batch = db.batch()
                    for (candidate in chunk) {
                        val parsed = candidate.parsed
                        val isIncome = parsed.type == TransactionType.INCOME
                        val category = com.example.data.model.ExpenseCategories.normalizeCategory(candidate.suggestedCategory)
                        val merchantTitle = (parsed.merchant?.takeIf { it.isNotBlank() }
                            ?: "${parsed.bankName} ${parsed.type.name.lowercase().replaceFirstChar { it.uppercase() }}").take(150)

                        val docId = "sms_${candidate.id}"
                        val docRef = collectionRef.document(docId)
                        val tags = ExpenseTransaction.sanitizeTags(
                            listOf(parsed.bankName.lowercase().replace(" ", "-").take(35)) + candidate.extraTags()
                        )

                        val paymentMode = if (candidate.suggestedPaymentMode in setOf("UPI", "BANK", "CARD", "WALLET", "CASH")) {
                            candidate.suggestedPaymentMode
                        } else {
                            "UPI"
                        }

                        LocalAccountDataStore.cacheSmsMessage(
                            signature = candidate.id,
                            sender = parsed.sender,
                            body = parsed.smsBody,
                            timestamp = parsed.timestamp
                        )

                        val cleanRawSender = parsed.sender.trim().ifBlank { "SMS" }.take(100)
                        val cleanRawBody = parsed.smsBody.trim().take(2000)
                        val cleanRawTs = parsed.timestamp.coerceAtLeast(1L)

                        val payload = mapOf(
                            "userId" to uid,
                            "userName" to userName.ifBlank { "Me" }.take(100),
                            "householdId" to targetHouseholdId,
                            "title" to merchantTitle,
                            "amount" to candidate.effectiveAmount().coerceAtLeast(0.01),
                            "type" to if (isIncome) "INCOME" else "EXPENSE",
                            "category" to category,
                            "accountName" to candidate.suggestedAccountName.ifBlank { parsed.bankName }.take(100),
                            "paymentMode" to paymentMode,
                            "tags" to tags,
                            "notes" to candidate.effectiveNotes(),
                            "visibility" to if (effectiveShared) "SHARED" else "PERSONAL",
                            "smsSignature" to candidate.id.take(200),
                            "linkedSmsSignatures" to emptyList<String>(),
                            "rawSmsSender" to cleanRawSender,
                            "rawSmsBody" to cleanRawBody,
                            "rawSmsReceivedAtMillis" to cleanRawTs,
                            "linkedRawSmsMessages" to emptyList<String>(),
                            "referenceNumber" to parsed.reference.orEmpty().take(100),
                            "isExcludedFromExpense" to candidate.suggestedExcluded,
                            "transactionDateMillis" to cleanRawTs,
                            "memberUids" to memberUids,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        batch.set(docRef, payload)

                        if (cleanRawBody.isNotBlank()) {
                            val rawSmsDocId = buildRawSmsDocId(
                                signature = candidate.id,
                                sender = cleanRawSender,
                                body = cleanRawBody,
                                receivedAtMillis = cleanRawTs
                            )
                            val rawSmsPayload = buildRawSmsPayload(
                                uid = uid,
                                userName = userName,
                                householdId = targetHouseholdId,
                                smsSignature = candidate.id.ifBlank { rawSmsDocId },
                                sender = cleanRawSender,
                                body = cleanRawBody,
                                receivedAtMillis = cleanRawTs,
                                linkedTransactionId = docId,
                                smsCategory = "TRANSACTION",
                                bankName = parsed.bankName,
                                isShared = effectiveShared,
                                memberUids = memberUids
                            )
                            batch.set(rawSmsCollectionRef.document(rawSmsDocId), rawSmsPayload)
                        }
                        importedCount++

                        if (parsed.balance != null || parsed.creditLimit != null || parsed.accountNumber != null) {
                            val existingAccCand = accountsToUpsert[candidate.suggestedAccountName]
                            val shouldReplace = when {
                                existingAccCand == null -> true
                                parsed.balance != null && existingAccCand.parsed.balance == null -> true
                                parsed.balance == null && existingAccCand.parsed.balance != null -> false
                                else -> parsed.timestamp >= existingAccCand.parsed.timestamp
                            }
                            if (shouldReplace) {
                                accountsToUpsert[candidate.suggestedAccountName] = candidate
                            }
                        }
                    }
                    try {
                        val commitTask = batch.commit()
                        withTimeoutOrNull(8_000L) { commitTask.await() }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        handleFirestoreError(e, OperationType.WRITE, collectionRef.path)
                        throw e
                    }
                }
            } catch (e: Throwable) {
                inFlightSignatures.removeAll(reservedInFlightKeys.toSet())
                throw e
            } finally {
                // Once committed to Firestore (or rolled back above), server queries observe it directly
                inFlightSignatures.removeAll(reservedInFlightKeys.toSet())
            }

            // Upsert discovered accounts with latest balance/limit
            for ((_, candidate) in accountsToUpsert) {
                val parsed = candidate.parsed
                val accType = when {
                    parsed.isFromCard -> "CREDIT_CARD"
                    candidate.suggestedPaymentMode == "WALLET" -> "WALLET"
                    else -> "BANK"
                }
                runCatching {
                    upsertAccount(
                        name = candidate.suggestedAccountName,
                        bankName = parsed.bankName,
                        accountType = accType,
                        lastFourDigits = parsed.accountNumber.orEmpty(),
                        balance = parsed.balance?.toDouble() ?: 0.0,
                        creditLimit = parsed.creditLimit?.toDouble() ?: 0.0,
                        isSharedVisible = effectiveShared,
                        asOfTimestampMillis = parsed.timestamp,
                        updateBalance = parsed.balance != null,
                        updateCreditLimit = parsed.creditLimit != null,
                        balanceSmsSender = if (parsed.balance != null) parsed.sender else null,
                        balanceSmsBody = if (parsed.balance != null) parsed.smsBody else null,
                        balanceSmsReceivedAtMillis = if (parsed.balance != null) parsed.timestamp else null,
                        balanceSmsSignature = if (parsed.balance != null) candidate.id else null,
                        isBalanceOnlySmsAlert = false,
                        householdIdForPrune = targetHouseholdId.takeIf { it.isNotBlank() }
                    )
                }
            }

            importedCount
        }
    }

    /**
     * Updates an existing transaction's details (merchant, amount, type, category, account,
     * paymentMode, tags, notes, date, and shared/personal visibility).
     */
    suspend fun updateExpense(
        existing: ExpenseTransaction,
        household: Household?,
        title: String,
        amount: Double,
        type: String,
        category: String,
        accountName: String,
        paymentMode: String,
        tags: List<String>,
        notes: String,
        transactionDateMillis: Long,
        isShared: Boolean,
        isExcludedFromExpense: Boolean = existing.isExcludedFromExpense
    ): Result<Unit> = runCatching {
        if (isLocalMode(existing.userId)) {
            val uid = requireLocalUserId()
            LocalAccountDataStore.updateExpense(
                uid = uid,
                existing = existing,
                household = household,
                title = title,
                amount = amount,
                type = type,
                category = category,
                accountName = accountName,
                paymentMode = paymentMode,
                tags = tags,
                notes = notes,
                transactionDateMillis = transactionDateMillis,
                isShared = isShared,
                isExcludedFromExpense = isExcludedFromExpense
            )
            return@runCatching
        }
        val uid = requireUserId()
        val wantShared = isShared && household != null
        val wasShared = existing.visibility == "SHARED" && existing.householdId.isNotBlank()

        val cleanTags = ExpenseTransaction.sanitizeTags(tags)

        val validMode = if (paymentMode in setOf("UPI", "BANK", "CARD", "WALLET", "CASH")) paymentMode else "UPI"
        val validType = if (type == "INCOME") "INCOME" else "EXPENSE"

        // If moving between PERSONAL and SHARED collections, atomically write to target and delete from source preserving ID & linked signatures
        if (wantShared != wasShared) {
            val targetHouseholdId = if (wantShared) household!!.id else ""
            val memberUids = if (wantShared) (household!!.memberUids + uid).distinct().take(20) else listOf(uid)
            val docId = existing.id.ifBlank { UUID.randomUUID().toString().take(16) }
            val sourceDocRef = if (wasShared) {
                db.collection("households").document(existing.householdId)
                    .collection("shared_expenses").document(existing.id)
            } else {
                db.collection("users").document(uid)
                    .collection("personal_expenses").document(existing.id)
            }
            val targetDocRef = if (wantShared) {
                db.collection("households").document(targetHouseholdId)
                    .collection("shared_expenses").document(docId)
            } else {
                db.collection("users").document(uid)
                    .collection("personal_expenses").document(docId)
            }
            val cleanLinkedSigs = existing.linkedSmsSignatures
                .map { it.trim().take(200) }
                .filter { it.isNotBlank() }
                .distinct()
                .take(20)
            val resolvedSms = LocalAccountDataStore.getSmsMessageForTransaction(existing)
            val resolvedRawBody = existing.rawSmsBody.trim().ifBlank { resolvedSms?.body.orEmpty() }.take(2000)
            val resolvedRawSender = existing.rawSmsSender.trim()
                .ifBlank { resolvedSms?.sender.orEmpty() }
                .ifBlank { if (resolvedRawBody.isNotBlank()) "SMS" else "" }
                .take(100)
            val resolvedRawTs = existing.rawSmsReceivedAtMillis.takeIf { it > 0L }
                ?: resolvedSms?.timestamp?.takeIf { it > 0L }
                ?: if (resolvedRawBody.isNotBlank()) transactionDateMillis.coerceAtLeast(1L) else 0L
            val cleanLinkedRawSms = existing.linkedRawSmsMessages
                .map { it.trim().take(2200) }
                .filter { it.isNotBlank() }
                .distinct()
                .take(20)
            val movePayload = mapOf(
                "userId" to existing.userId.ifBlank { uid },
                "userName" to existing.userName.ifBlank { "Me" }.take(100),
                "householdId" to targetHouseholdId,
                "title" to title.trim().ifBlank { category }.take(150),
                "amount" to amount.coerceAtLeast(0.01),
                "type" to validType,
                "category" to com.example.data.model.ExpenseCategories.normalizeCategory(category),
                "accountName" to accountName.trim().ifBlank { "Cash" }.take(100),
                "paymentMode" to validMode,
                "tags" to cleanTags,
                "notes" to notes.trim().take(500),
                "visibility" to if (wantShared) "SHARED" else "PERSONAL",
                "smsSignature" to existing.smsSignature.take(200),
                "linkedSmsSignatures" to cleanLinkedSigs,
                "rawSmsSender" to resolvedRawSender,
                "rawSmsBody" to resolvedRawBody,
                "rawSmsReceivedAtMillis" to resolvedRawTs,
                "linkedRawSmsMessages" to cleanLinkedRawSms,
                "referenceNumber" to existing.referenceNumber.take(100),
                "isExcludedFromExpense" to isExcludedFromExpense,
                "refundedAmount" to existing.refundedAmount.coerceIn(0.0, amount.coerceAtLeast(0.01)),
                "linkedRefundIds" to existing.linkedRefundIds.distinct().take(20),
                "refundOfTransactionId" to existing.refundOfTransactionId.take(128),
                "transactionDateMillis" to transactionDateMillis.coerceAtLeast(1L),
                "memberUids" to memberUids,
                "createdAt" to (existing.createdAt ?: FieldValue.serverTimestamp()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            try {
                val moveBatch = db.batch()
                moveBatch.set(targetDocRef, movePayload)
                moveBatch.delete(sourceDocRef)
                if (resolvedRawBody.isNotBlank() && existing.userId.ifBlank { uid } == uid) {
                    val rawSmsDocId = buildRawSmsDocId(
                        signature = existing.smsSignature.ifBlank { docId },
                        sender = resolvedRawSender,
                        body = resolvedRawBody,
                        receivedAtMillis = resolvedRawTs.coerceAtLeast(1L)
                    )
                    val targetRawRef = if (wantShared) {
                        db.collection("households").document(targetHouseholdId)
                            .collection("raw_sms").document(rawSmsDocId)
                    } else {
                        db.collection("users").document(uid)
                            .collection("raw_sms").document(rawSmsDocId)
                    }
                    val sourceRawRef = if (wasShared && existing.householdId.isNotBlank()) {
                        db.collection("households").document(existing.householdId)
                            .collection("raw_sms").document(rawSmsDocId)
                    } else {
                        db.collection("users").document(uid)
                            .collection("raw_sms").document(rawSmsDocId)
                    }
                    moveBatch.set(
                        targetRawRef,
                        buildRawSmsPayload(
                            uid = uid,
                            userName = existing.userName,
                            householdId = targetHouseholdId,
                            smsSignature = existing.smsSignature.ifBlank { rawSmsDocId },
                            sender = resolvedRawSender,
                            body = resolvedRawBody,
                            receivedAtMillis = resolvedRawTs.coerceAtLeast(1L),
                            linkedTransactionId = docId,
                            smsCategory = "TRANSACTION",
                            bankName = accountName,
                            isShared = wantShared,
                            memberUids = memberUids
                        )
                    )
                    moveBatch.delete(sourceRawRef)
                }
                moveBatch.commit().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, targetDocRef.path)
                throw e
            }
            return@runCatching
        }

        val docRef = if (wasShared) {
            db.collection("households").document(existing.householdId)
                .collection("shared_expenses").document(existing.id)
        } else {
            db.collection("users").document(uid)
                .collection("personal_expenses").document(existing.id)
        }

        val updateMap = mapOf(
            "title" to title.trim().ifBlank { category }.take(150),
            "amount" to amount.coerceAtLeast(0.01),
            "type" to validType,
            "category" to com.example.data.model.ExpenseCategories.normalizeCategory(category),
            "accountName" to accountName.trim().ifBlank { "Cash" }.take(100),
            "paymentMode" to validMode,
            "tags" to cleanTags,
            "notes" to notes.trim().take(500),
            "isExcludedFromExpense" to isExcludedFromExpense,
            "transactionDateMillis" to transactionDateMillis.coerceAtLeast(1L),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        try {
            docRef.update(updateMap).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    suspend fun setExpenseExcluded(
        expense: ExpenseTransaction,
        excluded: Boolean
    ): Result<ExpenseTransaction> = runCatching {
        if (isLocalMode(expense.userId)) {
            return@runCatching LocalAccountDataStore.setExpenseExcluded(expense.id, excluded)
                ?: expense.copy(isExcludedFromExpense = excluded)
        }
        val uid = requireUserId()
        require(expense.id.isNotBlank()) { "Expense ID must not be blank" }
        val docRef = if (expense.visibility == "SHARED" && expense.householdId.isNotBlank()) {
            db.collection("households").document(expense.householdId)
                .collection("shared_expenses").document(expense.id)
        } else {
            db.collection("users").document(uid)
                .collection("personal_expenses").document(expense.id)
        }
        try {
            docRef.update(
                mapOf(
                    "isExcludedFromExpense" to excluded,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            expense.copy(isExcludedFromExpense = excluded)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    /**
     * Fast category update by document ID & scope — used by both quick category chips
     * and the real-time Android Notification action buttons.
     */
    suspend fun updateExpenseCategoryById(
        expenseId: String,
        householdId: String,
        visibility: String,
        newCategory: String
    ): Result<Unit> = runCatching {
        val normalizedCat = com.example.data.model.ExpenseCategories.normalizeCategory(newCategory)
        val isIncomeCategory = com.example.data.model.ExpenseCategories.isIncomeCategory(normalizedCat)
        val isSelfTransfer = com.example.data.model.ExpenseCategories.isSelfTransferCategory(normalizedCat)
        if (isLocalMode() || householdId.startsWith("local_")) {
            LocalAccountDataStore.updateExpenseCategoryById(expenseId, normalizedCat)
            return@runCatching
        }
        val uid = requireUserId()
        val docRef = if (visibility == "SHARED" && householdId.isNotBlank()) {
            db.collection("households").document(householdId)
                .collection("shared_expenses").document(expenseId)
        } else {
            db.collection("users").document(uid)
                .collection("personal_expenses").document(expenseId)
        }
        try {
            val payload = buildMap<String, Any> {
                put("category", normalizedCat)
                if (isIncomeCategory) put("type", "INCOME")
                if (isSelfTransfer) put("isExcludedFromExpense", true)
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.update(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    suspend fun getExpenseOnce(
        expenseId: String,
        householdId: String,
        visibility: String
    ): ExpenseTransaction? {
        if (expenseId.isBlank()) return null
        if (isLocalMode() || householdId.startsWith("local_")) {
            return LocalAccountDataStore.getExpenseByIdOnce(expenseId)
        }
        val uid = runCatching { requireUserId() }.getOrNull() ?: return LocalAccountDataStore.getExpenseByIdOnce(expenseId)
        val cleanId = expenseId.trim().removePrefix("sms_")
        val candidateIds = listOf(expenseId.trim(), "sms_$cleanId", cleanId)
            .filter { it.isNotBlank() }
            .distinct()

        suspend fun fetchFromPersonal(): ExpenseTransaction? {
            for (candId in candidateIds) {
                val doc = runCatching {
                    withTimeoutOrNull(3_000L) {
                        db.collection("users").document(uid)
                            .collection("personal_expenses").document(candId)
                            .get().await()
                    }
                }.getOrNull()
                if (doc != null && doc.exists()) {
                    return doc.toObject(ExpenseTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
            }
            return null
        }

        suspend fun fetchFromShared(targetHhId: String): ExpenseTransaction? {
            if (targetHhId.isBlank()) return null
            for (candId in candidateIds) {
                val doc = runCatching {
                    withTimeoutOrNull(3_000L) {
                        db.collection("households").document(targetHhId)
                            .collection("shared_expenses").document(candId)
                            .get().await()
                    }
                }.getOrNull()
                if (doc != null && doc.exists()) {
                    return doc.toObject(ExpenseTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
            }
            return null
        }

        val resolvedHouseholdId = householdId.ifBlank {
            runCatching { getUserProfileOnce()?.activeHouseholdId }.getOrNull().orEmpty()
        }

        val primary = if (visibility == "SHARED" && resolvedHouseholdId.isNotBlank()) {
            fetchFromShared(resolvedHouseholdId)
        } else {
            fetchFromPersonal()
        }
        if (primary != null) return primary

        val secondary = if (visibility == "SHARED") {
            fetchFromPersonal()
        } else {
            fetchFromShared(resolvedHouseholdId)
        }
        return secondary ?: LocalAccountDataStore.getExpenseByIdOnce(expenseId)
    }

    suspend fun getRecentExpensesOnce(householdId: String): List<ExpenseTransaction> {
        if (isLocalMode() || householdId.startsWith("local_")) {
            val uid = runCatching { requireLocalUserId() }.getOrDefault("")
            return LocalAccountDataStore.getExpensesForUserOrHouseholdOnce(uid, householdId)
        }
        val uid = runCatching { requireUserId() }.getOrNull() ?: return emptyList()
        val list = mutableListOf<ExpenseTransaction>()
        runCatching {
            val pSnap = db.collection("users").document(uid).collection("personal_expenses").get().await()
            list.addAll(pSnap.toObjects(ExpenseTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
        }
        if (householdId.isNotBlank()) {
            runCatching {
                val sSnap = db.collection("households").document(householdId)
                    .collection("shared_expenses")
                    .whereArrayContains("memberUids", uid)
                    .get()
                    .await()
                list.addAll(sSnap.toObjects(ExpenseTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
            }
        }
        return list.distinctBy { it.id }
    }

    suspend fun batchUpdateExpenseCategories(
        expenses: List<ExpenseTransaction>,
        newCategory: String
    ): Result<Int> = runCatching {
        if (expenses.isEmpty()) return@runCatching 0
        val normalizedCat = com.example.data.model.ExpenseCategories.normalizeCategory(newCategory)
        val isIncomeCategory = com.example.data.model.ExpenseCategories.isIncomeCategory(normalizedCat)
        val isSelfTransfer = com.example.data.model.ExpenseCategories.isSelfTransferCategory(normalizedCat)
        if (isLocalMode(expenses.firstOrNull()?.userId)) {
            return@runCatching LocalAccountDataStore.batchUpdateExpenseCategories(
                expenseIds = expenses.map { it.id }.toSet(),
                newCategory = normalizedCat
            )
        }
        val uid = requireUserId()
        var updatedCount = 0
        expenses.distinctBy { "${it.visibility}_${it.id}" }
            .filter { it.id.isNotBlank() }
            .chunked(350)
            .forEach { chunk ->
                val batch = db.batch()
                var lastPath = ""
                chunk.forEach { tx ->
                    val docRef = if (tx.visibility == "SHARED" && tx.householdId.isNotBlank()) {
                        db.collection("households").document(tx.householdId)
                            .collection("shared_expenses").document(tx.id)
                    } else {
                        db.collection("users").document(uid)
                            .collection("personal_expenses").document(tx.id)
                    }
                    lastPath = docRef.path
                    val updatePayload = buildMap<String, Any> {
                        put("category", normalizedCat)
                        if (isIncomeCategory) put("type", "INCOME")
                        if (isSelfTransfer) put("isExcludedFromExpense", true)
                        put("updatedAt", FieldValue.serverTimestamp())
                    }
                    batch.update(docRef, updatePayload)
                }
                try {
                    batch.commit().await()
                    updatedCount += chunk.size
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.UPDATE, lastPath)
                    throw e
                }
            }
        updatedCount
    }

    suspend fun toggleExpensePrivacy(
        expense: ExpenseTransaction,
        household: Household
    ): Result<Unit> = runCatching {
        if (isLocalMode(expense.userId)) {
            val uid = requireLocalUserId()
            LocalAccountDataStore.toggleExpensePrivacy(uid, expense, household)
            return@runCatching
        }
        val uid = requireUserId()
        val movingToShared = expense.visibility == "PERSONAL"
        val targetHouseholdId = if (movingToShared) household.id else ""
        val memberUids = if (movingToShared) (household.memberUids + uid).distinct().take(20) else listOf(uid)
        val docId = expense.id.ifBlank { UUID.randomUUID().toString().take(16) }

        val sourceDocRef = if (!movingToShared && expense.householdId.isNotBlank()) {
            db.collection("households").document(expense.householdId)
                .collection("shared_expenses").document(expense.id)
        } else {
            db.collection("users").document(uid)
                .collection("personal_expenses").document(expense.id)
        }
        val targetDocRef = if (movingToShared) {
            db.collection("households").document(household.id)
                .collection("shared_expenses").document(docId)
        } else {
            db.collection("users").document(uid)
                .collection("personal_expenses").document(docId)
        }
        val cleanTags = ExpenseTransaction.sanitizeTags(expense.tags)
        val cleanLinkedSigs = expense.linkedSmsSignatures
            .map { it.trim().take(200) }
            .filter { it.isNotBlank() }
            .distinct()
            .take(20)
        val resolvedSms = LocalAccountDataStore.getSmsMessageForTransaction(expense)
        val resolvedRawBody = expense.rawSmsBody.trim().ifBlank { resolvedSms?.body.orEmpty() }.take(2000)
        val resolvedRawSender = expense.rawSmsSender.trim()
            .ifBlank { resolvedSms?.sender.orEmpty() }
            .ifBlank { if (resolvedRawBody.isNotBlank()) "SMS" else "" }
            .take(100)
        val resolvedRawTs = expense.rawSmsReceivedAtMillis.takeIf { it > 0L }
            ?: resolvedSms?.timestamp?.takeIf { it > 0L }
            ?: if (resolvedRawBody.isNotBlank()) expense.transactionDateMillis.coerceAtLeast(1L) else 0L
        val cleanLinkedRawSms = expense.linkedRawSmsMessages
            .map { it.trim().take(2200) }
            .filter { it.isNotBlank() }
            .distinct()
            .take(20)
        val movePayload = mapOf(
            "userId" to expense.userId.ifBlank { uid },
            "userName" to expense.userName.ifBlank { "Me" }.take(100),
            "householdId" to targetHouseholdId,
            "title" to expense.title.trim().ifBlank { expense.category }.take(150),
            "amount" to expense.amount.coerceAtLeast(0.01),
            "type" to if (expense.type == "INCOME") "INCOME" else "EXPENSE",
            "category" to com.example.data.model.ExpenseCategories.normalizeCategory(expense.category),
            "accountName" to expense.accountName.ifBlank { "Cash" }.take(100),
            "paymentMode" to if (expense.paymentMode in setOf("UPI", "BANK", "CARD", "WALLET", "CASH")) expense.paymentMode else "UPI",
            "tags" to cleanTags,
            "notes" to expense.notes.trim().take(500),
            "visibility" to if (movingToShared) "SHARED" else "PERSONAL",
            "smsSignature" to expense.smsSignature.take(200),
            "linkedSmsSignatures" to cleanLinkedSigs,
            "rawSmsSender" to resolvedRawSender,
            "rawSmsBody" to resolvedRawBody,
            "rawSmsReceivedAtMillis" to resolvedRawTs,
            "linkedRawSmsMessages" to cleanLinkedRawSms,
            "referenceNumber" to expense.referenceNumber.take(100),
            "isExcludedFromExpense" to expense.isExcludedFromExpense,
            "refundedAmount" to expense.refundedAmount.coerceIn(0.0, expense.amount.coerceAtLeast(0.01)),
            "linkedRefundIds" to expense.linkedRefundIds.distinct().take(20),
            "refundOfTransactionId" to expense.refundOfTransactionId.take(128),
            "transactionDateMillis" to expense.transactionDateMillis.coerceAtLeast(1L),
            "memberUids" to memberUids,
            "createdAt" to (expense.createdAt ?: FieldValue.serverTimestamp()),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            val moveBatch = db.batch()
            moveBatch.set(targetDocRef, movePayload)
            moveBatch.delete(sourceDocRef)
            if (resolvedRawBody.isNotBlank() && expense.userId.ifBlank { uid } == uid) {
                val rawSmsDocId = buildRawSmsDocId(
                    signature = expense.smsSignature.ifBlank { docId },
                    sender = resolvedRawSender,
                    body = resolvedRawBody,
                    receivedAtMillis = resolvedRawTs.coerceAtLeast(1L)
                )
                val targetRawRef = if (movingToShared) {
                    db.collection("households").document(household.id)
                        .collection("raw_sms").document(rawSmsDocId)
                } else {
                    db.collection("users").document(uid)
                        .collection("raw_sms").document(rawSmsDocId)
                }
                val sourceRawRef = if (!movingToShared && expense.householdId.isNotBlank()) {
                    db.collection("households").document(expense.householdId)
                        .collection("raw_sms").document(rawSmsDocId)
                } else {
                    db.collection("users").document(uid)
                        .collection("raw_sms").document(rawSmsDocId)
                }
                moveBatch.set(
                    targetRawRef,
                    buildRawSmsPayload(
                        uid = uid,
                        userName = expense.userName,
                        householdId = targetHouseholdId,
                        smsSignature = expense.smsSignature.ifBlank { rawSmsDocId },
                        sender = resolvedRawSender,
                        body = resolvedRawBody,
                        receivedAtMillis = resolvedRawTs.coerceAtLeast(1L),
                        linkedTransactionId = docId,
                        smsCategory = "TRANSACTION",
                        bankName = expense.accountName,
                        isShared = movingToShared,
                        memberUids = memberUids
                    )
                )
                moveBatch.delete(sourceRawRef)
            }
            moveBatch.commit().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, targetDocRef.path)
            throw e
        }
    }

    suspend fun deleteExpense(expense: ExpenseTransaction): Result<Unit> = runCatching {
        if (isLocalMode(expense.userId)) {
            LocalAccountDataStore.deleteExpense(expense.id)
            return@runCatching
        }
        val uid = requireUserId()
        require(expense.id.isNotBlank()) { "Expense ID must not be blank" }
        val docRef = if (expense.visibility == "SHARED" && expense.householdId.isNotBlank()) {
            db.collection("households").document(expense.householdId)
                .collection("shared_expenses").document(expense.id)
        } else {
            db.collection("users").document(uid)
                .collection("personal_expenses").document(expense.id)
        }
        try {
            docRef.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            throw e
        }
    }

    /**
     * Restores an exact [ExpenseTransaction] (with its original document ID, signatures,
     * tags, notes, timestamp, and visibility) when undoing an accidental swipe on the Home Screen.
     */
    suspend fun restoreExpense(expense: ExpenseTransaction): Result<Unit> = runCatching {
        if (isLocalMode(expense.userId)) {
            LocalAccountDataStore.restoreExpense(expense)
            return@runCatching
        }
        val uid = requireUserId()
        require(expense.id.isNotBlank()) { "Expense ID must not be blank" }
        val isShared = expense.visibility == "SHARED" && expense.householdId.isNotBlank()
        val docRef = if (isShared) {
            db.collection("households").document(expense.householdId)
                .collection("shared_expenses").document(expense.id)
        } else {
            db.collection("users").document(uid)
                .collection("personal_expenses").document(expense.id)
        }
        val cleanTags = ExpenseTransaction.sanitizeTags(expense.tags)
        val cleanLinkedSigs = expense.linkedSmsSignatures
            .map { it.trim().take(200) }
            .filter { it.isNotBlank() }
            .distinct()
            .take(20)
        val resolvedSms = LocalAccountDataStore.getSmsMessageForTransaction(expense)
        val resolvedRawBody = expense.rawSmsBody.trim().ifBlank { resolvedSms?.body.orEmpty() }.take(2000)
        val resolvedRawSender = expense.rawSmsSender.trim()
            .ifBlank { resolvedSms?.sender.orEmpty() }
            .ifBlank { if (resolvedRawBody.isNotBlank()) "SMS" else "" }
            .take(100)
        val resolvedRawTs = expense.rawSmsReceivedAtMillis.takeIf { it > 0L }
            ?: resolvedSms?.timestamp?.takeIf { it > 0L }
            ?: if (resolvedRawBody.isNotBlank()) expense.transactionDateMillis.coerceAtLeast(1L) else 0L
        val cleanLinkedRawSms = expense.linkedRawSmsMessages
            .map { it.trim().take(2200) }
            .filter { it.isNotBlank() }
            .distinct()
            .take(20)
        val payload = mapOf(
            "userId" to expense.userId.ifBlank { uid },
            "userName" to expense.userName.ifBlank { "Me" }.take(100),
            "householdId" to if (isShared) expense.householdId else "",
            "title" to expense.title.trim().ifBlank { expense.category }.take(150),
            "amount" to expense.amount.coerceAtLeast(0.01),
            "type" to if (expense.type == "INCOME") "INCOME" else "EXPENSE",
            "category" to com.example.data.model.ExpenseCategories.normalizeCategory(expense.category),
            "accountName" to expense.accountName.ifBlank { "Cash" }.take(100),
            "paymentMode" to if (expense.paymentMode in setOf("UPI", "BANK", "CARD", "WALLET", "CASH")) expense.paymentMode else "UPI",
            "tags" to cleanTags,
            "notes" to expense.notes.trim().take(500),
            "visibility" to if (isShared) "SHARED" else "PERSONAL",
            "smsSignature" to expense.smsSignature.take(200),
            "linkedSmsSignatures" to cleanLinkedSigs,
            "rawSmsSender" to resolvedRawSender,
            "rawSmsBody" to resolvedRawBody,
            "rawSmsReceivedAtMillis" to resolvedRawTs,
            "linkedRawSmsMessages" to cleanLinkedRawSms,
            "referenceNumber" to expense.referenceNumber.take(100),
            "isExcludedFromExpense" to expense.isExcludedFromExpense,
            "refundedAmount" to expense.refundedAmount.coerceIn(0.0, expense.amount.coerceAtLeast(0.01)),
            "linkedRefundIds" to expense.linkedRefundIds.distinct().take(20),
            "refundOfTransactionId" to expense.refundOfTransactionId.take(128),
            "transactionDateMillis" to expense.transactionDateMillis.coerceAtLeast(1L),
            "memberUids" to expense.memberUids.ifEmpty { listOf(uid) }.distinct().take(20),
            "createdAt" to (expense.createdAt ?: FieldValue.serverTimestamp()),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        try {
            docRef.set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            throw e
        }
    }

    suspend fun linkDuplicateTransaction(
        primaryTx: ExpenseTransaction,
        duplicateTx: ExpenseTransaction
    ): Result<ExpenseTransaction> = runCatching {
        require(primaryTx.id != duplicateTx.id) { "Cannot link a transaction to itself." }
        if (isLocalMode(primaryTx.userId) || isLocalMode(duplicateTx.userId)) {
            return@runCatching LocalAccountDataStore.linkDuplicateTransaction(primaryTx, duplicateTx)
        }
        val uid = requireUserId()
        LocalAccountDataStore.cacheLinkedDuplicateSnapshot(primaryTx.id, duplicateTx)
        LocalAccountDataStore.getSmsMessageForTransaction(duplicateTx)?.let { dupSms ->
            val key = duplicateTx.smsSignature.ifBlank { duplicateTx.id }
            LocalAccountDataStore.cacheSmsMessage(
                signature = key,
                sender = dupSms.sender,
                body = dupSms.body,
                timestamp = dupSms.timestamp
            )
        }
        val combinedSignatures = buildList {
            addAll(primaryTx.linkedSmsSignatures)
            if (duplicateTx.smsSignature.isNotBlank()) add(duplicateTx.smsSignature)
            if (duplicateTx.smsSignature.isNotBlank() || duplicateTx.id.startsWith("sms_")) {
                add(duplicateTx.id)
            }
            addAll(duplicateTx.linkedSmsSignatures)
        }.distinct().take(20)

        val combinedTags = ExpenseTransaction.sanitizeTags(primaryTx.tags + duplicateTx.tags + "linked-duplicate")

        val cleanedPrimaryNotes = com.example.data.sms.SmsInboxReader.stripSyntheticAutoParsedNote(primaryTx.notes)
        val linkNoteSuffix = "[Linked Duplicate: ${duplicateTx.title} • ${duplicateTx.accountName}]"
        val combinedNotes = if (cleanedPrimaryNotes.contains(linkNoteSuffix)) {
            cleanedPrimaryNotes
        } else if (cleanedPrimaryNotes.isBlank()) {
            linkNoteSuffix
        } else {
            "$cleanedPrimaryNotes\n$linkNoteSuffix"
        }.take(500)

        val primaryDocRef = if (primaryTx.visibility == "SHARED" && primaryTx.householdId.isNotBlank()) {
            db.collection("households").document(primaryTx.householdId)
                .collection("shared_expenses").document(primaryTx.id)
        } else {
            db.collection("users").document(uid)
                .collection("personal_expenses").document(primaryTx.id)
        }

        val combinedLinkedRawSms = buildList {
            addAll(primaryTx.linkedRawSmsMessages)
            LocalAccountDataStore.getSmsMessageForTransaction(duplicateTx)?.let { dupSms ->
                val formatted = LocalAccountDataStore.formatRawSmsEntry(dupSms.sender, dupSms.body)
                if (formatted.isNotBlank()) add(formatted)
            }
            addAll(duplicateTx.linkedRawSmsMessages)
        }.distinct().take(20)

        val primaryResolvedSms = if (primaryTx.rawSmsBody.isBlank()) {
            LocalAccountDataStore.getSmsMessageForTransaction(primaryTx)
        } else {
            null
        }

        val primaryUpdate = buildMap<String, Any> {
            put("linkedSmsSignatures", combinedSignatures)
            put("linkedRawSmsMessages", combinedLinkedRawSms)
            put("tags", combinedTags)
            put("notes", combinedNotes)
            if (primaryResolvedSms != null) {
                put("rawSmsSender", primaryResolvedSms.sender.trim().ifBlank { "SMS" }.take(100))
                put("rawSmsBody", primaryResolvedSms.body.trim().take(2000))
                put("rawSmsReceivedAtMillis", primaryResolvedSms.timestamp.takeIf { it > 0L } ?: primaryTx.transactionDateMillis)
            }
            put("updatedAt", FieldValue.serverTimestamp())
        }

        primaryDocRef.update(primaryUpdate).await()

        deleteExpense(duplicateTx).getOrThrow()

        primaryTx.copy(
            linkedSmsSignatures = combinedSignatures,
            linkedRawSmsMessages = combinedLinkedRawSms,
            rawSmsSender = primaryTx.rawSmsSender.ifBlank { primaryResolvedSms?.sender.orEmpty() },
            rawSmsBody = primaryTx.rawSmsBody.ifBlank { primaryResolvedSms?.body.orEmpty() },
            rawSmsReceivedAtMillis = primaryTx.rawSmsReceivedAtMillis.takeIf { it > 0L }
                ?: (primaryResolvedSms?.timestamp ?: 0L),
            tags = combinedTags,
            notes = combinedNotes,
            updatedAt = com.google.firebase.Timestamp.now()
        )
    }

    /**
     * Unlinks previously merged duplicate transaction(s) from [primaryTx], clearing duplicate
     * metadata on [primaryTx] and restoring the unlinked duplicate transaction(s) back to storage.
     */
    suspend fun unlinkDuplicateTransaction(
        primaryTx: ExpenseTransaction
    ): Result<Pair<ExpenseTransaction, List<ExpenseTransaction>>> = runCatching {
        if (isLocalMode(primaryTx.userId)) {
            return@runCatching LocalAccountDataStore.unlinkDuplicateTransaction(primaryTx)
        }
        val uid = requireUserId()
        val cleanedPrimary = LocalAccountDataStore.stripLinkedDuplicateArtifacts(primaryTx)
        val primaryDocRef = if (primaryTx.visibility == "SHARED" && primaryTx.householdId.isNotBlank()) {
            db.collection("households").document(primaryTx.householdId)
                .collection("shared_expenses").document(primaryTx.id)
        } else {
            db.collection("users").document(uid)
                .collection("personal_expenses").document(primaryTx.id)
        }

        try {
            primaryDocRef.update(
                mapOf(
                    "linkedSmsSignatures" to emptyList<String>(),
                    "linkedRawSmsMessages" to emptyList<String>(),
                    "tags" to cleanedPrimary.tags,
                    "notes" to cleanedPrimary.notes,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, primaryDocRef.path)
            throw e
        }

        val restoredDuplicates = LocalAccountDataStore.popOrReconstructLinkedDuplicates(primaryTx)
            .filter { it.id != primaryTx.id }
            .map { dup ->
                val validId = dup.id
                    .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                    .trim('_')
                    .ifBlank { "restored_dup_${UUID.randomUUID().toString().replace("-", "").take(12)}" }
                    .take(120)
                dup.copy(
                    id = if (validId == primaryTx.id) "restored_${validId.take(110)}" else validId,
                    userId = uid,
                    userName = dup.userName.ifBlank { primaryTx.userName.ifBlank { "Me" } },
                    memberUids = dup.memberUids.ifEmpty { primaryTx.memberUids.ifEmpty { listOf(uid) } },
                    createdAt = null,
                    updatedAt = null
                )
            }

        for (dup in restoredDuplicates) {
            restoreExpense(dup).getOrThrow()
        }

        cleanedPrimary to restoredDuplicates
    }

    /**
     * Links [refundTx] (a cashback or refund credit) to [originalExpense] so the original expense's
     * net spend is reduced by the refund amount and the refund credit is excluded from income.
     */
    suspend fun linkRefundToExpense(
        refundTx: ExpenseTransaction,
        originalExpense: ExpenseTransaction
    ): Result<Pair<ExpenseTransaction, ExpenseTransaction>> = runCatching {
        require(refundTx.id != originalExpense.id) { "Cannot link a transaction to itself." }
        if (isLocalMode(originalExpense.userId) || isLocalMode(refundTx.userId)) {
            return@runCatching LocalAccountDataStore.linkRefundToExpense(refundTx, originalExpense)
        }
        val uid = requireUserId()
        val origRef = if (originalExpense.visibility == "SHARED" && originalExpense.householdId.isNotBlank()) {
            db.collection("households").document(originalExpense.householdId)
                .collection("shared_expenses").document(originalExpense.id)
        } else {
            db.collection("users").document(uid)
                .collection("personal_expenses").document(originalExpense.id)
        }
        val refundRef = if (refundTx.visibility == "SHARED" && refundTx.householdId.isNotBlank()) {
            db.collection("households").document(refundTx.householdId)
                .collection("shared_expenses").document(refundTx.id)
        } else {
            db.collection("users").document(uid)
                .collection("personal_expenses").document(refundTx.id)
        }

        val newRefundedAmount = (originalExpense.refundedAmount + refundTx.amount)
            .coerceIn(0.0, originalExpense.amount)
        val newLinkedIds = (originalExpense.linkedRefundIds + refundTx.id).distinct().take(20)
        val normalizedRefundCat = com.example.data.model.ExpenseCategories.normalizeCategory(refundTx.category)
        val resolvedRefundCategory = if (
            normalizedRefundCat.equals("Unknown", ignoreCase = true) ||
            normalizedRefundCat.equals("Salary & Income", ignoreCase = true)
        ) {
            "Refund"
        } else {
            refundTx.category
        }

        try {
            val batch = db.batch()
            batch.update(
                origRef,
                mapOf(
                    "refundedAmount" to newRefundedAmount,
                    "linkedRefundIds" to newLinkedIds,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                refundRef,
                buildMap<String, Any> {
                    put("refundOfTransactionId", originalExpense.id.take(128))
                    put("isExcludedFromExpense", true)
                    if (resolvedRefundCategory != refundTx.category) {
                        put("category", resolvedRefundCategory)
                    }
                    put("updatedAt", FieldValue.serverTimestamp())
                }
            )
            batch.commit().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, origRef.path)
            throw e
        }

        val updatedOriginal = originalExpense.copy(
            refundedAmount = newRefundedAmount,
            linkedRefundIds = newLinkedIds,
            updatedAt = com.google.firebase.Timestamp.now()
        )
        val updatedRefund = refundTx.copy(
            category = resolvedRefundCategory,
            refundOfTransactionId = originalExpense.id,
            isExcludedFromExpense = true,
            updatedAt = com.google.firebase.Timestamp.now()
        )
        updatedOriginal to updatedRefund
    }

    /**
     * Unlinks a previously linked refund/cashback credit from its original expense, restoring both.
     */
    suspend fun unlinkRefundFromExpense(
        refundTx: ExpenseTransaction,
        originalExpense: ExpenseTransaction?
    ): Result<Pair<ExpenseTransaction?, ExpenseTransaction>> = runCatching {
        if (isLocalMode(refundTx.userId) || (originalExpense != null && isLocalMode(originalExpense.userId))) {
            return@runCatching LocalAccountDataStore.unlinkRefundFromExpense(refundTx, originalExpense)
        }
        val uid = requireUserId()
        val refundRef = if (refundTx.visibility == "SHARED" && refundTx.householdId.isNotBlank()) {
            db.collection("households").document(refundTx.householdId)
                .collection("shared_expenses").document(refundTx.id)
        } else {
            db.collection("users").document(uid)
                .collection("personal_expenses").document(refundTx.id)
        }

        val updatedOriginal = originalExpense?.let { orig ->
            val remainingIds = orig.linkedRefundIds.filterNot { it == refundTx.id }
            val reducedAmount = if (remainingIds.isEmpty()) {
                0.0
            } else {
                (orig.refundedAmount - refundTx.amount).coerceAtLeast(0.0)
            }
            orig.copy(
                refundedAmount = reducedAmount,
                linkedRefundIds = remainingIds,
                updatedAt = com.google.firebase.Timestamp.now()
            )
        }

        try {
            val batch = db.batch()
            if (updatedOriginal != null) {
                val origRef = if (updatedOriginal.visibility == "SHARED" && updatedOriginal.householdId.isNotBlank()) {
                    db.collection("households").document(updatedOriginal.householdId)
                        .collection("shared_expenses").document(updatedOriginal.id)
                } else {
                    db.collection("users").document(uid)
                        .collection("personal_expenses").document(updatedOriginal.id)
                }
                batch.update(
                    origRef,
                    mapOf(
                        "refundedAmount" to updatedOriginal.refundedAmount,
                        "linkedRefundIds" to updatedOriginal.linkedRefundIds,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.update(
                refundRef,
                mapOf(
                    "refundOfTransactionId" to "",
                    "isExcludedFromExpense" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, refundRef.path)
            throw e
        }

        val updatedRefund = refundTx.copy(
            refundOfTransactionId = "",
            isExcludedFromExpense = false,
            updatedAt = com.google.firebase.Timestamp.now()
        )
        updatedOriginal to updatedRefund
    }

    /**
     * Clears an orphaned refund offset on [originalExpense] when its linked refund credit was
     * already deleted or is no longer present in the workspace.
     */
    suspend fun clearOrphanedRefundOffset(
        originalExpense: ExpenseTransaction
    ): Result<ExpenseTransaction> = runCatching {
        if (isLocalMode(originalExpense.userId)) {
            return@runCatching LocalAccountDataStore.clearOrphanedRefundOffset(originalExpense)
        }
        val uid = requireUserId()
        val origRef = if (originalExpense.visibility == "SHARED" && originalExpense.householdId.isNotBlank()) {
            db.collection("households").document(originalExpense.householdId)
                .collection("shared_expenses").document(originalExpense.id)
        } else {
            db.collection("users").document(uid)
                .collection("personal_expenses").document(originalExpense.id)
        }
        try {
            origRef.update(
                mapOf(
                    "refundedAmount" to 0.0,
                    "linkedRefundIds" to emptyList<String>(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, origRef.path)
            throw e
        }
        originalExpense.copy(
            refundedAmount = 0.0,
            linkedRefundIds = emptyList(),
            updatedAt = com.google.firebase.Timestamp.now()
        )
    }

    // --- CATEGORY BUDGETS (PERSONAL & HOUSEHOLD SHARED) ---

    fun observePersonalCategoryBudgets(userId: String): Flow<List<CategoryBudget>> {
        if (isLocalMode(userId)) {
            return LocalAccountDataStore.observePersonalCategoryBudgets(userId)
        }
        val path = "users/$userId/personal_budgets"
        return db.collection("users").document(userId).collection("personal_budgets")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(CategoryBudget::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logAndRethrow(error, OperationType.LIST, path)
            }
    }

    fun observeSharedCategoryBudgets(householdId: String, userId: String): Flow<List<CategoryBudget>> {
        if (isLocalMode(userId) || householdId.startsWith("local_")) {
            return LocalAccountDataStore.observeSharedCategoryBudgets(householdId)
        }
        val path = "households/$householdId/category_budgets"
        return db.collection("households").document(householdId).collection("category_budgets")
            .whereArrayContains("memberUids", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(CategoryBudget::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logAndRethrow(error, OperationType.LIST, path)
            }
    }

    suspend fun saveCategoryBudget(
        category: String,
        monthlyLimit: Double,
        alertThresholdPercent: Int = 80,
        isShared: Boolean,
        household: Household?
    ): Result<String> = runCatching {
        if (isLocalMode()) {
            val uid = requireLocalUserId()
            return@runCatching LocalAccountDataStore.saveCategoryBudget(
                uid = uid,
                category = category,
                monthlyLimit = monthlyLimit,
                alertThresholdPercent = alertThresholdPercent,
                isShared = isShared,
                household = household
            )
        }
        val uid = requireUserId()
        val effectiveShared = isShared && household != null
        val sanitizedId = category.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "general" }

        val docRef = if (effectiveShared) {
            db.collection("households").document(household!!.id)
                .collection("category_budgets").document(sanitizedId)
        } else {
            db.collection("users").document(uid)
                .collection("personal_budgets").document(sanitizedId)
        }

        val memberUids = if (effectiveShared) {
            (household!!.memberUids + uid).distinct().take(20)
        } else {
            listOf(uid)
        }

        val payload = mapOf(
            "userId" to uid,
            "householdId" to if (effectiveShared) household!!.id else "",
            "category" to category.take(60),
            "monthlyLimit" to monthlyLimit.coerceAtLeast(0.0),
            "alertThresholdPercent" to alertThresholdPercent.coerceIn(1, 100),
            "memberUids" to memberUids,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        try {
            docRef.set(payload).await()
            docRef.id
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            throw e
        }
    }

    suspend fun deleteCategoryBudget(budget: CategoryBudget, isShared: Boolean): Result<Unit> = runCatching {
        if (isLocalMode(budget.userId)) {
            LocalAccountDataStore.deleteCategoryBudget(budget.id)
            return@runCatching
        }
        val uid = requireUserId()
        val docRef = if (isShared && budget.householdId.isNotBlank()) {
            db.collection("households").document(budget.householdId)
                .collection("category_budgets").document(budget.id)
        } else {
            db.collection("users").document(uid)
                .collection("personal_budgets").document(budget.id)
        }
        try {
            docRef.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            throw e
        }
    }

    // --- FINANCIAL ACCOUNTS (BANK, CARD, UPI, WALLET, CASH) ---

    fun observeAccounts(userId: String): Flow<List<FinancialAccount>> {
        if (isLocalMode(userId)) {
            return LocalAccountDataStore.observeAccounts(userId)
        }
        val path = "users/$userId/accounts"
        return db.collection("users").document(userId).collection("accounts")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(FinancialAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logAndRethrow(error, OperationType.LIST, path)
            }
    }

    suspend fun upsertAccount(
        name: String,
        bankName: String,
        accountType: String,
        lastFourDigits: String,
        balance: Double,
        creditLimit: Double = 0.0,
        isSharedVisible: Boolean = true,
        asOfTimestampMillis: Long = Long.MAX_VALUE,
        linkedBankAccountId: String? = null,
        linkedBankAccountName: String? = null,
        monthlySpendLimit: Double? = null,
        billingCycleDay: Int? = null,
        spendLimitPeriod: String? = null,
        spendLimitStartMillis: Long? = null,
        spendLimitEndMillis: Long? = null,
        alertThresholdPercent: Int? = null,
        isHidden: Boolean? = null,
        explicitId: String? = null,
        updateBalance: Boolean = true,
        updateCreditLimit: Boolean = true,
        balanceSmsSender: String? = null,
        balanceSmsBody: String? = null,
        balanceSmsReceivedAtMillis: Long? = null,
        balanceSmsSignature: String? = null,
        isBalanceOnlySmsAlert: Boolean = false,
        householdIdForPrune: String? = null
    ): Result<String> = runCatching {
        if (isLocalMode()) {
            val uid = requireLocalUserId()
            return@runCatching LocalAccountDataStore.upsertAccount(
                uid = uid,
                name = name,
                bankName = bankName,
                accountType = accountType,
                lastFourDigits = lastFourDigits,
                balance = balance,
                creditLimit = creditLimit,
                isSharedVisible = isSharedVisible,
                asOfTimestampMillis = asOfTimestampMillis,
                linkedBankAccountId = linkedBankAccountId,
                linkedBankAccountName = linkedBankAccountName,
                monthlySpendLimit = monthlySpendLimit,
                billingCycleDay = billingCycleDay,
                spendLimitPeriod = spendLimitPeriod,
                spendLimitStartMillis = spendLimitStartMillis,
                spendLimitEndMillis = spendLimitEndMillis,
                alertThresholdPercent = alertThresholdPercent,
                isHidden = isHidden,
                explicitId = explicitId,
                updateBalance = updateBalance,
                updateCreditLimit = updateCreditLimit,
                balanceSmsSender = balanceSmsSender,
                balanceSmsBody = balanceSmsBody,
                balanceSmsReceivedAtMillis = balanceSmsReceivedAtMillis,
                balanceSmsSignature = balanceSmsSignature,
                isBalanceOnlySmsAlert = isBalanceOnlySmsAlert
            )
        }
        val uid = requireUserId()
        val validType = FinancialAccount.normalizeAccountType(accountType)
        val docKey = explicitId?.takeIf { it.isNotBlank() } ?: "${bankName}_${validType}_${lastFourDigits}"
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(64)
            .ifBlank { UUID.randomUUID().toString().take(16) }

        val hasIncomingBalanceSms = !balanceSmsBody.isNullOrBlank()
        val lastApplied = firestoreAccountTimestampMap[docKey] ?: Long.MIN_VALUE
        val lastBalanceApplied = firestoreAccountBalanceTimestampMap[docKey] ?: Long.MIN_VALUE
        val canApplyBalance = updateBalance && (
            asOfTimestampMillis == Long.MAX_VALUE ||
                lastBalanceApplied == Long.MIN_VALUE ||
                asOfTimestampMillis >= lastBalanceApplied
            )
        if (asOfTimestampMillis != Long.MAX_VALUE &&
            lastApplied != Long.MAX_VALUE &&
            asOfTimestampMillis < lastApplied &&
            !canApplyBalance &&
            !hasIncomingBalanceSms
        ) {
            return@runCatching docKey
        }
        if (asOfTimestampMillis != Long.MAX_VALUE && asOfTimestampMillis >= lastApplied) {
            firestoreAccountTimestampMap[docKey] = asOfTimestampMillis
        }

        val docRef = db.collection("users").document(uid).collection("accounts").document(docKey)
        try {
            val existingSnap = withTimeoutOrNull(3_000L) { docRef.get().await() }
            val virtSlug = "virtual_${name.trim().ifBlank { bankName }.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')}"
            val virtSnap = if (explicitId == null && existingSnap?.exists() != true && virtSlug != docKey) {
                withTimeoutOrNull(2_000L) {
                    db.collection("users").document(uid).collection("accounts").document(virtSlug).get().await()
                }?.takeIf { it.exists() }
            } else {
                null
            }
            val sourceSnap = if (existingSnap?.exists() == true) existingSnap else virtSnap
            val resolvedBalance = if (canApplyBalance) {
                if (asOfTimestampMillis == Long.MAX_VALUE) {
                    if (balance != 0.0) {
                        firestoreAccountBalanceTimestampMap[docKey] = System.currentTimeMillis()
                    }
                } else {
                    firestoreAccountBalanceTimestampMap[docKey] = asOfTimestampMillis
                }
                balance
            } else {
                sourceSnap?.getDouble("balance") ?: 0.0
            }
            val resolvedCreditLimit = if (updateCreditLimit) {
                creditLimit.coerceAtLeast(0.0)
            } else {
                (sourceSnap?.getDouble("creditLimit") ?: 0.0).coerceAtLeast(0.0)
            }
            val resolvedLinkedId = (linkedBankAccountId ?: sourceSnap?.getString("linkedBankAccountId") ?: "")
                .trim()
                .take(128)
            val resolvedLinkedName = (linkedBankAccountName ?: sourceSnap?.getString("linkedBankAccountName") ?: "")
                .trim()
                .take(100)
            val resolvedSpendLimit = (monthlySpendLimit ?: sourceSnap?.getDouble("monthlySpendLimit") ?: 0.0)
                .coerceAtLeast(0.0)
            val resolvedCycleDay = (billingCycleDay?.toLong() ?: sourceSnap?.getLong("billingCycleDay") ?: 1L)
                .coerceIn(1L, 31L)
            val resolvedPeriod = com.example.data.model.AccountLimitPeriod.fromRaw(
                spendLimitPeriod ?: sourceSnap?.getString("spendLimitPeriod")
            ).name
            val resolvedStartMillis = (spendLimitStartMillis ?: sourceSnap?.getLong("spendLimitStartMillis") ?: 0L)
                .coerceAtLeast(0L)
            val resolvedEndMillis = (spendLimitEndMillis ?: sourceSnap?.getLong("spendLimitEndMillis") ?: 0L)
                .coerceAtLeast(0L)
            val resolvedAlertPct = (alertThresholdPercent?.toLong() ?: sourceSnap?.getLong("alertThresholdPercent") ?: 80L)
                .coerceIn(1L, 100L)
            val resolvedHidden = isHidden ?: sourceSnap?.getBoolean("isHidden") ?: false

            // Merge & retain ONLY the latest 3 balance raw SMS entries; unlink & delete older balance-only SMS
            @Suppress("UNCHECKED_CAST")
            val existingRecentEntries = (sourceSnap?.get("recentBalanceSmsEntries") as? List<*>)
                ?.mapNotNull { it as? String }
                ?.filter { it.isNotBlank() }
                .orEmpty()
                .ifEmpty {
                    val legacyBody = sourceSnap?.getString("lastBalanceSmsBody").orEmpty().trim()
                    if (legacyBody.isNotBlank()) {
                        listOf(
                            FinancialAccount.formatBalanceSmsEntry(
                                com.example.data.model.AccountBalanceSmsRecord(
                                    receivedAtMillis = sourceSnap?.getLong("lastBalanceSmsReceivedAtMillis") ?: 0L,
                                    signature = "",
                                    sender = sourceSnap?.getString("lastBalanceSmsSender").orEmpty().ifBlank { "Bank SMS" },
                                    body = legacyBody,
                                    isBalanceOnlyAlert = false
                                )
                            )
                        )
                    } else {
                        emptyList()
                    }
                }
            val incomingBalanceRecords = if (hasIncomingBalanceSms) {
                val cleanBody = balanceSmsBody!!.trim().take(2000)
                val cleanSender = balanceSmsSender?.trim().orEmpty().ifBlank { "Bank SMS" }.take(100)
                val resolvedTs = (balanceSmsReceivedAtMillis ?: asOfTimestampMillis.takeIf { it != Long.MAX_VALUE } ?: System.currentTimeMillis()).coerceAtLeast(0L)
                val resolvedSig = balanceSmsSignature?.trim().orEmpty().ifBlank {
                    com.example.data.sms.SmsInboxReader.buildSmsContentKey(cleanBody, resolvedTs)
                }
                listOf(
                    com.example.data.model.AccountBalanceSmsRecord(
                        receivedAtMillis = resolvedTs,
                        signature = resolvedSig,
                        sender = cleanSender,
                        body = cleanBody,
                        isBalanceOnlyAlert = isBalanceOnlySmsAlert
                    )
                )
            } else {
                emptyList()
            }
            val (keptBalanceRecords, droppedBalanceRecords) = FinancialAccount.mergeAndPruneBalanceSms(
                existingEntries = existingRecentEntries,
                incomingRecords = incomingBalanceRecords
            )
            val formattedRecentEntries = keptBalanceRecords
                .map { FinancialAccount.formatBalanceSmsEntry(it) }
                .filter { it.isNotBlank() }
                .take(FinancialAccount.MAX_RECENT_BALANCE_SMS)
            val latestBalanceRecord = keptBalanceRecords.firstOrNull()
            val resolvedLastBalSender = latestBalanceRecord?.sender?.take(100)
                ?: sourceSnap?.getString("lastBalanceSmsSender").orEmpty().take(100)
            val resolvedLastBalBody = latestBalanceRecord?.body?.take(2000)
                ?: sourceSnap?.getString("lastBalanceSmsBody").orEmpty().take(2000)
            val resolvedLastBalTs = (latestBalanceRecord?.receivedAtMillis
                ?: sourceSnap?.getLong("lastBalanceSmsReceivedAtMillis")
                ?: 0L).coerceAtLeast(0L)

            val payload = hashMapOf<String, Any>(
                "userId" to uid,
                "name" to name.trim().ifBlank { bankName }.take(100),
                "bankName" to bankName.trim().ifBlank { "Bank" }.take(100),
                "accountType" to validType,
                "lastFourDigits" to lastFourDigits.trim().take(10),
                "balance" to resolvedBalance,
                "creditLimit" to resolvedCreditLimit,
                "linkedBankAccountId" to resolvedLinkedId,
                "linkedBankAccountName" to resolvedLinkedName,
                "monthlySpendLimit" to resolvedSpendLimit,
                "billingCycleDay" to resolvedCycleDay,
                "spendLimitPeriod" to resolvedPeriod,
                "spendLimitStartMillis" to resolvedStartMillis,
                "spendLimitEndMillis" to resolvedEndMillis,
                "alertThresholdPercent" to resolvedAlertPct,
                "isHidden" to resolvedHidden,
                "isSharedVisible" to isSharedVisible,
                "lastBalanceSmsSender" to resolvedLastBalSender,
                "lastBalanceSmsBody" to resolvedLastBalBody,
                "lastBalanceSmsReceivedAtMillis" to resolvedLastBalTs,
                "recentBalanceSmsEntries" to formattedRecentEntries,
                "createdAt" to (sourceSnap?.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val setTask = docRef.set(payload)
            withTimeoutOrNull(4_000L) { setTask.await() }
            if (virtSnap != null && virtSlug != docKey) {
                withTimeoutOrNull(2_000L) {
                    db.collection("users").document(uid).collection("accounts").document(virtSlug).delete().await()
                }
            }

            // Delete any dropped older balance-only raw SMS records locally and in Firestore
            val droppedBalanceAlerts = droppedBalanceRecords.filter { it.isBalanceOnlyAlert }
            if (droppedBalanceAlerts.isNotEmpty()) {
                val droppedSigs = droppedBalanceAlerts.mapNotNull { it.signature.takeIf { s -> s.isNotBlank() } }
                if (droppedSigs.isNotEmpty()) {
                    LocalAccountDataStore.pruneOlderBalanceSmsFromCache(droppedSigs)
                }
                val cleanHid = householdIdForPrune?.trim().orEmpty().takeIf { it.isNotBlank() && !it.startsWith("local_") }.orEmpty()
                val pruneBatch = db.batch()
                var pruneOps = 0
                for (older in droppedBalanceAlerts) {
                    val olderDocId = buildRawSmsDocId(
                        signature = older.signature,
                        sender = older.sender,
                        body = older.body,
                        receivedAtMillis = older.receivedAtMillis.coerceAtLeast(1L)
                    )
                    pruneBatch.delete(db.collection("users").document(uid).collection("raw_sms").document(olderDocId))
                    pruneOps++
                    if (cleanHid.isNotBlank()) {
                        pruneBatch.delete(db.collection("households").document(cleanHid).collection("raw_sms").document(olderDocId))
                        pruneOps++
                    }
                }
                if (pruneOps > 0) {
                    runCatching { withTimeoutOrNull(4_000L) { pruneBatch.commit().await() } }
                }
            }
            docRef.id
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            throw e
        }
    }

    /**
     * Applies daily/enquiry bank balance SMS updates (such as HDFC daily balance SMS) onto
     * existing matching accounts (or creates the bank account if not yet tracked) without
     * creating any synthetic transaction records.
     */
    suspend fun applyAccountBalanceUpdates(
        updates: List<com.ritesh.parser.core.ParsedBalanceUpdate>,
        isSharedVisible: Boolean = true,
        household: Household? = null,
        userName: String = ""
    ): Result<Int> = runCatching {
        if (updates.isEmpty()) return@runCatching 0
        if (isLocalMode()) {
            val uid = requireLocalUserId()
            return@runCatching LocalAccountDataStore.applyAccountBalanceUpdates(
                uid = uid,
                updates = updates,
                isSharedVisible = isSharedVisible
            )
        }
        val uid = requireUserId()
        val effectiveHouseholdId = household?.id.orEmpty().takeIf { it.isNotBlank() && !it.startsWith("local_") }.orEmpty()
        val householdMembers = if (effectiveHouseholdId.isNotBlank() && household != null) {
            (household.memberUids + uid).distinct().take(20)
        } else {
            listOf(uid)
        }
        val resolvedUserName = userName.trim().ifBlank { "Member" }
        val existingAccounts = withTimeoutOrNull(4_000L) {
            db.collection("users")
                .document(uid)
                .collection("accounts")
                .get()
                .await()
                .toObjects(FinancialAccount::class.java)
        }.orEmpty()

        var applied = 0
        for (update in updates.sortedBy { it.timestamp }) {
            val bankClean = update.bankName.trim().ifBlank { "Bank" }
            val digits = update.accountNumber?.trim().orEmpty()
            val accType = if (update.isFromCard) "CREDIT_CARD" else "BANK"
            val bankToken = bankClean
                .lowercase()
                .replace(Regex("[^a-z0-9\\s]+"), " ")
                .split(Regex("\\s+"))
                .firstOrNull { it.length >= 3 && it !in setOf("bank", "india", "the") }
                ?: bankClean.lowercase()

            val matchedExisting = if (digits.isNotBlank()) {
                existingAccounts
                    .filter { existing ->
                        val sameDigits = existing.lastFourDigits.equals(digits, ignoreCase = true) ||
                            (existing.lastFourDigits.length >= 4 && digits.length >= 4 &&
                                existing.lastFourDigits.takeLast(4).equals(digits.takeLast(4), ignoreCase = true))
                        val isCardMatch = if (update.isFromCard) {
                            FinancialAccount.normalizeAccountType(existing.accountType) == "CREDIT_CARD"
                        } else {
                            FinancialAccount.normalizeAccountType(existing.accountType) != "CREDIT_CARD"
                        }
                        val bankMatches = existing.bankName.contains(bankToken, ignoreCase = true) ||
                            existing.name.contains(bankToken, ignoreCase = true) ||
                            bankClean.contains(existing.bankName.trim(), ignoreCase = true)
                        sameDigits && isCardMatch && bankMatches
                    }
                    .sortedBy { if (FinancialAccount.normalizeAccountType(it.accountType) == accType) 0 else 1 }
                    .firstOrNull()
            } else {
                existingAccounts.firstOrNull { existing ->
                    FinancialAccount.normalizeAccountType(existing.accountType) == accType &&
                        existing.lastFourDigits.isBlank() &&
                        (existing.bankName.equals(bankClean, ignoreCase = true) ||
                            existing.name.contains(bankToken, ignoreCase = true))
                }
            }

            val balSig = com.example.data.sms.SmsInboxReader.buildSmsContentKey(update.smsBody, update.timestamp)
            val isPureBalanceAlert = com.ritesh.parser.core.bank.BankParserFactory.parseSms(
                smsBody = update.smsBody,
                sender = update.sender,
                timestamp = update.timestamp
            ) == null

            runCatching {
                upsertAccount(
                    name = matchedExisting?.name
                        ?: com.ritesh.parser.core.bank.BankParserFactory.formatBalanceAccountDisplayName(update),
                    bankName = matchedExisting?.bankName?.ifBlank { bankClean } ?: bankClean,
                    accountType = matchedExisting?.accountType ?: accType,
                    lastFourDigits = matchedExisting?.lastFourDigits?.ifBlank { digits } ?: digits,
                    balance = update.balance.toDouble(),
                    creditLimit = update.creditLimit?.toDouble() ?: (matchedExisting?.creditLimit ?: 0.0),
                    isSharedVisible = matchedExisting?.isSharedVisible ?: isSharedVisible,
                    asOfTimestampMillis = update.timestamp,
                    explicitId = matchedExisting?.id,
                    updateBalance = true,
                    updateCreditLimit = update.creditLimit != null,
                    balanceSmsSender = update.sender,
                    balanceSmsBody = update.smsBody,
                    balanceSmsReceivedAtMillis = update.timestamp,
                    balanceSmsSignature = balSig,
                    isBalanceOnlySmsAlert = isPureBalanceAlert,
                    householdIdForPrune = effectiveHouseholdId.takeIf { it.isNotBlank() }
                )
                if (isPureBalanceAlert && update.smsBody.isNotBlank()) {
                    val rawDocId = buildRawSmsDocId(
                        signature = balSig,
                        sender = update.sender,
                        body = update.smsBody,
                        receivedAtMillis = update.timestamp.coerceAtLeast(1L)
                    )
                    val targetShared = effectiveHouseholdId.isNotBlank()
                    val rawRef = if (targetShared) {
                        db.collection("households").document(effectiveHouseholdId).collection("raw_sms").document(rawDocId)
                    } else {
                        db.collection("users").document(uid).collection("raw_sms").document(rawDocId)
                    }
                    val rawPayload = buildRawSmsPayload(
                        uid = uid,
                        userName = resolvedUserName,
                        householdId = if (targetShared) effectiveHouseholdId else "",
                        smsSignature = balSig,
                        sender = update.sender,
                        body = update.smsBody,
                        receivedAtMillis = update.timestamp.coerceAtLeast(1L),
                        linkedTransactionId = "",
                        smsCategory = "BALANCE",
                        bankName = bankClean,
                        isShared = targetShared,
                        memberUids = if (targetShared) householdMembers else listOf(uid)
                    )
                    runCatching { withTimeoutOrNull(4_000L) { rawRef.set(rawPayload).await() } }
                }
                applied++
            }
        }
        applied
    }

    suspend fun updateAccountSpendLimit(
        account: FinancialAccount,
        monthlySpendLimit: Double,
        alertThresholdPercent: Int = 80,
        billingCycleDay: Int = account.billingCycleDay,
        spendLimitPeriod: String = account.spendLimitPeriod,
        spendLimitStartMillis: Long = account.spendLimitStartMillis,
        spendLimitEndMillis: Long = account.spendLimitEndMillis
    ): Result<Unit> = runCatching {
        val normalizedPeriod = com.example.data.model.AccountLimitPeriod.fromRaw(spendLimitPeriod).name
        val cleanStart = spendLimitStartMillis.coerceAtLeast(0L)
        val cleanEnd = spendLimitEndMillis.coerceAtLeast(0L)
        val sanitizedCycleDay = billingCycleDay.coerceIn(1, 31)
        if (isLocalMode()) {
            val uid = requireLocalUserId()
            LocalAccountDataStore.updateAccountSpendLimit(
                uid = uid,
                account = account,
                monthlySpendLimit = monthlySpendLimit,
                alertThresholdPercent = alertThresholdPercent,
                billingCycleDay = sanitizedCycleDay,
                spendLimitPeriod = normalizedPeriod,
                spendLimitStartMillis = cleanStart,
                spendLimitEndMillis = cleanEnd
            )
            return@runCatching
        }
        val uid = requireUserId()
        val sanitizedLimit = monthlySpendLimit.coerceAtLeast(0.0)
        val sanitizedAlert = alertThresholdPercent.toLong().coerceIn(1L, 100L)
        val docId = account.id.takeIf { it.isNotBlank() }
        if (docId == null) {
            upsertAccount(
                name = account.name,
                bankName = account.bankName.ifBlank { account.name },
                accountType = account.accountType,
                lastFourDigits = account.lastFourDigits,
                balance = account.balance,
                creditLimit = account.creditLimit,
                isSharedVisible = account.isSharedVisible,
                linkedBankAccountId = account.linkedBankAccountId,
                linkedBankAccountName = account.linkedBankAccountName,
                monthlySpendLimit = sanitizedLimit,
                billingCycleDay = sanitizedCycleDay,
                spendLimitPeriod = normalizedPeriod,
                spendLimitStartMillis = cleanStart,
                spendLimitEndMillis = cleanEnd,
                alertThresholdPercent = sanitizedAlert.toInt(),
                isHidden = account.isHidden
            ).getOrThrow()
            return@runCatching
        }

        val docRef = db.collection("users").document(uid).collection("accounts").document(docId)
        try {
            val existingSnap = withTimeoutOrNull(3_000L) { docRef.get().await() }
            if (existingSnap?.exists() == true) {
                val mergePayload = mapOf(
                    "monthlySpendLimit" to sanitizedLimit,
                    "billingCycleDay" to sanitizedCycleDay.toLong(),
                    "spendLimitPeriod" to normalizedPeriod,
                    "spendLimitStartMillis" to cleanStart,
                    "spendLimitEndMillis" to cleanEnd,
                    "alertThresholdPercent" to sanitizedAlert,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                withTimeoutOrNull(4_000L) {
                    docRef.set(mergePayload, com.google.firebase.firestore.SetOptions.merge()).await()
                }
            } else {
                upsertAccount(
                    name = account.name,
                    bankName = account.bankName.ifBlank { account.name },
                    accountType = account.accountType,
                    lastFourDigits = account.lastFourDigits,
                    balance = account.balance,
                    creditLimit = account.creditLimit,
                    isSharedVisible = account.isSharedVisible,
                    linkedBankAccountId = account.linkedBankAccountId,
                    linkedBankAccountName = account.linkedBankAccountName,
                    monthlySpendLimit = sanitizedLimit,
                    billingCycleDay = sanitizedCycleDay,
                    spendLimitPeriod = normalizedPeriod,
                    spendLimitStartMillis = cleanStart,
                    spendLimitEndMillis = cleanEnd,
                    alertThresholdPercent = sanitizedAlert.toInt(),
                    isHidden = account.isHidden,
                    explicitId = docId
                ).getOrThrow()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            throw e
        }
    }

    suspend fun setAccountHidden(
        account: FinancialAccount,
        hidden: Boolean
    ): Result<Unit> = runCatching {
        if (isLocalMode()) {
            val uid = requireLocalUserId()
            LocalAccountDataStore.setAccountHidden(uid, account, hidden)
            return@runCatching
        }
        val uid = requireUserId()
        val docId = account.id.takeIf { it.isNotBlank() }
        if (docId == null) {
            upsertAccount(
                name = account.name,
                bankName = account.bankName.ifBlank { account.name },
                accountType = account.accountType,
                lastFourDigits = account.lastFourDigits,
                balance = account.balance,
                creditLimit = account.creditLimit,
                isSharedVisible = account.isSharedVisible,
                linkedBankAccountId = account.linkedBankAccountId,
                linkedBankAccountName = account.linkedBankAccountName,
                monthlySpendLimit = account.monthlySpendLimit,
                billingCycleDay = account.billingCycleDay,
                spendLimitPeriod = account.spendLimitPeriod,
                spendLimitStartMillis = account.spendLimitStartMillis,
                spendLimitEndMillis = account.spendLimitEndMillis,
                alertThresholdPercent = account.alertThresholdPercent.toInt(),
                isHidden = hidden
            ).getOrThrow()
            return@runCatching
        }

        val docRef = db.collection("users").document(uid).collection("accounts").document(docId)
        try {
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                docRef.update(
                    mapOf(
                        "isHidden" to hidden,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                upsertAccount(
                    name = account.name,
                    bankName = account.bankName.ifBlank { account.name },
                    accountType = account.accountType,
                    lastFourDigits = account.lastFourDigits,
                    balance = account.balance,
                    creditLimit = account.creditLimit,
                    isSharedVisible = account.isSharedVisible,
                    linkedBankAccountId = account.linkedBankAccountId,
                    linkedBankAccountName = account.linkedBankAccountName,
                    monthlySpendLimit = account.monthlySpendLimit,
                    billingCycleDay = account.billingCycleDay,
                    spendLimitPeriod = account.spendLimitPeriod,
                    spendLimitStartMillis = account.spendLimitStartMillis,
                    spendLimitEndMillis = account.spendLimitEndMillis,
                    alertThresholdPercent = account.alertThresholdPercent.toInt(),
                    isHidden = hidden,
                    explicitId = docId
                ).getOrThrow()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            throw e
        }
    }

    suspend fun deleteAccount(accountId: String): Result<Unit> = runCatching {
        if (isLocalMode()) {
            LocalAccountDataStore.deleteAccount(accountId)
            return@runCatching
        }
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("accounts").document(accountId)
        try {
            docRef.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            throw e
        }
    }

    /**
     * Permanently hard-deletes ALL user data from Firestore (`personal_expenses`, `personal_budgets`,
     * `accounts`, `users/{uid}`, and sole-member `households` + `shared_expenses` + `category_budgets`
     * + `household_codes`, or removes the user & their authored documents from multi-member households)
     * as well as local storage. Never soft-deletes (`deleted = true`).
     */
    suspend fun deleteAllUserData(uidOverride: String? = null): Result<Unit> = runCatching {
        val uid = uidOverride?.takeIf { it.isNotBlank() } ?: requireUserId()
        val capturedEmail = currentFirebaseUser?.email
            ?.takeIf { it.isNotBlank() }
            ?: LocalAccountSessionManager.getCurrentUser()?.email.orEmpty()
        if (isLocalMode(uid)) {
            LocalAccountDataStore.deleteAllUserData(uid, capturedEmail)
            return@runCatching
        }

        suspend fun deleteDocsInBatches(docs: List<DocumentSnapshot>, pathForError: String) {
            if (docs.isEmpty()) return
            for (chunk in docs.chunked(350)) {
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                try {
                    withTimeoutOrNull(3_000L) { batch.commit().await() }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.DELETE, pathForError)
                }
            }
        }

        try {
            val userRef = db.collection("users").document(uid)

            // 1. Hard-delete all personal subcollections (each bounded so offline/stalled backend never hangs)
            val personalExpensesPath = "users/$uid/personal_expenses"
            val personalExpensesDocs = try {
                withTimeoutOrNull(4_000L) {
                    userRef.collection("personal_expenses").get().await().documents
                }.orEmpty()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.LIST, personalExpensesPath)
                emptyList()
            }
            deleteDocsInBatches(personalExpensesDocs, personalExpensesPath)

            val personalBudgetsPath = "users/$uid/personal_budgets"
            val personalBudgetsDocs = try {
                withTimeoutOrNull(4_000L) {
                    userRef.collection("personal_budgets").get().await().documents
                }.orEmpty()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.LIST, personalBudgetsPath)
                emptyList()
            }
            deleteDocsInBatches(personalBudgetsDocs, personalBudgetsPath)

            val accountsPath = "users/$uid/accounts"
            val accountsDocs = try {
                withTimeoutOrNull(4_000L) {
                    userRef.collection("accounts").get().await().documents
                }.orEmpty()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.LIST, accountsPath)
                emptyList()
            }
            deleteDocsInBatches(accountsDocs, accountsPath)

            val personalRawSmsPath = "users/$uid/raw_sms"
            val personalRawSmsDocs = try {
                withTimeoutOrNull(4_000L) {
                    userRef.collection("raw_sms").get().await().documents
                }.orEmpty()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.LIST, personalRawSmsPath)
                emptyList()
            }
            deleteDocsInBatches(personalRawSmsDocs, personalRawSmsPath)

            // 2. Discover all households where user is a member (plus activeHouseholdId if set)
            val userSnap = try {
                withTimeoutOrNull(3_000L) { userRef.get().await() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.GET, userRef.path)
                null
            }
            val activeHid = userSnap?.getString("activeHouseholdId").orEmpty()

            val queriedHouseholds = try {
                withTimeoutOrNull(4_000L) {
                    db.collection("households")
                        .whereArrayContains("memberUids", uid)
                        .get()
                        .await()
                        .documents
                }.orEmpty()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.LIST, "households")
                emptyList()
            }

            val householdDocsById = queriedHouseholds.associateBy { it.id }.toMutableMap()
            if (activeHid.isNotBlank() && !householdDocsById.containsKey(activeHid)) {
                try {
                    val activeSnap = withTimeoutOrNull(3_000L) {
                        db.collection("households").document(activeHid).get().await()
                    }
                    if (activeSnap != null && activeSnap.exists()) {
                        householdDocsById[activeHid] = activeSnap
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                }
            }

            for ((hid, hhSnap) in householdDocsById) {
                val hh = hhSnap.toObject(Household::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: continue
                if (uid !in hh.memberUids && hh.ownerUid != uid) continue

                val sharedExpPath = "households/$hid/shared_expenses"
                val sharedExpDocs = try {
                    withTimeoutOrNull(4_000L) {
                        db.collection("households").document(hid)
                            .collection("shared_expenses")
                            .whereArrayContains("memberUids", uid)
                            .get()
                            .await()
                            .documents
                    }.orEmpty()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.LIST, sharedExpPath)
                    emptyList()
                }

                val sharedBudPath = "households/$hid/category_budgets"
                val sharedBudDocs = try {
                    withTimeoutOrNull(4_000L) {
                        db.collection("households").document(hid)
                            .collection("category_budgets")
                            .whereArrayContains("memberUids", uid)
                            .get()
                            .await()
                            .documents
                    }.orEmpty()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.LIST, sharedBudPath)
                    emptyList()
                }

                val sharedRawSmsPath = "households/$hid/raw_sms"
                val sharedRawSmsDocs = try {
                    withTimeoutOrNull(4_000L) {
                        db.collection("households").document(hid)
                            .collection("raw_sms")
                            .whereArrayContains("memberUids", uid)
                            .get()
                            .await()
                            .documents
                    }.orEmpty()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.LIST, sharedRawSmsPath)
                    emptyList()
                }

                val remainingMembers = hh.memberUids.filter { it.isNotBlank() && it != uid }
                if (remainingMembers.isEmpty()) {
                    deleteDocsInBatches(sharedExpDocs, sharedExpPath)
                    deleteDocsInBatches(sharedBudDocs, sharedBudPath)
                    deleteDocsInBatches(sharedRawSmsDocs, sharedRawSmsPath)

                    if (hh.joinCode.isNotBlank() && hh.ownerUid == uid) {
                        val codeRef = db.collection("household_codes").document(hh.joinCode)
                        try {
                            withTimeoutOrNull(3_000L) { codeRef.delete().await() }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                        }
                    }
                    if (hh.ownerUid == uid) {
                        val hhRef = db.collection("households").document(hid)
                        try {
                            withTimeoutOrNull(3_000L) { hhRef.delete().await() }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            handleFirestoreError(e, OperationType.DELETE, hhRef.path)
                        }
                    }
                } else {
                    val userAuthoredSharedExpenses = sharedExpDocs.filter { it.getString("userId") == uid }
                    val userAuthoredSharedBudgets = sharedBudDocs.filter { it.getString("userId") == uid }
                    val userAuthoredSharedRawSms = sharedRawSmsDocs.filter { it.getString("userId") == uid }
                    deleteDocsInBatches(userAuthoredSharedExpenses, sharedExpPath)
                    deleteDocsInBatches(userAuthoredSharedBudgets, sharedBudPath)
                    deleteDocsInBatches(userAuthoredSharedRawSms, sharedRawSmsPath)

                    val newOwnerUid = if (hh.ownerUid == uid) remainingMembers.first() else hh.ownerUid
                    if (hh.ownerUid == uid && hh.joinCode.isNotBlank()) {
                        val codeRef = db.collection("household_codes").document(hh.joinCode)
                        try {
                            withTimeoutOrNull(3_000L) {
                                codeRef.update(
                                    mapOf(
                                        "ownerUid" to newOwnerUid,
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                ).await()
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                        }
                    }

                    val hhRef = db.collection("households").document(hid)
                    val updatedNames = hh.memberNames.filterKeys { it != uid }
                    val updatedEmails = hh.memberEmails.filterKeys { it != uid }
                    val currentEmail = hh.memberEmails[uid].orEmpty()
                    val updatedInvites = if (currentEmail.isNotBlank()) {
                        hh.invitedEmails.filterNot { it.equals(currentEmail, ignoreCase = true) }
                    } else {
                        hh.invitedEmails
                    }
                    try {
                        withTimeoutOrNull(3_000L) {
                            hhRef.update(
                                mapOf(
                                    "ownerUid" to newOwnerUid,
                                    "memberUids" to remainingMembers,
                                    "memberNames" to updatedNames,
                                    "memberEmails" to updatedEmails,
                                    "invitedEmails" to updatedInvites,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        handleFirestoreError(e, OperationType.UPDATE, hhRef.path)
                    }
                }
            }

            // 3. Hard-delete user profile document
            try {
                withTimeoutOrNull(3_000L) { userRef.delete().await() }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        } finally {
            firestoreAccountTimestampMap.clear()
            firestoreAccountBalanceTimestampMap.clear()
            LocalAccountDataStore.deleteAllUserData(uid, capturedEmail)
        }
    }

    // --- RAW SMS CLOUD SYNC, BACKFILL & HOUSEHOLD MEMBER PROPAGATION ---

    data class RawSmsBackfillResult(
        val updatedExpensesCount: Int = 0,
        val uploadedRawSmsCount: Int = 0
    ) {
        val totalSyncedCount: Int get() = updatedExpensesCount + uploadedRawSmsCount
    }

    fun observePersonalRawSms(userId: String): Flow<List<RawSmsMessage>> {
        if (isLocalMode(userId)) {
            return LocalAccountDataStore.smsRawMessages.map { map ->
                map.values.map { rec ->
                    RawSmsMessage(
                        id = buildRawSmsDocId(rec.signature, rec.sender, rec.body, rec.timestamp),
                        userId = userId,
                        smsSignature = rec.signature,
                        sender = rec.sender,
                        body = rec.body,
                        receivedAtMillis = rec.timestamp,
                        smsCategory = "TRANSACTION",
                        visibility = "PERSONAL",
                        memberUids = listOf(userId)
                    )
                }.sortedByDescending { it.receivedAtMillis }
            }
        }
        val path = "users/$userId/raw_sms"
        return db.collection("users").document(userId).collection("raw_sms")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(RawSmsMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.receivedAtMillis }
            }
            .catch { error ->
                logAndRethrow(error, OperationType.LIST, path)
            }
    }

    fun observeSharedRawSms(householdId: String, userId: String): Flow<List<RawSmsMessage>> {
        if (isLocalMode(userId) || householdId.startsWith("local_")) {
            return observePersonalRawSms(userId)
        }
        val path = "households/$householdId/raw_sms"
        return db.collection("households").document(householdId).collection("raw_sms")
            .whereArrayContains("memberUids", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(RawSmsMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.receivedAtMillis }
            }
            .catch { error ->
                logAndRethrow(error, OperationType.LIST, path)
            }
    }

    /**
     * Auto-populates missing raw SMS fields (`rawSmsSender`, `rawSmsBody`, `rawSmsReceivedAtMillis`,
     * `linkedRawSmsMessages`) onto existing personal & shared transactions AND uploads any unstored
     * financial raw SMS records to `/users/{uid}/raw_sms` and `/households/{householdId}/raw_sms`.
     * Designed to run seamlessly during every SMS sync/resync so previously synced transactions get
     * their raw SMS backfilled in the cloud for all family members and web dashboards.
     */
    suspend fun backfillMissingRawSms(
        scannedRawSms: List<ScannedRawSmsItem>,
        userName: String,
        household: Household?
    ): Result<RawSmsBackfillResult> = runCatching {
        if (isLocalMode()) {
            val uid = requireLocalUserId()
            val updatedLocal = LocalAccountDataStore.backfillMissingRawSms(uid, scannedRawSms)
            return@runCatching RawSmsBackfillResult(
                updatedExpensesCount = updatedLocal,
                uploadedRawSmsCount = 0
            )
        }
        val uid = requireUserId()
        val effectiveHouseholdId = household?.id.orEmpty().takeIf { it.isNotBlank() && !it.startsWith("local_") }.orEmpty()
        val householdMembers = if (effectiveHouseholdId.isNotBlank() && household != null) {
            (household.memberUids + uid).distinct().take(20)
        } else {
            listOf(uid)
        }

        // Build lookup index combining freshly scanned inbox SMS + any locally cached raw SMS records
        val bySignature = linkedMapOf<String, ScannedRawSmsItem>()
        val byContentKey = mutableMapOf<String, ScannedRawSmsItem>()
        val byAmountAndType = mutableMapOf<String, MutableList<ScannedRawSmsItem>>()

        fun indexItem(item: ScannedRawSmsItem) {
            val cleanBody = item.body.trim()
            if (cleanBody.isBlank()) return
            val cleanSig = item.signature.trim().removePrefix("sms_")
            if (cleanSig.isNotBlank()) {
                bySignature.putIfAbsent(cleanSig, item)
                bySignature.putIfAbsent("sms_$cleanSig", item)
                bySignature.putIfAbsent(item.signature.trim(), item)
            }
            if (item.receivedAtMillis > 0L) {
                com.example.data.sms.SmsInboxReader.buildSmsAdjacentContentKeys(cleanBody, item.receivedAtMillis)
                    .forEach { key -> byContentKey.putIfAbsent(key, item) }
            }
            if (item.amount > 0.0 && item.type.isNotBlank()) {
                val amtKey = "${item.type.uppercase(java.util.Locale.US)}|${String.format(java.util.Locale.US, "%.2f", item.amount)}"
                byAmountAndType.getOrPut(amtKey) { mutableListOf() }.add(item)
            }
        }

        scannedRawSms.forEach(::indexItem)
        LocalAccountDataStore.getAllCachedSmsRecords().forEach { (sig, rec) ->
            if (rec.body.isNotBlank() &&
                !rec.sender.equals("Cash", ignoreCase = true) &&
                !com.example.data.sms.SmsInboxReader.isSyntheticAutoParsedText(rec.body)
            ) {
                val cleanSig = sig.trim().removePrefix("sms_")
                if (!bySignature.containsKey(cleanSig)) {
                    indexItem(
                        ScannedRawSmsItem(
                            signature = cleanSig.ifBlank { sig },
                            sender = rec.sender.ifBlank { "SMS" },
                            body = rec.body,
                            receivedAtMillis = rec.timestamp.coerceAtLeast(1L),
                            smsCategory = "TRANSACTION"
                        )
                    )
                }
            }
        }

        if (bySignature.isEmpty() && scannedRawSms.isEmpty()) {
            return@runCatching RawSmsBackfillResult()
        }

        // 1. Fetch existing personal & shared transactions plus existing raw_sms docs
        val personalExpDocs = runCatching {
            withTimeoutOrNull(8_000L) {
                db.collection("users").document(uid).collection("personal_expenses").get().await().documents
            }.orEmpty()
        }.getOrDefault(emptyList())

        val sharedExpDocs = if (effectiveHouseholdId.isNotBlank()) {
            runCatching {
                withTimeoutOrNull(8_000L) {
                    db.collection("households").document(effectiveHouseholdId)
                        .collection("shared_expenses")
                        .whereArrayContains("memberUids", uid)
                        .get()
                        .await()
                        .documents
                }.orEmpty()
            }.getOrDefault(emptyList())
        } else {
            emptyList()
        }

        val existingPersonalRawIds = runCatching {
            withTimeoutOrNull(6_000L) {
                db.collection("users").document(uid).collection("raw_sms").get().await().documents
            }.orEmpty()
        }.getOrDefault(emptyList()).associateBy { it.id }

        val existingSharedRawDocs = if (effectiveHouseholdId.isNotBlank()) {
            runCatching {
                withTimeoutOrNull(6_000L) {
                    db.collection("households").document(effectiveHouseholdId)
                        .collection("raw_sms")
                        .whereArrayContains("memberUids", uid)
                        .get()
                        .await()
                        .documents
                }.orEmpty()
            }.getOrDefault(emptyList()).associateBy { it.id }
        } else {
            emptyMap()
        }

        fun resolveItemForTransaction(tx: ExpenseTransaction): ScannedRawSmsItem? {
            val sig = tx.smsSignature.trim()
            val cleanSig = sig.removePrefix("sms_")
            val cleanDocId = tx.id.trim().removePrefix("sms_")
            bySignature[sig]?.let { return it }
            if (cleanSig.isNotBlank()) bySignature[cleanSig]?.let { return it }
            if (tx.id.startsWith("sms_") && cleanDocId.isNotBlank()) {
                bySignature[cleanDocId]?.let { return it }
            }
            val notesBody = com.example.data.sms.SmsInboxReader.extractRawSmsBodyFromNotes(tx.notes)
            if (notesBody.isNotBlank() && tx.transactionDateMillis > 0L) {
                com.example.data.sms.SmsInboxReader.buildSmsAdjacentContentKeys(notesBody, tx.transactionDateMillis)
                    .firstNotNullOfOrNull { byContentKey[it] }
                    ?.let { return it }
            }
            // Fallback match for transactions created by an older signature format:
            // same userId + same type + exact amount + (matching reference OR timestamp within ±5 min)
            val amtKey = "${tx.type.uppercase(java.util.Locale.US)}|${String.format(java.util.Locale.US, "%.2f", tx.amount)}"
            val candidates = byAmountAndType[amtKey].orEmpty()
            if (candidates.isNotEmpty()) {
                val txRef = tx.referenceNumber.trim()
                if (txRef.isNotBlank()) {
                    candidates.firstOrNull {
                        it.referenceNumber.equals(txRef, ignoreCase = true) &&
                            kotlin.math.abs(it.receivedAtMillis - tx.transactionDateMillis) <= 86_400_000L
                    }?.let { return it }
                }
                candidates
                    .filter { kotlin.math.abs(it.receivedAtMillis - tx.transactionDateMillis) <= 300_000L }
                    .minByOrNull { kotlin.math.abs(it.receivedAtMillis - tx.transactionDateMillis) }
                    ?.let { return it }
            }
            return null
        }

        // Track linked transaction scope per rawSmsDocId so raw_sms goes into the matching scope
        data class LinkedScopeInfo(
            val txId: String,
            val isShared: Boolean,
            val bankName: String
        )
        val rawDocScopeMap = mutableMapOf<String, LinkedScopeInfo>()
        val expenseUpdates = mutableListOf<Pair<com.google.firebase.firestore.DocumentReference, Map<String, Any>>>()
        val extraRawItemsFromExpenses = mutableListOf<ScannedRawSmsItem>()

        fun processExpenseDocs(docs: List<DocumentSnapshot>, isSharedCollection: Boolean) {
            for (doc in docs) {
                val tx = doc.toObject(ExpenseTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: continue
                if (tx.userId != uid) continue

                val matched = resolveItemForTransaction(tx)
                val existingRawBody = tx.rawSmsBody.trim()
                val resolvedBody = existingRawBody.ifBlank { matched?.body?.trim().orEmpty() }.take(2000)
                val resolvedSender = tx.rawSmsSender.trim()
                    .ifBlank { matched?.sender?.trim().orEmpty() }
                    .ifBlank { if (resolvedBody.isNotBlank()) "SMS" else "" }
                    .take(100)
                val resolvedTs = tx.rawSmsReceivedAtMillis.takeIf { it > 0L }
                    ?: matched?.receivedAtMillis?.takeIf { it > 0L }
                    ?: if (resolvedBody.isNotBlank()) tx.transactionDateMillis.coerceAtLeast(1L) else 0L

                val resolvedLinkedRaw = if (tx.linkedSmsSignatures.isNotEmpty()) {
                    buildList {
                        addAll(tx.linkedRawSmsMessages)
                        tx.linkedSmsSignatures.forEach { lSig ->
                            val cleanLSig = lSig.trim().removePrefix("sms_")
                            val lItem = bySignature[lSig] ?: bySignature[cleanLSig]
                            if (lItem != null) {
                                val formatted = LocalAccountDataStore.formatRawSmsEntry(lItem.sender, lItem.body)
                                if (formatted.isNotBlank()) add(formatted)
                            }
                        }
                    }.distinct().take(20)
                } else {
                    tx.linkedRawSmsMessages
                }

                val needsRawBackfill = existingRawBody.isBlank() && resolvedBody.isNotBlank()
                val needsLinkedBackfill = resolvedLinkedRaw.size > tx.linkedRawSmsMessages.size
                val needsMemberSync = isSharedCollection &&
                    effectiveHouseholdId.isNotBlank() &&
                    householdMembers.any { it !in tx.memberUids }

                if (needsRawBackfill || needsLinkedBackfill || needsMemberSync) {
                    val updateMap = buildMap<String, Any> {
                        if (needsRawBackfill) {
                            put("rawSmsSender", resolvedSender)
                            put("rawSmsBody", resolvedBody)
                            put("rawSmsReceivedAtMillis", resolvedTs)
                        }
                        if (needsLinkedBackfill) {
                            put("linkedRawSmsMessages", resolvedLinkedRaw)
                        }
                        if (needsMemberSync) {
                            put("memberUids", householdMembers)
                        }
                        put("updatedAt", FieldValue.serverTimestamp())
                    }
                    expenseUpdates.add(doc.reference to updateMap)
                }

                if (resolvedBody.isNotBlank()) {
                    val effectiveSig = tx.smsSignature.ifBlank { matched?.signature.orEmpty() }.ifBlank { doc.id }
                    val rawDocId = buildRawSmsDocId(
                        signature = effectiveSig,
                        sender = resolvedSender,
                        body = resolvedBody,
                        receivedAtMillis = resolvedTs.coerceAtLeast(1L)
                    )
                    rawDocScopeMap[rawDocId] = LinkedScopeInfo(
                        txId = doc.id,
                        isShared = isSharedCollection && effectiveHouseholdId.isNotBlank(),
                        bankName = matched?.bankName?.ifBlank { tx.accountName } ?: tx.accountName
                    )
                    if (matched == null) {
                        extraRawItemsFromExpenses.add(
                            ScannedRawSmsItem(
                                signature = effectiveSig,
                                sender = resolvedSender,
                                body = resolvedBody,
                                receivedAtMillis = resolvedTs.coerceAtLeast(1L),
                                smsCategory = "TRANSACTION",
                                bankName = tx.accountName
                            )
                        )
                    }
                }
            }
        }

        processExpenseDocs(personalExpDocs, isSharedCollection = false)
        processExpenseDocs(sharedExpDocs, isSharedCollection = true)

        var updatedExpensesCount = 0
        for (chunk in expenseUpdates.chunked(300)) {
            val batch = db.batch()
            chunk.forEach { (ref, map) -> batch.update(ref, map) }
            runCatching {
                withTimeoutOrNull(10_000L) { batch.commit().await() }
                updatedExpensesCount += chunk.size
            }
        }

        // 2. Upload all missing (or stale-memberUids) raw SMS records into raw_sms collection
        val uniqueItemsByDocId = linkedMapOf<String, ScannedRawSmsItem>()
        (scannedRawSms + extraRawItemsFromExpenses + bySignature.values).forEach { item ->
            val cleanBody = item.body.trim()
            if (cleanBody.isBlank()) return@forEach
            val docId = buildRawSmsDocId(
                signature = item.signature,
                sender = item.sender,
                body = cleanBody,
                receivedAtMillis = item.receivedAtMillis.coerceAtLeast(1L)
            )
            uniqueItemsByDocId.putIfAbsent(docId, item)
        }

        val rawSmsWrites = mutableListOf<Pair<com.google.firebase.firestore.DocumentReference, Map<String, Any>>>()
        for ((docId, item) in uniqueItemsByDocId) {
            val scopeInfo = rawDocScopeMap[docId]
            val targetShared = when {
                scopeInfo != null -> scopeInfo.isShared && effectiveHouseholdId.isNotBlank()
                else -> effectiveHouseholdId.isNotBlank()
            }
            val existingDoc = if (targetShared) existingSharedRawDocs[docId] else existingPersonalRawIds[docId]
            val existingOwnerUid = existingDoc?.getString("userId").orEmpty()
            if (existingDoc != null && existingOwnerUid.isNotBlank() && existingOwnerUid != uid) {
                continue
            }
            @Suppress("UNCHECKED_CAST")
            val existingMembers = (existingDoc?.get("memberUids") as? List<String>).orEmpty()
            val existingLinkedTxId = existingDoc?.getString("linkedTransactionId").orEmpty()
            val desiredLinkedTxId = scopeInfo?.txId ?: existingLinkedTxId
            val needsWrite = existingDoc == null ||
                (targetShared && householdMembers.any { it !in existingMembers }) ||
                (desiredLinkedTxId.isNotBlank() && existingLinkedTxId.isBlank())

            if (!needsWrite) continue

            val targetRef = if (targetShared) {
                db.collection("households").document(effectiveHouseholdId).collection("raw_sms").document(docId)
            } else {
                db.collection("users").document(uid).collection("raw_sms").document(docId)
            }
            val payload = buildRawSmsPayload(
                uid = uid,
                userName = userName,
                householdId = if (targetShared) effectiveHouseholdId else "",
                smsSignature = item.signature.ifBlank { docId },
                sender = item.sender,
                body = item.body,
                receivedAtMillis = item.receivedAtMillis.coerceAtLeast(1L),
                linkedTransactionId = desiredLinkedTxId,
                smsCategory = item.smsCategory,
                bankName = scopeInfo?.bankName?.ifBlank { item.bankName } ?: item.bankName,
                isShared = targetShared,
                memberUids = if (targetShared) householdMembers else listOf(uid),
                existingCreatedAt = existingDoc?.getTimestamp("createdAt")
            )
            rawSmsWrites.add(targetRef to payload)
        }

        var uploadedRawSmsCount = 0
        for (chunk in rawSmsWrites.chunked(300)) {
            val batch = db.batch()
            chunk.forEach { (ref, payload) -> batch.set(ref, payload) }
            runCatching {
                withTimeoutOrNull(10_000L) { batch.commit().await() }
                uploadedRawSmsCount += chunk.size
            }
        }

        // 3. Enforce latest-3 balance-only raw SMS cap per account: delete any older BALANCE raw_sms docs
        //    owned by this user from both personal and shared raw_sms collections.
        data class BalanceRawCandidate(
            val ref: com.google.firebase.firestore.DocumentReference,
            val accountBucket: String,
            val receivedAtMillis: Long,
            val signature: String
        )
        fun resolveBalanceBucket(bankName: String, sender: String, body: String, ts: Long, explicitAccountKey: String = ""): String {
            if (explicitAccountKey.isNotBlank()) return explicitAccountKey.lowercase()
            val parsedBal = runCatching {
                com.ritesh.parser.core.bank.BankParserFactory.parseBalanceSms(body, sender, ts)
            }.getOrNull()
            if (parsedBal != null) {
                return "${parsedBal.bankName.lowercase()}|${parsedBal.isFromCard}|${parsedBal.accountNumber.orEmpty()}"
            }
            val digitsMatch = Regex("(?:a/c|acct|account|card|xx|x{2,})\\D{0,6}(\\d{4})", RegexOption.IGNORE_CASE)
                .find(body)?.groupValues?.getOrNull(1).orEmpty()
            return "${bankName.trim().lowercase().ifBlank { sender.trim().lowercase() }}|$digitsMatch"
        }

        val balanceDocsToEvaluate = linkedMapOf<String, BalanceRawCandidate>()
        fun registerBalanceDoc(
            ref: com.google.firebase.firestore.DocumentReference,
            doc: DocumentSnapshot
        ) {
            if (doc.getString("userId") != uid) return
            if (!doc.getString("smsCategory").equals("BALANCE", ignoreCase = true)) return
            if (!doc.getString("linkedTransactionId").isNullOrBlank()) return
            val body = doc.getString("body").orEmpty()
            val sender = doc.getString("sender").orEmpty()
            val bank = doc.getString("bankName").orEmpty()
            val ts = doc.getLong("receivedAtMillis") ?: 0L
            val sig = doc.getString("smsSignature").orEmpty()
            balanceDocsToEvaluate[ref.path] = BalanceRawCandidate(
                ref = ref,
                accountBucket = resolveBalanceBucket(bank, sender, body, ts),
                receivedAtMillis = ts,
                signature = sig
            )
        }
        existingPersonalRawIds.values.forEach { doc -> registerBalanceDoc(doc.reference, doc) }
        existingSharedRawDocs.values.forEach { doc -> registerBalanceDoc(doc.reference, doc) }
        for ((ref, payload) in rawSmsWrites) {
            if ((payload["smsCategory"] as? String).equals("BALANCE", ignoreCase = true) &&
                (payload["linkedTransactionId"] as? String).isNullOrBlank()
            ) {
                val body = (payload["body"] as? String).orEmpty()
                val sender = (payload["sender"] as? String).orEmpty()
                val bank = (payload["bankName"] as? String).orEmpty()
                val ts = (payload["receivedAtMillis"] as? Number)?.toLong() ?: 0L
                val sig = (payload["smsSignature"] as? String).orEmpty()
                balanceDocsToEvaluate[ref.path] = BalanceRawCandidate(
                    ref = ref,
                    accountBucket = resolveBalanceBucket(bank, sender, body, ts),
                    receivedAtMillis = ts,
                    signature = sig
                )
            }
        }

        val staleBalanceDocRefs = mutableListOf<com.google.firebase.firestore.DocumentReference>()
        val staleBalanceSignatures = mutableListOf<String>()
        balanceDocsToEvaluate.values
            .groupBy { it.accountBucket }
            .forEach { (_, items) ->
                items.sortedByDescending { it.receivedAtMillis }
                    .drop(FinancialAccount.MAX_RECENT_BALANCE_SMS)
                    .forEach { stale ->
                        staleBalanceDocRefs.add(stale.ref)
                        if (stale.signature.isNotBlank()) staleBalanceSignatures.add(stale.signature)
                    }
            }
        if (staleBalanceSignatures.isNotEmpty()) {
            LocalAccountDataStore.pruneOlderBalanceSmsFromCache(staleBalanceSignatures)
        }
        for (chunk in staleBalanceDocRefs.chunked(300)) {
            val delBatch = db.batch()
            chunk.forEach { ref -> delBatch.delete(ref) }
            runCatching { withTimeoutOrNull(8_000L) { delBatch.commit().await() } }
        }

        RawSmsBackfillResult(
            updatedExpensesCount = updatedExpensesCount,
            uploadedRawSmsCount = uploadedRawSmsCount
        )
    }

    /**
     * Propagates the current household's `memberUids` roster onto any `shared_expenses`,
     * `category_budgets`, and `raw_sms` documents whose denormalized `memberUids` is out of date,
     * ensuring newly joined family members can see all historical shared transactions and raw SMS.
     */
    suspend fun syncHouseholdMemberUidsOnSharedData(household: Household): Result<Int> = runCatching {
        if (isLocalMode() || household.id.isBlank() || household.id.startsWith("local_")) {
            return@runCatching 0
        }
        val uid = requireUserId()
        if (uid !in household.memberUids) return@runCatching 0
        val desiredMembers = household.memberUids.filter { it.isNotBlank() }.distinct().take(20)
        if (desiredMembers.size <= 1) return@runCatching 0

        val desiredSet = desiredMembers.toSet()
        val hhRef = db.collection("households").document(household.id)
        val pendingUpdates = mutableListOf<com.google.firebase.firestore.DocumentReference>()

        for (subcol in listOf("shared_expenses", "category_budgets", "raw_sms")) {
            val docs = runCatching {
                withTimeoutOrNull(6_000L) {
                    hhRef.collection(subcol)
                        .whereArrayContains("memberUids", uid)
                        .get()
                        .await()
                        .documents
                }.orEmpty()
            }.getOrDefault(emptyList())

            docs.forEach { doc ->
                @Suppress("UNCHECKED_CAST")
                val docMembers = (doc.get("memberUids") as? List<String>).orEmpty().toSet()
                if (docMembers != desiredSet) {
                    pendingUpdates.add(doc.reference)
                }
            }
        }

        var updated = 0
        for (chunk in pendingUpdates.chunked(300)) {
            val batch = db.batch()
            chunk.forEach { ref ->
                batch.update(
                    ref,
                    mapOf(
                        "memberUids" to desiredMembers,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            runCatching {
                withTimeoutOrNull(8_000L) { batch.commit().await() }
                updated += chunk.size
            }
        }
        updated
    }

    private fun buildRawSmsDocId(
        signature: String,
        sender: String,
        body: String,
        receivedAtMillis: Long
    ): String {
        val cleanSig = signature.trim()
            .removePrefix("sms_")
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .trim('_')
            .take(120)
        if (cleanSig.isNotBlank()) {
            return "sms_$cleanSig"
        }
        val rawKey = "${sender.trim()}|$receivedAtMillis|${body.trim()}"
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(rawKey.toByteArray(Charsets.UTF_8))
            .take(16)
            .joinToString("") { "%02x".format(it) }
        return "sms_$digest"
    }

    private fun buildRawSmsPayload(
        uid: String,
        userName: String,
        householdId: String,
        smsSignature: String,
        sender: String,
        body: String,
        receivedAtMillis: Long,
        linkedTransactionId: String,
        smsCategory: String,
        bankName: String,
        isShared: Boolean,
        memberUids: List<String>,
        existingCreatedAt: com.google.firebase.Timestamp? = null
    ): Map<String, Any> {
        val validCategory = if (smsCategory in setOf("TRANSACTION", "BALANCE", "OTHER")) {
            smsCategory
        } else {
            "OTHER"
        }
        val cleanMembers = memberUids.filter { it.isNotBlank() }.distinct().take(20).ifEmpty { listOf(uid) }
        return mapOf(
            "userId" to uid,
            "userName" to userName.trim().ifBlank { "Me" }.take(100),
            "householdId" to if (isShared) householdId.take(128) else "",
            "smsSignature" to smsSignature.trim().ifBlank { "sms_$receivedAtMillis" }.take(200),
            "sender" to sender.trim().ifBlank { "SMS" }.take(100),
            "body" to body.trim().take(2000),
            "receivedAtMillis" to receivedAtMillis.coerceAtLeast(1L),
            "linkedTransactionId" to linkedTransactionId.trim().take(128),
            "smsCategory" to validCategory,
            "bankName" to bankName.trim().take(100),
            "visibility" to if (isShared) "SHARED" else "PERSONAL",
            "memberUids" to cleanMembers,
            "createdAt" to (existingCreatedAt ?: FieldValue.serverTimestamp()),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    private fun generateJoinCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..6).map { chars.random() }.joinToString("")
    }

    private fun logAndRethrow(error: Throwable, op: OperationType, path: String): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception) ?: RuntimeException(error)
        handleFirestoreError(exceptionToLog, op, path)
        throw error
    }

    companion object {
        private val batchImportMutex = Mutex()
        private val inFlightSignatures = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
        private val scrubbedLegacyAutoParsedIds = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
        private val firestoreAccountTimestampMap = java.util.concurrent.ConcurrentHashMap<String, Long>()
        private val firestoreAccountBalanceTimestampMap = java.util.concurrent.ConcurrentHashMap<String, Long>()

        fun clearInFlightSmsSignatures() {
            inFlightSignatures.clear()
        }
    }
}
