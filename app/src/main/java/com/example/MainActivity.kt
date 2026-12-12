package com.example

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.TradeLedgerRepository
import com.example.ui.TradeLedgerViewModel
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CatalogScreen
import com.example.ui.screens.CreateInvoiceScreen
import com.example.ui.screens.DailyReportsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.InvoiceDetailScreen
import com.example.ui.screens.InvoicesScreen
import com.example.ui.screens.ShopAccessLockScreen
import com.example.ui.screens.ShopSettingsScreen
import com.example.ui.screens.StaffSalaryScreen
import com.example.ui.screens.signOutShop
import com.example.ui.theme.TradeLedgerTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch

object Routes {
    const val SALES = "sales"
    const val INVOICES = "invoices"
    const val REPORTS = "reports"
    const val CATALOG = "catalog"
    const val STAFF = "staff"
    const val INVOICE_CREATE = "invoice_create"
    const val INVOICE_DETAIL = "invoice_detail/{invoiceId}"
    const val SETTINGS = "settings"

    fun invoiceDetail(id: String): String = "invoice_detail/${Uri.encode(id)}"
}

private data class NavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val primaryTabs = listOf(
    NavTab(Routes.SALES, "Sales", Icons.Rounded.Storefront, Icons.Outlined.Storefront),
    NavTab(Routes.INVOICES, "Invoices", Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong),
    NavTab(Routes.REPORTS, "Reports", Icons.Rounded.Assessment, Icons.Outlined.Assessment),
    NavTab(Routes.CATALOG, "Catalog", Icons.Rounded.Inventory2, Icons.Outlined.Inventory2),
    NavTab(Routes.STAFF, "Salary", Icons.Rounded.Groups, Icons.Outlined.Groups)
)

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TradeLedgerTheme {
                TradeLedgerApp()
            }
        }
    }
}

@Composable
fun TradeLedgerApp(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null || user.uid.isBlank()) {
        AuthScreen(
            onAuthSuccess = { /* AuthStateListener drives navigation */ }
        )
    } else {
        key(user.uid) {
            AuthenticatedTradeLedgerApp(
                shopId = user.uid,
                ownerEmail = user.email.orEmpty()
            )
        }
    }
}

@Composable
private fun AuthenticatedTradeLedgerApp(
    shopId: String,
    ownerEmail: String
) {
    val viewModel: TradeLedgerViewModel = viewModel(
        key = shopId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val firestore = FirebaseFirestore.getInstance(databaseId)
                TradeLedgerViewModel(
                    repository = TradeLedgerRepository(
                        db = firestore,
                        shopId = shopId,
                        ownerEmail = ownerEmail
                    ),
                    shopId = shopId
                )
            }
        }
    )

    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val scope = rememberCoroutineScope()

    val shopProfile by viewModel.shopProfile.collectAsStateWithLifecycle()
    val isShopLoaded by viewModel.isShopLoaded.collectAsStateWithLifecycle()
    val isPinUnlocked by viewModel.isPinUnlocked.collectAsStateWithLifecycle()
    val syncError by viewModel.syncError.collectAsStateWithLifecycle()

    val performSignOut: () -> Unit = {
        signOutShop(
            credentialManager = credentialManager,
            scope = scope
        )
    }

    if (!isShopLoaded) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
        return
    }

    if (shopProfile.hasAccessPin && !isPinUnlocked) {
        ShopAccessLockScreen(
            shopProfile = shopProfile,
            ownerEmail = ownerEmail,
            onUnlock = { pin -> viewModel.verifyAndUnlockPin(pin) },
            onSignOut = performSignOut
        )
        return
    }

    val catalogItems by viewModel.catalogItems.collectAsStateWithLifecycle()
    val invoices by viewModel.invoices.collectAsStateWithLifecycle()
    val dailyReport by viewModel.dailyReport.collectAsStateWithLifecycle()
    val staffSalaryState by viewModel.staffSalaryState.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showPrimaryNav = currentRoute in primaryTabs.map { it.route }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(syncError) {
        val msg = syncError ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearError()
    }

    val navigateToTab: (String) -> Unit = { route ->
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
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (showPrimaryNav && !useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        primaryTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        maxLines = 1,
                                        softWrap = false,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                modifier = Modifier.testTag("nav_tab_${tab.route}")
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
                if (showPrimaryNav && useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        primaryTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = Routes.SALES,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp)
                    ) {
                        composable(Routes.SALES) {
                            DashboardScreen(
                                shopProfile = shopProfile,
                                todayReport = dailyReport,
                                invoices = invoices,
                                onNewInvoice = { navController.navigate(Routes.INVOICE_CREATE) },
                                onOpenInvoice = { id -> navController.navigate(Routes.invoiceDetail(id)) },
                                onOpenReports = { navigateToTab(Routes.REPORTS) },
                                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                                onRecordPayment = { invId, amt, method, channel, ref ->
                                    viewModel.recordPayment(invId, amt, method, channel, ref) {
                                        scope.launch { snackbarHostState.showSnackbar("Payment recorded") }
                                    }
                                }
                            )
                        }

                        composable(Routes.INVOICES) {
                            InvoicesScreen(
                                shopProfile = shopProfile,
                                invoices = invoices,
                                onNewInvoice = { navController.navigate(Routes.INVOICE_CREATE) },
                                onOpenInvoice = { id -> navController.navigate(Routes.invoiceDetail(id)) },
                                onRecordPayment = { invId, amt, method, channel, ref ->
                                    viewModel.recordPayment(invId, amt, method, channel, ref) {
                                        scope.launch { snackbarHostState.showSnackbar("Payment recorded") }
                                    }
                                }
                            )
                        }

                        composable(Routes.REPORTS) {
                            DailyReportsScreen(
                                shopProfile = shopProfile,
                                report = dailyReport,
                                onStepDay = { delta -> viewModel.stepReportDay(delta) },
                                onSelectDay = { dayKey -> viewModel.selectReportDay(dayKey) },
                                onOpenInvoice = { id -> navController.navigate(Routes.invoiceDetail(id)) }
                            )
                        }

                        composable(Routes.CATALOG) {
                            CatalogScreen(
                                shopProfile = shopProfile,
                                catalogItems = catalogItems,
                                onSaveItem = { item ->
                                    viewModel.saveCatalogItem(item) {
                                        scope.launch { snackbarHostState.showSnackbar("Catalog updated") }
                                    }
                                },
                                onDeleteItem = { id -> viewModel.deleteCatalogItem(id) }
                            )
                        }

                        composable(Routes.STAFF) {
                            StaffSalaryScreen(
                                shopProfile = shopProfile,
                                salaryState = staffSalaryState,
                                onSaveStaff = { staff ->
                                    viewModel.saveStaffMember(staff) {
                                        scope.launch { snackbarHostState.showSnackbar("Staff saved") }
                                    }
                                },
                                onDeleteStaff = { staffId ->
                                    viewModel.deleteStaffMember(staffId) {
                                        scope.launch { snackbarHostState.showSnackbar("Staff removed") }
                                    }
                                },
                                onRecordSalaryPayment = { staffId, amount, mode, note ->
                                    viewModel.recordStaffSalaryPayment(staffId, amount, mode, note) {
                                        scope.launch { snackbarHostState.showSnackbar("Salary payment recorded ($mode)") }
                                    }
                                },
                                onDeleteSalaryPayment = { paymentId ->
                                    viewModel.deleteStaffSalaryPayment(paymentId)
                                }
                            )
                        }

                        composable(Routes.INVOICE_CREATE) {
                            CreateInvoiceScreen(
                                shopProfile = shopProfile,
                                catalogItems = catalogItems,
                                onBack = { navController.popBackStack() },
                                onCreateInvoice = { input ->
                                    viewModel.createInvoice(input) { createdId ->
                                        navController.navigate(Routes.invoiceDetail(createdId)) {
                                            popUpTo(Routes.INVOICE_CREATE) { inclusive = true }
                                        }
                                        scope.launch { snackbarHostState.showSnackbar("Invoice issued") }
                                    }
                                }
                            )
                        }

                        composable(
                            route = Routes.INVOICE_DETAIL,
                            arguments = listOf(navArgument("invoiceId") { type = NavType.StringType })
                        ) { entry ->
                            val invoiceId = Uri.decode(entry.arguments?.getString("invoiceId").orEmpty())
                            val details by viewModel.observeInvoice(invoiceId)
                                .collectAsStateWithLifecycle(initialValue = null)
                            InvoiceDetailScreen(
                                details = details,
                                shopProfile = shopProfile,
                                onBack = { navController.popBackStack() },
                                onRecordPayment = { amt, method, channel, ref ->
                                    viewModel.recordPayment(invoiceId, amt, method, channel, ref) {
                                        scope.launch { snackbarHostState.showSnackbar("Payment recorded") }
                                    }
                                },
                                onUpdateCustomization = { title, theme, notes, showPhone, showTax ->
                                    viewModel.updateInvoiceCustomization(
                                        invoiceId = invoiceId,
                                        headerTitle = title,
                                        accentTheme = theme,
                                        notes = notes,
                                        showBusinessPhone = showPhone,
                                        showTaxId = showTax
                                    ) {
                                        scope.launch { snackbarHostState.showSnackbar("Invoice layout updated") }
                                    }
                                },
                                onDeleteInvoice = {
                                    viewModel.deleteInvoice(invoiceId) {
                                        navController.popBackStack()
                                    }
                                },
                                onFeedbackMessage = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            )
                        }

                        composable(Routes.SETTINGS) {
                            ShopSettingsScreen(
                                shopProfile = shopProfile,
                                ownerEmail = ownerEmail,
                                onBack = { navController.popBackStack() },
                                onSaveProfile = { updated ->
                                    viewModel.saveShopProfile(updated) {
                                        navController.popBackStack()
                                        scope.launch { snackbarHostState.showSnackbar("Shop profile saved") }
                                    }
                                },
                                onSetAccessPin = { pin ->
                                    viewModel.setShopAccessPin(pin) { ok ->
                                        if (ok) {
                                            scope.launch { snackbarHostState.showSnackbar("Shop Access Code saved") }
                                        }
                                    }
                                },
                                onClearAccessPin = {
                                    viewModel.clearShopAccessPin { ok ->
                                        if (ok) {
                                            scope.launch { snackbarHostState.showSnackbar("Shop Access Code removed") }
                                        }
                                    }
                                },
                                onLockShopNow = {
                                    viewModel.lockShopNow()
                                },
                                onSignOut = performSignOut,
                                onGenerateBackupJson = { viewModel.generateBackupJson() },
                                onGenerateSalesCsv = { viewModel.generateSalesCsv() },
                                onGenerateStaffSalaryCsv = { viewModel.generateStaffSalaryCsv() },
                                onRestoreBackup = { backup, onDone ->
                                    viewModel.restoreFromBackup(backup, onDone)
                                },
                                onFeedbackMessage = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
