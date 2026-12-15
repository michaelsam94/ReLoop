package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.auth.AuthScreen
import com.example.auth.signOut
import com.example.location.DeviceLocation
import com.example.notifications.DropAlertNotifier
import com.example.data.ai.ReLoopAiRepository
import com.example.data.repository.MarketplaceRepository
import com.example.security.configureAppCheck
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.ImpactOrdersScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SellAiScreen
import com.example.ui.screens.WardrobeScreen
import com.example.ui.theme.ReLoopTheme
import com.example.ui.viewmodel.ReLoopViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.launch
import com.google.firebase.storage.FirebaseStorage

private data class NavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val APP_DESTINATIONS = listOf(
    NavDestination("discover", "Market", Icons.Filled.Storefront, Icons.Outlined.Storefront),
    NavDestination("sell", "Sell AI", Icons.Filled.AddCircle, Icons.Outlined.AddCircleOutline),
    NavDestination("wardrobe", "Wardrobe", Icons.Filled.Checkroom, Icons.Outlined.Checkroom),
    NavDestination("impact", "Impact", Icons.Filled.Eco, Icons.Outlined.Eco),
    NavDestination("profile", "Profile", Icons.Filled.Person, Icons.Outlined.Person)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before setContent, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            ReLoopTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppContent()
                }
            }
        }
    }
}

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            ReLoopAppShell(firebaseUser = user)
        }
    }
}

@Composable
private fun ReLoopAppShell(firebaseUser: FirebaseUser) {
    val currentUserId = firebaseUser.uid
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: ReLoopViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ReLoopViewModel(
                    repository = MarketplaceRepository(
                        db = db,
                        storage = FirebaseStorage.getInstance()
                    ),
                    aiRepository = ReLoopAiRepository(),
                    currentUserId = currentUserId,
                    firebaseUser = firebaseUser
                )
            }
        }
    )

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: "discover"

    val activeListingsState by viewModel.activeListingsState.collectAsStateWithLifecycle()
    val myListingsState by viewModel.myListingsState.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val wardrobeState by viewModel.wardrobeState.collectAsStateWithLifecycle()
    val alertsState by viewModel.alertsState.collectAsStateWithLifecycle()
    val ordersState by viewModel.ordersState.collectAsStateWithLifecycle()
    val swapsState by viewModel.swapsState.collectAsStateWithLifecycle()
    val ratingsState by viewModel.ratingsState.collectAsStateWithLifecycle()
    var viewerLat by remember { mutableStateOf<Double?>(null) }
    var viewerLng by remember { mutableStateOf<Double?>(null) }
    val deviceLocation = remember(context) { DeviceLocation(context) }
    val alertNotifier = remember(context) { DropAlertNotifier(context) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            granted[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            scope.launch {
                deviceLocation.lastKnown()?.let { fix ->
                    viewerLat = fix.latitude
                    viewerLng = fix.longitude
                    viewModel.updateViewerLocation(fix.latitude, fix.longitude)
                }
            }
        }
    }

    LaunchedEffect(currentUserId) {
        val needed = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            needed += Manifest.permission.ACCESS_FINE_LOCATION
            needed += Manifest.permission.ACCESS_COARSE_LOCATION
        } else {
            deviceLocation.lastKnown()?.let { fix ->
                viewerLat = fix.latitude
                viewerLng = fix.longitude
                viewModel.updateViewerLocation(fix.latitude, fix.longitude)
            }
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            needed += Manifest.permission.POST_NOTIFICATIONS
        }
        if (needed.isNotEmpty()) {
            permissionLauncher.launch(needed.toTypedArray())
        }
        runCatching {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                viewModel.savePushToken(token)
            }
        }
    }

    LaunchedEffect(activeListingsState, alertsState, viewerLat, viewerLng) {
        val listings = activeListingsState as? com.example.data.model.UiState.Success ?: return@LaunchedEffect
        val alerts = alertsState as? com.example.data.model.UiState.Success ?: return@LaunchedEffect
        alertNotifier.onMarketChanged(listings.data, alerts.data, viewerLat, viewerLng, currentUserId)
    }

    val aiListingState by viewModel.aiListingState.collectAsStateWithLifecycle()
    val aiBackgroundState by viewModel.aiBackgroundState.collectAsStateWithLifecycle()
    val visualSearchState by viewModel.visualSearchState.collectAsStateWithLifecycle()
    val sellPrefill by viewModel.sellPrefill.collectAsStateWithLifecycle()
    val feedbackBanner by viewModel.feedbackBanner.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var impactInitialTab by remember { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedbackBanner) {
        val msg = feedbackBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        APP_DESTINATIONS.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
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
                    NavigationRail {
                        APP_DESTINATIONS.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("rail_${dest.route}")
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = "discover",
                    modifier = Modifier.weight(1f)
                ) {
                    composable("discover") {
                        DiscoverScreen(
                            currentUserId = currentUserId,
                            listingsState = activeListingsState,
                            wardrobeState = wardrobeState,
                            myListingsState = myListingsState,
                            alertsState = alertsState,
                            visualSearchState = visualSearchState,
                            buyerNeighborhood = (profileState as? com.example.data.model.UiState.Success)?.data?.neighborhood.orEmpty(),
                            viewerLat = viewerLat,
                            viewerLng = viewerLng,
                            isBusy = isBusy,
                            onRunVisualSearch = viewModel::runVisualThriftSearch,
                            onClearVisualSearch = viewModel::clearVisualSearch,
                            onNavigateToSell = { navigateToTab("sell") },
                            onNavigateToAlerts = {
                                impactInitialTab = 2
                                navigateToTab("impact")
                            },
                            onPlaceEscrowOrder = { listing, bundled, method, info, payment, shipFrom, shipTo, done ->
                                viewModel.placeEscrowOrder(listing, bundled, method, info, payment, shipFrom, shipTo, done)
                            },
                            onProposeSwap = { target, offered, done ->
                                viewModel.proposeSwap(target, offered, done)
                            },
                            onToggleBump = viewModel::toggleBump,
                            onMarkSold = viewModel::markListingSold,
                            onDeleteListing = viewModel::deleteListing
                        )
                    }

                    composable("sell") {
                        SellAiScreen(
                            prefill = sellPrefill,
                            aiListingState = aiListingState,
                            aiBackgroundState = aiBackgroundState,
                            isBusy = isBusy,
                            onAnalyzePhoto = viewModel::analyzePhotoForListing,
                            onCleanBackground = viewModel::cleanPhotoBackground,
                            onResetAi = viewModel::resetAiListing,
                            onPublishListing = { title, desc, cat, brand, color, cond, price, retail, co2, water, meetup, imgKey, aiVer, bumped, wardrobeId, photo, existingUrl ->
                                viewModel.publishListing(
                                    title = title,
                                    description = desc,
                                    category = cat,
                                    brand = brand,
                                    color = color,
                                    condition = cond,
                                    priceUsd = price,
                                    originalRetailUsd = retail,
                                    co2SavedKg = co2,
                                    waterSavedLiters = water,
                                    meetupSpot = meetup,
                                    imageKey = imgKey,
                                    aiVerified = aiVer,
                                    bumped = bumped,
                                    wardrobeItemId = wardrobeId,
                                    photo = photo,
                                    existingImageUrl = existingUrl,
                                    onPublished = {
                                        viewModel.resetAiListing()
                                        navigateToTab("discover")
                                    }
                                )
                            }
                        )
                    }

                    composable("wardrobe") {
                        WardrobeScreen(
                            wardrobeState = wardrobeState,
                            isBusy = isBusy,
                            onAddWardrobeItem = viewModel::addWardrobeItem,
                            onLogWear = viewModel::logWear,
                            onDeleteItem = viewModel::deleteWardrobeItem,
                            onListToMarketplace = { prefill ->
                                viewModel.setSellPrefill(prefill)
                                navigateToTab("sell")
                            }
                        )
                    }

                    composable("impact") {
                        ImpactOrdersScreen(
                            initialSection = impactInitialTab,
                            currentUserId = currentUserId,
                            profileState = profileState,
                            listingsState = myListingsState,
                            marketListingsState = activeListingsState,
                            ordersState = ordersState,
                            swapsState = swapsState,
                            alertsState = alertsState,
                            ratingsState = ratingsState,
                            viewerLat = viewerLat,
                            viewerLng = viewerLng,
                            isBusy = isBusy,
                            onMarkShipped = viewModel::markOrderShipped,
                            onConfirmEscrow = viewModel::confirmEscrowOutcome,
                            onRateSeller = viewModel::rateSeller,
                            onUpdateSwap = viewModel::updateSwap,
                            onCreateAlert = viewModel::createDropAlert,
                            onToggleAlert = viewModel::toggleAlert,
                            onDeleteAlert = viewModel::deleteAlert
                        )
                    }

                    composable("profile") {
                        ProfileScreen(
                            currentUserId = currentUserId,
                            profileState = profileState,
                            myListingsState = myListingsState,
                            ratingsState = ratingsState,
                            isBusy = isBusy,
                            onSaveProfile = viewModel::updateProfile,
                            onSetSellerPro = viewModel::updateSellerPro,
                            onToggleBump = viewModel::toggleBump,
                            onDeleteListing = viewModel::deleteListing,
                            onSignOut = {
                                signOut(credentialManager = credentialManager, scope = scope)
                            }
                        )
                    }
                }
            }
        }
    }
}
