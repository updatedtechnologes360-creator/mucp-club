package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AccountTransfer
import com.example.model.AccountType
import com.example.model.AttachmentDocument
import com.example.model.AuditLogEntry
import com.example.model.BeneficiaryConfidential
import com.example.model.CLUB_ID
import com.example.model.ClubAccount
import com.example.model.ClubConfig
import com.example.model.ClubMeeting
import com.example.model.ClubMember
import com.example.model.ClubPermission
import com.example.model.ClubRole
import com.example.model.ClubUser
import com.example.model.ContributionRecord
import com.example.model.DonationRecord
import com.example.model.ExpenseRecord
import com.example.model.ExpenseStatus
import com.example.model.HumanitarianCase
import com.example.model.HumanitarianStatus
import com.example.model.IncomeEntry
import com.example.model.MemberPrivateContact
import com.example.model.mapOfNonNull
import com.example.model.serverTs
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private const val BOOTSTRAP_SUPER_ADMIN_EMAIL = "mohammad.taleb.055@gmail.com"

class ClubRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun newDocId(prefix: String): String {
        val shortUuid = UUID.randomUUID().toString().replace("-", "").take(12)
        return "${prefix}_$shortUuid"
    }

    private fun todayDateStr(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun currentMonthStamp(): String =
        SimpleDateFormat("yyyyMM", Locale.US).format(Date())

    private fun <T> safeCollectionFlow(
        path: String,
        query: com.google.firebase.firestore.Query,
        clazz: Class<T>
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // --- USER SESSION & BOOTSTRAP ---

    suspend fun ensureUserRegistered(firebaseUser: FirebaseUser): Result<ClubUser> {
        val uid = firebaseUser.uid
        val path = "club_users/$uid"
        return try {
            val docRef = db.collection("club_users").document(uid)
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val existingUser = existingSnap.toObject(
                    ClubUser::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (existingUser != null) {
                    val newName = firebaseUser.displayName?.takeIf { it.isNotBlank() } ?: existingUser.displayName
                    val newEmail = firebaseUser.email?.takeIf { it.isNotBlank() } ?: existingUser.email
                    val newPhoto = firebaseUser.photoUrl?.toString()
                    if (newName != existingUser.displayName || newEmail != existingUser.email || newPhoto != existingUser.photoUrl) {
                        docRef.update(
                            mapOfNonNull(
                                "displayName" to newName,
                                "email" to newEmail,
                                "photoUrl" to newPhoto,
                                "updatedAt" to serverTs()
                            )
                        ).await()
                    }
                    return Result.success(existingUser)
                }
            }

            val isBootstrapped = firebaseUser.email.equals(BOOTSTRAP_SUPER_ADMIN_EMAIL, ignoreCase = true) &&
                firebaseUser.isEmailVerified
            val assignedRole = if (isBootstrapped) ClubRole.SUPER_ADMIN else ClubRole.GENERAL_MEMBER
            val assignedPermissions = assignedRole.defaultPermissions()
            val displayName = firebaseUser.displayName?.takeIf { it.isNotBlank() }
                ?: firebaseUser.email?.substringBefore("@")
                ?: "Club Member"
            val email = firebaseUser.email ?: "$uid@club.local"

            val payload = mapOfNonNull(
                "uid" to uid,
                "clubId" to CLUB_ID,
                "displayName" to displayName.take(100),
                "email" to email.take(160),
                "photoUrl" to firebaseUser.photoUrl?.toString()?.take(500),
                "role" to assignedRole.name,
                "active" to true,
                "permissions" to assignedPermissions,
                "createdAt" to serverTs(),
                "updatedAt" to serverTs()
            )
            docRef.set(payload).await()

            if (isBootstrapped) {
                ensureClubDefaultsInternal(uid)
            }

            val created = docRef.get().await().toObject(
                ClubUser::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: ClubUser(
                id = uid,
                uid = uid,
                displayName = displayName,
                email = email,
                role = assignedRole.name,
                active = true,
                permissions = assignedPermissions
            )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun ensureClubDefaultsIfAdmin(user: ClubUser): Result<Unit> {
        if (!user.roleEnum().isAdmin) return Result.success(Unit)
        return try {
            ensureClubDefaultsInternal(user.uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "club_config/main")
            Result.failure(e)
        }
    }

    private suspend fun ensureClubDefaultsInternal(uid: String) {
        val configRef = db.collection("club_config").document("main")
        if (!configRef.get().await().exists()) {
            configRef.set(
                mapOf(
                    "clubId" to CLUB_ID,
                    "clubName" to "মানিকপুর ইউনাইটেড ক্লাব ও প্রবাসী সংঘ",
                    "shortName" to "MUCP",
                    "currencySymbol" to "৳",
                    "standardRequiredApprovals" to 2L,
                    "highValueThreshold" to 10000.0,
                    "highValueRequiredApprovals" to 3L,
                    "requireReceiptForExpense" to false,
                    "monthlyFeeDefault" to 500.0,
                    "annualFeeDefault" to 6000.0,
                    "officialInviteLink" to "https://ais-pre-uvcai3wjr5uxar46tz2qj6-1025529647391.europe-west2.run.app",
                    "updatedByUid" to uid,
                    "updatedAt" to serverTs()
                )
            ).await()
        }

        val cashRef = db.collection("accounts").document("club_cash")
        if (!cashRef.get().await().exists()) {
            cashRef.set(
                mapOf(
                    "clubId" to CLUB_ID,
                    "name" to "ক্লাব ক্যাশ",
                    "accountType" to AccountType.CLUB_CASH.name,
                    "openingBalance" to 0.0,
                    "currentBalance" to 0.0,
                    "createdByUid" to uid,
                    "createdAt" to serverTs(),
                    "updatedAt" to serverTs()
                )
            ).await()
        }

        val bankRef = db.collection("accounts").document("bank_main")
        if (!bankRef.get().await().exists()) {
            bankRef.set(
                mapOf(
                    "clubId" to CLUB_ID,
                    "name" to "ক্লাব ব্যাংক হিসাব",
                    "accountType" to AccountType.BANK_ACCOUNT.name,
                    "bankName" to "সোনালী / ইসলামী ব্যাংক",
                    "accountNumberMasked" to "****0001",
                    "openingBalance" to 0.0,
                    "currentBalance" to 0.0,
                    "createdByUid" to uid,
                    "createdAt" to serverTs(),
                    "updatedAt" to serverTs()
                )
            ).await()
        }
    }

    // --- REALTIME STREAMS ---

    fun observeCurrentUser(uid: String): Flow<ClubUser?> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        emitAll(
            db.collection("club_users").document(uid)
                .snapshots()
                .map { snap -> snap.toObject(ClubUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, "club_users/$uid")
                    }
                    throw error
                }
        )
    }

    fun observeClubConfig(): Flow<ClubConfig> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("club_config").document("main")
                .snapshots()
                .map { snap ->
                    snap.toObject(ClubConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: ClubConfig(id = "main")
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, "club_config/main")
                    }
                    throw error
                }
        )
    }

    fun observeAllUsers(): Flow<List<ClubUser>> = safeCollectionFlow(
        "club_users",
        db.collection("club_users").whereEqualTo("clubId", CLUB_ID),
        ClubUser::class.java
    )

    fun observeMembers(): Flow<List<ClubMember>> = safeCollectionFlow(
        "members",
        db.collection("members").whereEqualTo("clubId", CLUB_ID),
        ClubMember::class.java
    )

    fun observeAccounts(): Flow<List<ClubAccount>> = safeCollectionFlow(
        "accounts",
        db.collection("accounts").whereEqualTo("clubId", CLUB_ID),
        ClubAccount::class.java
    )

    fun observeTransfers(): Flow<List<AccountTransfer>> = safeCollectionFlow(
        "account_transfers",
        db.collection("account_transfers").whereEqualTo("clubId", CLUB_ID),
        AccountTransfer::class.java
    )

    fun observeContributions(viewAll: Boolean, uid: String, linkedMemberId: String? = null): Flow<List<ContributionRecord>> {
        val q = if (viewAll) {
            db.collection("contributions").whereEqualTo("clubId", CLUB_ID)
        } else {
            val targetMemberId = linkedMemberId?.takeIf { it.isNotBlank() } ?: "mem_$uid"
            db.collection("contributions")
                .whereEqualTo("clubId", CLUB_ID)
                .whereEqualTo("memberId", targetMemberId)
        }
        return safeCollectionFlow("contributions", q, ContributionRecord::class.java)
    }

    fun observeDonations(viewAll: Boolean, uid: String): Flow<List<DonationRecord>> {
        val q = if (viewAll) {
            db.collection("donations").whereEqualTo("clubId", CLUB_ID)
        } else {
            db.collection("donations").whereEqualTo("clubId", CLUB_ID).whereEqualTo("createdByUid", uid)
        }
        return safeCollectionFlow("donations", q, DonationRecord::class.java)
    }

    fun observeIncomeEntries(): Flow<List<IncomeEntry>> = safeCollectionFlow(
        "income_entries",
        db.collection("income_entries").whereEqualTo("clubId", CLUB_ID),
        IncomeEntry::class.java
    )

    fun observeExpenses(viewAll: Boolean, uid: String): Flow<List<ExpenseRecord>> {
        val q = if (viewAll) {
            db.collection("expenses").whereEqualTo("clubId", CLUB_ID)
        } else {
            db.collection("expenses").whereEqualTo("clubId", CLUB_ID).whereEqualTo("submittedByUid", uid)
        }
        return safeCollectionFlow("expenses", q, ExpenseRecord::class.java)
    }

    fun observeHumanitarianCases(): Flow<List<HumanitarianCase>> = safeCollectionFlow(
        "humanitarian_cases",
        db.collection("humanitarian_cases").whereEqualTo("clubId", CLUB_ID),
        HumanitarianCase::class.java
    )

    fun observeMeetings(): Flow<List<ClubMeeting>> = safeCollectionFlow(
        "meetings",
        db.collection("meetings").whereEqualTo("clubId", CLUB_ID),
        ClubMeeting::class.java
    )

    fun observeAuditLogs(): Flow<List<AuditLogEntry>> = safeCollectionFlow(
        "audit_logs",
        db.collection("audit_logs").whereEqualTo("clubId", CLUB_ID),
        AuditLogEntry::class.java
    )

    // --- AUDIT HELPER ---

    private fun appendAuditLogToBatch(
        batch: com.google.firebase.firestore.WriteBatch,
        actor: ClubUser,
        action: String,
        entityType: String,
        recordId: String,
        summary: String
    ) {
        val logId = newDocId("log")
        val ref = db.collection("audit_logs").document(logId)
        batch.set(
            ref,
            mapOf(
                "clubId" to CLUB_ID,
                "actorUid" to actor.uid,
                "actorName" to actor.displayName.take(100),
                "actorRole" to actor.role,
                "action" to action.take(60),
                "entityType" to entityType.take(60),
                "recordId" to recordId.take(128),
                "changesSummary" to summary.take(600),
                "createdAt" to serverTs()
            )
        )
    }

    // --- ATTACHMENTS ---

    suspend fun uploadAttachment(
        actor: ClubUser,
        payload: CompressedAttachmentPayload,
        linkedType: String,
        linkedId: String
    ): Result<String> {
        val attachmentId = newDocId("att")
        val path = "attachments/$attachmentId"
        return try {
            val uid = requireUserId()
            db.collection("attachments").document(attachmentId).set(
                mapOf(
                    "clubId" to CLUB_ID,
                    "fileName" to payload.fileName.take(120),
                    "mimeType" to payload.mimeType,
                    "sizeBytes" to payload.sizeBytes.toLong(),
                    "base64Data" to payload.base64Data,
                    "linkedType" to linkedType.take(40),
                    "linkedId" to linkedId.take(128),
                    "uploadedByUid" to uid,
                    "createdAt" to serverTs()
                )
            ).await()
            Result.success(attachmentId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchAttachment(attachmentId: String): Result<AttachmentDocument?> {
        val path = "attachments/$attachmentId"
        return try {
            requireUserId()
            val snap = db.collection("attachments").document(attachmentId).get().await()
            Result.success(snap.toObject(AttachmentDocument::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    // --- MEMBERS ---

    suspend fun saveMember(
        actor: ClubUser,
        existingMember: ClubMember?,
        memberCode: String,
        fullName: String,
        membershipType: String,
        status: String,
        village: String,
        country: String,
        joiningDate: String,
        bloodGroup: String,
        clubDesignation: String,
        occupation: String,
        fatherOrSpouseName: String,
        phone: String,
        whatsapp: String,
        emergencyContact: String,
        dateOfBirth: String,
        address: String,
        notes: String,
        photoAttachmentId: String?
    ): Result<String> {
        val memberId = existingMember?.id?.takeIf { it.isNotBlank() } ?: newDocId("mem")
        val path = "members/$memberId"
        return try {
            val uid = requireUserId()
            require(fullName.trim().length >= 2) { "সদস্যের নাম কমপক্ষে ২ অক্ষরের হতে হবে।" }
            require(memberCode.trim().length >= 2) { "সদস্য কোড কমপক্ষে ২ অক্ষরের হতে হবে।" }

            val cleanBlood = bloodGroup.trim().take(16)
            val cleanDesignation = clubDesignation.trim().take(80)
            val cleanOccupation = occupation.trim().take(80)
            val cleanFather = fatherOrSpouseName.trim().take(100)

            val canManageAll = actor.hasPermission(ClubPermission.MANAGE_MEMBERS)

            val batch = db.batch()
            val memberRef = db.collection("members").document(memberId)
            if (existingMember == null) {
                batch.set(
                    memberRef,
                    mapOfNonNull(
                        "clubId" to CLUB_ID,
                        "memberCode" to memberCode.trim().take(32),
                        "fullName" to fullName.trim().take(100),
                        "membershipType" to membershipType,
                        "status" to status,
                        "village" to village.trim().take(100),
                        "country" to country.trim().take(80),
                        "joiningDate" to joiningDate.ifBlank { todayDateStr() }.take(32),
                        "bloodGroup" to cleanBlood.takeIf { it.isNotEmpty() },
                        "clubDesignation" to cleanDesignation.takeIf { it.isNotEmpty() },
                        "occupation" to cleanOccupation.takeIf { it.isNotEmpty() },
                        "fatherOrSpouseName" to cleanFather.takeIf { it.isNotEmpty() },
                        "photoAttachmentId" to photoAttachmentId,
                        "createdByUid" to uid,
                        "createdAt" to serverTs(),
                        "updatedAt" to serverTs()
                    )
                )
            } else if (canManageAll) {
                batch.update(
                    memberRef,
                    mapOfNonNull(
                        "memberCode" to memberCode.trim().take(32),
                        "fullName" to fullName.trim().take(100),
                        "membershipType" to membershipType,
                        "status" to status,
                        "village" to village.trim().take(100),
                        "country" to country.trim().take(80),
                        "joiningDate" to joiningDate.ifBlank { todayDateStr() }.take(32),
                        "bloodGroup" to cleanBlood,
                        "clubDesignation" to cleanDesignation,
                        "occupation" to cleanOccupation,
                        "fatherOrSpouseName" to cleanFather,
                        "photoAttachmentId" to (photoAttachmentId ?: if (existingMember.photoAttachmentId != null) FieldValue.delete() else null),
                        "updatedAt" to serverTs()
                    )
                )
            } else {
                batch.update(
                    memberRef,
                    mapOfNonNull(
                        "fullName" to fullName.trim().take(100),
                        "membershipType" to membershipType,
                        "village" to village.trim().take(100),
                        "country" to country.trim().take(80),
                        "bloodGroup" to cleanBlood,
                        "occupation" to cleanOccupation,
                        "fatherOrSpouseName" to cleanFather,
                        "photoAttachmentId" to (photoAttachmentId ?: if (existingMember.photoAttachmentId != null) FieldValue.delete() else null),
                        "updatedAt" to serverTs()
                    )
                )
            }

            val privateRef = memberRef.collection("private").document("contact")
            batch.set(
                privateRef,
                mapOfNonNull(
                    "clubId" to CLUB_ID,
                    "memberId" to memberId,
                    "phone" to phone.trim().take(40),
                    "whatsapp" to whatsapp.trim().take(40),
                    "emergencyContact" to emergencyContact.trim().take(60),
                    "dateOfBirth" to dateOfBirth.trim().take(32),
                    "address" to address.trim().take(300),
                    "notes" to notes.trim().take(1000),
                    "linkedUserUid" to (existingMember?.linkedUserUid ?: if (!canManageAll) uid else null),
                    "updatedAt" to serverTs()
                )
            )

            appendAuditLogToBatch(
                batch = batch,
                actor = actor,
                action = if (existingMember == null) "ADD_MEMBER" else "UPDATE_MEMBER",
                entityType = "MEMBER",
                recordId = memberId,
                summary = "${if (existingMember == null) "নতুন সদস্য যোগ:" else "সদস্য হালনাগাদ:"} $memberCode ($fullName, $membershipType, $status)"
            )

            batch.commit().await()
            Result.success(memberId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun registerSelfAsMember(
        actor: ClubUser,
        suggestedCode: String,
        fullName: String,
        membershipType: String,
        village: String,
        country: String,
        bloodGroup: String,
        occupation: String,
        fatherOrSpouseName: String,
        phone: String,
        whatsapp: String,
        emergencyContact: String,
        dateOfBirth: String,
        address: String,
        notes: String,
        photoAttachmentId: String?
    ): Result<String> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val memberId = "mem_$uid"
        val path = "members/$memberId"
        return try {
            val cleanName = fullName.trim().take(100)
            require(cleanName.length >= 2) { "পূর্ণ নাম কমপক্ষে ২ অক্ষরের হতে হবে।" }
            require(phone.trim().length >= 6) { "সঠিক মোবাইল নম্বর প্রদান করুন।" }

            val memberRef = db.collection("members").document(memberId)
            val existingMemberSnap = memberRef.get().await()
            val userRef = db.collection("club_users").document(uid)

            if (existingMemberSnap.exists()) {
                userRef.update(
                    mapOf(
                        "displayName" to cleanName,
                        "linkedMemberId" to memberId,
                        "updatedAt" to serverTs()
                    )
                ).await()
                return Result.success(memberId)
            }

            val cleanCode = suggestedCode.trim()
                .ifBlank { "MUCP-${uid.take(4).uppercase(Locale.US)}" }
                .take(32)
            val cleanBlood = bloodGroup.trim().take(16)
            val cleanOccupation = occupation.trim().take(80)
            val cleanFather = fatherOrSpouseName.trim().take(100)
            val cleanVillage = village.trim().ifBlank { "মানিকপুর" }.take(100)
            val cleanCountry = country.trim().ifBlank { "বাংলাদেশ" }.take(80)

            val batch = db.batch()
            batch.set(
                memberRef,
                mapOfNonNull(
                    "clubId" to CLUB_ID,
                    "memberCode" to cleanCode,
                    "fullName" to cleanName,
                    "membershipType" to membershipType,
                    "status" to "ACTIVE",
                    "village" to cleanVillage,
                    "country" to cleanCountry,
                    "joiningDate" to todayDateStr(),
                    "bloodGroup" to cleanBlood.takeIf { it.isNotEmpty() },
                    "clubDesignation" to "সাধারণ সদস্য",
                    "occupation" to cleanOccupation.takeIf { it.isNotEmpty() },
                    "fatherOrSpouseName" to cleanFather.takeIf { it.isNotEmpty() },
                    "photoAttachmentId" to photoAttachmentId,
                    "linkedUserUid" to uid,
                    "createdByUid" to uid,
                    "createdAt" to serverTs(),
                    "updatedAt" to serverTs()
                )
            )
            batch.set(
                memberRef.collection("private").document("contact"),
                mapOfNonNull(
                    "clubId" to CLUB_ID,
                    "memberId" to memberId,
                    "phone" to phone.trim().take(40),
                    "whatsapp" to whatsapp.trim().take(40),
                    "emergencyContact" to emergencyContact.trim().take(60),
                    "dateOfBirth" to dateOfBirth.trim().take(32),
                    "address" to address.trim().take(300),
                    "notes" to notes.trim().take(1000),
                    "linkedUserUid" to uid,
                    "updatedAt" to serverTs()
                )
            )
            batch.update(
                userRef,
                mapOf(
                    "displayName" to cleanName,
                    "linkedMemberId" to memberId,
                    "updatedAt" to serverTs()
                )
            )
            appendAuditLogToBatch(
                batch = batch,
                actor = actor,
                action = "SELF_REGISTER_MEMBER",
                entityType = "MEMBER",
                recordId = memberId,
                summary = "সাইন-ইন পরবর্তী স্ব-নিবন্ধন সম্পন্ন: $cleanCode ($cleanName)"
            )
            batch.commit().await()
            Result.success(memberId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun getMemberPrivateContact(memberId: String): Result<MemberPrivateContact?> {
        val path = "members/$memberId/private/contact"
        return try {
            requireUserId()
            val snap = db.collection("members").document(memberId)
                .collection("private").document("contact").get().await()
            Result.success(snap.toObject(MemberPrivateContact::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMember(actor: ClubUser, member: ClubMember): Result<Unit> {
        val path = "members/${member.id}"
        return try {
            requireUserId()
            val batch = db.batch()
            val linkedUid = member.linkedUserUid?.takeIf { it.isNotBlank() }
            if (linkedUid != null && (actor.roleEnum().isAdmin || actor.hasPermission(ClubPermission.MANAGE_USERS))) {
                val userRef = db.collection("club_users").document(linkedUid)
                val userExists = runCatching { userRef.get().await().exists() }.getOrDefault(false)
                if (userExists) {
                    batch.update(
                        userRef,
                        mapOf(
                            "linkedMemberId" to FieldValue.delete(),
                            "updatedAt" to serverTs()
                        )
                    )
                }
            }
            batch.delete(db.collection("members").document(member.id).collection("private").document("contact"))
            batch.delete(db.collection("members").document(member.id))
            appendAuditLogToBatch(
                batch, actor, "DELETE_MEMBER", "MEMBER", member.id,
                "সদস্য মুছে ফেলা হয়েছে: ${member.memberCode} (${member.fullName})"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- ACCOUNTS & TRANSFERS ---

    suspend fun createAccount(
        actor: ClubUser,
        name: String,
        accountType: AccountType,
        bankName: String?,
        accountNumberMasked: String?,
        openingBalance: Double
    ): Result<String> {
        val accountId = newDocId("acc")
        val path = "accounts/$accountId"
        return try {
            val uid = requireUserId()
            require(name.trim().length >= 2) { "হিসাবের নাম কমপক্ষে ২ অক্ষরের হতে হবে।" }
            val batch = db.batch()
            batch.set(
                db.collection("accounts").document(accountId),
                mapOfNonNull(
                    "clubId" to CLUB_ID,
                    "name" to name.trim().take(80),
                    "accountType" to accountType.name,
                    "bankName" to bankName?.trim()?.takeIf { it.isNotEmpty() }?.take(100),
                    "accountNumberMasked" to accountNumberMasked?.trim()?.takeIf { it.isNotEmpty() }?.take(40),
                    "openingBalance" to openingBalance,
                    "currentBalance" to openingBalance,
                    "createdByUid" to uid,
                    "createdAt" to serverTs(),
                    "updatedAt" to serverTs()
                )
            )
            appendAuditLogToBatch(
                batch, actor, "CREATE_ACCOUNT", "ACCOUNT", accountId,
                "নতুন হিসাব '${name}' (${accountType.label}), প্রারম্ভিক ব্যালেন্স $openingBalance"
            )
            batch.commit().await()
            Result.success(accountId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAccount(
        actor: ClubUser,
        existing: ClubAccount,
        name: String,
        accountType: AccountType,
        bankName: String?,
        accountNumberMasked: String?,
        openingBalance: Double,
        currentBalance: Double
    ): Result<Unit> {
        val path = "accounts/${existing.id}"
        return try {
            requireUserId()
            require(name.trim().length >= 2) { "হিসাবের নাম কমপক্ষে ২ অক্ষরের হতে হবে।" }
            val batch = db.batch()
            batch.update(
                db.collection("accounts").document(existing.id),
                mapOf(
                    "name" to name.trim().take(80),
                    "accountType" to accountType.name,
                    "bankName" to (bankName?.trim()?.take(100) ?: ""),
                    "accountNumberMasked" to (accountNumberMasked?.trim()?.take(40) ?: ""),
                    "openingBalance" to openingBalance,
                    "currentBalance" to currentBalance,
                    "updatedAt" to serverTs()
                )
            )
            appendAuditLogToBatch(
                batch, actor, "UPDATE_ACCOUNT", "ACCOUNT", existing.id,
                "হিসাব হালনাগাদ: '${name.trim()}' (${accountType.label}), ব্যালেন্স $currentBalance"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun adjustAccountBalanceIfExists(
        batch: com.google.firebase.firestore.WriteBatch,
        accountId: String,
        delta: Double
    ) {
        if (accountId.isBlank() || kotlin.math.abs(delta) < 0.0001) return
        val ref = db.collection("accounts").document(accountId)
        val exists = runCatching { ref.get().await().exists() }.getOrDefault(false)
        if (exists) {
            batch.update(
                ref,
                mapOf("currentBalance" to FieldValue.increment(delta), "updatedAt" to serverTs())
            )
        }
    }

    suspend fun transferBetweenAccounts(
        actor: ClubUser,
        fromAccount: ClubAccount,
        toAccount: ClubAccount,
        amount: Double,
        transferDate: String,
        referenceNo: String?,
        notes: String?
    ): Result<String> {
        val transferId = newDocId("trf")
        val path = "account_transfers/$transferId"
        return try {
            val uid = requireUserId()
            require(fromAccount.id != toAccount.id) { "প্রেরক ও প্রাপক হিসাব আলাদা হতে হবে।" }
            require(amount > 0.0) { "ট্রান্সফারের পরিমাণ শূন্যের চেয়ে বেশি হতে হবে।" }
            require(fromAccount.currentBalance >= amount) { "${fromAccount.name} হিসাবে পর্যাপ্ত ব্যালেন্স নেই।" }

            val batch = db.batch()
            batch.set(
                db.collection("account_transfers").document(transferId),
                mapOfNonNull(
                    "clubId" to CLUB_ID,
                    "fromAccountId" to fromAccount.id,
                    "fromAccountName" to fromAccount.name.take(80),
                    "toAccountId" to toAccount.id,
                    "toAccountName" to toAccount.name.take(80),
                    "amount" to amount,
                    "transferDate" to transferDate.ifBlank { todayDateStr() }.take(32),
                    "referenceNo" to referenceNo?.trim()?.takeIf { it.isNotEmpty() }?.take(64),
                    "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
                    "createdByUid" to uid,
                    "createdByName" to actor.displayName.take(100),
                    "createdAt" to serverTs()
                )
            )
            batch.update(
                db.collection("accounts").document(fromAccount.id),
                mapOf("currentBalance" to FieldValue.increment(-amount), "updatedAt" to serverTs())
            )
            batch.update(
                db.collection("accounts").document(toAccount.id),
                mapOf("currentBalance" to FieldValue.increment(amount), "updatedAt" to serverTs())
            )
            appendAuditLogToBatch(
                batch, actor, "ACCOUNT_TRANSFER", "TRANSFER", transferId,
                "Transferred $amount from ${fromAccount.name} to ${toAccount.name} (non-income internal transfer)"
            )
            batch.commit().await()
            Result.success(transferId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- CONTRIBUTIONS, DONATIONS & INCOME ---

    suspend fun addContribution(
        actor: ClubUser,
        member: ClubMember,
        contributionType: String,
        periodKey: String,
        amount: Double,
        paymentDate: String,
        paymentMethod: String,
        accountId: String,
        receiptNumber: String,
        attachmentId: String?,
        notes: String?
    ): Result<String> {
        return addContributionsBatch(
            actor = actor,
            member = member,
            contributionType = contributionType,
            periodKeys = listOf(periodKey),
            amountPerPeriod = amount,
            paymentDate = paymentDate,
            paymentMethod = paymentMethod,
            accountId = accountId,
            receiptNumber = receiptNumber,
            attachmentId = attachmentId,
            notes = notes
        ).map { it.firstOrNull() ?: "" }
    }

    suspend fun addContributionsBatch(
        actor: ClubUser,
        member: ClubMember,
        contributionType: String,
        periodKeys: List<String>,
        amountPerPeriod: Double,
        paymentDate: String,
        paymentMethod: String,
        accountId: String,
        receiptNumber: String,
        attachmentId: String?,
        notes: String?
    ): Result<List<String>> {
        val cleanPeriods = periodKeys.map { it.trim().take(16) }.filter { it.isNotEmpty() }.distinct().take(24)
        val firstId = newDocId("con")
        val path = "contributions/$firstId"
        return try {
            val uid = requireUserId()
            require(cleanPeriods.isNotEmpty()) { "অন্তত একটি মাস বা সময়কাল নির্বাচন করুন।" }
            require(amountPerPeriod > 0.0) { "চাঁদার পরিমাণ শূন্যের চেয়ে বেশি হতে হবে।" }

            val baseReceipt = receiptNumber.trim().ifBlank { "CON-${currentMonthStamp()}-${firstId.takeLast(4).uppercase()}" }
            val payDate = paymentDate.ifBlank { todayDateStr() }.take(32)
            val totalAmount = amountPerPeriod * cleanPeriods.size
            val createdIds = mutableListOf<String>()

            val batch = db.batch()
            cleanPeriods.forEachIndexed { idx, period ->
                val docId = if (idx == 0) firstId else newDocId("con")
                createdIds.add(docId)
                val itemReceipt = if (cleanPeriods.size == 1) {
                    baseReceipt
                } else {
                    "$baseReceipt-${idx + 1}"
                }.take(40)
                batch.set(
                    db.collection("contributions").document(docId),
                    mapOfNonNull(
                        "clubId" to CLUB_ID,
                        "memberId" to member.id,
                        "memberName" to member.fullName.take(100),
                        "memberCode" to member.memberCode.take(32),
                        "contributionType" to contributionType,
                        "periodKey" to period,
                        "amount" to amountPerPeriod,
                        "paymentDate" to payDate,
                        "paymentMethod" to paymentMethod.take(40),
                        "accountId" to accountId,
                        "receiptNumber" to itemReceipt,
                        "attachmentId" to attachmentId,
                        "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
                        "createdByUid" to uid,
                        "createdByName" to actor.displayName.take(100),
                        "createdAt" to serverTs(),
                        "updatedAt" to serverTs()
                    )
                )
            }

            batch.update(
                db.collection("accounts").document(accountId),
                mapOf("currentBalance" to FieldValue.increment(totalAmount), "updatedAt" to serverTs())
            )
            appendAuditLogToBatch(
                batch, actor, "ADD_CONTRIBUTION", "CONTRIBUTION", firstId,
                "${member.fullName}-এর ${cleanPeriods.joinToString(", ")} চাঁদা মোট $totalAmount [রশিদ $baseReceipt]"
            )
            batch.commit().await()
            Result.success(createdIds)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addDonation(
        actor: ClubUser,
        donorName: String,
        memberId: String?,
        amount: Double,
        donationDate: String,
        purpose: String,
        category: String,
        paymentMethod: String,
        accountId: String,
        receiptNumber: String,
        attachmentId: String?,
        notes: String?
    ): Result<String> {
        val docId = newDocId("don")
        val path = "donations/$docId"
        return try {
            val uid = requireUserId()
            require(donorName.trim().length >= 2) { "দাতার নাম কমপক্ষে ২ অক্ষরের হতে হবে।" }
            require(purpose.trim().length >= 2) { "অনুদানের উদ্দেশ্য কমপক্ষে ২ অক্ষরের হতে হবে।" }
            require(amount > 0.0) { "পরিমাণ শূন্যের চেয়ে বেশি হতে হবে।" }
            val receipt = receiptNumber.trim().ifBlank { "DON-${currentMonthStamp()}-${docId.takeLast(4).uppercase()}" }

            val batch = db.batch()
            batch.set(
                db.collection("donations").document(docId),
                mapOfNonNull(
                    "clubId" to CLUB_ID,
                    "donorName" to donorName.trim().take(120),
                    "memberId" to memberId?.takeIf { it.isNotBlank() },
                    "amount" to amount,
                    "donationDate" to donationDate.ifBlank { todayDateStr() }.take(32),
                    "purpose" to purpose.trim().take(200),
                    "category" to category,
                    "paymentMethod" to paymentMethod.take(40),
                    "accountId" to accountId,
                    "receiptNumber" to receipt.take(40),
                    "attachmentId" to attachmentId,
                    "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
                    "createdByUid" to uid,
                    "createdByName" to actor.displayName.take(100),
                    "createdAt" to serverTs(),
                    "updatedAt" to serverTs()
                )
            )
            batch.update(
                db.collection("accounts").document(accountId),
                mapOf("currentBalance" to FieldValue.increment(amount), "updatedAt" to serverTs())
            )
            appendAuditLogToBatch(
                batch, actor, "ADD_DONATION", "DONATION", docId,
                "$donorName হতে অনুদান $amount ($category) [রশিদ $receipt]"
            )
            batch.commit().await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addIncomeEntry(
        actor: ClubUser,
        title: String,
        category: String,
        sourceName: String,
        amount: Double,
        incomeDate: String,
        paymentMethod: String,
        accountId: String,
        receiptNumber: String,
        attachmentId: String?,
        notes: String?
    ): Result<String> {
        val docId = newDocId("inc")
        val path = "income_entries/$docId"
        return try {
            val uid = requireUserId()
            require(title.trim().length >= 2) { "আয়ের শিরোনাম কমপক্ষে ২ অক্ষরের হতে হবে।" }
            require(sourceName.trim().length >= 2) { "উৎসের নাম কমপক্ষে ২ অক্ষরের হতে হবে।" }
            require(amount > 0.0) { "পরিমাণ শূন্যের চেয়ে বেশি হতে হবে।" }
            val receipt = receiptNumber.trim().ifBlank { "INC-${currentMonthStamp()}-${docId.takeLast(4).uppercase()}" }

            val batch = db.batch()
            batch.set(
                db.collection("income_entries").document(docId),
                mapOfNonNull(
                    "clubId" to CLUB_ID,
                    "title" to title.trim().take(140),
                    "category" to category.trim().take(60),
                    "sourceName" to sourceName.trim().take(120),
                    "amount" to amount,
                    "incomeDate" to incomeDate.ifBlank { todayDateStr() }.take(32),
                    "paymentMethod" to paymentMethod.take(40),
                    "accountId" to accountId,
                    "receiptNumber" to receipt.take(40),
                    "attachmentId" to attachmentId,
                    "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
                    "createdByUid" to uid,
                    "createdByName" to actor.displayName.take(100),
                    "createdAt" to serverTs(),
                    "updatedAt" to serverTs()
                )
            )
            batch.update(
                db.collection("accounts").document(accountId),
                mapOf("currentBalance" to FieldValue.increment(amount), "updatedAt" to serverTs())
            )
            appendAuditLogToBatch(
                batch, actor, "ADD_INCOME", "INCOME", docId,
                "আয় '$title' ($amount) — উৎস: $sourceName [রশিদ $receipt]"
            )
            batch.commit().await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateContribution(
        actor: ClubUser,
        existing: ContributionRecord,
        member: ClubMember,
        contributionType: String,
        periodKey: String,
        amount: Double,
        paymentDate: String,
        paymentMethod: String,
        accountId: String,
        receiptNumber: String,
        attachmentId: String?,
        notes: String?
    ): Result<Unit> {
        val path = "contributions/${existing.id}"
        return try {
            requireUserId()
            val cleanPeriod = periodKey.trim().take(16)
            require(cleanPeriod.length >= 4) { "সঠিক মাস বা বছর (YYYY-MM / YYYY) প্রদান করুন।" }
            require(amount > 0.0) { "চাঁদার পরিমাণ শূন্যের চেয়ে বেশি হতে হবে।" }
            val receipt = receiptNumber.trim().ifBlank { existing.receiptNumber }.take(40)

            val batch = db.batch()
            batch.update(
                db.collection("contributions").document(existing.id),
                mapOfNonNull(
                    "memberId" to member.id,
                    "memberName" to member.fullName.take(100),
                    "memberCode" to member.memberCode.take(32),
                    "contributionType" to contributionType,
                    "periodKey" to cleanPeriod,
                    "amount" to amount,
                    "paymentDate" to paymentDate.ifBlank { existing.paymentDate.ifBlank { todayDateStr() } }.take(32),
                    "paymentMethod" to paymentMethod.take(40),
                    "accountId" to accountId,
                    "receiptNumber" to receipt,
                    "attachmentId" to (attachmentId ?: existing.attachmentId),
                    "notes" to (notes?.trim()?.take(500) ?: ""),
                    "updatedAt" to serverTs()
                )
            )
            if (existing.accountId == accountId) {
                adjustAccountBalanceIfExists(batch, accountId, amount - existing.amount)
            } else {
                adjustAccountBalanceIfExists(batch, existing.accountId, -existing.amount)
                adjustAccountBalanceIfExists(batch, accountId, amount)
            }
            appendAuditLogToBatch(
                batch, actor, "UPDATE_CONTRIBUTION", "CONTRIBUTION", existing.id,
                "চাঁদা হালনাগাদ: ${member.fullName} ($cleanPeriod), পূর্বের ${existing.amount} -> নতুন $amount [রশিদ $receipt]"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteContribution(
        actor: ClubUser,
        contribution: ContributionRecord
    ): Result<Unit> {
        val path = "contributions/${contribution.id}"
        return try {
            requireUserId()
            val batch = db.batch()
            adjustAccountBalanceIfExists(batch, contribution.accountId, -contribution.amount)
            batch.delete(db.collection("contributions").document(contribution.id))
            appendAuditLogToBatch(
                batch, actor, "DELETE_CONTRIBUTION", "CONTRIBUTION", contribution.id,
                "চাঁদার রশিদ মুছে ফেলা হয়েছে: ${contribution.memberName} (${contribution.periodKey}) পরিমাণ ${contribution.amount} [রশিদ ${contribution.receiptNumber}]"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDonation(
        actor: ClubUser,
        existing: DonationRecord,
        donorName: String,
        memberId: String?,
        amount: Double,
        donationDate: String,
        purpose: String,
        category: String,
        paymentMethod: String,
        accountId: String,
        receiptNumber: String,
        attachmentId: String?,
        notes: String?
    ): Result<Unit> {
        val path = "donations/${existing.id}"
        return try {
            requireUserId()
            require(donorName.trim().length >= 2) { "দাতার নাম কমপক্ষে ২ অক্ষরের হতে হবে।" }
            require(purpose.trim().length >= 2) { "অনুদানের উদ্দেশ্য কমপক্ষে ২ অক্ষরের হতে হবে।" }
            require(amount > 0.0) { "পরিমাণ শূন্যের চেয়ে বেশি হতে হবে।" }
            val receipt = receiptNumber.trim().ifBlank { existing.receiptNumber }.take(40)

            val batch = db.batch()
            batch.update(
                db.collection("donations").document(existing.id),
                mapOfNonNull(
                    "donorName" to donorName.trim().take(120),
                    "memberId" to (memberId?.takeIf { it.isNotBlank() } ?: FieldValue.delete()),
                    "amount" to amount,
                    "donationDate" to donationDate.ifBlank { existing.donationDate.ifBlank { todayDateStr() } }.take(32),
                    "purpose" to purpose.trim().take(200),
                    "category" to category,
                    "paymentMethod" to paymentMethod.take(40),
                    "accountId" to accountId,
                    "receiptNumber" to receipt,
                    "attachmentId" to (attachmentId ?: existing.attachmentId),
                    "notes" to (notes?.trim()?.take(500) ?: ""),
                    "updatedAt" to serverTs()
                )
            )
            if (existing.accountId == accountId) {
                adjustAccountBalanceIfExists(batch, accountId, amount - existing.amount)
            } else {
                adjustAccountBalanceIfExists(batch, existing.accountId, -existing.amount)
                adjustAccountBalanceIfExists(batch, accountId, amount)
            }
            appendAuditLogToBatch(
                batch, actor, "UPDATE_DONATION", "DONATION", existing.id,
                "অনুদান হালনাগাদ: ${donorName.trim()} (${existing.amount} -> $amount) [রশিদ $receipt]"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDonation(
        actor: ClubUser,
        donation: DonationRecord
    ): Result<Unit> {
        val path = "donations/${donation.id}"
        return try {
            requireUserId()
            val batch = db.batch()
            adjustAccountBalanceIfExists(batch, donation.accountId, -donation.amount)
            batch.delete(db.collection("donations").document(donation.id))
            appendAuditLogToBatch(
                batch, actor, "DELETE_DONATION", "DONATION", donation.id,
                "অনুদান মুছে ফেলা হয়েছে: ${donation.donorName} পরিমাণ ${donation.amount} [রশিদ ${donation.receiptNumber}]"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun updateIncomeEntry(
        actor: ClubUser,
        existing: IncomeEntry,
        title: String,
        category: String,
        sourceName: String,
        amount: Double,
        incomeDate: String,
        paymentMethod: String,
        accountId: String,
        receiptNumber: String,
        attachmentId: String?,
        notes: String?
    ): Result<Unit> {
        val path = "income_entries/${existing.id}"
        return try {
            requireUserId()
            require(title.trim().length >= 2) { "আয়ের শিরোনাম কমপক্ষে ২ অক্ষরের হতে হবে।" }
            require(sourceName.trim().length >= 2) { "উৎসের নাম কমপক্ষে ২ অক্ষরের হতে হবে।" }
            require(amount > 0.0) { "পরিমাণ শূন্যের চেয়ে বেশি হতে হবে।" }
            val receipt = receiptNumber.trim().ifBlank { existing.receiptNumber }.take(40)

            val batch = db.batch()
            batch.update(
                db.collection("income_entries").document(existing.id),
                mapOfNonNull(
                    "title" to title.trim().take(140),
                    "category" to category.trim().take(60),
                    "sourceName" to sourceName.trim().take(120),
                    "amount" to amount,
                    "incomeDate" to incomeDate.ifBlank { existing.incomeDate.ifBlank { todayDateStr() } }.take(32),
                    "paymentMethod" to paymentMethod.take(40),
                    "accountId" to accountId,
                    "receiptNumber" to receipt,
                    "attachmentId" to (attachmentId ?: existing.attachmentId),
                    "notes" to (notes?.trim()?.take(500) ?: ""),
                    "updatedAt" to serverTs()
                )
            )
            if (existing.accountId == accountId) {
                adjustAccountBalanceIfExists(batch, accountId, amount - existing.amount)
            } else {
                adjustAccountBalanceIfExists(batch, existing.accountId, -existing.amount)
                adjustAccountBalanceIfExists(batch, accountId, amount)
            }
            appendAuditLogToBatch(
                batch, actor, "UPDATE_INCOME", "INCOME", existing.id,
                "অন্যান্য আয় হালনাগাদ: '${title.trim()}' (${existing.amount} -> $amount) [রশিদ $receipt]"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteIncomeEntry(
        actor: ClubUser,
        income: IncomeEntry
    ): Result<Unit> {
        val path = "income_entries/${income.id}"
        return try {
            requireUserId()
            val batch = db.batch()
            adjustAccountBalanceIfExists(batch, income.accountId, -income.amount)
            batch.delete(db.collection("income_entries").document(income.id))
            appendAuditLogToBatch(
                batch, actor, "DELETE_INCOME", "INCOME", income.id,
                "অন্যান্য আয় মুছে ফেলা হয়েছে: '${income.title}' পরিমাণ ${income.amount} [রশিদ ${income.receiptNumber}]"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- EXPENSES & STRICT MULTI-OFFICER APPROVALS ---

    suspend fun submitExpense(
        actor: ClubUser,
        config: ClubConfig,
        title: String,
        category: String,
        amount: Double,
        expenseDate: String,
        description: String,
        paymentMethod: String,
        accountId: String,
        attachmentId: String?,
        notes: String?
    ): Result<String> {
        val docId = newDocId("exp")
        val path = "expenses/$docId"
        return try {
            val uid = requireUserId()
            require(title.trim().length >= 2) { "খরচের শিরোনাম কমপক্ষে ২ অক্ষরের হতে হবে।" }
            require(description.trim().length >= 2) { "খরচের বিবরণ লেখা আবশ্যক।" }
            require(amount > 0.0) { "পরিমাণ শূন্যের চেয়ে বেশি হতে হবে।" }
            if (config.requireReceiptForExpense && attachmentId.isNullOrBlank()) {
                return Result.failure(IllegalArgumentException("ক্লাবের নিয়ম অনুযায়ী খরচের সাথে বিল/রশিদের ছবি যুক্ত করা আবশ্যক।"))
            }

            val requiredApprovals = if (amount >= config.highValueThreshold) {
                config.highValueRequiredApprovals
            } else {
                config.standardRequiredApprovals
            }.coerceIn(1L, 8L)

            val code = "EXP-${currentMonthStamp()}-${docId.takeLast(4).uppercase()}"
            val batch = db.batch()
            batch.set(
                db.collection("expenses").document(docId),
                mapOfNonNull(
                    "clubId" to CLUB_ID,
                    "expenseCode" to code,
                    "title" to title.trim().take(140),
                    "category" to category,
                    "amount" to amount,
                    "expenseDate" to expenseDate.ifBlank { todayDateStr() }.take(32),
                    "description" to description.trim().take(1000),
                    "submittedByUid" to uid,
                    "submittedByName" to actor.displayName.take(100),
                    "paymentMethod" to paymentMethod.take(40),
                    "accountId" to accountId,
                    "attachmentId" to attachmentId,
                    "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
                    "status" to ExpenseStatus.PENDING.name,
                    "requiredApprovals" to requiredApprovals,
                    "approverUids" to emptyList<String>(),
                    "approvalHistory" to emptyList<String>(),
                    "createdAt" to serverTs(),
                    "updatedAt" to serverTs()
                )
            )
            appendAuditLogToBatch(
                batch, actor, "SUBMIT_EXPENSE", "EXPENSE", docId,
                "খরচ জমা $code '$title' ($amount, প্রয়োজনীয় অনুমোদন ${requiredApprovals}টি)"
            )
            batch.commit().await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePendingExpense(
        actor: ClubUser,
        expense: ExpenseRecord,
        title: String,
        category: String,
        amount: Double,
        expenseDate: String,
        description: String,
        paymentMethod: String,
        accountId: String,
        attachmentId: String?,
        notes: String?
    ): Result<Unit> {
        val path = "expenses/${expense.id}"
        return try {
            requireUserId()
            require(expense.statusEnum() == ExpenseStatus.PENDING) { "শুধুমাত্র অপেক্ষমাণ খরচ সম্পাদনা করা যাবে।" }
            val batch = db.batch()
            batch.update(
                db.collection("expenses").document(expense.id),
                mapOfNonNull(
                    "title" to title.trim().take(140),
                    "category" to category,
                    "amount" to amount,
                    "expenseDate" to expenseDate.ifBlank { todayDateStr() }.take(32),
                    "description" to description.trim().take(1000),
                    "paymentMethod" to paymentMethod.take(40),
                    "accountId" to accountId,
                    "attachmentId" to (attachmentId ?: expense.attachmentId),
                    "notes" to notes?.trim()?.take(500),
                    "updatedAt" to serverTs()
                )
            )
            appendAuditLogToBatch(
                batch, actor, "EDIT_EXPENSE", "EXPENSE", expense.id,
                "অপেক্ষমাণ খরচ হালনাগাদ ${expense.expenseCode} ($title, $amount)"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun approveExpense(actor: ClubUser, expense: ExpenseRecord): Result<ExpenseStatus> {
        val path = "expenses/${expense.id}"
        return try {
            val uid = requireUserId()
            require(expense.statusEnum() in listOf(ExpenseStatus.PENDING, ExpenseStatus.PARTIALLY_APPROVED)) {
                "এই খরচটি ইতোমধ্যে চূড়ান্ত হয়েছে।"
            }
            if (expense.approverUids.contains(uid)) {
                return Result.failure(IllegalStateException("আপনি ইতোমধ্যে ${expense.expenseCode} অনুমোদন করেছেন। অন্য একজন কর্মকর্তার অনুমোদন প্রয়োজন।"))
            }

            val updatedApprovers = expense.approverUids + uid
            val stepLabel = "APPROVED by ${actor.displayName} (${actor.roleEnum().label}) on ${todayDateStr()}"
            val updatedHistory = expense.approvalHistory + stepLabel
            val nextStatus = if (updatedApprovers.size >= expense.requiredApprovals) {
                ExpenseStatus.APPROVED
            } else {
                ExpenseStatus.PARTIALLY_APPROVED
            }
            val namesCombined = listOfNotNull(
                expense.approvedByNames?.takeIf { it.isNotBlank() },
                actor.displayName
            ).joinToString(", ").take(300)

            val batch = db.batch()
            batch.update(
                db.collection("expenses").document(expense.id),
                mapOf(
                    "approverUids" to updatedApprovers,
                    "approvedByNames" to namesCombined,
                    "approvalHistory" to updatedHistory,
                    "status" to nextStatus.name,
                    "updatedAt" to serverTs()
                )
            )

            if (nextStatus == ExpenseStatus.APPROVED) {
                batch.update(
                    db.collection("accounts").document(expense.accountId),
                    mapOf("currentBalance" to FieldValue.increment(-expense.amount), "updatedAt" to serverTs())
                )
            }

            appendAuditLogToBatch(
                batch, actor,
                if (nextStatus == ExpenseStatus.APPROVED) "FINAL_APPROVE_EXPENSE" else "PARTIAL_APPROVE_EXPENSE",
                "EXPENSE", expense.id,
                "${expense.expenseCode}: ${updatedApprovers.size}/${expense.requiredApprovals} approvals -> ${nextStatus.name}"
            )
            batch.commit().await()
            Result.success(nextStatus)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun rejectExpense(actor: ClubUser, expense: ExpenseRecord, reason: String): Result<Unit> {
        val path = "expenses/${expense.id}"
        return try {
            requireUserId()
            val trimmed = reason.trim()
            require(trimmed.length >= 3) { "বাতিলের কারণ কমপক্ষে ৩ অক্ষরের হতে হবে।" }
            val stepLabel = "বাতিল: ${actor.displayName} (${actor.roleEnum().label}) - ${todayDateStr()}: $trimmed"
            val updatedHistory = expense.approvalHistory + stepLabel

            val batch = db.batch()
            batch.update(
                db.collection("expenses").document(expense.id),
                mapOf(
                    "status" to ExpenseStatus.REJECTED.name,
                    "rejectionReason" to trimmed.take(500),
                    "approvalHistory" to updatedHistory,
                    "updatedAt" to serverTs()
                )
            )
            appendAuditLogToBatch(
                batch, actor, "REJECT_EXPENSE", "EXPENSE", expense.id,
                "বাতিল ${expense.expenseCode} (${expense.title}): $trimmed"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePendingExpense(actor: ClubUser, expense: ExpenseRecord): Result<Unit> {
        val path = "expenses/${expense.id}"
        return try {
            requireUserId()
            require(expense.statusEnum() == ExpenseStatus.PENDING) { "অনুমোদিত বা বাতিল খরচ মুছে ফেলা যাবে না।" }
            val batch = db.batch()
            batch.delete(db.collection("expenses").document(expense.id))
            appendAuditLogToBatch(
                batch, actor, "DELETE_EXPENSE", "EXPENSE", expense.id,
                "অপেক্ষমাণ খরচ মুছে ফেলা হয়েছে ${expense.expenseCode} (${expense.title})"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- HUMANITARIAN ASSISTANCE ---

    suspend fun saveHumanitarianCase(
        actor: ClubUser,
        title: String,
        category: String,
        amount: Double,
        assistanceDate: String,
        description: String,
        accountId: String,
        attachmentId: String?,
        beneficiaryName: String,
        beneficiaryAddress: String,
        contactNumber: String,
        confidentialNotes: String
    ): Result<String> {
        val caseId = newDocId("hum")
        val path = "humanitarian_cases/$caseId"
        return try {
            val uid = requireUserId()
            require(title.trim().length >= 2) { "সহায়তার শিরোনাম লেখা আবশ্যক।" }
            require(beneficiaryName.trim().length >= 2) { "উপকারভোগীর নাম লেখা আবশ্যক।" }
            require(amount > 0.0) { "সহায়তার পরিমাণ শূন্যের চেয়ে বেশি হতে হবে।" }
            val code = "HUM-${currentMonthStamp()}-${caseId.takeLast(4).uppercase()}"

            val batch = db.batch()
            val caseRef = db.collection("humanitarian_cases").document(caseId)
            batch.set(
                caseRef,
                mapOfNonNull(
                    "clubId" to CLUB_ID,
                    "caseCode" to code,
                    "title" to title.trim().take(140),
                    "category" to category,
                    "amount" to amount,
                    "assistanceDate" to assistanceDate.ifBlank { todayDateStr() }.take(32),
                    "description" to description.trim().take(1000),
                    "status" to HumanitarianStatus.PENDING.name,
                    "accountId" to accountId,
                    "attachmentId" to attachmentId,
                    "createdByUid" to uid,
                    "createdByName" to actor.displayName.take(100),
                    "createdAt" to serverTs(),
                    "updatedAt" to serverTs()
                )
            )
            batch.set(
                caseRef.collection("confidential").document("beneficiary"),
                mapOfNonNull(
                    "clubId" to CLUB_ID,
                    "caseId" to caseId,
                    "beneficiaryName" to beneficiaryName.trim().take(120),
                    "beneficiaryAddress" to beneficiaryAddress.trim().take(300),
                    "contactNumber" to contactNumber.trim().take(40),
                    "notes" to confidentialNotes.trim().take(1000),
                    "createdByUid" to uid,
                    "updatedAt" to serverTs()
                )
            )
            appendAuditLogToBatch(
                batch, actor, "CREATE_HUMANITARIAN", "HUMANITARIAN", caseId,
                "Submitted humanitarian case $code '$title' for $amount ($category)"
            )
            batch.commit().await()
            Result.success(caseId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateHumanitarianStatus(
        actor: ClubUser,
        caseItem: HumanitarianCase,
        newStatus: HumanitarianStatus
    ): Result<Unit> {
        val path = "humanitarian_cases/${caseItem.id}"
        return try {
            requireUserId()
            val prev = caseItem.statusEnum()
            val batch = db.batch()
            batch.update(
                db.collection("humanitarian_cases").document(caseItem.id),
                mapOf(
                    "status" to newStatus.name,
                    "approvedBy" to actor.displayName.take(200),
                    "updatedAt" to serverTs()
                )
            )
            // Deduct from account when transitioning into DISBURSED for the first time
            if (newStatus == HumanitarianStatus.DISBURSED && prev != HumanitarianStatus.DISBURSED) {
                batch.update(
                    db.collection("accounts").document(caseItem.accountId),
                    mapOf("currentBalance" to FieldValue.increment(-caseItem.amount), "updatedAt" to serverTs())
                )
            }
            appendAuditLogToBatch(
                batch, actor, "UPDATE_HUMANITARIAN_STATUS", "HUMANITARIAN", caseItem.id,
                "${caseItem.caseCode}: ${prev.name} -> ${newStatus.name} (${caseItem.amount})"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun getBeneficiaryConfidential(caseId: String): Result<BeneficiaryConfidential?> {
        val path = "humanitarian_cases/$caseId/confidential/beneficiary"
        return try {
            requireUserId()
            val snap = db.collection("humanitarian_cases").document(caseId)
                .collection("confidential").document("beneficiary").get().await()
            Result.success(snap.toObject(BeneficiaryConfidential::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    // --- MEETINGS ---

    suspend fun saveMeeting(
        actor: ClubUser,
        existing: ClubMeeting?,
        title: String,
        meetingDate: String,
        meetingTime: String,
        location: String,
        agenda: String,
        minutes: String,
        decisions: String,
        noticeText: String,
        attendeeNames: List<String>,
        audioMeetingLink: String?,
        attachmentId: String?
    ): Result<String> {
        val meetingId = existing?.id?.takeIf { it.isNotBlank() } ?: newDocId("meet")
        val path = "meetings/$meetingId"
        return try {
            val uid = requireUserId()
            require(title.trim().length >= 2) { "মিটিংয়ের শিরোনাম লেখা আবশ্যক।" }
            require(location.trim().length >= 2) { "মিটিংয়ের স্থান লেখা আবশ্যক।" }
            val cleanAudioLink = audioMeetingLink?.trim()?.take(300) ?: ""
            require(cleanAudioLink.isEmpty() || cleanAudioLink.startsWith("https://")) {
                "অডিও মিটিং লিংক অবশ্যই https:// দিয়ে শুরু হতে হবে।"
            }
            val cleanAttendees = attendeeNames.map { it.trim() }.filter { it.isNotEmpty() }.take(150)

            val batch = db.batch()
            val ref = db.collection("meetings").document(meetingId)
            if (existing == null) {
                batch.set(
                    ref,
                    mapOfNonNull(
                        "clubId" to CLUB_ID,
                        "title" to title.trim().take(140),
                        "meetingDate" to meetingDate.ifBlank { todayDateStr() }.take(32),
                        "meetingTime" to meetingTime.ifBlank { "18:00" }.take(32),
                        "location" to location.trim().take(160),
                        "agenda" to agenda.trim().take(2000),
                        "minutes" to minutes.trim().takeIf { it.isNotEmpty() }?.take(4000),
                        "decisions" to decisions.trim().takeIf { it.isNotEmpty() }?.take(2000),
                        "noticeText" to noticeText.trim().takeIf { it.isNotEmpty() }?.take(1000),
                        "attendeeNames" to cleanAttendees,
                        "attendeeCount" to cleanAttendees.size.toLong(),
                        "audioMeetingLink" to cleanAudioLink.takeIf { it.isNotEmpty() },
                        "attachmentId" to attachmentId,
                        "createdByUid" to uid,
                        "createdByName" to actor.displayName.take(100),
                        "createdAt" to serverTs(),
                        "updatedAt" to serverTs()
                    )
                )
            } else {
                batch.update(
                    ref,
                    mapOfNonNull(
                        "title" to title.trim().take(140),
                        "meetingDate" to meetingDate.ifBlank { todayDateStr() }.take(32),
                        "meetingTime" to meetingTime.ifBlank { "18:00" }.take(32),
                        "location" to location.trim().take(160),
                        "agenda" to agenda.trim().take(2000),
                        "minutes" to minutes.trim().take(4000),
                        "decisions" to decisions.trim().take(2000),
                        "noticeText" to noticeText.trim().take(1000),
                        "attendeeNames" to cleanAttendees,
                        "attendeeCount" to cleanAttendees.size.toLong(),
                        "audioMeetingLink" to cleanAudioLink,
                        "attachmentId" to (attachmentId ?: existing.attachmentId),
                        "updatedAt" to serverTs()
                    )
                )
            }
            appendAuditLogToBatch(
                batch, actor,
                if (existing == null) "CREATE_MEETING" else "UPDATE_MEETING",
                "MEETING", meetingId,
                "${if (existing == null) "Scheduled" else "Updated"} meeting '$title' on $meetingDate"
            )
            batch.commit().await()
            Result.success(meetingId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- ADMIN: USER ROLES, APPROVAL RULES, RESTORE ---

    suspend fun updateUserRoleAndPermissions(
        actor: ClubUser,
        targetUser: ClubUser,
        newRole: ClubRole,
        newPermissions: List<String>,
        active: Boolean
    ): Result<Unit> {
        val path = "club_users/${targetUser.uid}"
        return try {
            requireUserId()
            val batch = db.batch()
            batch.update(
                db.collection("club_users").document(targetUser.uid),
                mapOf(
                    "role" to newRole.name,
                    "permissions" to newPermissions.distinct().take(20),
                    "active" to active,
                    "updatedAt" to serverTs()
                )
            )
            appendAuditLogToBatch(
                batch, actor, "UPDATE_USER_PERMISSIONS", "USER", targetUser.uid,
                "Updated ${targetUser.displayName} role=${newRole.name}, active=$active, perms=${newPermissions.size}"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateClubConfig(
        actor: ClubUser,
        currencySymbol: String,
        standardRequiredApprovals: Long,
        highValueThreshold: Double,
        highValueRequiredApprovals: Long,
        requireReceiptForExpense: Boolean,
        monthlyFeeDefault: Double,
        annualFeeDefault: Double,
        officialInviteLink: String,
        githubRepoUrl: String,
        githubApkDownloadUrl: String
    ): Result<Unit> {
        val path = "club_config/main"
        return try {
            val uid = requireUserId()
            val cleanRepoUrl = githubRepoUrl.trim().take(300)
            val cleanApkUrl = githubApkDownloadUrl.trim().take(300)
            require(cleanRepoUrl.isEmpty() || cleanRepoUrl.startsWith("https://")) {
                "গিটহাব রিপোজিটরি লিংক অবশ্যই https:// দিয়ে শুরু হতে হবে।"
            }
            require(cleanApkUrl.isEmpty() || cleanApkUrl.startsWith("https://")) {
                "গিটহাব APK ডাউনলোড লিংক অবশ্যই https:// দিয়ে শুরু হতে হবে।"
            }
            val std = standardRequiredApprovals.coerceIn(1L, 8L)
            val high = highValueRequiredApprovals.coerceIn(std, 8L)
            val batch = db.batch()
            batch.set(
                db.collection("club_config").document("main"),
                mapOfNonNull(
                    "clubId" to CLUB_ID,
                    "clubName" to "মানিকপুর ইউনাইটেড ক্লাব ও প্রবাসী সংঘ",
                    "shortName" to "MUCP",
                    "currencySymbol" to currencySymbol.trim().ifBlank { "৳" }.take(10),
                    "standardRequiredApprovals" to std,
                    "highValueThreshold" to highValueThreshold.coerceAtLeast(0.0),
                    "highValueRequiredApprovals" to high,
                    "requireReceiptForExpense" to requireReceiptForExpense,
                    "monthlyFeeDefault" to monthlyFeeDefault.coerceAtLeast(0.0),
                    "annualFeeDefault" to annualFeeDefault.coerceAtLeast(0.0),
                    "officialInviteLink" to officialInviteLink.trim().take(300),
                    "githubRepoUrl" to cleanRepoUrl,
                    "githubApkDownloadUrl" to cleanApkUrl,
                    "updatedByUid" to uid,
                    "updatedAt" to serverTs()
                )
            )
            appendAuditLogToBatch(
                batch, actor, "UPDATE_APPROVAL_RULES", "CONFIG", "main",
                "Standard approvals=$std, High-value >= $highValueThreshold requires $high, Receipt required=$requireReceiptForExpense"
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun logBackupExport(actor: ClubUser, summary: String): Result<Unit> {
        return try {
            requireUserId()
            val batch = db.batch()
            appendAuditLogToBatch(batch, actor, "EXPORT_BACKUP", "SYSTEM", "backup", summary)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "audit_logs")
            Result.failure(e)
        }
    }

    suspend fun restoreFromBackupJson(actor: ClubUser, jsonString: String): Result<Int> {
        return try {
            val uid = requireUserId()
            val root = org.json.JSONObject(jsonString)
            var restoredCount = 0
            val batch = db.batch()

            val membersArr = root.optJSONArray("members")
            if (membersArr != null) {
                for (i in 0 until membersArr.length().coerceAtMost(200)) {
                    val obj = membersArr.getJSONObject(i)
                    val docId = obj.optString("id").takeIf { it.isNotBlank() } ?: newDocId("mem")
                    val ref = db.collection("members").document(docId)
                    batch.set(
                        ref,
                        mapOf(
                            "clubId" to CLUB_ID,
                            "memberCode" to obj.optString("memberCode", "MUCP-REST").take(32),
                            "fullName" to obj.optString("fullName", "Restored Member").take(100),
                            "membershipType" to obj.optString("membershipType", "LOCAL"),
                            "status" to obj.optString("status", "ACTIVE"),
                            "village" to obj.optString("village", "Manikpur").take(100),
                            "country" to obj.optString("country", "Bangladesh").take(80),
                            "joiningDate" to obj.optString("joiningDate", todayDateStr()).take(32),
                            "createdByUid" to uid,
                            "createdAt" to serverTs(),
                            "updatedAt" to serverTs()
                        )
                    )
                    restoredCount++
                }
            }

            appendAuditLogToBatch(
                batch, actor, "RESTORE_BACKUP", "SYSTEM", "restore",
                "Restored $restoredCount records from authorized JSON backup"
            )
            batch.commit().await()
            Result.success(restoredCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "restore")
            Result.failure(e)
        }
    }
}
