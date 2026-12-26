package com.example.ui.screens

import android.content.res.Configuration
import android.content.res.Resources
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.data.rewards.CreatorRewardsSnapshot
import com.example.ui.theme.IgBlue
import java.util.Locale

sealed interface CreatorRewardsUiState {
    data object Loading : CreatorRewardsUiState
    data class Success(val snapshot: CreatorRewardsSnapshot) : CreatorRewardsUiState
    data class Error(val message: String) : CreatorRewardsUiState
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatorRewardsScreen(
    uiState: CreatorRewardsUiState,
    requestingReelId: String? = null,
    isProcessingAction: Boolean = false,
    actionMessage: String? = null,
    onDismissActionMessage: () -> Unit = {},
    onRefresh: () -> Unit = {},
    onRequestReward: (String) -> Unit = {},
    onRequestWithdrawal: (amountPaise: Long, method: String, destination: String) -> Unit = { _, _, _ -> },
    onApproveReward: (String) -> Unit = {},
    onRejectReward: (String, String) -> Unit = { _, _ -> },
    onReviewWithdrawal: (withdrawalId: String, approve: Boolean, reason: String) -> Unit = { _, _, _ -> },
    onBack: () -> Unit = {},
    onRecordReelClick: (() -> Unit)? = null,
    languageCode: String? = null,
    onToggleLanguage: (() -> Unit)? = null,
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

    val isAdmin = (uiState as? CreatorRewardsUiState.Success)?.snapshot?.isAdmin == true
    val tabCount = if (isAdmin) 3 else 2
    var selectedTab by remember(isAdmin) { mutableIntStateOf(0) }
    val safeTab = selectedTab.coerceIn(0, tabCount - 1)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = res.getString(R.string.creator_rewards_title),
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                        Text(
                            text = res.getString(R.string.creator_rewards_subtitle),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("creator_rewards_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = res.getString(R.string.creator_rewards_back_desc)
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
                            .testTag("creator_rewards_lang_toggle")
                    )
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("creator_rewards_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = res.getString(R.string.creator_rewards_refresh_desc)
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
            .testTag("creator_rewards_screen")
    ) { innerPadding ->
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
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
                            .testTag("creator_rewards_status_banner")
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
                                    .testTag("creator_rewards_dismiss_banner_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Dismiss message",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                if (uiState is CreatorRewardsUiState.Success) {
                    TabRow(
                        selectedTabIndex = safeTab,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        Tab(
                            selected = safeTab == 0,
                            onClick = { selectedTab = 0 },
                            text = { Text(res.getString(R.string.creator_rewards_tab_dashboard)) },
                            modifier = Modifier.testTag("creator_rewards_tab_dashboard")
                        )
                        Tab(
                            selected = safeTab == 1,
                            onClick = { selectedTab = 1 },
                            text = { Text(res.getString(R.string.creator_rewards_tab_wallet)) },
                            modifier = Modifier.testTag("creator_rewards_tab_wallet")
                        )
                        if (isAdmin) {
                            Tab(
                                selected = safeTab == 2,
                                onClick = { selectedTab = 2 },
                                text = { Text(res.getString(R.string.creator_rewards_tab_admin)) },
                                modifier = Modifier.testTag("creator_rewards_tab_admin")
                            )
                        }
                    }
                }

                when (uiState) {
                    is CreatorRewardsUiState.Loading -> {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("creator_rewards_loading")
                        ) {
                            CircularProgressIndicator(color = IgBlue)
                        }
                    }

                    is CreatorRewardsUiState.Error -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp)
                                .testTag("creator_rewards_error")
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
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = onRefresh,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("creator_rewards_retry_button")
                            ) {
                                Text(text = res.getString(R.string.creator_rewards_retry))
                            }
                            Spacer(modifier = Modifier.height(20.dp))
                            BackendSetupGuidanceCard(
                                res = res,
                                showPoolItem = true,
                                showFunctionsItem = true,
                                showAdminItem = false,
                                testTag = "creator_rewards_error_setup_guidance"
                            )
                        }
                    }

                    is CreatorRewardsUiState.Success -> {
                        when (safeTab) {
                            0 -> CreatorRewardsDashboardTab(
                                snapshot = uiState.snapshot,
                                res = res,
                                requestingReelId = requestingReelId,
                                payoutsEnabled = payoutsEnabled,
                                onRequestReward = onRequestReward,
                                onRecordReelClick = onRecordReelClick
                            )
                            1 -> CreatorRewardsWalletTab(
                                snapshot = uiState.snapshot,
                                res = res,
                                isProcessingAction = isProcessingAction,
                                payoutsEnabled = payoutsEnabled,
                                onRequestWithdrawal = onRequestWithdrawal
                            )
                            2 -> if (isAdmin) {
                                CreatorRewardsAdminTab(
                                    snapshot = uiState.snapshot,
                                    res = res,
                                    isProcessingAction = isProcessingAction,
                                    payoutsEnabled = payoutsEnabled,
                                    onApproveReward = onApproveReward,
                                    onRejectReward = onRejectReward,
                                    onReviewWithdrawal = onReviewWithdrawal
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
