package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val CLUB_ID = "mucp_main"

inline fun <reified T : Enum<T>> safeEnumValueOf(raw: String?, default: T): T {
    if (raw.isNullOrBlank()) return default
    return enumValues<T>().firstOrNull { it.name == raw } ?: default
}

enum class ClubRole(val label: String, val isOfficer: Boolean, val isAdmin: Boolean) {
    SUPER_ADMIN("সুপার অ্যাডমিন", true, true),
    PRESIDENT("সভাপতি", true, true),
    GENERAL_SECRETARY("সাধারণ সম্পাদক", true, true),
    LOCAL_FINANCE_SECRETARY("স্থানীয় অর্থ সম্পাদক", true, false),
    EXPATRIATE_FINANCE_SECRETARY("প্রবাসী অর্থ সম্পাদক", true, false),
    EXPATRIATE_PRESIDENT("প্রবাসী সভাপতি", true, false),
    ACCOUNTANT("হিসাবরক্ষক", true, false),
    SUPERVISOR("তত্ত্বাবধায়ক", true, false),
    GENERAL_MEMBER("সাধারণ সদস্য", false, false);

    fun defaultPermissions(): List<String> = when (this) {
        SUPER_ADMIN -> ClubPermission.entries.map { it.key }
        PRESIDENT, GENERAL_SECRETARY -> listOf(
            ClubPermission.VIEW_DASHBOARD.key,
            ClubPermission.VIEW_FINANCIALS.key,
            ClubPermission.ADD_INCOME.key,
            ClubPermission.ADD_EXPENSE.key,
            ClubPermission.APPROVE_EXPENSE.key,
            ClubPermission.EDIT_RECORDS.key,
            ClubPermission.MANAGE_MEMBERS.key,
            ClubPermission.VIEW_REPORTS.key,
            ClubPermission.EXPORT_REPORTS.key,
            ClubPermission.MANAGE_USERS.key,
            ClubPermission.MANAGE_SETTINGS.key
        )
        LOCAL_FINANCE_SECRETARY, EXPATRIATE_FINANCE_SECRETARY, ACCOUNTANT -> listOf(
            ClubPermission.VIEW_DASHBOARD.key,
            ClubPermission.VIEW_FINANCIALS.key,
            ClubPermission.ADD_INCOME.key,
            ClubPermission.ADD_EXPENSE.key,
            ClubPermission.APPROVE_EXPENSE.key,
            ClubPermission.EDIT_RECORDS.key,
            ClubPermission.VIEW_REPORTS.key,
            ClubPermission.EXPORT_REPORTS.key
        )
        EXPATRIATE_PRESIDENT, SUPERVISOR -> listOf(
            ClubPermission.VIEW_DASHBOARD.key,
            ClubPermission.VIEW_FINANCIALS.key,
            ClubPermission.ADD_EXPENSE.key,
            ClubPermission.APPROVE_EXPENSE.key,
            ClubPermission.VIEW_REPORTS.key,
            ClubPermission.EXPORT_REPORTS.key
        )
        GENERAL_MEMBER -> listOf(ClubPermission.VIEW_DASHBOARD.key)
    }
}

enum class ClubPermission(val key: String, val label: String) {
    VIEW_DASHBOARD("viewDashboard", "ড্যাশবোর্ড দেখা"),
    VIEW_FINANCIALS("viewFinancials", "আর্থিক হিসাব দেখা"),
    ADD_INCOME("addIncome", "আয় / চাঁদা / অনুদান যোগ করা"),
    ADD_EXPENSE("addExpense", "ব্যয় / মানবিক সহায়তা যোগ করা"),
    APPROVE_EXPENSE("approveExpense", "ব্যয় অনুমোদন / বাতিল করা"),
    EDIT_RECORDS("editRecords", "রেকর্ড সম্পাদনা করা"),
    DELETE_RECORDS("deleteRecords", "সদস্য ও অপেক্ষমাণ রেকর্ড মুছে ফেলা"),
    MANAGE_MEMBERS("manageMembers", "সদস্য যোগ ও সম্পাদনা"),
    VIEW_REPORTS("viewReports", "রিপোর্ট দেখা"),
    EXPORT_REPORTS("exportReports", "রিপোর্ট এক্সপোর্ট ও প্রিন্ট"),
    MANAGE_USERS("manageUsers", "ইউজার ও পারমিশন পরিচালনা"),
    MANAGE_SETTINGS("manageSettings", "অনুমোদন নিয়ম ও ব্যাকআপ")
}

enum class MembershipType(val label: String) {
    LOCAL("স্থানীয় সদস্য"),
    EXPATRIATE("প্রবাসী সদস্য")
}

enum class MemberStatus(val label: String) {
    ACTIVE("সক্রিয়"),
    INACTIVE("নিষ্ক্রিয়")
}

enum class AccountType(val label: String) {
    CLUB_CASH("ক্লাব ক্যাশ"),
    BANK_ACCOUNT("ব্যাংক হিসাব"),
    OTHER("অন্যান্য হিসাব")
}

enum class ContributionType(val label: String) {
    MONTHLY("মাসিক"),
    ANNUAL("বার্ষিক")
}

enum class DonationCategory(val label: String) {
    GENERAL("সাধারণ অনুদান"),
    HUMANITARIAN("মানবিক অনুদান"),
    MEDICAL("চিকিৎসা অনুদান"),
    EMERGENCY("জরুরি অনুদান"),
    OTHER("অন্যান্য অনুদান")
}

enum class ExpenseCategory(val label: String) {
    CLUB_RENT("ক্লাব ভাড়া"),
    ELECTRICITY("বিদ্যুৎ বিল"),
    ESSENTIAL_CLUB("ক্লাবের জরুরি খরচ"),
    HUMANITARIAN_ASSISTANCE("মানবিক সহায়তা"),
    MEDICAL_ASSISTANCE("চিকিৎসা সহায়তা"),
    EVENT("অনুষ্ঠান খরচ"),
    FOOD("খাবার খরচ"),
    TRANSPORTATION("যাতায়াত খরচ"),
    MAINTENANCE("রক্ষণাবেক্ষণ"),
    OTHER("অন্যান্য খরচ")
}

enum class ExpenseStatus(val label: String) {
    PENDING("অপেক্ষমাণ"),
    PARTIALLY_APPROVED("আংশিক অনুমোদিত"),
    APPROVED("অনুমোদিত"),
    REJECTED("বাতিল")
}

enum class HumanitarianCategory(val label: String) {
    MEDICAL("চিকিৎসা সহায়তা"),
    FINANCIAL("আর্থিক সহায়তা"),
    EMERGENCY("জরুরি সহায়তা"),
    POOR_FAMILIES("দরিদ্র পরিবার সহায়তা"),
    OTHER("অন্যান্য মানবিক সহায়তা")
}

enum class HumanitarianStatus(val label: String) {
    PENDING("অপেক্ষমাণ"),
    APPROVED("অনুমোদিত"),
    DISBURSED("বিতরণকৃত"),
    REJECTED("বাতিল")
}

enum class PaymentMethodOption(val label: String) {
    CASH("নগদ (ক্যাশ)"),
    BANK_TRANSFER("ব্যাংক ট্রান্সফার"),
    MOBILE_BANKING("মোবাইল ব্যাংকিং (বিকাশ/নগদ)"),
    CHEQUE("চেক"),
    OTHER("অন্যান্য")
}

@Keep
@IgnoreExtraProperties
data class ClubUser(
    @DocumentId val id: String = "",
    val uid: String = "",
    val clubId: String = CLUB_ID,
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val role: String = ClubRole.GENERAL_MEMBER.name,
    val active: Boolean = true,
    val permissions: List<String> = listOf(ClubPermission.VIEW_DASHBOARD.key),
    val linkedMemberId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun roleEnum(): ClubRole = safeEnumValueOf(role, ClubRole.GENERAL_MEMBER)
    fun hasPermission(perm: ClubPermission): Boolean =
        active && (roleEnum() == ClubRole.SUPER_ADMIN || permissions.contains(perm.key))
}

@Keep
@IgnoreExtraProperties
data class ClubConfig(
    @DocumentId val id: String = "",
    val clubId: String = CLUB_ID,
    val clubName: String = "মানিকপুর ইউনাইটেড ক্লাব ও প্রবাসী সংঘ",
    val shortName: String = "MUCP",
    val currencySymbol: String = "৳",
    val standardRequiredApprovals: Long = 2L,
    val highValueThreshold: Double = 10000.0,
    val highValueRequiredApprovals: Long = 3L,
    val requireReceiptForExpense: Boolean = false,
    val monthlyFeeDefault: Double = 500.0,
    val annualFeeDefault: Double = 6000.0,
    val officialInviteLink: String = "https://ais-pre-uvcai3wjr5uxar46tz2qj6-1025529647391.europe-west2.run.app",
    val githubRepoUrl: String = "",
    val githubApkDownloadUrl: String = "",
    val updatedByUid: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class BloodGroupOption(val label: String) {
    A_POS("A+"),
    A_NEG("A-"),
    B_POS("B+"),
    B_NEG("B-"),
    O_POS("O+"),
    O_NEG("O-"),
    AB_POS("AB+"),
    AB_NEG("AB-"),
    UNKNOWN("জানা নেই")
}

@Keep
@IgnoreExtraProperties
data class ClubMember(
    @DocumentId val id: String = "",
    val clubId: String = CLUB_ID,
    val memberCode: String = "",
    val fullName: String = "",
    val membershipType: String = MembershipType.LOCAL.name,
    val status: String = MemberStatus.ACTIVE.name,
    val village: String = "মানিকপুর",
    val country: String = "বাংলাদেশ",
    val joiningDate: String = "",
    val bloodGroup: String = "",
    val clubDesignation: String = "",
    val occupation: String = "",
    val fatherOrSpouseName: String = "",
    val photoAttachmentId: String? = null,
    val linkedUserUid: String? = null,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun typeEnum(): MembershipType = safeEnumValueOf(membershipType, MembershipType.LOCAL)
    fun statusEnum(): MemberStatus = safeEnumValueOf(status, MemberStatus.ACTIVE)
}

@Keep
@IgnoreExtraProperties
data class MemberPrivateContact(
    @DocumentId val id: String = "",
    val clubId: String = CLUB_ID,
    val memberId: String = "",
    val phone: String = "",
    val whatsapp: String = "",
    val emergencyContact: String = "",
    val dateOfBirth: String = "",
    val address: String = "",
    val notes: String = "",
    val linkedUserUid: String? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ClubAccount(
    @DocumentId val id: String = "",
    val clubId: String = CLUB_ID,
    val name: String = "",
    val accountType: String = AccountType.CLUB_CASH.name,
    val bankName: String? = null,
    val accountNumberMasked: String? = null,
    val openingBalance: Double = 0.0,
    val currentBalance: Double = 0.0,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun typeEnum(): AccountType = safeEnumValueOf(accountType, AccountType.CLUB_CASH)
}

@Keep
@IgnoreExtraProperties
data class AccountTransfer(
    @DocumentId val id: String = "",
    val clubId: String = CLUB_ID,
    val fromAccountId: String = "",
    val fromAccountName: String = "",
    val toAccountId: String = "",
    val toAccountName: String = "",
    val amount: Double = 0.0,
    val transferDate: String = "",
    val referenceNo: String? = null,
    val notes: String? = null,
    val createdByUid: String = "",
    val createdByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ContributionRecord(
    @DocumentId val id: String = "",
    val clubId: String = CLUB_ID,
    val memberId: String = "",
    val memberName: String = "",
    val memberCode: String = "",
    val contributionType: String = ContributionType.MONTHLY.name,
    val periodKey: String = "",
    val amount: Double = 0.0,
    val paymentDate: String = "",
    val paymentMethod: String = PaymentMethodOption.CASH.name,
    val accountId: String = "",
    val receiptNumber: String = "",
    val attachmentId: String? = null,
    val notes: String? = null,
    val createdByUid: String = "",
    val createdByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun typeEnum(): ContributionType = safeEnumValueOf(contributionType, ContributionType.MONTHLY)
}

@Keep
@IgnoreExtraProperties
data class DonationRecord(
    @DocumentId val id: String = "",
    val clubId: String = CLUB_ID,
    val donorName: String = "",
    val memberId: String? = null,
    val amount: Double = 0.0,
    val donationDate: String = "",
    val purpose: String = "",
    val category: String = DonationCategory.GENERAL.name,
    val paymentMethod: String = PaymentMethodOption.CASH.name,
    val accountId: String = "",
    val receiptNumber: String = "",
    val attachmentId: String? = null,
    val notes: String? = null,
    val createdByUid: String = "",
    val createdByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): DonationCategory = safeEnumValueOf(category, DonationCategory.GENERAL)
}

@Keep
@IgnoreExtraProperties
data class IncomeEntry(
    @DocumentId val id: String = "",
    val clubId: String = CLUB_ID,
    val title: String = "",
    val category: String = "Event Income",
    val sourceName: String = "",
    val amount: Double = 0.0,
    val incomeDate: String = "",
    val paymentMethod: String = PaymentMethodOption.CASH.name,
    val accountId: String = "",
    val receiptNumber: String = "",
    val attachmentId: String? = null,
    val notes: String? = null,
    val createdByUid: String = "",
    val createdByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExpenseRecord(
    @DocumentId val id: String = "",
    val clubId: String = CLUB_ID,
    val expenseCode: String = "",
    val title: String = "",
    val category: String = ExpenseCategory.ESSENTIAL_CLUB.name,
    val amount: Double = 0.0,
    val expenseDate: String = "",
    val description: String = "",
    val submittedByUid: String = "",
    val submittedByName: String = "",
    val paymentMethod: String = PaymentMethodOption.CASH.name,
    val accountId: String = "",
    val attachmentId: String? = null,
    val notes: String? = null,
    val status: String = ExpenseStatus.PENDING.name,
    val requiredApprovals: Long = 2L,
    val approverUids: List<String> = emptyList(),
    val approvedByNames: String? = null,
    val approvalHistory: List<String> = emptyList(),
    val rejectionReason: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): ExpenseCategory = safeEnumValueOf(category, ExpenseCategory.OTHER)
    fun statusEnum(): ExpenseStatus = safeEnumValueOf(status, ExpenseStatus.PENDING)
}

@Keep
@IgnoreExtraProperties
data class HumanitarianCase(
    @DocumentId val id: String = "",
    val clubId: String = CLUB_ID,
    val caseCode: String = "",
    val title: String = "",
    val category: String = HumanitarianCategory.MEDICAL.name,
    val amount: Double = 0.0,
    val assistanceDate: String = "",
    val description: String = "",
    val status: String = HumanitarianStatus.PENDING.name,
    val approvedBy: String? = null,
    val accountId: String = "",
    val attachmentId: String? = null,
    val createdByUid: String = "",
    val createdByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): HumanitarianCategory = safeEnumValueOf(category, HumanitarianCategory.OTHER)
    fun statusEnum(): HumanitarianStatus = safeEnumValueOf(status, HumanitarianStatus.PENDING)
}

@Keep
@IgnoreExtraProperties
data class BeneficiaryConfidential(
    @DocumentId val id: String = "",
    val clubId: String = CLUB_ID,
    val caseId: String = "",
    val beneficiaryName: String = "",
    val beneficiaryAddress: String = "",
    val contactNumber: String = "",
    val notes: String = "",
    val createdByUid: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ClubMeeting(
    @DocumentId val id: String = "",
    val clubId: String = CLUB_ID,
    val title: String = "",
    val meetingDate: String = "",
    val meetingTime: String = "",
    val location: String = "",
    val agenda: String = "",
    val minutes: String? = null,
    val decisions: String? = null,
    val noticeText: String? = null,
    val attendeeNames: List<String> = emptyList(),
    val attendeeCount: Long = 0L,
    val audioMeetingLink: String? = null,
    val attachmentId: String? = null,
    val createdByUid: String = "",
    val createdByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AttachmentDocument(
    @DocumentId val id: String = "",
    val clubId: String = CLUB_ID,
    val fileName: String = "",
    val mimeType: String = "image/jpeg",
    val sizeBytes: Long = 0L,
    val base64Data: String = "",
    val linkedType: String = "",
    val linkedId: String = "",
    val uploadedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLogEntry(
    @DocumentId val id: String = "",
    val clubId: String = CLUB_ID,
    val actorUid: String = "",
    val actorName: String = "",
    val actorRole: String = "",
    val action: String = "",
    val entityType: String = "",
    val recordId: String = "",
    val changesSummary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

fun mapOfNonNull(vararg pairs: Pair<String, Any?>): Map<String, Any> {
    return pairs.mapNotNull { (k, v) -> if (v != null) k to v else null }.toMap()
}

fun serverTs(): Any = FieldValue.serverTimestamp()
