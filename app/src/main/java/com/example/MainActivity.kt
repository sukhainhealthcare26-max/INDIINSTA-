package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.preferences.AppLanguagePreferences
import com.example.data.preferences.ProvideAppLanguage
import com.example.firebase.configureAppCheck
import com.example.notification.NotificationHelper
import com.example.ui.components.InAppNotificationBanner
import com.example.ui.components.InstagramBottomNav
import com.example.ui.components.InstagramNavRail
import com.example.ui.components.InstagramTopBar
import com.example.ui.components.MainMediaAndFeedOverlays
import com.example.ui.components.MainSocialAndSettingsOverlays
import com.example.ui.components.signOutGoogle
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.MainTabScreenContent
import com.example.ui.screens.SignUpProfileDraft
import com.example.ui.theme.IgBlue
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.ThemeMode
import com.example.ui.viewmodel.InstagramViewModel
import com.example.ui.viewmodel.NavigationTab
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    private val pendingNotificationIntentState = mutableStateOf<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        pendingNotificationIntentState.value = intent
        setContent {
            val pendingIntent by pendingNotificationIntentState
            InstagramAuthRoot(
                pendingNotificationIntent = pendingIntent,
                onNotificationIntentConsumed = { pendingNotificationIntentState.value = null },
                onHandleNotificationIntent = { incoming, vm ->
                    handleNotificationIntent(incoming, vm)
                }
            )
        }
    }

    @Composable
    private fun InstagramAuthRoot(
        pendingNotificationIntent: Intent?,
        onNotificationIntentConsumed: () -> Unit,
        onHandleNotificationIntent: (Intent, InstagramViewModel) -> Unit
    ) {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val credentialManager = remember(context) { CredentialManager.create(context) }
        val firebaseAuth = remember(context) {
            runCatching {
                if (FirebaseApp.getApps(context).isEmpty()) {
                    FirebaseApp.initializeApp(context)
                }
                Firebase.auth
            }.getOrNull()
        }
        var currentUser by remember { mutableStateOf<FirebaseUser?>(firebaseAuth?.currentUser) }
        var pendingSignUpDraft by remember { mutableStateOf<SignUpProfileDraft?>(null) }

        DisposableEffect(firebaseAuth) {
            if (firebaseAuth != null) {
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    currentUser = auth.currentUser
                }
                firebaseAuth.addAuthStateListener(listener)
                onDispose { firebaseAuth.removeAuthStateListener(listener) }
            } else {
                onDispose { }
            }
        }

        val user = currentUser
        val isSystemDark = isSystemInDarkTheme()

        if (user == null) {
            val savedLang = remember(context) { AppLanguagePreferences.getLanguageCode(context) }
            ProvideAppLanguage(languageCode = savedLang) {
                MyApplicationTheme(darkTheme = isSystemDark, dynamicColor = false) {
                    AuthScreen(
                        onAuthSuccess = { draft ->
                            pendingSignUpDraft = draft
                            currentUser = firebaseAuth?.currentUser
                        }
                    )
                }
            }
        } else {
            val uid = user.uid
            key(uid) {
                val viewModel: InstagramViewModel = viewModel(key = uid)
                val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
                val useDynamicColor by viewModel.useDynamicColor.collectAsStateWithLifecycle()
                val appLanguageCode by viewModel.appLanguageCode.collectAsStateWithLifecycle()
                val isDarkTheme = when (themeMode) {
                    ThemeMode.LIGHT -> false
                    ThemeMode.DARK -> true
                    ThemeMode.SYSTEM -> isSystemDark
                }

                LaunchedEffect(uid, pendingSignUpDraft) {
                    val draft = pendingSignUpDraft
                    if (draft != null) {
                        viewModel.completeSignUpProfile(
                            username = draft.username,
                            displayName = draft.displayName,
                            bio = draft.bio,
                            avatarUrl = user.photoUrl?.toString()
                        )
                        pendingSignUpDraft = null
                    }
                }

                LaunchedEffect(pendingNotificationIntent, uid) {
                    pendingNotificationIntent?.let { incomingIntent ->
                        onHandleNotificationIntent(incomingIntent, viewModel)
                        onNotificationIntentConsumed()
                    }
                }

                ProvideAppLanguage(languageCode = appLanguageCode) {
                    MyApplicationTheme(
                        darkTheme = isDarkTheme,
                        dynamicColor = useDynamicColor
                    ) {
                        InstagramApp(
                            viewModel = viewModel,
                            onLogOutClick = {
                                signOutGoogle(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onSignOutComplete = { currentUser = null },
                                    scope = scope,
                                    onBeforeSignOut = { viewModel.prepareForSignOut() }
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingNotificationIntentState.value = intent
    }

    private fun handleNotificationIntent(intent: Intent, viewModel: InstagramViewModel) {
        val type = intent.getStringExtra(NotificationHelper.EXTRA_NOTIFICATION_TYPE) ?: return
        val targetId = intent.getStringExtra(NotificationHelper.EXTRA_TARGET_ID)
        val sender = intent.getStringExtra(NotificationHelper.EXTRA_SENDER)
        viewModel.handleNotificationTap(type = type, targetId = targetId, sender = sender)
    }
}

@Composable
fun InstagramApp(
    viewModel: InstagramViewModel = viewModel(),
    onLogOutClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            NotificationHelper.createNotificationChannels(context)
            viewModel.refreshNotificationsSync(context, forceTokenRefresh = false)
        }
    }

    LaunchedEffect(Unit) {
        NotificationHelper.createNotificationChannels(context)
        NotificationHelper.syncFcmTopicSubscriptions(context)
        viewModel.refreshNotificationsSync(context, forceTokenRefresh = false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationHelper.hasNotificationPermission(context)
        ) {
            runCatching {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val isDarkTheme by viewModel.isDarkTheme.collectAsStateWithLifecycle()
    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val posts by viewModel.posts.collectAsStateWithLifecycle()
    val followedStories by viewModel.followedStories.collectAsStateWithLifecycle()
    val reels by viewModel.reels.collectAsStateWithLifecycle()
    val suggestedUsers by viewModel.suggested.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val filteredPosts by viewModel.filteredPosts.collectAsStateWithLifecycle()
    val savedPosts by viewModel.savedPosts.collectAsStateWithLifecycle()
    val selectedStory by viewModel.selectedStory.collectAsStateWithLifecycle()
    val commentingPost by viewModel.commentingPost.collectAsStateWithLifecycle()
    val commentingReel by viewModel.commentingReel.collectAsStateWithLifecycle()
    val isCreatePostOpen by viewModel.isCreatePostOpen.collectAsStateWithLifecycle()
    val isEditProfileOpen by viewModel.isEditProfileOpen.collectAsStateWithLifecycle()
    val isArchiveOpen by viewModel.isArchiveOpen.collectAsStateWithLifecycle()
    val selectedHighlight by viewModel.selectedHighlight.collectAsStateWithLifecycle()
    val isMessagesOpen by viewModel.isMessagesOpen.collectAsStateWithLifecycle()
    val activeConversation by viewModel.activeConversation.collectAsStateWithLifecycle()
    val isRecordingReelOpen by viewModel.isRecordingReelOpen.collectAsStateWithLifecycle()
    val viewingUserProfile by viewModel.viewingUserProfile.collectAsStateWithLifecycle()
    val isPushSettingsOpen by viewModel.isPushSettingsOpen.collectAsStateWithLifecycle()
    val isThemeSettingsOpen by viewModel.isThemeSettingsOpen.collectAsStateWithLifecycle()
    val isTimeSpentOpen by viewModel.isTimeSpentOpen.collectAsStateWithLifecycle()
    val isDiscoverPeopleOpen by viewModel.isDiscoverPeopleOpen.collectAsStateWithLifecycle()
    val isStoryCameraOpen by viewModel.isStoryCameraOpen.collectAsStateWithLifecycle()
    val isFeedCameraOpen by viewModel.isFeedCameraOpen.collectAsStateWithLifecycle()
    val unreadNotificationCount by viewModel.unreadNotificationCount.collectAsStateWithLifecycle()
    val unreadMessagesCount by viewModel.unreadMessagesCount.collectAsStateWithLifecycle()
    val activeInAppNotification by viewModel.activeInAppNotification.collectAsStateWithLifecycle()
    val isAccountSettingsOpen by viewModel.isAccountSettingsOpen.collectAsStateWithLifecycle()
    val isBlockedAccountsOpen by viewModel.isBlockedAccountsOpen.collectAsStateWithLifecycle()
    val postToShareViaDm by viewModel.postToShareViaDm.collectAsStateWithLifecycle()
    val selectedPostForInsights by viewModel.selectedPostForInsights.collectAsStateWithLifecycle()
    val isCreatorRewardsOpen by viewModel.isCreatorRewardsOpen.collectAsStateWithLifecycle()
    val isAdminPanelOpen by viewModel.isAdminPanelOpen.collectAsStateWithLifecycle()
    val isPrivacyPolicyOpen by viewModel.isPrivacyPolicyOpen.collectAsStateWithLifecycle()

    val hasActiveOverlay = selectedPostForInsights != null ||
        postToShareViaDm != null ||
        isPrivacyPolicyOpen ||
        isAdminPanelOpen ||
        isCreatorRewardsOpen ||
        isFeedCameraOpen ||
        isStoryCameraOpen ||
        isAccountSettingsOpen ||
        isBlockedAccountsOpen ||
        isThemeSettingsOpen ||
        isTimeSpentOpen ||
        isDiscoverPeopleOpen ||
        isPushSettingsOpen ||
        viewingUserProfile != null ||
        selectedHighlight != null ||
        activeConversation != null ||
        isMessagesOpen ||
        isEditProfileOpen ||
        isArchiveOpen ||
        selectedStory != null ||
        commentingPost != null ||
        commentingReel != null ||
        isCreatePostOpen ||
        isRecordingReelOpen

    BackHandler(enabled = hasActiveOverlay || currentTab != NavigationTab.HOME) {
        when {
            selectedPostForInsights != null -> viewModel.closePostInsights()
            postToShareViaDm != null -> viewModel.closeSendPostToDm()
            isPrivacyPolicyOpen -> viewModel.closePrivacyPolicy()
            isAdminPanelOpen -> viewModel.closeAdminPanel()
            isCreatorRewardsOpen -> viewModel.closeCreatorRewards()
            isFeedCameraOpen -> viewModel.closeFeedCamera()
            isStoryCameraOpen -> viewModel.closeStoryCamera()
            isAccountSettingsOpen -> viewModel.closeAccountSettings()
            isBlockedAccountsOpen -> viewModel.closeBlockedAccounts()
            isThemeSettingsOpen -> viewModel.closeThemeSettings()
            isTimeSpentOpen -> viewModel.closeTimeSpent()
            isDiscoverPeopleOpen -> viewModel.closeDiscoverPeople()
            isPushSettingsOpen -> viewModel.closePushSettings()
            viewingUserProfile != null -> viewModel.closeUserProfile()
            selectedHighlight != null -> viewModel.closeHighlight()
            isRecordingReelOpen -> viewModel.closeRecordReel()
            activeConversation != null -> viewModel.closeChat()
            isMessagesOpen -> viewModel.closeMessages()
            isEditProfileOpen -> viewModel.closeEditProfile()
            isArchiveOpen -> viewModel.closeArchive()
            selectedStory != null -> viewModel.closeStory()
            commentingPost != null -> viewModel.closeComments()
            commentingReel != null -> viewModel.closeReelComments()
            isCreatePostOpen -> viewModel.closeCreatePost()
            currentTab != NavigationTab.HOME -> viewModel.selectTab(NavigationTab.HOME)
        }
    }

    val openCameraXForFeed: () -> Unit = { viewModel.openFeedCamera() }
    val isReelsFeedActive = currentTab == NavigationTab.REELS && !hasActiveOverlay

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("instagram_app_root")
    ) {
        val isTabletLandscape = maxWidth >= 840.dp

        if (isTabletLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
            ) {
                InstagramNavRail(
                    currentTab = currentTab,
                    userAvatarUrl = userProfile.avatarUrl,
                    onTabSelected = { viewModel.selectTab(it) },
                    onMessagesClick = { viewModel.openMessages() },
                    isDarkTheme = isDarkTheme,
                    onToggleTheme = { viewModel.openThemeSettings() },
                    unreadMessagesCount = unreadMessagesCount,
                    unreadNotificationsCount = unreadNotificationCount
                )

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    MainTabScreenContent(
                        currentTab = currentTab,
                        posts = posts,
                        stories = followedStories,
                        reels = reels,
                        suggestedUsers = suggestedUsers,
                        userProfile = userProfile,
                        searchQuery = searchQuery,
                        filteredPosts = filteredPosts,
                        savedPosts = savedPosts,
                        isReelsFeedActive = isReelsFeedActive,
                        viewModel = viewModel
                    )

                    if (currentTab == NavigationTab.HOME) {
                        CameraPostFab(
                            onClick = openCameraXForFeed,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .navigationBarsPadding()
                                .padding(24.dp)
                        )
                    }
                }
            }
        } else {
            Scaffold(
                topBar = {
                    if (currentTab == NavigationTab.HOME) {
                        InstagramTopBar(
                            onActivityClick = { viewModel.selectTab(NavigationTab.ACTIVITY) },
                            onMessagesClick = { viewModel.openMessages() },
                            isDarkTheme = isDarkTheme,
                            onToggleTheme = { viewModel.openThemeSettings() },
                            onPushNotificationSettingsClick = { viewModel.openPushSettings() },
                            unreadNotificationsCount = unreadNotificationCount,
                            unreadMessagesCount = unreadMessagesCount,
                            modifier = Modifier.statusBarsPadding()
                        )
                    }
                },
                bottomBar = {
                    InstagramBottomNav(
                        currentTab = currentTab,
                        userAvatarUrl = userProfile.avatarUrl,
                        onTabSelected = { viewModel.selectTab(it) },
                        unreadNotificationsCount = unreadNotificationCount
                    )
                },
                floatingActionButton = {
                    if (currentTab == NavigationTab.HOME) {
                        CameraPostFab(onClick = openCameraXForFeed)
                    }
                },
                containerColor = if (currentTab == NavigationTab.REELS) {
                    Color.Black
                } else {
                    MaterialTheme.colorScheme.background
                },
                modifier = Modifier.fillMaxSize()
            ) { innerPadding ->
                val contentInsets = if (currentTab == NavigationTab.REELS) {
                    PaddingValues(bottom = innerPadding.calculateBottomPadding())
                } else {
                    innerPadding
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(contentInsets)
                        .consumeWindowInsets(contentInsets)
                ) {
                    MainTabScreenContent(
                        currentTab = currentTab,
                        posts = posts,
                        stories = followedStories,
                        reels = reels,
                        suggestedUsers = suggestedUsers,
                        userProfile = userProfile,
                        searchQuery = searchQuery,
                        filteredPosts = filteredPosts,
                        savedPosts = savedPosts,
                        isReelsFeedActive = isReelsFeedActive,
                        viewModel = viewModel
                    )
                }
            }
        }

        InAppNotificationBanner(
            event = activeInAppNotification,
            onClick = { viewModel.handleInAppNotificationClick(it) },
            onDismiss = { viewModel.dismissInAppNotification() }
        )
    }

    MainMediaAndFeedOverlays(viewModel = viewModel)
    MainSocialAndSettingsOverlays(viewModel = viewModel, onLogOutClick = onLogOutClick)
}

@Composable
internal fun CameraPostFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    FloatingActionButton(
        onClick = onClick,
        shape = CircleShape,
        containerColor = IgBlue,
        contentColor = Color.White,
        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag("feed_camera_fab")
    ) {
        Icon(
            imageVector = Icons.Filled.PhotoCamera,
            contentDescription = stringResource(R.string.fab_take_photo_desc)
        )
    }
}
