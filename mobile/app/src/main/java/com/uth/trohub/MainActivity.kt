package com.uth.trohub

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.uth.trohub.data.local.TokenManager
import com.uth.trohub.navigation.AppRoute
import com.uth.trohub.navigation.BottomNavItem
import com.uth.trohub.ui.components.AppBottomBar
import com.uth.trohub.ui.components.AppTopBar
import com.uth.trohub.ui.screens.auth.LoginScreen
import com.uth.trohub.ui.screens.auth.RegisterScreen
import com.uth.trohub.ui.screens.home.HomeScreen
import com.uth.trohub.ui.screens.invoices.InvoiceListScreen
import com.uth.trohub.ui.screens.meters.MeterReadingScreen
import com.uth.trohub.ui.screens.reports.RevenueReportScreen
import com.uth.trohub.ui.screens.rooms.RoomListScreen
import com.uth.trohub.ui.screens.settings.SettingsScreen
import com.uth.trohub.ui.screens.tenants.TenantListScreen
import com.uth.trohub.ui.theme.TroHubTheme

class MainActivity : ComponentActivity() {
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLink(intent)
    }

    private fun handleDeepLink(intent: android.content.Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "trohub" && data.host == "payment-result") {
            val status = data.getQueryParameter("status")
            if (status == "success") {
                Toast.makeText(this, "🎉 Nhận kết quả: Thanh toán VNPay thành công!", Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        TokenManager.init(this)
        handleDeepLink(intent)
        enableEdgeToEdge()

        setContent {
            TroHubTheme {
                val navController = rememberNavController()
                val context = LocalContext.current

                // Lấy route hiện tại để đổi tiêu đề TopBar tương ứng
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route
                val topBarTitle = when (currentRoute) {
                    BottomNavItem.Home.route -> "Trang Chủ"
                    BottomNavItem.Room.route -> "Danh Sách Phòng"
                    BottomNavItem.Tenant.route -> "Khách Thuê"
                    BottomNavItem.Invoice.route -> "Thu Tiền & Hóa Đơn"
                    BottomNavItem.Settings.route -> "Cài Đặt"
                    else -> "Trọ Hub"
                }
                val showMainNavigation = currentRoute in setOf(
                    BottomNavItem.Home.route,
                    BottomNavItem.Room.route,
                    BottomNavItem.Tenant.route,
                    BottomNavItem.Invoice.route,
                    BottomNavItem.Settings.route
                )

                Scaffold(
                    topBar = {
                        if (showMainNavigation) AppTopBar(title = topBarTitle)
                    },
                    bottomBar = {
                        if (showMainNavigation) AppBottomBar(navController = navController)
                    }
                ) { innerPadding ->
                    Surface(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        val initialDestination = if (TokenManager.isLoggedIn()) {
                            if (TokenManager.getUserMode() == TokenManager.MODE_LANDLORD) {
                                BottomNavItem.Home.route
                            } else {
                                AppRoute.TenantPortal
                            }
                        } else if (!TokenManager.isOnboardingCompleted()) {
                            AppRoute.Onboarding
                        } else {
                            AppRoute.Login
                        }

                        // Khai báo các màn hình
                        NavHost(
                            navController = navController,
                            startDestination = initialDestination
                        ) {
                            composable(AppRoute.Onboarding) {
                                com.uth.trohub.ui.screens.onboarding.OnboardingScreen(
                                    onFinished = {
                                        navController.navigate(AppRoute.Login) {
                                            popUpTo(AppRoute.Onboarding) { inclusive = true }
                                        }
                                    }
                                )
                            }
                            composable(AppRoute.Login) {
                                LoginScreen(
                                    onLoginSuccess = { token ->
                                        TokenManager.saveToken(token)
                                        val destination = if (TokenManager.getUserMode() == TokenManager.MODE_LANDLORD) {
                                            BottomNavItem.Home.route
                                        } else {
                                            AppRoute.TenantPortal
                                        }
                                        navController.navigate(destination) {
                                            popUpTo(0) { inclusive = true }
                                        }
                                    },
                                    onNavigateToRegister = {
                                        navController.navigate(AppRoute.Register)
                                    }
                                )
                            }
                            composable(AppRoute.Register) {
                                RegisterScreen(
                                    onRegisterSuccess = {
                                        navController.popBackStack()
                                    },
                                    onNavigateBack = {
                                        navController.popBackStack()
                                    }
                                )
                            }
                            composable(BottomNavItem.Home.route) {
                                HomeScreen(
                                    onOpenRooms = { navController.navigate(BottomNavItem.Room.route) },
                                    onOpenTenants = { navController.navigate(BottomNavItem.Tenant.route) },
                                    onOpenMeterReading = { navController.navigate(AppRoute.MeterReading) },
                                    onOpenRevenueReport = { navController.navigate(AppRoute.RevenueReport) },
                                    onOpenInvoices = { navController.navigate(BottomNavItem.Invoice.route) },
                                    onOpenSettings = { navController.navigate(BottomNavItem.Settings.route) }
                                )
                            }
                            composable(BottomNavItem.Room.route) {
                                RoomListScreen(
                                    onOpenMeterReading = { navController.navigate(AppRoute.MeterReading) },
                                    onOpenInvoices = { navController.navigate(BottomNavItem.Invoice.route) }
                                )
                            }
                            composable(BottomNavItem.Tenant.route) {
                                TenantListScreen()
                            }
                            composable(BottomNavItem.Invoice.route) {
                                InvoiceListScreen()
                            }
                            composable(BottomNavItem.Settings.route) {
                                SettingsScreen(
                                    onLogout = {
                                        TokenManager.clearToken()
                                        navController.navigate(AppRoute.Login) {
                                            popUpTo(0) { inclusive = true }
                                        }
                                    },
                                    onSwitchToTenant = {
                                        TokenManager.setUserMode(TokenManager.MODE_TENANT)
                                        navController.navigate(AppRoute.TenantPortal) {
                                            popUpTo(0) { inclusive = true }
                                        }
                                    }
                                )
                            }
                            composable(AppRoute.TenantPortal) {
                                com.uth.trohub.ui.screens.tenantportal.TenantPortalScreen(
                                    onSwitchToLandlord = {
                                        TokenManager.setUserMode(TokenManager.MODE_LANDLORD)
                                        navController.navigate(BottomNavItem.Home.route) {
                                            popUpTo(0) { inclusive = true }
                                        }
                                    },
                                    onLogout = {
                                        TokenManager.clearToken()
                                        navController.navigate(AppRoute.Login) {
                                            popUpTo(0) { inclusive = true }
                                        }
                                    }
                                )
                            }
                            composable(AppRoute.MeterReading) {
                                MeterReadingScreen(
                                    onBackClick = { navController.popBackStack() },
                                    onSaveAndNext = { navController.popBackStack() },
                                    onSkip = { navController.popBackStack() }
                                )
                            }
                            composable(AppRoute.RevenueReport) {
                                RevenueReportScreen(
                                    onBackClick = { navController.popBackStack() },
                                    onOpenInvoices = { navController.navigate(BottomNavItem.Invoice.route) },
                                    onExportReport = {
                                        Toast.makeText(context, "Đang chuẩn bị báo cáo", Toast.LENGTH_SHORT).show()
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
