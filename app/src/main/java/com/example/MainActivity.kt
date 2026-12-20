package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.Login
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.attemptAutoSignIn
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOutWithCleanup
import com.example.data.AccessRole
import com.example.data.ConsejoRepository
import com.example.ui.AuthSessionState
import com.example.ui.ConsejoViewModel
import com.example.ui.screens.AccessScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.CouncilPanelScreen
import com.example.ui.screens.HermandadesScreen
import com.example.ui.screens.HermanoMayorScreen
import com.example.ui.theme.ConsejoTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class AppDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    CALENDAR("calendar", R.string.nav_calendar, Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth),
    HERMANDADES("hermandades", R.string.nav_hermandades, Icons.Filled.Shield, Icons.Outlined.Shield),
    REQUESTS("requests", R.string.nav_requests, Icons.Filled.EditCalendar, Icons.Outlined.EditCalendar),
    PANEL("panel", R.string.nav_panel, Icons.Filled.AdminPanelSettings, Icons.Outlined.AdminPanelSettings),
    ACCESS("access", R.string.nav_access, Icons.Filled.Login, Icons.Outlined.Login)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ConsejoTheme {
                ConsejoApp()
            }
        }
    }
}

@Composable
private fun ConsejoApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: ConsejoViewModel = viewModel(
        key = "consejo_main_vm",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ConsejoViewModel(ConsejoRepository(db))
            }
        }
    )

    val session by viewModel.session.collectAsStateWithLifecycle()
    val publicEvents by viewModel.publicEvents.collectAsStateWithLifecycle()
    val hermandades by viewModel.hermandades.collectAsStateWithLifecycle()
    val announcements by viewModel.announcements.collectAsStateWithLifecycle()
    val myRequests by viewModel.myRequests.collectAsStateWithLifecycle()
    val allRequests by viewModel.allRequests.collectAsStateWithLifecycle()
    val councilMembers by viewModel.councilMembers.collectAsStateWithLifecycle()
    val pendingCount by viewModel.pendingCount.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()

    var currentDestination by remember { mutableStateOf(AppDestination.CALENDAR) }
    var selectedRole by remember { mutableStateOf(AccessRole.HERMANO_MAYOR) }
    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    // Observe Firebase Auth state
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val user = auth.currentUser
            viewModel.syncAuthUser(user?.uid, user?.email, user?.displayName)
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    // Silent Google auto sign-in on startup (uses GetGoogleIdOption in a separate request)
    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = { user ->
                viewModel.syncAuthUser(user.uid, user.email, user.displayName)
            },
            onUnauthenticated = {}
        )
    }

    // Collect ViewModel feedback messages
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Back gesture returns from secondary tabs to public Calendar
    BackHandler(enabled = currentDestination != AppDestination.CALENDAR) {
        currentDestination = AppDestination.CALENDAR
    }

    val isAuthorizedMember = session is AuthSessionState.Authenticated &&
        (session as AuthSessionState.Authenticated).isCouncilMember

    val destinations = remember(isAuthorizedMember) {
        if (isAuthorizedMember) {
            listOf(
                AppDestination.CALENDAR,
                AppDestination.HERMANDADES,
                AppDestination.REQUESTS,
                AppDestination.PANEL,
                AppDestination.ACCESS
            )
        } else {
            listOf(
                AppDestination.CALENDAR,
                AppDestination.HERMANDADES,
                AppDestination.REQUESTS,
                AppDestination.ACCESS
            )
        }
    }

    fun triggerGoogleSignIn(navigateAfter: Boolean = false) {
        isSigningIn = true
        authError = null
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onAuthSuccess = { user ->
                isSigningIn = false
                viewModel.syncAuthUser(user.uid, user.email, user.displayName)
                if (navigateAfter) {
                    currentDestination = if (selectedRole == AccessRole.MIEMBRO) {
                        AppDestination.ACCESS
                    } else {
                        AppDestination.REQUESTS
                    }
                }
            },
            onAuthError = { msg ->
                isSigningIn = false
                authError = msg
            },
            onAuthCancelled = {
                isSigningIn = false
            }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 3.dp
                    ) {
                        destinations.forEach { dest ->
                            val selected = currentDestination == dest
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentDestination = dest },
                                icon = {
                                    if (dest == AppDestination.PANEL && pendingCount > 0) {
                                        BadgedBox(badge = { Badge { Text(pendingCount.toString()) } }) {
                                            Icon(
                                                if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = stringResource(dest.labelRes)
                                            )
                                        }
                                    } else {
                                        Icon(
                                            if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    }
                                },
                                label = { Text(stringResource(dest.labelRes), maxLines = 1) },
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(Modifier.weight(0.2f))
                        destinations.forEach { dest ->
                            val selected = currentDestination == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentDestination = dest },
                                icon = {
                                    if (dest == AppDestination.PANEL && pendingCount > 0) {
                                        BadgedBox(badge = { Badge { Text(pendingCount.toString()) } }) {
                                            Icon(
                                                if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = stringResource(dest.labelRes)
                                            )
                                        }
                                    } else {
                                        Icon(
                                            if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    }
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag("rail_${dest.route}")
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }
                }

                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val contentModifier = Modifier.widthIn(max = 820.dp).fillMaxSize()
                    when (currentDestination) {
                        AppDestination.CALENDAR -> {
                            CalendarScreen(
                                eventsState = publicEvents,
                                announcementsState = announcements,
                                onOpenRequestFlow = {
                                    selectedRole = AccessRole.HERMANO_MAYOR
                                    currentDestination = if (session is AuthSessionState.Authenticated) {
                                        AppDestination.REQUESTS
                                    } else {
                                        AppDestination.ACCESS
                                    }
                                },
                                modifier = contentModifier
                            )
                        }

                        AppDestination.HERMANDADES -> {
                            HermandadesScreen(
                                hermandadesState = hermandades,
                                modifier = contentModifier
                            )
                        }

                        AppDestination.REQUESTS -> {
                            val uidKey = (session as? AuthSessionState.Authenticated)?.uid ?: "anon"
                            key(uidKey) {
                                HermanoMayorScreen(
                                    session = session,
                                    myRequestsState = myRequests,
                                    busy = busy,
                                    isSigningIn = isSigningIn,
                                    onSignInClick = {
                                        selectedRole = AccessRole.HERMANO_MAYOR
                                        triggerGoogleSignIn(navigateAfter = false)
                                    },
                                    onSubmitRequest = { h, t, d, tm, c, loc, desc, ok ->
                                        viewModel.submitEventRequest(h, t, d, tm, c, loc, desc, ok)
                                    },
                                    onUpdatePending = { id, h, t, d, tm, c, loc, desc, ok ->
                                        viewModel.updateOwnPendingRequest(id, h, t, d, tm, c, loc, desc, ok)
                                    },
                                    onDeleteRequest = { id -> viewModel.deleteRequest(id) },
                                    modifier = contentModifier
                                )
                            }
                        }

                        AppDestination.PANEL -> {
                            val authSession = session as? AuthSessionState.Authenticated
                            if (authSession != null && authSession.isCouncilMember) {
                                key(authSession.uid) {
                                    CouncilPanelScreen(
                                        session = authSession,
                                        allRequestsState = allRequests,
                                        publicEventsState = publicEvents,
                                        announcementsState = announcements,
                                        hermandadesState = hermandades,
                                        membersState = councilMembers,
                                        onAcceptRequest = { viewModel.acceptRequest(it) },
                                        onModifyAndAccept = { req, h, t, d, tm, c, loc, desc, notes, ok ->
                                            viewModel.modifyAndAcceptRequest(req, h, t, d, tm, c, loc, desc, notes, ok)
                                        },
                                        onRejectRequest = { id, reason, ok ->
                                            viewModel.rejectRequest(id, reason, ok)
                                        },
                                        onDeleteRequest = { viewModel.deleteRequest(it) },
                                        onSaveEvent = { id, t, h, d, tm, c, loc, desc, note, st, ok ->
                                            viewModel.savePublicEvent(id, t, h, d, tm, c, loc, desc, note, st, ok)
                                        },
                                        onDeleteEvent = { viewModel.deletePublicEvent(it) },
                                        onSaveAnnouncement = { id, t, b, p, a, ok ->
                                            viewModel.saveAnnouncement(id, t, b, p, a, ok)
                                        },
                                        onDeleteAnnouncement = { viewModel.deleteAnnouncement(it) },
                                        onSaveHermandad = { id, n, tit, sede, hex, hm, desc, ok ->
                                            viewModel.saveHermandad(id, n, tit, sede, hex, hm, desc, ok)
                                        },
                                        onDeleteHermandad = { viewModel.deleteHermandad(it) },
                                        onAddMember = { email, name, role, ok ->
                                            viewModel.addCouncilMember(email, name, role, ok)
                                        },
                                        onRemoveMember = { viewModel.removeCouncilMember(it) },
                                        modifier = contentModifier
                                    )
                                }
                            } else {
                                AccessScreen(
                                    session = session,
                                    selectedRole = AccessRole.MIEMBRO,
                                    isSigningIn = isSigningIn,
                                    authError = authError,
                                    onSelectRole = { selectedRole = it },
                                    onSignInClick = { triggerGoogleSignIn(navigateAfter = false) },
                                    onSignOutClick = {
                                        signOutWithCleanup(credentialManager, scope) {
                                            currentDestination = AppDestination.CALENDAR
                                        }
                                    },
                                    onRecheckRole = { viewModel.recheckCouncilRole() },
                                    onOpenHermanoMayor = { currentDestination = AppDestination.REQUESTS },
                                    onOpenCouncilPanel = { currentDestination = AppDestination.PANEL },
                                    modifier = contentModifier
                                )
                            }
                        }

                        AppDestination.ACCESS -> {
                            AccessScreen(
                                session = session,
                                selectedRole = selectedRole,
                                isSigningIn = isSigningIn,
                                authError = authError,
                                onSelectRole = {
                                    selectedRole = it
                                    authError = null
                                },
                                onSignInClick = { triggerGoogleSignIn(navigateAfter = false) },
                                onSignOutClick = {
                                    signOutWithCleanup(credentialManager, scope) {
                                        authError = null
                                        currentDestination = AppDestination.CALENDAR
                                    }
                                },
                                onRecheckRole = { viewModel.recheckCouncilRole() },
                                onOpenHermanoMayor = { currentDestination = AppDestination.REQUESTS },
                                onOpenCouncilPanel = { currentDestination = AppDestination.PANEL },
                                modifier = contentModifier
                            )
                        }
                    }
                }
            }
        }
    }
}
