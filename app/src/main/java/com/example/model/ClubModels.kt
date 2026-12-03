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
    SUPER_ADMIN("Super Admin", true, true),
    PRESIDENT("President", true, true),
    GENERAL_SECRETARY("General Secretary", true, true),
    LOCAL_FINANCE_SECRETARY("Local Finance Secretary", true, false),
    EXPATRIATE_FINANCE_SECRETARY("Expatriate Finance Secretary", true, false),
    EXPATRIATE_PRESIDENT("Expatriate President", true, false),
    ACCOUNTANT("Accountant", true, false),
    SUPERVISOR("Supervisor", true, false),
    GENERAL_MEMBER("General Member", false, false);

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
    VIEW_DASHBOARD("viewDashboard", "View Dashboard"),
    VIEW_FINANCIALS("viewFinancials", "View Financial Information"),
    ADD_INCOME("addIncome", "Add Income / Contributions / Donations"),
    ADD_EXPENSE("addExpense", "Add Expense / Assistance"),
    APPROVE_EXPENSE("approveExpense", "Approve / Reject Expenses"),
    EDIT_RECORDS("editRecords", "Edit Records"),
    DELETE_RECORDS("deleteRecords", "Delete Pending Records"),
    MANAGE_MEMBERS("manageMembers", "Manage Members"),
    VIEW_REPORTS("viewReports", "View Reports"),
    EXPORT_REPORTS("exportReports", "Export & Print Reports"),
    MANAGE_USERS("manageUsers", "Manage Users & Permissions"),
    MANAGE_SETTINGS("manageSettings", "Manage Approval Rules & Backup")
}

enum class MembershipType(val label: String) {
    LOCAL("Local Member"),
    EXPATRIATE("Expatriate Member")
}

enum class MemberStatus(val label: String) {
    ACTIVE("Active"),
    INACTIVE("Inactive")
}

enum class AccountType(val label: String) {
    CLUB_CASH("Club Cash"),
    BANK_ACCOUNT("Bank Account"),
    OTHER("Other Account")
}

enum class ContributionType(val label: String) {
    MONTHLY("Monthly"),
    ANNUAL("Annual")
}

enum class DonationCategory(val label: String) {
    GENERAL("General Donation"),
    HUMANITARIAN("Humanitarian Donation"),
    MEDICAL("Medical Donation"),
    EMERGENCY("Emergency Donation"),
    OTHER("Other Donations")
}

enum class ExpenseCategory(val label: String) {
    CLUB_RENT("Club Rent"),
    ELECTRICITY("Electricity"),
    ESSENTIAL_CLUB("Essential Club Expenses"),
    HUMANITARIAN_ASSISTANCE("Humanitarian Assistance"),
    MEDICAL_ASSISTANCE("Medical Assistance"),
    EVENT("Event Expenses"),
    FOOD("Food"),
    TRANSPORTATION("Transportation"),
    MAINTENANCE("Maintenance"),
    OTHER("Other Expenses")
}

enum class ExpenseStatus(val label: String) {
    PENDING("Pending"),
    PARTIALLY_APPROVED("Partially Approved"),
    APPROVED("Approved"),
    REJECTED("Rejected")
}

enum class HumanitarianCategory(val label: String) {
    MEDICAL("Medical Assistance"),
    FINANCIAL("Financial Assistance"),
    EMERGENCY("Emergency Assistance"),
    POOR_FAMILIES("Support for Poor Families"),
    OTHER("Other Humanitarian Assistance")
}

enum class HumanitarianStatus(val label: String) {
    PENDING("Pending"),
    APPROVED("Approved"),
    DISBURSED("Disbursed"),
    REJECTED("Rejected")
}

enum class PaymentMethodOption(val label: String) {
    CASH("Cash"),
    BANK_TRANSFER("Bank Transfer"),
    MOBILE_BANKING("Mobile Banking (bKash/Nagad)"),
    CHEQUE("Cheque"),
    OTHER("Other")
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
    val clubName: String = "Manikpur United Club & Probashi Sangha",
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

@Keep
@IgnoreExtraProperties
data class ClubMember(
    @DocumentId val id: String = "",
    val clubId: String = CLUB_ID,
    val memberCode: String = "",
    val fullName: String = "",
    val membershipType: String = MembershipType.LOCAL.name,
    val status: String = MemberStatus.ACTIVE.name,
    val village: String = "Manikpur",
    val country: String = "Bangladesh",
    val joiningDate: String = "",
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
