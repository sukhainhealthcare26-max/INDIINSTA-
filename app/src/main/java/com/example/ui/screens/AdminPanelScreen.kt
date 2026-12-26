package com.example.ui.screens

import android.content.res.Resources
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.data.rewards.AdminPanelSnapshot
import com.example.data.rewards.CreatorReelMilestone
import com.example.data.rewards.CreatorRewardRequest
import com.example.data.rewards.CreatorRewardsRepository
import com.example.data.rewards.RewardPoolState
import com.example.ui.theme.IgBlue
import com.example.ui.theme.IgGradientDeepPurple
import com.example.ui.theme.IgGradientOrange
import com.example.ui.theme.IgGradientPink
import java.text.NumberFormat
import java.util.Locale

sealed interface AdminPanelUiState {
    data object Loading : AdminPanelUiState
    data class Success(val snapshot: AdminPanelSnapshot) : AdminPanelUiState
    data class Error(val message: String) : AdminPanelUiState
}

private enum class AdminRequestFilter {
    ALL,
    PENDING,
    APPROVED,
    REJECTED
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPanelScreen(
    uiState: AdminPanelUiState,
    reportsUiState: AdminReportsUiState = AdminReportsUiState.Loading,
    isProcessingAction: Boolean = false,
    actionMessage: String? = null,
    onDismissActionMessage: () -> Unit = {},
    onRefresh: () -> Unit = {},
    onRefreshReports: () -> Unit = onRefresh,
    onApproveRequest: (String) -> Unit = {},
    onRejectRequest: (String, String) -> Unit = { _, _ -> },
    onUpdateReportStatus: (reportId: String, status: String, note: String) -> Unit = { _, _, _ -> },
    onBack: () -> Unit = {},
    languageCode: String? = null,
    onToggleLanguage: (() -> Unit)? = null,
    initialTab: Int = 0,
    payoutsEnabled: Boolean = BuildConfig.CREATOR_REWARDS_PAYOUTS_ENABLED,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val defaultLang = remember {
        if (Locale.getDefault().language.equals("hi", ignoreCase = true)) "hi" else "en"
    }
    var localLanguageCode by remember { mutableStateOf(defaultLang) }
    val activeLanguageCode = languageCode ?: localLanguageCode
    val toggleLang: () -> Unit = {
        if (onToggleLanguage != null) {
            onToggleLanguage()
        } else {
            localLanguageCode = if (localLanguageCode == "en") "hi" else "en"
        }
    }
    val res = rememberRewardsLocalizedResources(activeLanguageCode)

    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(AdminRequestFilter.ALL) }
    var approveCandidate by remember { mutableStateOf<CreatorRewardRequest?>(null) }
    var rejectCandidate by remember { mutableStateOf<CreatorRewardRequest?>(null) }

    approveCandidate?.let { req ->
        ApproveRewardConfirmDialog(
            request = req,
            res = res,
            onDismiss = { approveCandidate = null },
            onConfirm = {
                approveCandidate = null
                onApproveRequest(req.reelId)
            }
        )
    }

    rejectCandidate?.let { req ->
        RejectRewardReasonDialog(
            title = res.getString(R.string.creator_rewards_admin_reject_reason_title),
            body = res.getString(R.string.admin_panel_reject_dialog_body, req.reelId),
            res = res,
            onDismiss = { rejectCandidate = null },
            onConfirm = { reason ->
                rejectCandidate = null
                onRejectRequest(req.reelId, reason)
            },
            inputTestTag = "admin_panel_reject_reason_input",
            confirmButtonTestTag = "admin_panel_reject_confirm_button",
            presetTagPrefix = "admin_panel_reject_preset_"
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(IgBlue.copy(alpha = 0.14f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.AdminPanelSettings,
                                contentDescription = null,
                                tint = IgBlue,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = res.getString(R.string.admin_panel_title),
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                            Text(
                                text = res.getString(R.string.admin_panel_subtitle),
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("admin_panel_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = res.getString(R.string.admin_panel_back_desc)
                        )
                    }
                },
                actions = {
                    FilterChip(
                        selected = activeLanguageCode == "hi",
                        onClick = toggleLang,
                        label = {
                            Text(
                                text = if (activeLanguageCode == "en") {
                                    res.getString(R.string.creator_rewards_lang_hi)
                                } else {
                                    res.getString(R.string.creator_rewards_lang_en)
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .testTag("admin_panel_lang_toggle")
                    )
                    IconButton(
                        onClick = {
                            onRefresh()
                            onRefreshReports()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("admin_panel_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = res.getString(R.string.admin_panel_refresh_desc)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
        modifier = modifier
            .fillMaxSize()
            .testTag("admin_panel_screen")
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize()
            ) {
                if (!actionMessage.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .testTag("admin_panel_status_banner")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = actionMessage,
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = onDismissActionMessage,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("admin_panel_dismiss_banner_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = res.getString(R.string.admin_panel_dismiss_banner_desc),
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_panel_tab_row")
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("admin_panel_tab_rewards"),
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.EmojiEvents,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = res.getString(R.string.admin_panel_tab_rewards),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("admin_panel_tab_reports"),
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Flag,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = res.getString(R.string.admin_panel_tab_reports),
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    )
                }

                if (selectedTab == 1) {
                    AdminReportsTabContent(
                        uiState = reportsUiState,
                        res = res,
                        isProcessingAction = isProcessingAction,
                        onRefresh = onRefreshReports,
                        onUpdateReportStatus = onUpdateReportStatus
                    )
                } else {
                    when (uiState) {
                        is AdminPanelUiState.Loading -> {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("admin_panel_loading")
                            ) {
                                CircularProgressIndicator(color = IgBlue)
                            }
                        }

                        is AdminPanelUiState.Error -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp)
                                    .testTag("admin_panel_error")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = uiState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Button(
                                    onClick = onRefresh,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("admin_panel_retry_button")
                                ) {
                                    Text(res.getString(R.string.creator_rewards_retry))
                                }
                                Spacer(modifier = Modifier.height(20.dp))
                                BackendSetupGuidanceCard(
                                    res = res,
                                    showPoolItem = true,
                                    showFunctionsItem = true,
                                    showAdminItem = true,
                                    testTag = "admin_panel_error_setup_guidance"
                                )
                            }
                        }

                        is AdminPanelUiState.Success -> {
                            if (!uiState.snapshot.isAuthorized) {
                                AdminUnauthorizedView(res = res, onBack = onBack)
                            } else {
                                AdminAuthorizedContent(
                                    snapshot = uiState.snapshot,
                                    res = res,
                                    searchQuery = searchQuery,
                                    onSearchQueryChange = { searchQuery = it },
                                    selectedFilter = selectedFilter,
                                    onSelectFilter = { selectedFilter = it },
                                    isProcessingAction = isProcessingAction,
                                    payoutsEnabled = payoutsEnabled,
                                    actionMessage = actionMessage,
                                    onRequestApprove = { approveCandidate = it },
                                    onRequestReject = { rejectCandidate = it }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminUnauthorizedView(
    res: Resources,
    onBack: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .testTag("admin_panel_unauthorized")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.errorContainer)
        ) {
            Icon(
                imageVector = Icons.Default.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(32.dp)
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = res.getString(R.string.admin_panel_unauthorized_title),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = res.getString(R.string.admin_panel_unauthorized_body),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))
        BackendSetupGuidanceCard(
            res = res,
            showPoolItem = false,
            showFunctionsItem = false,
            showAdminItem = true,
            testTag = "admin_panel_unauthorized_setup_guidance"
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = onBack,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("admin_panel_unauthorized_back_button")
        ) {
            Text(res.getString(R.string.admin_panel_unauthorized_cta))
        }
    }
}

@Composable
private fun AdminAuthorizedContent(
    snapshot: AdminPanelSnapshot,
    res: Resources,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    selectedFilter: AdminRequestFilter,
    onSelectFilter: (AdminRequestFilter) -> Unit,
    isProcessingAction: Boolean,
    payoutsEnabled: Boolean,
    actionMessage: String?,
    onRequestApprove: (CreatorRewardRequest) -> Unit,
    onRequestReject: (CreatorRewardRequest) -> Unit
) {
    val allRequests = snapshot.requests
    val pendingCount = remember(allRequests) {
        allRequests.count { it.status == CreatorReelMilestone.STATUS_PENDING_REVIEW }
    }
    val approvedCount = remember(allRequests) {
        allRequests.count { it.status == CreatorReelMilestone.STATUS_APPROVED }
    }
    val rejectedCount = remember(allRequests) {
        allRequests.count { it.status == CreatorReelMilestone.STATUS_REJECTED }
    }

    val filteredRequests = remember(allRequests, searchQuery, selectedFilter) {
        val needle = searchQuery.trim().lowercase(Locale.US)
        allRequests.filter { req ->
            val matchesFilter = when (selectedFilter) {
                AdminRequestFilter.ALL -> true
                AdminRequestFilter.PENDING -> req.status == CreatorReelMilestone.STATUS_PENDING_REVIEW
                AdminRequestFilter.APPROVED -> req.status == CreatorReelMilestone.STATUS_APPROVED
                AdminRequestFilter.REJECTED -> req.status == CreatorReelMilestone.STATUS_REJECTED
            }
            val matchesQuery = needle.isEmpty() ||
                req.reelId.lowercase(Locale.US).contains(needle) ||
                req.creatorUid.lowercase(Locale.US).contains(needle)
            matchesFilter && matchesQuery
        }
    }

    val isPoolUnfunded = snapshot.pool == null ||
        (snapshot.pool.availablePaise <= 0L && snapshot.pool.reservedPaise <= 0L && snapshot.pool.totalDisbursedPaise <= 0L)
    val functionsNotDeployedHint = actionMessage?.contains("not deployed", ignoreCase = true) == true

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("admin_panel_requests_list")
    ) {
        item {
            AdminPanelPoolHeroCard(
                pool = snapshot.pool,
                res = res,
                isPoolUnfunded = isPoolUnfunded
            )
        }

        if (!payoutsEnabled) {
            item {
                RewardsPayoutsDisabledBanner(
                    res = res,
                    testTag = "admin_panel_payouts_disabled_banner"
                )
            }
        }

        if (isPoolUnfunded || functionsNotDeployedHint) {
            item {
                BackendSetupGuidanceCard(
                    res = res,
                    showPoolItem = isPoolUnfunded,
                    showFunctionsItem = functionsNotDeployedHint || isPoolUnfunded,
                    showAdminItem = false,
                    testTag = "admin_panel_pool_setup_guidance"
                )
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text(res.getString(R.string.admin_panel_search_hint)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onSearchQueryChange("") },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("admin_panel_search_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = res.getString(R.string.admin_panel_search_clear_desc)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_panel_search_input")
            )
        }

        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_panel_filter_row")
            ) {
                item {
                    FilterChip(
                        selected = selectedFilter == AdminRequestFilter.ALL,
                        onClick = { onSelectFilter(AdminRequestFilter.ALL) },
                        label = { Text(res.getString(R.string.admin_panel_filter_all, allRequests.size)) },
                        modifier = Modifier.testTag("admin_panel_filter_all")
                    )
                }
                item {
                    FilterChip(
                        selected = selectedFilter == AdminRequestFilter.PENDING,
                        onClick = { onSelectFilter(AdminRequestFilter.PENDING) },
                        label = { Text(res.getString(R.string.admin_panel_filter_pending, pendingCount)) },
                        modifier = Modifier.testTag("admin_panel_filter_pending")
                    )
                }
                item {
                    FilterChip(
                        selected = selectedFilter == AdminRequestFilter.APPROVED,
                        onClick = { onSelectFilter(AdminRequestFilter.APPROVED) },
                        label = { Text(res.getString(R.string.admin_panel_filter_approved, approvedCount)) },
                        modifier = Modifier.testTag("admin_panel_filter_approved")
                    )
                }
                item {
                    FilterChip(
                        selected = selectedFilter == AdminRequestFilter.REJECTED,
                        onClick = { onSelectFilter(AdminRequestFilter.REJECTED) },
                        label = { Text(res.getString(R.string.admin_panel_filter_rejected, rejectedCount)) },
                        modifier = Modifier.testTag("admin_panel_filter_rejected")
                    )
                }
            }
        }

        if (filteredRequests.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_panel_empty_requests")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Inbox,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = res.getString(R.string.admin_panel_empty_queue_title),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (allRequests.isEmpty()) {
                                res.getString(R.string.creator_rewards_admin_no_requests)
                            } else {
                                res.getString(R.string.admin_panel_no_matching_requests)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(
                items = filteredRequests,
                key = { "admin_panel_req_${it.reelId}" }
            ) { request ->
                AdminPanelRequestCard(
                    request = request,
                    res = res,
                    isProcessingAction = isProcessingAction || !payoutsEnabled,
                    onApproveClick = { onRequestApprove(request) },
                    onRejectClick = { onRequestReject(request) }
                )
            }
        }
    }
}

@Composable
private fun AdminPanelPoolHeroCard(
    pool: RewardPoolState?,
    res: Resources,
    isPoolUnfunded: Boolean
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_panel_pool_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(IgGradientOrange, IgGradientPink, IgGradientDeepPurple)
                    )
                )
                .padding(16.dp)
        ) {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = res.getString(R.string.creator_rewards_admin_pool_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    if (isPoolUnfunded) {
                        Surface(
                            color = Color.White.copy(alpha = 0.24f),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = res.getString(R.string.admin_panel_pool_unfunded_badge),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    HeroPoolStat(
                        label = res.getString(R.string.creator_rewards_admin_pool_available),
                        value = CreatorRewardsRepository.formatAmount(pool?.availablePaise ?: 0L),
                        testTag = "admin_panel_pool_available",
                        modifier = Modifier.weight(1f)
                    )
                    HeroPoolStat(
                        label = res.getString(R.string.creator_rewards_admin_pool_reserved),
                        value = CreatorRewardsRepository.formatAmount(pool?.reservedPaise ?: 0L),
                        testTag = "admin_panel_pool_reserved",
                        modifier = Modifier.weight(1f)
                    )
                    HeroPoolStat(
                        label = res.getString(R.string.creator_rewards_admin_pool_disbursed),
                        value = CreatorRewardsRepository.formatAmount(pool?.totalDisbursedPaise ?: 0L),
                        testTag = "admin_panel_pool_disbursed",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroPoolStat(
    label: String,
    value: String,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color.White.copy(alpha = 0.18f),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
            .semantics(mergeDescendants = true) {}
            .testTag(testTag)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AdminPanelRequestCard(
    request: CreatorRewardRequest,
    res: Resources,
    isProcessingAction: Boolean,
    onApproveClick: () -> Unit,
    onRejectClick: () -> Unit
) {
    val isPending = request.status == CreatorReelMilestone.STATUS_PENDING_REVIEW
    val viewsFormatted = NumberFormat.getNumberInstance(Locale.US).format(request.eligibleViewsAtRequest)

    val (statusLabel, badgeBg, badgeFg) = when (request.status) {
        CreatorReelMilestone.STATUS_APPROVED -> Triple(
            res.getString(R.string.admin_panel_status_approved),
            Color(0xFF16A34A).copy(alpha = 0.14f),
            Color(0xFF15803D)
        )
        CreatorReelMilestone.STATUS_REJECTED -> Triple(
            res.getString(R.string.admin_panel_status_rejected),
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer
        )
        else -> Triple(
            res.getString(R.string.admin_panel_status_pending),
            Color(0xFFD97706).copy(alpha = 0.14f),
            Color(0xFFB45309)
        )
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_panel_request_card_${request.reelId}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = res.getString(R.string.admin_panel_reel_id_label, request.reelId),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = res.getString(R.string.admin_panel_creator_uid_label, request.creatorUid),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    color = badgeBg,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = statusLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Verified,
                        contentDescription = null,
                        tint = Color(0xFF16A34A),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = res.getString(R.string.admin_panel_verified_views_label, viewsFormatted),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Text(
                    text = CreatorRewardsRepository.formatAmount(request.rewardPaise),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (request.status == CreatorReelMilestone.STATUS_REJECTED && request.reason.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = res.getString(R.string.admin_panel_reason_prefix, request.reason),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            if (isPending) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = onApproveClick,
                        enabled = !isProcessingAction,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF16A34A),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("admin_panel_approve_btn_${request.reelId}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(res.getString(R.string.creator_rewards_admin_approve))
                    }
                    OutlinedButton(
                        onClick = onRejectClick,
                        enabled = !isProcessingAction,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("admin_panel_reject_btn_${request.reelId}")
                    ) {
                        Text(
                            text = res.getString(R.string.creator_rewards_admin_reject),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}
