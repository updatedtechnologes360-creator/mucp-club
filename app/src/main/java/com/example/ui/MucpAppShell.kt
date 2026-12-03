package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.ThemeMode
import com.example.model.ClubPermission
import com.example.model.ClubRole
import com.example.ui.auth.MemberRegistrationScreen
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FinanceActionRequest
import com.example.ui.screens.FinanceScreen
import com.example.ui.screens.HumanitarianScreen
import com.example.ui.screens.MeetingsScreen
import com.example.ui.screens.MembersScreen
import com.example.ui.screens.PermissionsScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.viewmodel.ClubViewModel
import com.example.ui.viewmodel.UiState

enum class MucpDestination(
    val label: String,
    val icon: ImageVector,
    val testTag: String
) {
    DASHBOARD("ড্যাশবোর্ড", Icons.Rounded.Dashboard, "nav_dashboard"),
    MEMBERS("সদস্য", Icons.Rounded.Groups, "nav_members"),
    FINANCE("হিসাব", Icons.Rounded.AccountBalanceWallet, "nav_finance"),
    HUMANITARIAN("সহায়তা", Icons.Rounded.VolunteerActivism, "nav_humanitarian"),
    MEETINGS("মিটিং", Icons.Rounded.Event, "nav_meetings"),
    REPORTS("রিপোর্ট", Icons.Rounded.Assessment, "nav_reports"),
    PERMISSIONS("পারমিশন", Icons.Rounded.VerifiedUser, "nav_permissions"),
    ADMIN("অ্যাডমিন", Icons.Rounded.AdminPanelSettings, "nav_admin")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MucpAuthenticatedRoot(
    viewModel: ClubViewModel,
    currentThemeMode: ThemeMode,
    onChangeThemeMode: (ThemeMode) -> Unit,
    onSignOutClick: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.feedback.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    var currentDest by remember { mutableStateOf(MucpDestination.DASHBOARD) }
    var showMoreSheet by remember { mutableStateOf(false) }
    var financeRequest by remember { mutableStateOf(FinanceActionRequest.NONE) }
    var openAddMember by remember { mutableStateOf(false) }
    var openAddAid by remember { mutableStateOf(false) }
    var skippedRegistration by remember { mutableStateOf(false) }

    val activeSuccessState = (uiState as? UiState.Success)?.data
    val canManageUsers = activeSuccessState?.currentUser?.let {
        it.roleEnum() == ClubRole.SUPER_ADMIN ||
            it.roleEnum().isAdmin ||
            it.hasPermission(ClubPermission.MANAGE_USERS)
    } == true
    val requiresRegistrationOnboarding = activeSuccessState != null &&
        activeSuccessState.needsMemberRegistration &&
        !(skippedRegistration && (activeSuccessState.currentUser.roleEnum().isOfficer || activeSuccessState.currentUser.roleEnum().isAdmin))

    BackHandler(enabled = !requiresRegistrationOnboarding && (showMoreSheet || currentDest != MucpDestination.DASHBOARD)) {
        if (showMoreSheet) {
            showMoreSheet = false
        } else {
            currentDest = MucpDestination.DASHBOARD
        }
    }

    val pendingCount = activeSuccessState?.pendingExpensesCount ?: 0

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                shadowElevation = 2.dp,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_mucp_official_logo_1796207661585),
                                    contentDescription = stringResource(R.string.cd_club_logo),
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape),
                                    contentScale = ContentScale.Crop
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.club_short_name),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = currentDest.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                val next = when (currentThemeMode) {
                                    ThemeMode.SYSTEM -> ThemeMode.LIGHT
                                    ThemeMode.LIGHT -> ThemeMode.DARK
                                    ThemeMode.DARK -> ThemeMode.SYSTEM
                                }
                                onChangeThemeMode(next)
                            },
                            modifier = Modifier.testTag("toggle_theme_button")
                        ) {
                            Icon(
                                imageVector = if (currentThemeMode == ThemeMode.DARK) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = stringResource(R.string.cd_toggle_theme)
                            )
                        }
                        IconButton(
                            onClick = onSignOutClick,
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = stringResource(R.string.cd_sign_out)
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail && !requiresRegistrationOnboarding) {
                    val primaryTabs = listOf(
                        MucpDestination.DASHBOARD,
                        MucpDestination.MEMBERS,
                        MucpDestination.FINANCE,
                        MucpDestination.HUMANITARIAN
                    )
                    val isMoreActive = currentDest in listOf(
                        MucpDestination.MEETINGS,
                        MucpDestination.REPORTS,
                        MucpDestination.PERMISSIONS,
                        MucpDestination.ADMIN
                    )
                    NavigationBar {
                        primaryTabs.forEach { dest ->
                            NavigationBarItem(
                                selected = currentDest == dest,
                                onClick = { currentDest = dest },
                                modifier = Modifier.testTag(dest.testTag),
                                icon = {
                                    if (dest == MucpDestination.FINANCE && pendingCount > 0) {
                                        BadgedBox(badge = { Badge { Text(pendingCount.toString()) } }) {
                                            Icon(dest.icon, contentDescription = dest.label)
                                        }
                                    } else {
                                        Icon(dest.icon, contentDescription = dest.label)
                                    }
                                },
                                label = { Text(dest.label) }
                            )
                        }
                        NavigationBarItem(
                            selected = isMoreActive,
                            onClick = { showMoreSheet = true },
                            modifier = Modifier.testTag("nav_more"),
                            icon = { Icon(Icons.Rounded.Apps, contentDescription = "আরও মেনু") },
                            label = { Text("আরও") }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && !requiresRegistrationOnboarding) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.height(8.dp))
                        MucpDestination.entries
                            .filter { it != MucpDestination.PERMISSIONS || canManageUsers }
                            .forEach { dest ->
                                NavigationRailItem(
                                    selected = currentDest == dest,
                                    onClick = { currentDest = dest },
                                    modifier = Modifier.testTag(dest.testTag),
                                    icon = {
                                        if (dest == MucpDestination.FINANCE && pendingCount > 0) {
                                            BadgedBox(badge = { Badge { Text(pendingCount.toString()) } }) {
                                                Icon(dest.icon, contentDescription = dest.label)
                                            }
                                        } else {
                                            Icon(dest.icon, contentDescription = dest.label)
                                        }
                                    },
                                    label = { Text(dest.label) }
                                )
                            }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (busy) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    when (val s = uiState) {
                        is UiState.Loading -> {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                    Surface(shape = CircleShape, modifier = Modifier.size(72.dp), shadowElevation = 4.dp) {
                                        Image(
                                            painter = painterResource(id = R.drawable.img_mucp_official_logo_1796207661585),
                                            contentDescription = stringResource(R.string.cd_club_logo),
                                            contentScale = ContentScale.Crop
                                        )
                                    }
                                    CircularProgressIndicator()
                                    Text("MUCP ক্লাউড হিসাব লোড হচ্ছে...", style = MaterialTheme.typography.titleSmall)
                                }
                            }
                        }

                        is UiState.Error -> {
                            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("ক্লাবের তথ্য লোড করা যায়নি", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onErrorContainer)
                                        Text(s.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                                    }
                                }
                            }
                        }

                        is UiState.Success -> {
                            val state = s.data
                            if (requiresRegistrationOnboarding) {
                                MemberRegistrationScreen(
                                    state = state,
                                    viewModel = viewModel,
                                    busy = busy,
                                    canSkip = state.currentUser.roleEnum().isOfficer || state.currentUser.roleEnum().isAdmin,
                                    onSkip = { skippedRegistration = true },
                                    onSignOutClick = onSignOutClick
                                )
                            } else when (currentDest) {
                                MucpDestination.DASHBOARD -> DashboardScreen(
                                    state = state,
                                    onQuickAddIncome = {
                                        financeRequest = FinanceActionRequest.ADD_INCOME
                                        currentDest = MucpDestination.FINANCE
                                    },
                                    onQuickAddExpense = {
                                        financeRequest = FinanceActionRequest.ADD_EXPENSE
                                        currentDest = MucpDestination.FINANCE
                                    },
                                    onQuickAddDonation = {
                                        financeRequest = FinanceActionRequest.ADD_DONATION
                                        currentDest = MucpDestination.FINANCE
                                    },
                                    onQuickAddMember = {
                                        openAddMember = true
                                        currentDest = MucpDestination.MEMBERS
                                    },
                                    onQuickAddAssistance = {
                                        openAddAid = true
                                        currentDest = MucpDestination.HUMANITARIAN
                                    },
                                    onNavigateToReports = { currentDest = MucpDestination.REPORTS },
                                    onNavigateToApprovals = {
                                        financeRequest = FinanceActionRequest.REVIEW_APPROVALS
                                        currentDest = MucpDestination.FINANCE
                                    },
                                    onNavigateToContributions = {
                                        financeRequest = FinanceActionRequest.VIEW_CONTRIBUTIONS
                                        currentDest = MucpDestination.FINANCE
                                    },
                                    onNavigateToMeetings = { currentDest = MucpDestination.MEETINGS },
                                    onApproveExpense = { viewModel.approveExpense(it) }
                                )

                                MucpDestination.MEMBERS -> MembersScreen(
                                    state = state,
                                    viewModel = viewModel,
                                    openAddDialogInitially = openAddMember,
                                    onConsumeInitialDialog = { openAddMember = false }
                                )

                                MucpDestination.FINANCE -> FinanceScreen(
                                    state = state,
                                    viewModel = viewModel,
                                    initialRequest = financeRequest,
                                    onConsumeRequest = { financeRequest = FinanceActionRequest.NONE }
                                )

                                MucpDestination.HUMANITARIAN -> HumanitarianScreen(
                                    state = state,
                                    viewModel = viewModel,
                                    openAddInitially = openAddAid,
                                    onConsumeInitial = { openAddAid = false }
                                )

                                MucpDestination.MEETINGS -> MeetingsScreen(
                                    state = state,
                                    viewModel = viewModel
                                )

                                MucpDestination.REPORTS -> ReportsScreen(state = state)

                                MucpDestination.PERMISSIONS -> PermissionsScreen(
                                    state = state,
                                    viewModel = viewModel
                                )

                                MucpDestination.ADMIN -> AdminScreen(
                                    state = state,
                                    viewModel = viewModel,
                                    currentThemeMode = currentThemeMode,
                                    onChangeThemeMode = onChangeThemeMode,
                                    onNavigateToPermissions = { currentDest = MucpDestination.PERMISSIONS }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showMoreSheet) {
        ModalBottomSheet(onDismissRequest = { showMoreSheet = false }) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                Text(
                    text = "ক্লাব পরিচালনা ও অন্যান্য টুলস",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
                HorizontalDivider()
                buildList {
                    add(Triple(MucpDestination.MEETINGS, "মিটিং ও কার্যক্রম ক্যালেন্ডার", "নোটিশ, আলোচ্যসূচি, উপস্থিতি ও সিদ্ধান্ত"))
                    add(Triple(MucpDestination.REPORTS, "আর্থিক ও অডিট রিপোর্ট", "১৩টি রিপোর্ট • A4 PDF, প্রিন্ট ও Excel CSV"))
                    if (canManageUsers) {
                        add(Triple(MucpDestination.PERMISSIONS, "সুপার অ্যাডমিন পারমিশন পেইজ", "অর্থ সম্পাদকের আয়-ব্যয় ও সকল ইউজারের বিভাগীয় অ্যাক্সেস"))
                    }
                    add(Triple(MucpDestination.ADMIN, "অ্যাডমিন ও ব্যাকআপ", "অনুমোদন নিয়ম, থিম, অডিট লগ ও JSON ব্যাকআপ"))
                }.forEach { (dest, title, subtitle) ->
                    ListItem(
                        headlineContent = { Text(title) },
                        supportingContent = { Text(subtitle) },
                        leadingContent = { Icon(dest.icon, contentDescription = null) },
                        modifier = Modifier
                            .clickable {
                                currentDest = dest
                                showMoreSheet = false
                            }
                            .testTag("sheet_${dest.testTag}")
                    )
                }
            }
        }
    }
}
