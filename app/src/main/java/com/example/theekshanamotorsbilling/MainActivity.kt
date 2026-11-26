package com.example.theekshanamotorsbilling

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.theekshanamotorsbilling.model.Bill
import com.example.theekshanamotorsbilling.ui.*
import com.example.theekshanamotorsbilling.viewmodel.GarageViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = ActionBlue,
                    background = BgWhite,
                    surface = BgWhite,
                    onBackground = TextBlack,
                    onSurface = TextBlack
                )
            ) {
                TheekshanaMotorsApp()
            }
        }
    }
}

@Composable
fun TheekshanaMotorsApp(viewModel: GarageViewModel = viewModel()) {
    val context = LocalContext.current
    val toastMessage by viewModel.toastMessage.collectAsState()
    val allBills by viewModel.bills.collectAsState()

    // Live count of unpaid / credit bills for the bottom bar badge
    val unpaidCount = remember(allBills) {
        allBills.count { it.paymentStatus.equals("UNPAID", ignoreCase = true) }
    }

    val permissionsToRequest = remember {
        buildList {
            add(Manifest.permission.CALL_PHONE)
            add(Manifest.permission.SEND_SMS)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_CONNECT)
                add(Manifest.permission.BLUETOOTH_SCAN)
            }
        }.toTypedArray()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    LaunchedEffect(Unit) {
        permissionLauncher.launch(permissionsToRequest)
    }

    LaunchedEffect(toastMessage) {
        toastMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearToast()
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Jobs, 1 = Quotations, 2 = Bills, 3 = Credits
    var showNewIntake by remember { mutableStateOf(false) }
    var showCounterSale by remember { mutableStateOf(false) }
    var showPartsCatalog by remember { mutableStateOf(false) }
    var historyBikeNumber by remember { mutableStateOf<String?>(null) }
    var activeJobId by remember { mutableStateOf<String?>(null) }
    var activeBill by remember { mutableStateOf<Bill?>(null) }

    val hasActiveSubScreen = activeBill != null ||
            showPartsCatalog ||
            historyBikeNumber != null ||
            activeJobId != null ||
            showNewIntake ||
            showCounterSale

    BackHandler(enabled = hasActiveSubScreen) {
        when {
            activeBill != null -> activeBill = null
            showPartsCatalog -> showPartsCatalog = false
            historyBikeNumber != null -> historyBikeNumber = null
            activeJobId != null -> activeJobId = null
            showNewIntake -> showNewIntake = false
            showCounterSale -> showCounterSale = false
        }
    }

    when {
        activeBill != null -> {
            BillReceiptScreen(
                bill = activeBill!!,
                viewModel = viewModel,
                onBack = { activeBill = null },
                onDone = {
                    activeBill = null
                    activeJobId = null
                    showCounterSale = false
                    showPartsCatalog = false
                    historyBikeNumber = null
                    selectedTab = 0
                }
            )
        }
        showPartsCatalog -> {
            PartsCatalogScreen(
                viewModel = viewModel,
                onBack = { showPartsCatalog = false }
            )
        }
        historyBikeNumber != null -> {
            BikeHistoryScreen(
                viewModel = viewModel,
                initialBikeNumber = historyBikeNumber!!,
                onBack = { historyBikeNumber = null },
                onSelectBill = { bill -> activeBill = bill }
            )
        }
        activeJobId != null -> {
            JobDetailScreen(
                jobId = activeJobId!!,
                viewModel = viewModel,
                onBack = { activeJobId = null },
                onProceedToBill = { generatedBill ->
                    activeJobId = null
                    activeBill = generatedBill
                }
            )
        }
        showNewIntake -> {
            NewBikeIntakeScreen(
                viewModel = viewModel,
                onBack = { showNewIntake = false },
                onJobCreated = { newId ->
                    showNewIntake = false
                    activeJobId = newId
                },
                onViewBikeHistory = { bikeNo ->
                    showNewIntake = false
                    historyBikeNumber = bikeNo
                }
            )
        }
        showCounterSale -> {
            CounterSaleScreen(
                viewModel = viewModel,
                onBack = { showCounterSale = false },
                onProceedToBill = { generatedBill ->
                    showCounterSale = false
                    activeBill = generatedBill
                }
            )
        }
        else -> {
            Scaffold(
                containerColor = BgWhite,
                bottomBar = {
                    NavigationBar(containerColor = CardGray) {
                        NavigationBarItem(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            icon = { Icon(Icons.Default.Build, contentDescription = "Jobs") },
                            label = { Text("Jobs", fontWeight = FontWeight.Bold, fontSize = 11.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = ActionBlue,
                                selectedTextColor = ActionBlue,
                                indicatorColor = Color.Transparent
                            )
                        )
                        NavigationBarItem(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            icon = { Icon(Icons.Default.Description, contentDescription = "Quotations") },
                            label = { Text("Quotations", fontWeight = FontWeight.Bold, fontSize = 11.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = ActionBlue,
                                selectedTextColor = ActionBlue,
                                indicatorColor = Color.Transparent
                            )
                        )
                        NavigationBarItem(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            icon = { Icon(Icons.Default.ReceiptLong, contentDescription = "Bills") },
                            label = { Text("Bills", fontWeight = FontWeight.Bold, fontSize = 11.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = ActionBlue,
                                selectedTextColor = ActionBlue,
                                indicatorColor = Color.Transparent
                            )
                        )
                        NavigationBarItem(
                            selected = selectedTab == 3,
                            onClick = { selectedTab = 3 },
                            icon = {
                                BadgedBox(
                                    badge = {
                                        if (unpaidCount > 0) {
                                            Badge(
                                                containerColor = Color(0xFFDC2626),
                                                contentColor = Color.White
                                            ) {
                                                Text(
                                                    text = "$unpaidCount",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 11.sp
                                                )
                                            }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AccountBalanceWallet,
                                        contentDescription = "Credits"
                                    )
                                }
                            },
                            label = { Text("Credits", fontWeight = FontWeight.Bold, fontSize = 11.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = ActionBlue,
                                selectedTextColor = ActionBlue,
                                indicatorColor = Color.Transparent
                            )
                        )
                    }
                }
            ) { innerPadding ->
                Box(modifier = Modifier.padding(innerPadding)) {
                    when (selectedTab) {
                        0 -> DashboardScreen(
                            viewModel = viewModel,
                            onNewBikeClick = { showNewIntake = true },
                            onCounterSaleClick = { showCounterSale = true },
                            onBikeHistoryClick = { historyBikeNumber = "" },
                            onCreditBillsClick = { selectedTab = 3 },
                            onPartsCatalogClick = { showPartsCatalog = true },
                            onOpenJobClick = { id -> activeJobId = id }
                        )
                        1 -> QuotationsScreen(
                            viewModel = viewModel,
                            onJobConverted = { selectedTab = 0 }
                        )
                        2 -> BillHistoryScreen(
                            viewModel = viewModel,
                            onSelectBill = { bill -> activeBill = bill }
                        )
                        3 -> CreditBillsScreen(
                            viewModel = viewModel,
                            showBackButton = false,
                            onBack = { selectedTab = 0 },
                            onSelectBill = { bill -> activeBill = bill }
                        )
                    }
                }
            }
        }
    }
}