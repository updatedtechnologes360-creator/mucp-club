package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PendingActions
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ClubPermission
import com.example.model.DonationCategory
import com.example.model.ExpenseRecord
import com.example.model.ExpenseStatus
import com.example.model.MemberStatus
import com.example.model.MonthlyDuesCalculator
import com.example.model.MonthlyDuesStanding
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ExpenseCategoryDonutChart
import com.example.ui.components.FinancialTrendLineChart
import com.example.ui.components.KpiStatCard
import com.example.ui.components.MonthlyIncomeExpenseChart
import com.example.ui.components.StatusPill
import com.example.ui.theme.Emerald100
import com.example.ui.theme.Emerald500
import com.example.ui.theme.Emerald600
import com.example.ui.theme.Emerald700
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RoseContainer
import com.example.ui.theme.RoseError
import com.example.ui.theme.RoyalBlue100
import com.example.ui.theme.RoyalBlue700
import com.example.ui.theme.RoyalBlue800
import com.example.ui.theme.RoyalBlue900
import com.example.ui.viewmodel.ClubDashboardState
import com.example.ui.viewmodel.formatCurrency

private data class RecentLedgerItem(
    val date: String,
    val title: String,
    val subtitle: String,
    val amount: Double,
    val isInflow: Boolean
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    state: ClubDashboardState,
    onQuickAddIncome: () -> Unit,
    onQuickAddExpense: () -> Unit,
    onQuickAddDonation: () -> Unit,
    onQuickAddMember: () -> Unit,
    onQuickAddAssistance: () -> Unit,
    onNavigateToReports: () -> Unit,
    onNavigateToApprovals: () -> Unit,
    onNavigateToMeetings: () -> Unit,
    onNavigateToContributions: () -> Unit,
    onApproveExpense: (ExpenseRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val currency = state.config.currencySymbol
    val user = state.currentUser
    val canViewFin = user.hasPermission(ClubPermission.VIEW_FINANCIALS)
    val canAddIncome = user.hasPermission(ClubPermission.ADD_INCOME)
    val canAddExpense = user.hasPermission(ClubPermission.ADD_EXPENSE)
    val canApprove = user.hasPermission(ClubPermission.APPROVE_EXPENSE)
    val canManageMembers = user.hasPermission(ClubPermission.MANAGE_MEMBERS)
    val canViewReports = user.hasPermission(ClubPermission.VIEW_REPORTS)

    val activeMembers = state.members.filter { it.statusEnum() == MemberStatus.ACTIVE }
    val paidThisMonthCount = state.contributions
        .filter { it.periodKey == state.currentMonthKey }
        .map { it.memberId }
        .distinct()
        .size

    val pendingExpenses = state.expenses.filter {
        it.statusEnum() in listOf(ExpenseStatus.PENDING, ExpenseStatus.PARTIALLY_APPROVED)
    }

    val dueMembersList = state.memberDuesStatuses
        .filter { it.standing == MonthlyDuesStanding.DUE }
        .sortedByDescending { it.dueMonthKeys.size }

    val advanceMembersList = state.memberDuesStatuses
        .filter { it.advanceMonthKeys.isNotEmpty() }
        .sortedByDescending { it.advanceMonthKeys.size }

    val recentTransactions = buildList {
        state.contributions.take(6).forEach {
            add(RecentLedgerItem(it.paymentDate, "${it.memberName} (${MonthlyDuesCalculator.formatMonthLabel(it.periodKey)})", "মাসিক/বার্ষিক চাঁদা • ${it.receiptNumber}", it.amount, true))
        }
        state.donations.take(6).forEach {
            add(RecentLedgerItem(it.donationDate, it.donorName, "${it.categoryEnum().label} • ${it.receiptNumber}", it.amount, true))
        }
        state.incomes.take(6).forEach {
            add(RecentLedgerItem(it.incomeDate, it.title, "${it.category} • ${it.sourceName}", it.amount, true))
        }
        state.expenses.filter { it.statusEnum() == ExpenseStatus.APPROVED }.take(6).forEach {
            add(RecentLedgerItem(it.expenseDate, it.title, "${it.categoryEnum().label} • ${it.expenseCode}", it.amount, false))
        }
    }.sortedByDescending { it.date }.take(8)

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 760.dp

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Hero Banking Balance Card
            item {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_hero_card")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(RoyalBlue900, RoyalBlue800, Emerald700)
                                )
                            )
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_club_banner_1796207071161),
                            contentDescription = null,
                            modifier = Modifier.matchParentSize(),
                            contentScale = ContentScale.Crop,
                            alpha = 0.14f
                        )
                        Column(modifier = Modifier.padding(20.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.White,
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Image(
                                            painter = painterResource(id = R.drawable.img_mucp_official_logo_1796207661585),
                                            contentDescription = stringResource(R.string.cd_club_logo),
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(2.dp)
                                                .clip(CircleShape),
                                            contentScale = ContentScale.Crop
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = state.config.clubName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${user.displayName} • ${user.roleEnum().label}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.85f)
                                        )
                                    }
                                }
                                StatusPill(
                                    label = "${MonthlyDuesCalculator.toBanglaDigits(activeMembers.size.toString())} জন সক্রিয়",
                                    containerColor = Color.White.copy(alpha = 0.18f),
                                    contentColor = Color.White
                                )
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            if (canViewFin) {
                                Text(
                                    text = "মোট ক্লাব ব্যালেন্স",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.82f)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = formatCurrency(state.totalClubBalance, currency),
                                    style = MaterialTheme.typography.displayMedium.copy(
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    HeroMetricPill(
                                        label = "চলতি মাসের আয়",
                                        value = formatCurrency(state.currentMonthIncome, currency),
                                        accent = Emerald100
                                    )
                                    HeroMetricPill(
                                        label = "চলতি মাসের ব্যয়",
                                        value = formatCurrency(state.currentMonthExpenses, currency),
                                        accent = Color(0xFFFEE2E2)
                                    )
                                    HeroMetricPill(
                                        label = "মাসের নিট ব্যালেন্স",
                                        value = formatCurrency(state.currentMonthBalance, currency),
                                        accent = RoyalBlue100
                                    )
                                }
                            } else {
                                Text(
                                    text = "সদস্য পোর্টাল সারসংক্ষেপ",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "আপনার অ্যাকাউন্টে সাধারণ সদস্যের অনুমতি রয়েছে। নিচে আপনার চাঁদা, অনুদান, ক্লাবের মিটিং ও মানবিক সহায়তার তথ্য দেখতে পাবেন।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.88f)
                                )
                            }
                        }
                    }
                }
            }

            // 2. Quick Action Buttons
            if (canAddIncome || canAddExpense || canManageMembers || canViewReports) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "দ্রুত কার্যক্রম",
                            style = MaterialTheme.typography.titleMedium
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (canAddIncome) {
                                QuickActionTile(
                                    label = "আয় যোগ করুন",
                                    icon = Icons.Rounded.AddCard,
                                    accent = Emerald600,
                                    testTag = "quick_add_income",
                                    onClick = onQuickAddIncome
                                )
                                QuickActionTile(
                                    label = "অনুদান যোগ",
                                    icon = Icons.Rounded.Favorite,
                                    accent = RoyalBlue700,
                                    testTag = "quick_add_donation",
                                    onClick = onQuickAddDonation
                                )
                            }
                            if (canAddExpense) {
                                QuickActionTile(
                                    label = "খরচ জমা দিন",
                                    icon = Icons.Rounded.ReceiptLong,
                                    accent = GoldAccent,
                                    testTag = "quick_add_expense",
                                    onClick = onQuickAddExpense
                                )
                                QuickActionTile(
                                    label = "সহায়তা যোগ",
                                    icon = Icons.Rounded.VolunteerActivism,
                                    accent = RoseError,
                                    testTag = "quick_add_assistance",
                                    onClick = onQuickAddAssistance
                                )
                            }
                            if (canManageMembers) {
                                QuickActionTile(
                                    label = "সদস্য যোগ করুন",
                                    icon = Icons.Rounded.PersonAdd,
                                    accent = RoyalBlue900,
                                    testTag = "quick_add_member",
                                    onClick = onQuickAddMember
                                )
                            }
                            if (canViewReports) {
                                QuickActionTile(
                                    label = "রিপোর্ট তৈরি",
                                    icon = Icons.Rounded.Assessment,
                                    accent = Emerald700,
                                    testTag = "quick_generate_report",
                                    onClick = onNavigateToReports
                                )
                            }
                        }
                    }
                }
            }

            // 2b. Monthly Dues & Advance Overview Card (for financial viewers)
            if (canViewFin && activeMembers.isNotEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.testTag("dashboard_dues_advance_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Rounded.Savings, contentDescription = null, tint = RoyalBlue900)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text("মাসিক চাঁদা: বাকি ও অগ্রিম", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "চলতি মাস: ${MonthlyDuesCalculator.formatMonthLabel(state.currentMonthKey)} • মাসিক হার ${formatCurrency(state.config.monthlyFeeDefault, currency)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                TextButton(onClick = onNavigateToContributions) {
                                    Text("সব দেখুন")
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StatusPill(
                                    label = "বাকি: ${MonthlyDuesCalculator.toBanglaDigits(state.dueMembersCount.toString())} জন (${MonthlyDuesCalculator.toBanglaDigits(state.totalDueMonthsCount.toString())} মাস • ${formatCurrency(state.totalDueAmount, currency)})",
                                    containerColor = RoseContainer,
                                    contentColor = RoseError
                                )
                                StatusPill(
                                    label = "অগ্রিম: ${MonthlyDuesCalculator.toBanglaDigits(state.advanceMembersCount.toString())} জন (${MonthlyDuesCalculator.toBanglaDigits(state.totalAdvanceMonthsCount.toString())} মাস • ${formatCurrency(state.totalAdvanceAmount, currency)})",
                                    containerColor = Emerald100,
                                    contentColor = Emerald700
                                )
                                StatusPill(
                                    label = "হালনাগাদ: ${MonthlyDuesCalculator.toBanglaDigits(state.upToDateMembersCount.toString())} জন",
                                    containerColor = RoyalBlue100,
                                    contentColor = RoyalBlue900
                                )
                            }

                            if (dueMembersList.isNotEmpty()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = RoseError, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("যাদের মাসিক চাঁদা বাকি আছে:", style = MaterialTheme.typography.labelLarge, color = RoseError)
                                }
                                dueMembersList.take(4).forEach { st ->
                                    val monthsPreview = st.dueMonthKeys.takeLast(3).joinToString(", ") {
                                        MonthlyDuesCalculator.formatMonthLabel(it)
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${st.member.fullName} (${st.member.memberCode})", style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                "বাকি মাস: $monthsPreview${if (st.dueMonthKeys.size > 3) " + আরও" else ""}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        StatusPill(
                                            label = "${MonthlyDuesCalculator.toBanglaDigits(st.dueMonthKeys.size.toString())} মাস (${formatCurrency(st.dueAmount, currency)})",
                                            containerColor = RoseContainer,
                                            contentColor = RoseError
                                        )
                                    }
                                }
                            }

                            if (advanceMembersList.isNotEmpty()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Emerald600, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("যারা অগ্রিম চাঁদা দিয়েছেন:", style = MaterialTheme.typography.labelLarge, color = Emerald700)
                                }
                                advanceMembersList.take(4).forEach { st ->
                                    val advPreview = st.advanceMonthKeys.take(3).joinToString(", ") {
                                        MonthlyDuesCalculator.formatMonthLabel(it)
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${st.member.fullName} (${st.member.memberCode})", style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                "অগ্রিম মাস: $advPreview${if (st.advanceMonthKeys.size > 3) " + আরও" else ""}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        StatusPill(
                                            label = "${MonthlyDuesCalculator.toBanglaDigits(st.advanceMonthKeys.size.toString())} মাস (${formatCurrency(st.advanceAmount, currency)})",
                                            containerColor = Emerald100,
                                            contentColor = Emerald700
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. All Requested Financial KPI Cards
            if (canViewFin) {
                item {
                    val cards = listOf(
                        Triple("মোট ক্লাব ব্যালেন্স", formatCurrency(state.totalClubBalance, currency), "${state.accounts.size}টি হিসাব") to Pair(Icons.Rounded.AccountBalanceWallet, RoyalBlue900),
                        Triple("মোট আয়", formatCurrency(state.totalIncome, currency), "চাঁদা + অনুদান + অন্যান্য") to Pair(Icons.AutoMirrored.Rounded.TrendingUp, Emerald600),
                        Triple("মোট ব্যয়", formatCurrency(state.totalExpenses, currency), "অনুমোদিত খরচ ও মানবিক সহায়তা") to Pair(Icons.Rounded.Payments, RoseError),
                        Triple("মোট অনুদান", formatCurrency(state.totalDonations, currency), "${state.donations.size}টি অনুদান রশিদ") to Pair(Icons.Rounded.Favorite, RoyalBlue700),
                        Triple("সদস্যদের মোট চাঁদা", formatCurrency(state.totalContributions, currency), "চলতি মাসে $paidThisMonthCount/${activeMembers.size} জন পরিশোধিত") to Pair(Icons.Rounded.Savings, Emerald700),
                        Triple("মানবিক সহায়তা", formatCurrency(state.totalHumanitarianAssistance, currency), "মোট ${state.humanitarianCases.size}টি কেস") to Pair(Icons.Rounded.VolunteerActivism, GoldAccent),
                        Triple("চলতি মাসের আয়", formatCurrency(state.currentMonthIncome, currency), MonthlyDuesCalculator.formatMonthLabel(state.currentMonthKey)) to Pair(Icons.Rounded.CalendarMonth, Emerald500),
                        Triple("চলতি মাসের ব্যয়", formatCurrency(state.currentMonthExpenses, currency), MonthlyDuesCalculator.formatMonthLabel(state.currentMonthKey)) to Pair(Icons.Rounded.ReceiptLong, RoseError),
                        Triple("চলতি মাসের নিট হিসাব", formatCurrency(state.currentMonthBalance, currency), if (state.currentMonthBalance >= 0) "নিট উদ্বৃত্ত" else "নিট ঘাটতি") to Pair(Icons.Rounded.PendingActions, RoyalBlue800)
                    )
                    val cols = if (isWide) 3 else 2
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        cards.chunked(cols).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowItems.forEach { (textTriple, stylePair) ->
                                    KpiStatCard(
                                        title = textTriple.first,
                                        value = textTriple.second,
                                        subtitle = textTriple.third,
                                        icon = stylePair.first,
                                        accentColor = stylePair.second,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(cols - rowItems.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                // 4. Financial Charts
                item {
                    if (isWide) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            MonthlyIncomeExpenseChart(
                                points = state.monthlySeries,
                                currencySymbol = currency,
                                modifier = Modifier.weight(1f)
                            )
                            FinancialTrendLineChart(
                                points = state.monthlySeries,
                                currencySymbol = currency,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            MonthlyIncomeExpenseChart(points = state.monthlySeries, currencySymbol = currency)
                            FinancialTrendLineChart(points = state.monthlySeries, currencySymbol = currency)
                        }
                    }
                }

                item {
                    if (isWide) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            ExpenseCategoryDonutChart(
                                breakdown = state.expenseByCategory,
                                currencySymbol = currency,
                                modifier = Modifier.weight(1f)
                            )
                            DonationAndContributionStatsCard(
                                state = state,
                                activeMemberCount = activeMembers.size,
                                paidThisMonthCount = paidThisMonthCount,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            ExpenseCategoryDonutChart(
                                breakdown = state.expenseByCategory,
                                currencySymbol = currency
                            )
                            DonationAndContributionStatsCard(
                                state = state,
                                activeMemberCount = activeMembers.size,
                                paidThisMonthCount = paidThisMonthCount
                            )
                        }
                    }
                }
            }

            // 5. Pending Approvals Queue
            if (pendingExpenses.isNotEmpty() && (canViewFin || canApprove)) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.PendingActions, contentDescription = null, tint = GoldAccent)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("অনুমোদনের অপেক্ষায় খরচ (${pendingExpenses.size})", style = MaterialTheme.typography.titleMedium)
                                }
                                TextButton(onClick = onNavigateToApprovals) { Text("সব পর্যালোচনা") }
                            }
                            pendingExpenses.take(4).forEach { exp ->
                                val alreadyApprovedByMe = exp.approverUids.contains(user.uid)
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(exp.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                "${exp.expenseCode} • ${exp.approverUids.size}/${exp.requiredApprovals} অনুমোদন • ${exp.submittedByName}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                formatCurrency(exp.amount, currency),
                                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (canApprove && !alreadyApprovedByMe) {
                                                TextButton(
                                                    onClick = { onApproveExpense(exp) },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                                ) {
                                                    Text("অনুমোদন দিন")
                                                }
                                            } else if (alreadyApprovedByMe) {
                                                Text("আপনি অনুমোদন দিয়েছেন", style = MaterialTheme.typography.labelSmall, color = Emerald600)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 6. Recent Transactions & Recent Donations
            item {
                val txCard: @Composable (Modifier) -> Unit = { mod ->
                    Card(
                        modifier = mod.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("সাম্প্রতিক লেনদেন", style = MaterialTheme.typography.titleMedium)
                            if (recentTransactions.isEmpty()) {
                                EmptyStateCard(Icons.Rounded.ReceiptLong, "এখনো কোনো লেনদেন নেই", "চাঁদা, অনুদান, অন্যান্য আয় ও অনুমোদিত ব্যয় এখানে দেখা যাবে।")
                            } else {
                                recentTransactions.forEachIndexed { idx, item ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text("${item.date} • ${item.subtitle}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = (if (item.isInflow) "+" else "-") + formatCurrency(item.amount, currency),
                                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                            color = if (item.isInflow) Emerald600 else RoseError,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (idx < recentTransactions.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                }
                            }
                        }
                    }
                }

                val donationsCard: @Composable (Modifier) -> Unit = { mod ->
                    Card(
                        modifier = mod.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("সাম্প্রতিক অনুদান", style = MaterialTheme.typography.titleMedium)
                            if (state.donations.isEmpty()) {
                                EmptyStateCard(Icons.Rounded.Favorite, "এখনো কোনো অনুদান নেই", "সদস্য ও শুভাকাঙ্ক্ষীদের অনুদান এখানে প্রদর্শিত হবে।")
                            } else {
                                state.donations.take(5).forEachIndexed { idx, d ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(d.donorName, style = MaterialTheme.typography.titleSmall)
                                            Text("${d.donationDate} • ${d.purpose}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        Text(
                                            formatCurrency(d.amount, currency),
                                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                            color = RoyalBlue700,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (idx < state.donations.take(5).lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                }
                            }
                        }
                    }
                }

                if (isWide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
                        txCard(Modifier.weight(1f))
                        donationsCard(Modifier.weight(1f))
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        txCard(Modifier)
                        donationsCard(Modifier)
                    }
                }
            }

            // 7. Upcoming Meetings & Recent Club Activities
            item {
                val meetingsCard: @Composable (Modifier) -> Unit = { mod ->
                    Card(
                        modifier = mod.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Event, contentDescription = null, tint = RoyalBlue700)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("আসন্ন ও সাম্প্রতিক মিটিং", style = MaterialTheme.typography.titleMedium)
                                }
                                TextButton(onClick = onNavigateToMeetings) { Text("সকল") }
                            }
                            if (state.meetings.isEmpty()) {
                                EmptyStateCard(Icons.Rounded.Groups, "কোনো মিটিং নির্ধারিত নেই", "মিটিং ট্যাব থেকে কমিটি বা সাধারণ সভার সময়সূচি যুক্ত করুন।")
                            } else {
                                state.meetings.take(4).forEach { m ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.32f),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text(m.title, style = MaterialTheme.typography.titleSmall)
                                            Text("${m.meetingDate} সময় ${m.meetingTime} • ${m.location}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                val activitiesCard: @Composable (Modifier) -> Unit = { mod ->
                    Card(
                        modifier = mod.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.History, contentDescription = null, tint = Emerald600)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("সাম্প্রতিক কার্যক্রম", style = MaterialTheme.typography.titleMedium)
                            }
                            if (state.auditLogs.isEmpty()) {
                                EmptyStateCard(Icons.Rounded.CheckCircle, "কার্যক্রম লগ প্রস্তুত", "সকল আর্থিক ও সদস্য সংক্রান্ত কার্যক্রম স্বয়ংক্রিয়ভাবে সংরক্ষিত হয়।")
                            } else {
                                state.auditLogs.take(6).forEachIndexed { idx, log ->
                                    Column {
                                        Text(log.changesSummary, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text("${log.actorName} (${log.action})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (idx < state.auditLogs.take(6).lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                }
                            }
                        }
                    }
                }

                if (isWide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth()) {
                        meetingsCard(Modifier.weight(1f))
                        activitiesCard(Modifier.weight(1f))
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        meetingsCard(Modifier)
                        activitiesCard(Modifier)
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMetricPill(label: String, value: String, accent: Color) {
    Surface(
        color = Color.White.copy(alpha = 0.14f),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                color = accent
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        shadowElevation = 1.dp,
        modifier = Modifier
            .testTag(testTag)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = accent.copy(alpha = 0.14f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
private fun DonationAndContributionStatsCard(
    state: ClubDashboardState,
    activeMemberCount: Int,
    paidThisMonthCount: Int,
    modifier: Modifier = Modifier
) {
    val currency = state.config.currencySymbol
    val totalDonations = state.totalDonations.coerceAtLeast(1.0)
    val paidRatio = if (activeMemberCount > 0) (paidThisMonthCount.toFloat() / activeMemberCount.toFloat()).coerceIn(0f, 1f) else 0f

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("চাঁদা ও অনুদান পরিসংখ্যান", style = MaterialTheme.typography.titleMedium)

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("মাসিক চাঁদা আদায় (${MonthlyDuesCalculator.formatMonthLabel(state.currentMonthKey)})", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "$paidThisMonthCount / $activeMemberCount জন পরিশোধ",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                        color = Emerald600,
                        fontWeight = FontWeight.Bold
                    )
                }
                LinearProgressIndicator(
                    progress = { paidRatio },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(50)),
                    color = Emerald600,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Text("ক্যাটাগরি অনুযায়ী অনুদান", style = MaterialTheme.typography.labelLarge)
            if (state.donations.isEmpty()) {
                Text("এখনো কোনো অনুদান সংরক্ষিত হয়নি।", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                DonationCategory.entries.forEach { cat ->
                    val amount = state.donationByCategory[cat] ?: 0.0
                    if (amount > 0.0) {
                        val ratio = (amount / totalDonations).toFloat().coerceIn(0f, 1f)
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(cat.label, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    formatCurrency(amount, currency),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            LinearProgressIndicator(
                                progress = { ratio },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = RoyalBlue700,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
