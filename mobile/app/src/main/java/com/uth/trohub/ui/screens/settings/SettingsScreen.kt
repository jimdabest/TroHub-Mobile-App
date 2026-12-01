package com.uth.trohub.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uth.trohub.data.model.MemberResponse
import com.uth.trohub.data.model.ServicePriceResponse
import com.uth.trohub.ui.components.StatusChip
import com.uth.trohub.ui.theme.*
import java.text.NumberFormat
import java.util.Locale

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel = viewModel(),
    onLogout: () -> Unit = {},
    onSwitchToTenant: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showEditPropertyDialog by remember { mutableStateOf(false) }
    var showAddMemberDialog by remember { mutableStateOf(false) }
    var showAddServiceDialog by remember { mutableStateOf(false) }
    var editingServicePrice by remember { mutableStateOf<ServicePriceResponse?>(null) }
    var deletingServicePrice by remember { mutableStateOf<ServicePriceResponse?>(null) }

    LaunchedEffect(uiState.isLoggedOut) {
        if (uiState.isLoggedOut) {
            onLogout()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundGray)
            .padding(horizontal = 16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(modifier = Modifier.height(8.dp))

        if (uiState.isLoading) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = PrimaryGreen)
            }
        }

        if (uiState.errorMessage != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = AlertBackground),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = uiState.errorMessage ?: "",
                        color = AlertRed,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { viewModel.clearMessages() }) {
                        Text("Đóng", color = AlertRed)
                    }
                }
            }
        }

        if (uiState.successMessage != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = White),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = uiState.successMessage ?: "",
                        color = PrimaryGreen,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { viewModel.clearMessages() }) {
                        Text("Đóng", color = PrimaryGreen)
                    }
                }
            }
        }

        if (uiState.isLoading && uiState.userProfile == null && uiState.activeProperty == null) {
            com.uth.trohub.ui.components.SkeletonListCard()
            com.uth.trohub.ui.components.SkeletonSummaryCard()
            com.uth.trohub.ui.components.SkeletonListCard()
        } else {
        // --- Mục 0: Thông tin tài khoản người dùng ---
        Card(
            colors = CardDefaults.cardColors(containerColor = White),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(44.dp).background(LightMint, RoundedCornerShape(22.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Person, contentDescription = null, tint = PrimaryGreen)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = uiState.userProfile?.fullName ?: uiState.userProfile?.username ?: "Người dùng",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = "@${uiState.userProfile?.username ?: "..."} • Vai trò: ${uiState.userProfile?.role ?: "USER"}",
                            fontSize = 12.sp,
                            color = TextSecondary
                        )
                    }
                    IconButton(onClick = { showEditProfileDialog = true }) {
                        Icon(Icons.Default.Edit, contentDescription = "Chỉnh sửa thông tin", tint = PrimaryGreen)
                    }
                }

                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = LightMint)
                Spacer(Modifier.height(8.dp))

                Text("Số điện thoại: ${uiState.userProfile?.phone ?: "Chưa cập nhật"}", fontSize = 13.sp, color = TextSecondary)
                Text("Email: ${uiState.userProfile?.email ?: "Chưa cập nhật"}", fontSize = 13.sp, color = TextSecondary)
            }
        }

        // --- Mục 1: Thông tin Nhà Trọ & Tài khoản nhận tiền VietQR ---
        Card(
            colors = CardDefaults.cardColors(containerColor = White),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(36.dp).background(LightMint, RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Apartment, contentDescription = null, tint = PrimaryGreen, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = uiState.activeProperty?.name ?: "Chưa chọn nhà trọ",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = "Vai trò: ${uiState.activeProperty?.myRole ?: "N/A"}",
                            fontSize = 11.sp,
                            color = TextSecondary
                        )
                    }
                    IconButton(onClick = { showEditPropertyDialog = true }) {
                        Icon(Icons.Default.Edit, contentDescription = "Sửa thông tin trọ", tint = PrimaryGreen)
                    }
                }

                Spacer(Modifier.height(4.dp))
                HorizontalDivider(color = LightMint)
                Spacer(Modifier.height(4.dp))

                Text("📍 Địa chỉ: ${uiState.activeProperty?.address ?: "Chưa cập nhật"}", fontSize = 13.sp, color = TextSecondary)
                if (!uiState.activeProperty?.description.isNullOrBlank()) {
                    Text("📝 Mô tả: ${uiState.activeProperty?.description}", fontSize = 12.sp, color = TextSecondary)
                }

                Spacer(Modifier.height(4.dp))
                Text("🏦 Tài khoản nhận tiền (VietQR):", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                Text("• Ngân hàng: ${uiState.bankName.ifEmpty { "Chưa cập nhật" }}", fontSize = 13.sp, color = TextSecondary)
                Text("• Số tài khoản: ${uiState.bankAccount.ifEmpty { "Chưa cập nhật" }}", fontSize = 13.sp, color = TextSecondary)
                Text("• Chủ tài khoản: ${uiState.bankAccountHolder.ifEmpty { "Chưa cập nhật" }}", fontSize = 13.sp, color = TextSecondary)
            }
        }

        // --- Mục 2: Thành viên cùng Quản lý trọ (Members) ---
        Card(
            colors = CardDefaults.cardColors(containerColor = White),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(36.dp).background(LightMint, RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Group, contentDescription = null, tint = PrimaryGreen, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Thành viên quản lý trọ", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                        Text("${uiState.members.size} người tham gia", fontSize = 11.sp, color = TextSecondary)
                    }
                    Button(
                        onClick = { showAddMemberDialog = true },
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Default.PersonAdd, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Thêm", fontSize = 12.sp)
                    }
                }

                Spacer(Modifier.height(4.dp))
                HorizontalDivider(color = LightMint)
                Spacer(Modifier.height(4.dp))

                if (uiState.members.isEmpty()) {
                    Text("Chưa có thành viên nào khác trong trọ.", fontSize = 12.sp, color = TextSecondary)
                } else {
                    uiState.members.forEach { member ->
                        MemberRow(
                            member = member,
                            canRemove = uiState.isOwner && member.role != "OWNER",
                            onRemove = { viewModel.removeMember(member.userId) }
                        )
                    }
                }
            }
        }

        // --- Mục 3: Biểu giá & Dịch vụ của nhà trọ ---
        Card(
            colors = CardDefaults.cardColors(containerColor = White),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, BorderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "Bảng Giá Dịch Vụ Áp Dụng",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (uiState.servicePrices.isNotEmpty()) {
                                StatusChip(
                                    text = "${uiState.servicePrices.size} dịch vụ",
                                    backgroundColor = LightMint,
                                    textColor = PrimaryGreen
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(
                                text = "Tự động tính vào hóa đơn",
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        }
                    }

                    Button(
                        onClick = { showAddServiceDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp), tint = White)
                        Spacer(Modifier.width(4.dp))
                        Text("Thêm", color = White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                Spacer(Modifier.height(14.dp))

                if (uiState.servicePrices.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(BackgroundGray, RoundedCornerShape(12.dp))
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("🏷️", fontSize = 28.sp)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Chưa có biểu giá dịch vụ nào cho nhà trọ này",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = TextPrimary
                            )
                            Text(
                                text = "Nhấn nút '+ Thêm' phía trên để cài đặt đơn giá điện, nước, wifi...",
                                fontSize = 11.sp,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    val formatter = NumberFormat.getCurrencyInstance(Locale("vi", "VN"))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        uiState.servicePrices.forEach { service ->
                            ServicePriceRow(
                                service = service,
                                formatter = formatter,
                                onEdit = { editingServicePrice = service },
                                onDelete = { deletingServicePrice = service }
                            )
                        }
                    }
                }
            }
        }

        // --- Mục Chuyển đổi sang Cổng Khách Thuê ---
        Card(
            colors = CardDefaults.cardColors(containerColor = White),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().clickable(onClick = onSwitchToTenant)
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(40.dp).background(LightMint, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Person, contentDescription = null, tint = PrimaryGreen)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Cổng Khách Thuê (Xem phòng & hóa đơn)", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextPrimary)
                    Text("Nhập mã mời hoặc xem các khoản tiền phòng cần đóng", fontSize = 11.sp, color = TextSecondary)
                }
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = PrimaryGreen, modifier = Modifier.size(18.dp))
            }
        }

        // --- Mục 4: Bảo mật & Hệ thống ---
        Card(
            colors = CardDefaults.cardColors(containerColor = White),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Bảo mật & Trạng thái", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Đồng bộ dữ liệu Backend", color = TextPrimary, fontSize = 14.sp)
                    StatusChip("Đang kết nối", LightMint, PrimaryGreen)
                }
            }
        }
        }

        // --- Nút Đăng Xuất ---
        Button(
            onClick = { viewModel.logout() },
            colors = ButtonDefaults.buttonColors(containerColor = AlertBackground, contentColor = AlertRed),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = AlertRed)
            Spacer(Modifier.width(8.dp))
            Text("Đăng xuất tài khoản", fontWeight = FontWeight.Bold)
        }

        Spacer(modifier = Modifier.height(32.dp))
    }

    if (showEditProfileDialog) {
        EditProfileDialog(
            currentName = uiState.userProfile?.fullName ?: "",
            currentPhone = uiState.userProfile?.phone ?: "",
            currentEmail = uiState.userProfile?.email ?: "",
            onDismiss = { showEditProfileDialog = false },
            onConfirm = { name, phone, email ->
                viewModel.updateProfile(name, phone, email)
                showEditProfileDialog = false
            }
        )
    }

    if (showEditPropertyDialog) {
        EditPropertyDialog(
            currentName = uiState.activeProperty?.name ?: "",
            currentAddress = uiState.activeProperty?.address ?: "",
            currentDesc = uiState.activeProperty?.description ?: "",
            currentBankName = uiState.bankName,
            currentBankAccount = uiState.bankAccount,
            currentBankHolder = uiState.bankAccountHolder,
            onDismiss = { showEditPropertyDialog = false },
            onConfirm = { name, addr, desc, bankName, bankAcc, bankHolder ->
                viewModel.updateProperty(name, addr, desc, bankName, bankAcc, bankHolder)
                showEditPropertyDialog = false
            }
        )
    }

    if (showAddMemberDialog) {
        AddMemberDialog(
            onDismiss = { showAddMemberDialog = false },
            onConfirm = { username ->
                viewModel.addMember(username)
                showAddMemberDialog = false
            }
        )
    }

    if (showAddServiceDialog || editingServicePrice != null) {
        val targetService = editingServicePrice
        ServicePriceFormDialog(
            service = targetService,
            onDismiss = {
                showAddServiceDialog = false
                editingServicePrice = null
            },
            onConfirm = { name, type, unit, price, active ->
                if (targetService != null) {
                    viewModel.updateServicePrice(targetService.id, name, type, unit, price, active)
                } else {
                    viewModel.addServicePrice(name, type, unit, price)
                }
                showAddServiceDialog = false
                editingServicePrice = null
            }
        )
    }

    if (deletingServicePrice != null) {
        val s = deletingServicePrice!!
        AlertDialog(
            onDismissRequest = { deletingServicePrice = null },
            title = { Text("Xác nhận xóa dịch vụ", fontWeight = FontWeight.Bold) },
            text = { Text("Bạn có chắc chắn muốn xóa biểu giá '${s.name}'? Thao tác này sẽ không áp dụng khoản phí này cho các hóa đơn mới.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteServicePrice(s.id)
                        deletingServicePrice = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AlertRed)
                ) {
                    Text("Xóa")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingServicePrice = null }) {
                    Text("Hủy")
                }
            }
        )
    }
}

@Composable
private fun MemberRow(
    member: MemberResponse,
    canRemove: Boolean,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(LightMint.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(34.dp).background(White, RoundedCornerShape(17.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = (member.fullName?.take(1) ?: member.username.take(1)).uppercase(),
                fontWeight = FontWeight.Bold,
                color = PrimaryGreen
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = member.fullName ?: member.username,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Text(
                text = "@${member.username}",
                fontSize = 11.sp,
                color = TextSecondary
            )
        }
        StatusChip(
            text = if (member.role == "OWNER") "Chủ trọ" else "Quản lý",
            backgroundColor = if (member.role == "OWNER") PrimaryGreen else LightMint,
            textColor = if (member.role == "OWNER") White else PrimaryGreen
        )
        if (canRemove) {
            IconButton(onClick = onRemove, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "Xóa", tint = AlertRed, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun ServicePriceRow(
    service: ServicePriceResponse,
    formatter: NumberFormat,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val formattedPrice = try {
        formatter.format(service.unitPrice)
    } catch (_: Exception) {
        "${service.unitPrice} đ"
    }

    val (typeEmoji, typeLabel, iconBg, iconTint) = when (service.type) {
        "ELECTRIC" -> listOf("⚡", "Điện công tơ", WarningBg, WarningAmber)
        "WATER" -> listOf("💧", "Nước đồng hồ", LightBlue, AccentBlue)
        "PER_PERSON" -> listOf("👥", "Theo đầu người", LightMint, PrimaryGreen)
        "FIXED" -> listOf("🏷️", "Cố định phòng", LightMint, PrimaryGreen)
        else -> listOf("✨", service.type, LightMint, PrimaryGreen)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = White),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, BorderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .background(iconBg as androidx.compose.ui.graphics.Color, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(typeEmoji as String, fontSize = 22.sp)
            }

            Spacer(Modifier.width(12.dp))

            Column(Modifier.weight(1f)) {
                Text(
                    text = service.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = formattedPrice,
                        fontSize = 14.sp,
                        color = PrimaryGreen,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = " / ${service.unit ?: "kỳ"}",
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                }
                Spacer(Modifier.height(4.dp))
                StatusChip(
                    text = "${typeEmoji} ${typeLabel}",
                    backgroundColor = (iconBg as androidx.compose.ui.graphics.Color).copy(alpha = 0.65f),
                    textColor = iconTint as androidx.compose.ui.graphics.Color
                )
            }

            Spacer(Modifier.width(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    onClick = onEdit,
                    shape = RoundedCornerShape(8.dp),
                    color = LightMint,
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = "Sửa",
                            tint = PrimaryGreen,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Surface(
                    onClick = onDelete,
                    shape = RoundedCornerShape(8.dp),
                    color = AlertBackground,
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = "Xóa",
                            tint = AlertRed,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditPropertyDialog(
    currentName: String,
    currentAddress: String,
    currentDesc: String,
    currentBankName: String,
    currentBankAccount: String,
    currentBankHolder: String,
    onDismiss: () -> Unit,
    onConfirm: (name: String, address: String?, desc: String?, bankName: String?, bankAcc: String?, bankHolder: String?) -> Unit
) {
    var name by remember { mutableStateOf(currentName) }
    var address by remember { mutableStateOf(currentAddress) }
    var desc by remember { mutableStateOf(currentDesc) }
    var bankName by remember { mutableStateOf(currentBankName) }
    var bankAcc by remember { mutableStateOf(currentBankAccount) }
    var bankHolder by remember { mutableStateOf(currentBankHolder) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sửa Thông Tin Nhà Trọ & Ngân Hàng", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Tên nhà trọ (*)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Địa chỉ") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Mô tả / Giới thiệu trọ") },
                    modifier = Modifier.fillMaxWidth()
                )
                HorizontalDivider()
                Text("Thông tin VietQR nhận tiền:", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                OutlinedTextField(
                    value = bankName,
                    onValueChange = { bankName = it },
                    label = { Text("Tên ngân hàng (VD: MB, VCB, ACB)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bankAcc,
                    onValueChange = { bankAcc = it },
                    label = { Text("Số tài khoản ngân hàng") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = bankHolder,
                    onValueChange = { bankHolder = it },
                    label = { Text("Tên chủ tài khoản") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onConfirm(name.trim(), address.trim().ifEmpty { null }, desc.trim().ifEmpty { null }, bankName.trim().ifEmpty { null }, bankAcc.trim().ifEmpty { null }, bankHolder.trim().ifEmpty { null })
                    }
                },
                enabled = name.isNotBlank()
            ) {
                Text("Lưu thay đổi")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy")
            }
        }
    )
}

@Composable
private fun AddMemberDialog(
    onDismiss: () -> Unit,
    onConfirm: (username: String) -> Unit
) {
    var username by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Thêm Người Quản Lý Trọ", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Nhập tên đăng nhập (username) của tài khoản bạn muốn cùng quản lý khu trọ này:",
                    fontSize = 13.sp,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Tên đăng nhập (*)") },
                    placeholder = { Text("VD: chutro02") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (username.isNotBlank()) {
                        onConfirm(username.trim())
                    }
                },
                enabled = username.isNotBlank()
            ) {
                Text("Thêm quản lý")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy")
            }
        }
    )
}

@Composable
private fun EditProfileDialog(
    currentName: String,
    currentPhone: String,
    currentEmail: String,
    onDismiss: () -> Unit,
    onConfirm: (name: String, phone: String?, email: String?) -> Unit
) {
    var name by remember { mutableStateOf(currentName) }
    var phone by remember { mutableStateOf(currentPhone) }
    var email by remember { mutableStateOf(currentEmail) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Chỉnh Sửa Thông Tin Cá Nhân", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Họ và tên (*)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Số điện thoại") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onConfirm(name.trim(), phone.trim(), email.trim())
                    }
                },
                enabled = name.isNotBlank()
            ) {
                Text("Lưu")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy")
            }
        }
    )
}

@Composable
private fun ServicePriceFormDialog(
    service: ServicePriceResponse? = null,
    onDismiss: () -> Unit,
    onConfirm: (name: String, type: String, unit: String?, price: Double, active: Boolean) -> Unit
) {
    val isEditing = service != null
    var name by remember { mutableStateOf(service?.name ?: "") }
    var selectedType by remember { mutableStateOf(service?.type ?: "ELECTRIC") }
    var unit by remember {
        mutableStateOf(service?.unit ?: when (selectedType) {
            "ELECTRIC" -> "kWh"
            "WATER" -> "m³"
            "PER_PERSON" -> "người/tháng"
            else -> "phòng/tháng"
        })
    }
    var priceStr by remember { mutableStateOf(service?.unitPrice?.toLong()?.toString() ?: "") }
    var active by remember { mutableStateOf(service?.active ?: true) }

    // Gợi ý dịch vụ phổ biến khi tạo mới
    val quickTemplates = listOf(
        Triple("⚡ Điện sinh hoạt", "ELECTRIC", "3500"),
        Triple("💧 Nước sinh hoạt", "WATER", "20000"),
        Triple("🗑️ Rác & vệ sinh", "PER_PERSON", "30000"),
        Triple("📶 Wifi Internet", "FIXED", "100000"),
        Triple("🛵 Gửi xe máy", "PER_PERSON", "100000"),
        Triple("🛗 Thang máy", "PER_PERSON", "50000")
    )

    val typeOptions = listOf(
        Triple("ELECTRIC", "⚡ Theo số điện", "kWh"),
        Triple("WATER", "💧 Theo khối nước", "m³"),
        Triple("PER_PERSON", "👥 Theo đầu người", "người/tháng"),
        Triple("FIXED", "🏷️ Cố định phòng", "phòng/tháng")
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (isEditing) "Sửa Biểu Giá: ${service!!.name}" else "Thêm Biểu Giá Dịch Vụ Mới",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!isEditing) {
                    Text("Gợi ý dịch vụ thông dụng:", fontSize = 11.sp, color = TextSecondary)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        quickTemplates.forEach { (tmplName, tmplType, tmplPrice) ->
                            Box(
                                modifier = Modifier
                                    .background(LightMint, RoundedCornerShape(14.dp))
                                    .clickable {
                                        name = tmplName.substring(2).trim()
                                        selectedType = tmplType
                                        priceStr = tmplPrice
                                        unit = when (tmplType) {
                                            "ELECTRIC" -> "kWh"
                                            "WATER" -> "m³"
                                            "PER_PERSON" -> "người/tháng"
                                            else -> "phòng/tháng"
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(tmplName, fontSize = 11.sp, color = PrimaryGreen, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Tên dịch vụ (*)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Cách tính phí dịch vụ (*):", fontSize = 12.sp, color = TextSecondary, fontWeight = FontWeight.SemiBold)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    typeOptions.chunked(2).forEach { rowOptions ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            rowOptions.forEach { (typeKey, typeLabel, defaultUnit) ->
                                val isSelected = selectedType == typeKey
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .background(
                                            if (isSelected) PrimaryGreen else LightMint,
                                            RoundedCornerShape(8.dp)
                                        )
                                        .clickable {
                                            selectedType = typeKey
                                            unit = defaultUnit
                                        }
                                        .padding(vertical = 8.dp, horizontal = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        typeLabel,
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (isSelected) White else PrimaryGreen
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = priceStr,
                    onValueChange = { priceStr = it },
                    label = { Text("Đơn giá (VNĐ) (*)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = unit,
                    onValueChange = { unit = it },
                    label = { Text("Đơn vị tính (VD: kWh, m³, người/tháng)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val priceVal = priceStr.toDoubleOrNull()
            Button(
                onClick = {
                    if (name.isNotBlank() && priceVal != null && priceVal >= 0) {
                        onConfirm(name.trim(), selectedType, unit.trim().ifEmpty { null }, priceVal, active)
                    }
                },
                enabled = name.isNotBlank() && priceVal != null && priceVal >= 0
            ) {
                Text(if (isEditing) "Lưu thay đổi" else "Thêm")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy")
            }
        }
    )
}