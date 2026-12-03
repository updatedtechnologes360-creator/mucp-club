package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ClubRepository
import com.example.data.CompressedAttachmentPayload
import com.example.data.ImageCompressionUtil
import com.example.model.AccountTransfer
import com.example.model.AccountType
import com.example.model.AttachmentDocument
import com.example.model.AuditLogEntry
import com.example.model.BeneficiaryConfidential
import com.example.model.ClubAccount
import com.example.model.ClubConfig
import com.example.model.ClubMeeting
import com.example.model.ClubMember
import com.example.model.ClubPermission
import com.example.model.ClubRole
import com.example.model.ClubUser
import com.example.model.ContributionRecord
import com.example.model.DonationCategory
import com.example.model.DonationRecord
import com.example.model.ExpenseCategory
import com.example.model.ExpenseRecord
import com.example.model.ExpenseStatus
import com.example.model.HumanitarianCase
import com.example.model.HumanitarianStatus
import com.example.model.IncomeEntry
import com.example.model.MemberMonthlyStatus
import com.example.model.MemberPrivateContact
import com.example.model.MemberStatus
import com.example.model.MonthlyDuesCalculator
import com.example.model.MonthlyDuesStanding
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class MonthlyChartPoint(
    val monthIndex: Int,
    val label: String,
    val income: Double,
    val expense: Double
)

data class ClubDashboardState(
    val currentUser: ClubUser,
    val config: ClubConfig,
    val members: List<ClubMember>,
    val accounts: List<ClubAccount>,
    val transfers: List<AccountTransfer>,
    val contributions: List<ContributionRecord>,
    val donations: List<DonationRecord>,
    val incomes: List<IncomeEntry>,
    val expenses: List<ExpenseRecord>,
    val humanitarianCases: List<HumanitarianCase>,
    val meetings: List<ClubMeeting>,
    val auditLogs: List<AuditLogEntry>,
    val allUsers: List<ClubUser>
) {
    val currentMonthKey: String
        get() = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

    val currentYearKey: String
        get() = SimpleDateFormat("yyyy", Locale.US).format(Date())

    val totalClubBalance: Double
        get() = accounts.sumOf { it.currentBalance }

    val totalContributions: Double
        get() = contributions.sumOf { it.amount }

    val totalDonations: Double
        get() = donations.sumOf { it.amount }

    val totalOtherIncome: Double
        get() = incomes.sumOf { it.amount }

    val totalIncome: Double
        get() = totalContributions + totalDonations + totalOtherIncome

    val totalApprovedExpenses: Double
        get() = expenses.filter { it.statusEnum() == ExpenseStatus.APPROVED }.sumOf { it.amount }

    val totalHumanitarianAssistance: Double
        get() = humanitarianCases
            .filter { it.statusEnum() in listOf(HumanitarianStatus.APPROVED, HumanitarianStatus.DISBURSED) }
            .sumOf { it.amount }

    val totalExpenses: Double
        get() = totalApprovedExpenses + totalHumanitarianAssistance

    val currentMonthIncome: Double
        get() {
            val prefix = currentMonthKey
            return contributions.filter { it.paymentDate.startsWith(prefix) }.sumOf { it.amount } +
                donations.filter { it.donationDate.startsWith(prefix) }.sumOf { it.amount } +
                incomes.filter { it.incomeDate.startsWith(prefix) }.sumOf { it.amount }
        }

    val currentMonthExpenses: Double
        get() {
            val prefix = currentMonthKey
            return expenses.filter {
                it.statusEnum() == ExpenseStatus.APPROVED && it.expenseDate.startsWith(prefix)
            }.sumOf { it.amount } + humanitarianCases.filter {
                it.statusEnum() in listOf(HumanitarianStatus.APPROVED, HumanitarianStatus.DISBURSED) &&
                    it.assistanceDate.startsWith(prefix)
            }.sumOf { it.amount }
        }

    val currentMonthBalance: Double
        get() = currentMonthIncome - currentMonthExpenses

    val pendingExpensesCount: Int
        get() = expenses.count { it.statusEnum() in listOf(ExpenseStatus.PENDING, ExpenseStatus.PARTIALLY_APPROVED) }

    val monthlySeries: List<MonthlyChartPoint>
        get() {
            val year = currentYearKey
            val labels = listOf("জানু", "ফেব্রু", "মার্চ", "এপ্রি", "মে", "জুন", "জুলা", "আগ", "সেপ্টে", "অক্টো", "নভে", "ডিসে")
            return labels.mapIndexed { idx, label ->
                val monthKey = "$year-${(idx + 1).toString().padStart(2, '0')}"
                val inc = contributions.filter { it.paymentDate.startsWith(monthKey) }.sumOf { it.amount } +
                    donations.filter { it.donationDate.startsWith(monthKey) }.sumOf { it.amount } +
                    incomes.filter { it.incomeDate.startsWith(monthKey) }.sumOf { it.amount }
                val exp = expenses.filter {
                    it.statusEnum() == ExpenseStatus.APPROVED && it.expenseDate.startsWith(monthKey)
                }.sumOf { it.amount } + humanitarianCases.filter {
                    it.statusEnum() in listOf(HumanitarianStatus.APPROVED, HumanitarianStatus.DISBURSED) &&
                        it.assistanceDate.startsWith(monthKey)
                }.sumOf { it.amount }
                MonthlyChartPoint(idx + 1, label, inc, exp)
            }
        }

    val memberDuesStatuses: List<MemberMonthlyStatus>
        get() = MonthlyDuesCalculator.calculateAll(
            members = members,
            contributions = contributions,
            monthlyFeeDefault = config.monthlyFeeDefault,
            currentYmKey = currentMonthKey
        )

    val dueMembersCount: Int
        get() = memberDuesStatuses.count { it.standing == MonthlyDuesStanding.DUE }

    val advanceMembersCount: Int
        get() = memberDuesStatuses.count { it.advanceMonthKeys.isNotEmpty() }

    val upToDateMembersCount: Int
        get() = memberDuesStatuses.count { it.standing == MonthlyDuesStanding.UP_TO_DATE }

    val totalDueMonthsCount: Int
        get() = memberDuesStatuses.sumOf { it.dueMonthKeys.size }

    val totalDueAmount: Double
        get() = memberDuesStatuses.sumOf { it.dueAmount }

    val totalAdvanceMonthsCount: Int
        get() = memberDuesStatuses.sumOf { it.advanceMonthKeys.size }

    val totalAdvanceAmount: Double
        get() = memberDuesStatuses.sumOf { it.advanceAmount }

    val expenseByCategory: Map<ExpenseCategory, Double>
        get() {
            val map = linkedMapOf<ExpenseCategory, Double>()
            expenses.filter { it.statusEnum() == ExpenseStatus.APPROVED }.forEach { exp ->
                val cat = exp.categoryEnum()
                map[cat] = (map[cat] ?: 0.0) + exp.amount
            }
            if (totalHumanitarianAssistance > 0) {
                map[ExpenseCategory.HUMANITARIAN_ASSISTANCE] =
                    (map[ExpenseCategory.HUMANITARIAN_ASSISTANCE] ?: 0.0) + totalHumanitarianAssistance
            }
            return map
        }

    val donationByCategory: Map<DonationCategory, Double>
        get() {
            val map = linkedMapOf<DonationCategory, Double>()
            donations.forEach { d ->
                val cat = d.categoryEnum()
                map[cat] = (map[cat] ?: 0.0) + d.amount
            }
            return map
        }

    val currentUserMember: ClubMember?
        get() = members.firstOrNull {
            (!currentUser.linkedMemberId.isNullOrBlank() && it.id == currentUser.linkedMemberId) ||
                it.linkedUserUid == currentUser.uid ||
                it.id == "mem_${currentUser.uid}"
        }

    val needsMemberRegistration: Boolean
        get() = currentUser.linkedMemberId.isNullOrBlank() && currentUserMember == null
}

fun formatCurrency(amount: Double, symbol: String = "৳"): String {
    val nf = NumberFormat.getNumberInstance(Locale.US).apply {
        maximumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
        minimumFractionDigits = 0
    }
    return "$symbol${nf.format(amount)}"
}

class ClubViewModel(
    private val repository: ClubRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _feedback = MutableSharedFlow<String>(extraBufferCapacity = 10)
    val feedback = _feedback.asSharedFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy

    init {
        viewModelScope.launch {
            Firebase.auth.currentUser?.let { user ->
                repository.ensureUserRegistered(user)
                    .onSuccess { clubUser ->
                        repository.ensureClubDefaultsIfAdmin(clubUser)
                    }
                    .onFailure { err ->
                        _feedback.tryEmit("প্রোফাইল সিঙ্ক ত্রুটি: ${err.localizedMessage ?: "অজানা ত্রুটি"}")
                    }
            }
        }
    }

    private fun <T> Flow<T>.unwrapFirestoreError(fallback: T): Flow<T> = this.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        Log.w(TAG, "Stream fallback triggered", firestoreError ?: error)
        emit(fallback)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<UiState<ClubDashboardState>> =
        combine(
            repository.observeCurrentUser(currentUserId),
            repository.observeClubConfig()
        ) { user, config -> user to config }
            .flatMapLatest { (user, config) ->
                if (user == null) {
                    flowOf<UiState<ClubDashboardState>>(UiState.Loading)
                } else {
                    val canViewFin = user.hasPermission(ClubPermission.VIEW_FINANCIALS)
                    val canManageUsers = user.hasPermission(ClubPermission.MANAGE_USERS) || user.roleEnum().isAdmin

                    val coreFlow = combine(
                        repository.observeMembers().unwrapFirestoreError(emptyList()),
                        repository.observeAccounts().unwrapFirestoreError(emptyList()),
                        if (canViewFin) repository.observeTransfers().unwrapFirestoreError(emptyList()) else flowOf(emptyList()),
                        repository.observeContributions(canViewFin, currentUserId, user.linkedMemberId).unwrapFirestoreError(emptyList()),
                        repository.observeDonations(canViewFin, currentUserId).unwrapFirestoreError(emptyList())
                    ) { members, accounts, transfers, contributions, donations ->
                        CoreSlice(members, accounts, transfers, contributions, donations)
                    }

                    val secondaryFlow = combine(
                        if (canViewFin) repository.observeIncomeEntries().unwrapFirestoreError(emptyList()) else flowOf(emptyList()),
                        repository.observeExpenses(canViewFin, currentUserId).unwrapFirestoreError(emptyList()),
                        repository.observeHumanitarianCases().unwrapFirestoreError(emptyList()),
                        repository.observeMeetings().unwrapFirestoreError(emptyList()),
                        if (canViewFin || user.roleEnum().isOfficer) repository.observeAuditLogs().unwrapFirestoreError(emptyList()) else flowOf(emptyList()),
                        if (canManageUsers) repository.observeAllUsers().unwrapFirestoreError(listOf(user)) else flowOf(listOf(user))
                    ) { arr ->
                        @Suppress("UNCHECKED_CAST")
                        SecondarySlice(
                            incomes = arr[0] as List<IncomeEntry>,
                            expenses = arr[1] as List<ExpenseRecord>,
                            humanitarianCases = arr[2] as List<HumanitarianCase>,
                            meetings = arr[3] as List<ClubMeeting>,
                            auditLogs = arr[4] as List<AuditLogEntry>,
                            allUsers = arr[5] as List<ClubUser>
                        )
                    }

                    combine(coreFlow, secondaryFlow) { core, sec ->
                        UiState.Success(
                            ClubDashboardState(
                                currentUser = user,
                                config = config,
                                members = core.members.sortedBy { it.memberCode },
                                accounts = core.accounts.sortedBy { it.accountType },
                                transfers = core.transfers.sortedByDescending { it.transferDate },
                                contributions = core.contributions.sortedByDescending { it.paymentDate },
                                donations = core.donations.sortedByDescending { it.donationDate },
                                incomes = sec.incomes.sortedByDescending { it.incomeDate },
                                expenses = sec.expenses.sortedByDescending { it.expenseDate },
                                humanitarianCases = sec.humanitarianCases.sortedByDescending { it.assistanceDate },
                                meetings = sec.meetings.sortedByDescending { it.meetingDate },
                                auditLogs = sec.auditLogs.sortedByDescending { it.createdAt?.seconds ?: 0L },
                                allUsers = sec.allUsers.sortedBy { it.displayName }
                            )
                        ) as UiState<ClubDashboardState>
                    }
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing club dashboard", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "ক্লাবের তথ্য লোড করতে ব্যর্থ হয়েছে"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    private fun runMutation(successMessage: String, block: suspend (ClubUser, ClubConfig) -> Result<*>) {
        val state = (uiState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _busy.value = true
            try {
                block(state.currentUser, state.config)
                    .onSuccess { _feedback.tryEmit(successMessage) }
                    .onFailure { err -> _feedback.tryEmit(err.localizedMessage ?: "কাজটি সম্পন্ন করা যায়নি") }
            } finally {
                _busy.value = false
            }
        }
    }

    private val bitmapCache = java.util.concurrent.ConcurrentHashMap<String, Bitmap>()

    suspend fun uploadImageAttachment(
        payload: CompressedAttachmentPayload,
        linkedType: String,
        linkedId: String
    ): Result<String> {
        val actor = (uiState.value as? UiState.Success)?.data?.currentUser
            ?: return Result.failure(IllegalStateException("ইউজার প্রোফাইল এখনো লোড হয়নি।"))
        return repository.uploadAttachment(actor, payload, linkedType, linkedId).onSuccess { attId ->
            ImageCompressionUtil.decodeBase64Bitmap(payload.base64Data)?.let { bmp ->
                bitmapCache[attId] = bmp
            }
        }
    }

    suspend fun loadAttachment(attachmentId: String): Result<AttachmentDocument?> =
        repository.fetchAttachment(attachmentId)

    suspend fun loadAttachmentBitmap(attachmentId: String): Bitmap? {
        if (attachmentId.isBlank()) return null
        bitmapCache[attachmentId]?.let { return it }
        val doc = repository.fetchAttachment(attachmentId).getOrNull() ?: return null
        val bmp = ImageCompressionUtil.decodeBase64Bitmap(doc.base64Data) ?: return null
        bitmapCache[attachmentId] = bmp
        return bmp
    }

    suspend fun loadMemberPrivateContact(memberId: String): Result<MemberPrivateContact?> =
        repository.getMemberPrivateContact(memberId)

    suspend fun loadBeneficiaryConfidential(caseId: String): Result<BeneficiaryConfidential?> =
        repository.getBeneficiaryConfidential(caseId)

    fun saveMember(
        existing: ClubMember?,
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
    ) = runMutation(if (existing == null) "নতুন সদস্য যোগ করা হয়েছে" else "সদস্যের তথ্য হালনাগাদ হয়েছে") { actor, _ ->
        repository.saveMember(
            actor, existing, memberCode, fullName, membershipType, status,
            village, country, joiningDate, bloodGroup, clubDesignation, occupation, fatherOrSpouseName,
            phone, whatsapp, emergencyContact, dateOfBirth, address, notes, photoAttachmentId
        )
    }

    fun registerSelfAsMember(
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
    ) = runMutation("সদস্য রেজিস্ট্রেশন সম্পন্ন হয়েছে! ক্লাবে স্বাগতম।") { actor, _ ->
        repository.registerSelfAsMember(
            actor = actor,
            suggestedCode = suggestedCode,
            fullName = fullName,
            membershipType = membershipType,
            village = village,
            country = country,
            bloodGroup = bloodGroup,
            occupation = occupation,
            fatherOrSpouseName = fatherOrSpouseName,
            phone = phone,
            whatsapp = whatsapp,
            emergencyContact = emergencyContact,
            dateOfBirth = dateOfBirth,
            address = address,
            notes = notes,
            photoAttachmentId = photoAttachmentId
        )
    }

    fun deleteMember(member: ClubMember) = runMutation("সদস্যকে তালিকা থেকে সরানো হয়েছে") { actor, _ ->
        repository.deleteMember(actor, member)
    }

    fun createAccount(
        name: String,
        type: AccountType,
        bankName: String?,
        accountNumberMasked: String?,
        openingBalance: Double
    ) = runMutation("নতুন হিসাব তৈরি হয়েছে") { actor, _ ->
        repository.createAccount(actor, name, type, bankName, accountNumberMasked, openingBalance)
    }

    fun updateAccount(
        existing: ClubAccount,
        name: String,
        type: AccountType,
        bankName: String?,
        accountNumberMasked: String?,
        openingBalance: Double,
        currentBalance: Double
    ) = runMutation("ক্লাব হিসাব হালনাগাদ হয়েছে") { actor, _ ->
        repository.updateAccount(
            actor, existing, name, type, bankName, accountNumberMasked, openingBalance, currentBalance
        )
    }

    fun transferBetweenAccounts(
        from: ClubAccount,
        to: ClubAccount,
        amount: Double,
        date: String,
        referenceNo: String?,
        notes: String?
    ) = runMutation("অভ্যন্তরীণ ফান্ড ট্রান্সফার সম্পন্ন হয়েছে") { actor, _ ->
        repository.transferBetweenAccounts(actor, from, to, amount, date, referenceNo, notes)
    }

    fun addContribution(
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
    ) = runMutation("সদস্যের চাঁদা সংরক্ষিত হয়েছে") { actor, _ ->
        repository.addContribution(
            actor, member, contributionType, periodKey, amount,
            paymentDate, paymentMethod, accountId, receiptNumber, attachmentId, notes
        )
    }

    fun addContributionsForPeriods(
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
    ) = runMutation("${member.fullName}-এর ${periodKeys.size}টি সময়ের চাঁদা সংরক্ষিত হয়েছে") { actor, _ ->
        repository.addContributionsBatch(
            actor, member, contributionType, periodKeys, amountPerPeriod,
            paymentDate, paymentMethod, accountId, receiptNumber, attachmentId, notes
        )
    }

    fun updateContribution(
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
    ) = runMutation("চাঁদার রশিদ হালনাগাদ হয়েছে") { actor, _ ->
        repository.updateContribution(
            actor, existing, member, contributionType, periodKey, amount,
            paymentDate, paymentMethod, accountId, receiptNumber, attachmentId, notes
        )
    }

    fun deleteContribution(contribution: ContributionRecord) =
        runMutation("মাসিক চাঁদার রশিদ মুছে ফেলা হয়েছে") { actor, _ ->
            repository.deleteContribution(actor, contribution)
        }

    fun addDonation(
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
    ) = runMutation("অনুদান সংরক্ষিত হয়েছে") { actor, _ ->
        repository.addDonation(
            actor, donorName, memberId, amount, donationDate, purpose,
            category, paymentMethod, accountId, receiptNumber, attachmentId, notes
        )
    }

    fun updateDonation(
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
    ) = runMutation("অনুদান তথ্য হালনাগাদ হয়েছে") { actor, _ ->
        repository.updateDonation(
            actor, existing, donorName, memberId, amount, donationDate, purpose,
            category, paymentMethod, accountId, receiptNumber, attachmentId, notes
        )
    }

    fun deleteDonation(donation: DonationRecord) =
        runMutation("অনুদান রশিদ মুছে ফেলা হয়েছে") { actor, _ ->
            repository.deleteDonation(actor, donation)
        }

    fun addIncome(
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
    ) = runMutation("আয় সংরক্ষিত হয়েছে") { actor, _ ->
        repository.addIncomeEntry(
            actor, title, category, sourceName, amount,
            incomeDate, paymentMethod, accountId, receiptNumber, attachmentId, notes
        )
    }

    fun updateIncome(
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
    ) = runMutation("আয়ের হিসাব হালনাগাদ হয়েছে") { actor, _ ->
        repository.updateIncomeEntry(
            actor, existing, title, category, sourceName, amount,
            incomeDate, paymentMethod, accountId, receiptNumber, attachmentId, notes
        )
    }

    fun deleteIncome(income: IncomeEntry) =
        runMutation("আয়ের হিসাব মুছে ফেলা হয়েছে") { actor, _ ->
            repository.deleteIncomeEntry(actor, income)
        }

    fun submitExpense(
        title: String,
        category: String,
        amount: Double,
        expenseDate: String,
        description: String,
        paymentMethod: String,
        accountId: String,
        attachmentId: String?,
        notes: String?
    ) = runMutation("অনুমোদনের জন্য খরচ জমা দেওয়া হয়েছে") { actor, config ->
        repository.submitExpense(
            actor, config, title, category, amount,
            expenseDate, description, paymentMethod, accountId, attachmentId, notes
        )
    }

    fun updatePendingExpense(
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
    ) = runMutation("অপেক্ষমাণ খরচ হালনাগাদ হয়েছে") { actor, _ ->
        repository.updatePendingExpense(
            actor, expense, title, category, amount, expenseDate,
            description, paymentMethod, accountId, attachmentId, notes
        )
    }

    fun approveExpense(expense: ExpenseRecord) {
        val state = (uiState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _busy.value = true
            try {
                repository.approveExpense(state.currentUser, expense)
                    .onSuccess { status ->
                        val msg = if (status == ExpenseStatus.APPROVED) {
                            "${expense.expenseCode} চূড়ান্ত অনুমোদিত হয়েছে এবং হিসাব হালনাগাদ হয়েছে"
                        } else {
                            "${expense.expenseCode} অনুমোদন সংরক্ষিত (বাকি কর্মকর্তাদের অনুমোদনের অপেক্ষায়)"
                        }
                        _feedback.tryEmit(msg)
                    }
                    .onFailure { err ->
                        _feedback.tryEmit(err.localizedMessage ?: "অনুমোদন ব্যর্থ হয়েছে")
                    }
            } finally {
                _busy.value = false
            }
        }
    }

    fun rejectExpense(expense: ExpenseRecord, reason: String) =
        runMutation("খরচ বাতিল করা হয়েছে") { actor, _ ->
            repository.rejectExpense(actor, expense, reason)
        }

    fun deletePendingExpense(expense: ExpenseRecord) =
        runMutation("অপেক্ষমাণ খরচ মুছে ফেলা হয়েছে") { actor, _ ->
            repository.deletePendingExpense(actor, expense)
        }

    fun saveHumanitarianCase(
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
    ) = runMutation("মানবিক সহায়তার কেস তৈরি হয়েছে") { actor, _ ->
        repository.saveHumanitarianCase(
            actor, title, category, amount, assistanceDate, description,
            accountId, attachmentId, beneficiaryName, beneficiaryAddress, contactNumber, confidentialNotes
        )
    }

    fun updateHumanitarianStatus(caseItem: HumanitarianCase, newStatus: HumanitarianStatus) =
        runMutation("মানবিক সহায়তার অবস্থা '${newStatus.label}'-এ হালনাগাদ হয়েছে") { actor, _ ->
            repository.updateHumanitarianStatus(actor, caseItem, newStatus)
        }

    fun saveMeeting(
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
    ) = runMutation(if (existing == null) "মিটিং নির্ধারিত হয়েছে" else "মিটিং তথ্য হালনাগাদ হয়েছে") { actor, _ ->
        repository.saveMeeting(
            actor, existing, title, meetingDate, meetingTime, location,
            agenda, minutes, decisions, noticeText, attendeeNames, audioMeetingLink, attachmentId
        )
    }

    fun updateUserRoleAndPermissions(
        targetUser: ClubUser,
        newRole: ClubRole,
        newPermissions: List<String>,
        active: Boolean
    ) = runMutation("${targetUser.displayName}-এর পারমিশন হালনাগাদ হয়েছে") { actor, _ ->
        repository.updateUserRoleAndPermissions(actor, targetUser, newRole, newPermissions, active)
    }

    fun updateClubConfig(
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
    ) = runMutation("ক্লাবের নিয়ম ও ডিস্ট্রিবিউশন সেটিংস সংরক্ষিত হয়েছে") { actor, _ ->
        repository.updateClubConfig(
            actor, currencySymbol, standardRequiredApprovals, highValueThreshold,
            highValueRequiredApprovals, requireReceiptForExpense, monthlyFeeDefault,
            annualFeeDefault, officialInviteLink, githubRepoUrl, githubApkDownloadUrl
        )
    }

    fun logBackupExport(summary: String) {
        val state = (uiState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.logBackupExport(state.currentUser, summary)
        }
    }

    fun restoreFromBackupJson(jsonString: String) =
        runMutation("ব্যাকআপ পুনরুদ্ধার সম্পন্ন হয়েছে") { actor, _ ->
            repository.restoreFromBackupJson(actor, jsonString)
        }

    private data class CoreSlice(
        val members: List<ClubMember>,
        val accounts: List<ClubAccount>,
        val transfers: List<AccountTransfer>,
        val contributions: List<ContributionRecord>,
        val donations: List<DonationRecord>
    )

    private data class SecondarySlice(
        val incomes: List<IncomeEntry>,
        val expenses: List<ExpenseRecord>,
        val humanitarianCases: List<HumanitarianCase>,
        val meetings: List<ClubMeeting>,
        val auditLogs: List<AuditLogEntry>,
        val allUsers: List<ClubUser>
    )

    private companion object {
        const val TAG = "ClubVM"
    }
}
