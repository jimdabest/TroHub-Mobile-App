package com.uth.trohub.ui.screens.rooms

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BedroomParent
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uth.trohub.data.model.TenantResponse
import com.uth.trohub.ui.components.StatusChip
import com.uth.trohub.ui.theme.*
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale

@Composable
fun RoomListScreen(
    viewModel: RoomViewModel = viewModel(),
    onOpenMeterReading: () -> Unit = {},
    onOpenInvoices: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    var showAddDialog by remember { mutableStateOf(false) }
    var editingRoom by remember { mutableStateOf<RoomItemUiModel?>(null) }
    var rentingRoom by remember { mutableStateOf<RoomItemUiModel?>(null) }
    var terminatingRoom by remember { mutableStateOf<RoomItemUiModel?>(null) }
    var updatingOccupantsRoom by remember { mutableStateOf<RoomItemUiModel?>(null) }

    val filteredRooms = uiState.rooms.filter { room ->
        val matchesFilter = when (uiState.selectedFilter) {
            "OCCUPIED" -> room.status == "OCCUPIED"
            "AVAILABLE" -> room.status == "AVAILABLE"
            "MAINTENANCE" -> room.status == "MAINTENANCE"
            else -> true
        }
        val matchesQuery = uiState.searchQuery.isBlank() ||
                room.code.contains(uiState.searchQuery, ignoreCase = true) ||
                (room.tenantName?.contains(uiState.searchQuery, ignoreCase = true) == true)
        matchesFilter && matchesQuery
    }

    val occupiedCount = uiState.rooms.count { it.status == "OCCUPIED" }
    val availableCount = uiState.rooms.count { it.status == "AVAILABLE" }
    val maintenanceCount = uiState.rooms.count { it.status == "MAINTENANCE" }

    LazyColumn(
        modifier = Modifier.background(BackgroundGray),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = uiState.propertyName.ifEmpty { "Khu nhà trọ" },
                        color = TextSecondary,
                        fontSize = 12.sp
                    )
                    Text("Danh sách phòng", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                }
                Button(
                    onClick = { showAddDialog = true },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Thêm phòng", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Thêm phòng", fontSize = 12.sp)
                }
            }
        }

        // Ô tìm kiếm
        item {
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = { viewModel.setSearchQuery(it) },
                placeholder = { Text("Tìm theo số phòng hoặc tên khách...", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Default.Search, null, tint = TextSecondary, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = White,
                    unfocusedContainerColor = White,
                    focusedBorderColor = PrimaryGreen,
                    unfocusedBorderColor = InputBorder
                ),
                singleLine = true
            )
        }

        // Lọc trạng thái
        item {
            RoomFilters(
                selectedFilter = uiState.selectedFilter,
                totalCount = uiState.rooms.size,
                occupiedCount = occupiedCount,
                availableCount = availableCount,
                maintenanceCount = maintenanceCount,
                onSelectFilter = { viewModel.setFilter(it) }
            )
        }

        // Hiển thị thông báo lỗi nếu có
        if (uiState.errorMessage != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = AlertBackground),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = uiState.errorMessage ?: "",
                            color = AlertRed,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { viewModel.clearError() }) {
                            Text("Đóng", fontSize = 12.sp, color = AlertRed)
                        }
                    }
                }
            }
        }

        if (uiState.isLoading) {
            item {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = PrimaryGreen)
                }
            }
        } else if (filteredRooms.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (uiState.rooms.isEmpty())
                                "Chưa có phòng nào trong nhà trọ này.\nBấm 'Thêm phòng' để bắt đầu tạo!"
                            else
                                "Không tìm thấy phòng phù hợp với bộ lọc.",
                            color = TextSecondary,
                            fontSize = 13.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(filteredRooms) { room ->
                RoomCard(
                    room = room,
                    isToggling = uiState.togglingRoomId == room.id,
                    onOpenMeterReading = onOpenMeterReading,
                    onToggleStatus = { viewModel.toggleRoomStatus(room.id, room.status) },
                    onRentRoom = { rentingRoom = room },
                    onTerminateContract = { terminatingRoom = room },
                    onEditRoom = { editingRoom = room },
                    onUpdateOccupants = { updatingOccupantsRoom = room }
                )
            }
        }
    }

    if (showAddDialog) {
        AddRoomDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { code, price, block, floor, area, desc, onError ->
                viewModel.createRoom(
                    code = code,
                    price = price,
                    block = block,
                    floor = floor,
                    areaM2 = area,
                    desc = desc,
                    onSuccess = { showAddDialog = false },
                    onError = onError
                )
            }
        )
    }

    if (rentingRoom != null) {
        RentRoomDialog(
            room = rentingRoom!!,
            onDismiss = { rentingRoom = null },
            onConfirm = { fullName, phone, idNumber, startDate, deposit, rent, occupants ->
                viewModel.createTenantAndContract(
                    roomId = rentingRoom!!.id,
                    fullName = fullName,
                    phone = phone,
                    idNumber = idNumber,
                    startDate = startDate,
                    deposit = deposit,
                    monthlyRent = rent,
                    occupants = occupants
                ) {
                    rentingRoom = null
                }
            }
        )
    }

    if (terminatingRoom != null) {
        AlertDialog(
            onDismissRequest = { terminatingRoom = null },
            title = { Text("Thanh lý hợp đồng", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Bạn có chắc muốn thanh lý hợp đồng của phòng ${terminatingRoom!!.code} " +
                            "(Khách: ${terminatingRoom!!.tenantName ?: "N/A"})? " +
                            "Phòng sẽ tự động chuyển về trạng thái Trống."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val contractId = terminatingRoom!!.contractId
                        if (contractId != null) {
                            viewModel.terminateContract(contractId) {
                                terminatingRoom = null
                            }
                        } else {
                            terminatingRoom = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AlertRed)
                ) {
                    Text("Xác nhận thanh lý")
                }
            },
            dismissButton = {
                TextButton(onClick = { terminatingRoom = null }) {
                    Text("Hủy")
                }
            }
        )
    }

    if (editingRoom != null) {
        EditRoomDialog(
            room = editingRoom!!,
            onDismiss = { editingRoom = null },
            onConfirm = { code, price, block, floor, area, desc, onError ->
                viewModel.updateRoom(
                    roomId = editingRoom!!.id,
                    code = code,
                    block = block,
                    floor = floor,
                    areaM2 = area,
                    price = price,
                    description = desc,
                    onSuccess = { editingRoom = null },
                    onError = onError
                )
            }
        )
    }

    if (updatingOccupantsRoom != null) {
        val curRoom = updatingOccupantsRoom!!
        val contractId = curRoom.contractId
        if (contractId != null) {
            UpdateOccupantsDialog(
                room = curRoom,
                onDismiss = { updatingOccupantsRoom = null },
                onConfirm = { count ->
                    viewModel.updateOccupants(contractId, count) {
                        updatingOccupantsRoom = null
                    }
                }
            )
        } else {
            updatingOccupantsRoom = null
        }
    }
}

@Composable
private fun RoomFilters(
    selectedFilter: String,
    totalCount: Int,
    occupiedCount: Int,
    availableCount: Int,
    maintenanceCount: Int,
    onSelectFilter: (String) -> Unit
) {
    val filters = listOf(
        Pair("ALL", "Tất cả  $totalCount"),
        Pair("OCCUPIED", "Đang thuê  $occupiedCount"),
        Pair("AVAILABLE", "Trống  $availableCount"),
        Pair("MAINTENANCE", "Bảo trì  $maintenanceCount")
    )
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        filters.forEach { (key, label) ->
            val isSelected = selectedFilter == key
            StatusChip(
                text = label,
                backgroundColor = if (isSelected) PrimaryGreen else White,
                textColor = if (isSelected) White else TextSecondary,
                modifier = Modifier.clickable { onSelectFilter(key) }
            )
        }
    }
}

@Composable
private fun RoomCard(
    room: RoomItemUiModel,
    isToggling: Boolean = false,
    onOpenMeterReading: () -> Unit,
    onToggleStatus: () -> Unit,
    onRentRoom: () -> Unit,
    onTerminateContract: () -> Unit,
    onEditRoom: () -> Unit,
    onUpdateOccupants: () -> Unit = {}
) {
    val formatter = NumberFormat.getCurrencyInstance(Locale("vi", "VN"))
    val formattedPrice = try {
        formatter.format(room.price)
    } catch (_: Exception) {
        "${room.price} đ"
    }

    val (statusLabel, statusBg, statusColor) = when (room.status) {
        "OCCUPIED" -> Triple("Đang thuê", LightMint, PrimaryGreen)
        "AVAILABLE" -> Triple("Trống", LightMint, PrimaryGreen)
        "MAINTENANCE" -> Triple("Bảo trì", AlertBackground, AlertRed)
        else -> Triple(room.status, LightMint, PrimaryGreen)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = White),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Phòng ${room.code}",
                            color = PrimaryGreen,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.width(8.dp))
                        StatusChip(
                            text = statusLabel,
                            backgroundColor = statusBg,
                            textColor = statusColor
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    if (!room.tenantName.isNullOrBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.Person,
                                contentDescription = null,
                                tint = PrimaryGreen,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Khách: ${room.tenantName} (${room.occupants ?: 1} người)",
                                color = TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    } else {
                        val subText = listOfNotNull(
                            room.block?.let { "Khu $it" },
                            room.floor?.let { "Tầng $it" },
                            room.areaM2?.let { "${it.toInt()}m²" }
                        ).joinToString(" • ")
                        Text(
                            text = subText.ifEmpty { "Chưa có khách thuê" },
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onEditRoom, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "Sửa thông tin phòng", tint = TextSecondary, modifier = Modifier.size(17.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                    Box(
                        Modifier.size(34.dp).background(LightMint, RoundedCornerShape(17.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.BedroomParent, null, tint = PrimaryGreen, modifier = Modifier.size(19.dp))
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(LightMint.copy(alpha = .65f), RoundedCornerShape(8.dp))
                    .padding(11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Giá thuê cơ bản", color = TextSecondary, fontSize = 11.sp)
                    Text(formattedPrice, color = PrimaryGreen, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
                }
                if (!room.description.isNullOrBlank()) {
                    Spacer(Modifier.width(12.dp))
                    Column(horizontalAlignment = Alignment.End, modifier = Modifier.weight(1f, fill = false)) {
                        Text("Ghi chú", color = TextSecondary, fontSize = 11.sp)
                        Text(
                            room.description,
                            color = PrimaryGreen,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                // Trạng thái AVAILABLE: Cho phép Bảo trì HOẶC Tạo Hợp đồng cho thuê
                if (room.status == "AVAILABLE") {
                    TextButton(
                        onClick = onToggleStatus,
                        enabled = !isToggling,
                        modifier = Modifier.height(32.dp)
                    ) {
                        if (isToggling) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(13.dp),
                                strokeWidth = 2.dp,
                                color = AlertRed
                            )
                        } else {
                            Icon(Icons.Default.Build, null, modifier = Modifier.size(14.dp), tint = AlertRed)
                        }
                        Spacer(Modifier.width(4.dp))
                        Text(if (isToggling) "Đang lưu..." else "Bảo trì", fontSize = 11.sp, color = AlertRed)
                    }

                    Spacer(Modifier.width(8.dp))

                    Button(
                        onClick = onRentRoom,
                        modifier = Modifier.height(32.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Icon(Icons.Default.PersonAdd, null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Cho thuê", fontSize = 11.sp)
                    }
                } else if (room.status == "MAINTENANCE") {
                    TextButton(
                        onClick = onToggleStatus,
                        enabled = !isToggling,
                        modifier = Modifier.height(32.dp)
                    ) {
                        if (isToggling) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(13.dp),
                                strokeWidth = 2.dp,
                                color = PrimaryGreen
                            )
                        } else {
                            Icon(Icons.Default.Check, null, modifier = Modifier.size(14.dp), tint = PrimaryGreen)
                        }
                        Spacer(Modifier.width(4.dp))
                        Text(if (isToggling) "Đang lưu..." else "Đưa vào sử dụng", fontSize = 11.sp, color = PrimaryGreen)
                    }
                } else if (room.status == "OCCUPIED") {
                    // Cập nhật số người ở
                    OutlinedButton(
                        onClick = onUpdateOccupants,
                        modifier = Modifier.height(32.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Icon(Icons.Default.Group, null, modifier = Modifier.size(13.dp), tint = PrimaryGreen)
                        Spacer(Modifier.width(4.dp))
                        Text("${room.occupants ?: 1} người", fontSize = 11.sp, color = PrimaryGreen)
                    }

                    Spacer(Modifier.width(6.dp))

                    // Phòng đang có khách thuê: Cho phép thanh lý hợp đồng
                    OutlinedButton(
                        onClick = onTerminateContract,
                        modifier = Modifier.height(32.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Icon(Icons.Default.Close, null, modifier = Modifier.size(13.dp), tint = AlertRed)
                        Spacer(Modifier.width(4.dp))
                        Text("Thanh lý HĐ", fontSize = 11.sp, color = AlertRed)
                    }
                }

                Spacer(Modifier.weight(1f))

                Box(
                    Modifier
                        .size(30.dp)
                        .background(LightMint, RoundedCornerShape(15.dp))
                        .clickable(onClick = onOpenMeterReading),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Xem chỉ số",
                        tint = PrimaryGreen,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AddRoomDialog(
    onDismiss: () -> Unit,
    onConfirm: (
        code: String,
        price: Double,
        block: String?,
        floor: Int?,
        area: Double?,
        desc: String?,
        onError: (String) -> Unit
    ) -> Unit
) {
    var code by remember { mutableStateOf("") }
    var priceStr by remember { mutableStateOf("") }
    var block by remember { mutableStateOf("") }
    var floorStr by remember { mutableStateOf("") }
    var areaStr by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = {
            if (!isSubmitting) onDismiss()
        },
        title = { Text("Thêm Phòng Mới", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (errorMessage != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = AlertBackground),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Info,
                                contentDescription = null,
                                tint = AlertRed,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(errorMessage!!, color = AlertRed, fontSize = 13.sp)
                        }
                    }
                }

                OutlinedTextField(
                    value = code,
                    onValueChange = {
                        code = it
                        errorMessage = null
                    },
                    label = { Text("Mã phòng (VD: 101, 102) (*)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = priceStr,
                    onValueChange = {
                        priceStr = it
                        errorMessage = null
                    },
                    label = { Text("Giá thuê (VNĐ/tháng) (*)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = block,
                        onValueChange = { block = it },
                        label = { Text("Dãy / Khu") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = floorStr,
                        onValueChange = { floorStr = it },
                        label = { Text("Tầng") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                OutlinedTextField(
                    value = areaStr,
                    onValueChange = { areaStr = it },
                    label = { Text("Diện tích (m²)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Mô tả / Tiện ích") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val price = priceStr.toDoubleOrNull() ?: 0.0
                    if (code.isBlank()) {
                        errorMessage = "Vui lòng nhập mã phòng"
                        return@Button
                    }
                    if (price <= 0) {
                        errorMessage = "Giá thuê phải lớn hơn 0"
                        return@Button
                    }
                    isSubmitting = true
                    errorMessage = null
                    onConfirm(
                        code.trim(),
                        price,
                        block.trim().ifEmpty { null },
                        floorStr.toIntOrNull(),
                        areaStr.toDoubleOrNull(),
                        desc.trim().ifEmpty { null }
                    ) { error ->
                        isSubmitting = false
                        errorMessage = error
                    }
                },
                enabled = !isSubmitting && code.isNotBlank() && (priceStr.toDoubleOrNull() ?: 0.0) > 0
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = White,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Đang tạo...")
                } else {
                    Text("Tạo")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSubmitting
            ) {
                Text("Hủy")
            }
        }
    )
}

@Composable
private fun RentRoomDialog(
    room: RoomItemUiModel,
    onDismiss: () -> Unit,
    onConfirm: (fullName: String, phone: String?, idNumber: String?, startDate: String, deposit: Double?, rent: Double?, occupants: Int) -> Unit
) {
    // Thông tin khách thuê
    var fullName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var idNumber by remember { mutableStateOf("") }

    // Thông tin hợp đồng
    val todayStr = remember { LocalDate.now().toString() }
    var startDate by remember { mutableStateOf(todayStr) }
    var rentStr by remember { mutableStateOf(room.price.toLong().toString()) }
    var depositStr by remember { mutableStateOf((room.price.toLong()).toString()) }
    var occupantsStr by remember { mutableStateOf("1") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ký Hợp Đồng Thuê - Phòng ${room.code}", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Họ tên khách (*)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Số điện thoại") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = idNumber,
                    onValueChange = { idNumber = it },
                    label = { Text("CCCD / CMND") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = startDate,
                    onValueChange = { startDate = it },
                    label = { Text("Ngày bắt đầu (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = rentStr,
                    onValueChange = { rentStr = it },
                    label = { Text("Tiền thuê thỏa thuận (đ/tháng)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = depositStr,
                    onValueChange = { depositStr = it },
                    label = { Text("Tiền cọc giữ phòng (đ)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = occupantsStr,
                    onValueChange = { occupantsStr = it },
                    label = { Text("Số người ở (tính phí DV theo đầu người) (*)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val rent = rentStr.toDoubleOrNull()
                    val deposit = depositStr.toDoubleOrNull()
                    val occupants = (occupantsStr.toIntOrNull() ?: 1).coerceAtLeast(1)
                    if (fullName.isNotBlank() && startDate.isNotBlank()) {
                        onConfirm(
                            fullName.trim(),
                            phone.trim().ifEmpty { null },
                            idNumber.trim().ifEmpty { null },
                            startDate.trim(),
                            deposit,
                            rent,
                            occupants
                        )
                    }
                },
                enabled = fullName.isNotBlank() && startDate.isNotBlank() && (occupantsStr.toIntOrNull() ?: 0) >= 1
            ) {
                Text("Ký hợp đồng")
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
private fun EditRoomDialog(
    room: RoomItemUiModel,
    onDismiss: () -> Unit,
    onConfirm: (
        code: String,
        price: Double,
        block: String?,
        floor: Int?,
        area: Double?,
        desc: String?,
        onError: (String) -> Unit
    ) -> Unit
) {
    var code by remember { mutableStateOf(room.code) }
    var priceStr by remember { mutableStateOf(room.price.toLong().toString()) }
    var block by remember { mutableStateOf(room.block ?: "") }
    var floorStr by remember { mutableStateOf(room.floor?.toString() ?: "") }
    var areaStr by remember { mutableStateOf(room.areaM2?.toString() ?: "") }
    var desc by remember { mutableStateOf(room.description ?: "") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = {
            if (!isSubmitting) onDismiss()
        },
        title = { Text("Sửa Thông Tin Phòng ${room.code}", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (errorMessage != null) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = AlertBackground),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Info,
                                contentDescription = null,
                                tint = AlertRed,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(errorMessage!!, color = AlertRed, fontSize = 13.sp)
                        }
                    }
                }

                OutlinedTextField(
                    value = code,
                    onValueChange = {
                        code = it
                        errorMessage = null
                    },
                    label = { Text("Mã phòng (*)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = priceStr,
                    onValueChange = {
                        priceStr = it
                        errorMessage = null
                    },
                    label = { Text("Giá thuê (VNĐ/tháng) (*)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = block,
                        onValueChange = { block = it },
                        label = { Text("Dãy / Khu") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = floorStr,
                        onValueChange = { floorStr = it },
                        label = { Text("Tầng") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                }
                OutlinedTextField(
                    value = areaStr,
                    onValueChange = { areaStr = it },
                    label = { Text("Diện tích (m²)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Mô tả / Tiện nghi phòng") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val priceVal = priceStr.toDoubleOrNull()
            Button(
                onClick = {
                    if (code.isBlank()) {
                        errorMessage = "Vui lòng nhập mã phòng"
                        return@Button
                    }
                    if (priceVal == null || priceVal < 0) {
                        errorMessage = "Giá thuê không hợp lệ"
                        return@Button
                    }
                    isSubmitting = true
                    errorMessage = null
                    onConfirm(
                        code.trim(),
                        priceVal,
                        block.trim().ifEmpty { null },
                        floorStr.toIntOrNull(),
                        areaStr.toDoubleOrNull(),
                        desc.trim().ifEmpty { null }
                    ) { error ->
                        isSubmitting = false
                        errorMessage = error
                    }
                },
                enabled = !isSubmitting && code.isNotBlank() && priceVal != null && priceVal >= 0
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = White,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Đang lưu...")
                } else {
                    Text("Lưu")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSubmitting
            ) {
                Text("Hủy")
            }
        }
    )
}

@Composable
private fun UpdateOccupantsDialog(
    room: RoomItemUiModel,
    onDismiss: () -> Unit,
    onConfirm: (occupants: Int) -> Unit
) {
    var occupantsStr by remember { mutableStateOf((room.occupants ?: 1).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Số Người Ở - Phòng ${room.code}", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Số người ở thực tế trong phòng dùng để tính tự động các dịch vụ thu theo đầu người (như tiền rác, nước khoán/người...).",
                    fontSize = 13.sp,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = occupantsStr,
                    onValueChange = { occupantsStr = it },
                    label = { Text("Số người ở (*)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val count = occupantsStr.toIntOrNull() ?: 1
                    onConfirm(count.coerceAtLeast(1))
                },
                enabled = (occupantsStr.toIntOrNull() ?: 0) >= 1
            ) {
                Text("Cập nhật")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy")
            }
        }
    )
}
