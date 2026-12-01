package com.uth.trohub.ui.screens.invoices

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uth.trohub.data.model.PropertyResponse
import com.uth.trohub.data.model.ServicePriceResponse
import com.uth.trohub.ui.components.StatusChip
import com.uth.trohub.ui.theme.*
import java.text.NumberFormat
import java.util.Locale

/**
 * Màn hình Danh sách Hóa đơn & Lọc dữ liệu (Yêu cầu 1 & 2)
 * - Filter Bar chọn Nhà trọ & Month Picker (Tháng/Năm)
 * - Nút "Sửa biểu giá" mở BottomSheet chỉnh sửa đơn giá
 * - Danh sách thẻ hóa đơn các phòng
 * - Bấm vào hóa đơn sẽ mở màn hình Chi tiết hóa đơn (Yêu cầu 3)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceListScreen(
    viewModel: InvoiceViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val formatter = NumberFormat.getCurrencyInstance(Locale("vi", "VN"))
    val lifecycleOwner = LocalLifecycleOwner.current

    // Tự động nạp lại hóa đơn & chỉ số điện nước mỗi khi vào tab Hóa đơn hoặc quay lại màn hình
    LaunchedEffect(Unit) {
        viewModel.loadData(force = true)
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.loadData(force = true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Quản lý trạng thái mở Chi tiết hóa đơn
    var selectedInvoiceForDetail by remember { mutableStateOf<InvoiceItemUiModel?>(null) }

    // Quản lý BottomSheet chỉnh sửa biểu giá dịch vụ
    var showEditServicePriceSheet by remember { mutableStateOf(false) }

    // Quản lý Dialog tạo hóa đơn tự động
    var showGenerateInvoicesDialog by remember { mutableStateOf(false) }

    // Nếu đang xem chi tiết hóa đơn, hiển thị InvoiceDetailScreen
    if (selectedInvoiceForDetail != null) {
        val activeInvoice = uiState.invoices.find {
            it.id == selectedInvoiceForDetail!!.id ||
                (selectedInvoiceForDetail!!.roomId != null && it.roomId == selectedInvoiceForDetail!!.roomId && it.realInvoiceId != null)
        } ?: selectedInvoiceForDetail!!
        val targetId = activeInvoice.realInvoiceId ?: activeInvoice.id
        LaunchedEffect(activeInvoice.realInvoiceId) {
            if (activeInvoice.realInvoiceId != null && uiState.selectedInvoiceDetail?.id != activeInvoice.realInvoiceId) {
                viewModel.loadInvoiceDetail(activeInvoice.id)
            }
        }
        InvoiceDetailScreen(
            invoice = activeInvoice,
            backendDetail = uiState.selectedInvoiceDetail,
            payments = uiState.selectedInvoicePayments,
            bankName = uiState.bankName,
            bankAccount = uiState.bankAccount,
            accountOwner = uiState.accountOwner,
            onBackClick = {
                selectedInvoiceForDetail = null
                viewModel.dismissInvoiceDetail()
            },
            onConfirmPayment = { invoiceId ->
                viewModel.confirmPayment(invoiceId)
                selectedInvoiceForDetail = activeInvoice.copy(isPaid = true)
            },
            onGenerateInvoice = activeInvoice.roomId?.let { rId ->
                {
                    viewModel.generateInvoices(roomIds = listOf(rId))
                }
            },
            onAddItem = { desc, qty, price ->
                viewModel.addInvoiceItem(targetId, desc, qty, price)
            },
            onRemoveItem = { itemId ->
                viewModel.removeInvoiceItem(targetId, itemId)
            },
            onVoidPayment = { paymentId ->
                viewModel.voidPayment(targetId, paymentId)
            }
        )
        return
    }

    // Lọc danh sách theo trạng thái (Tất cả / Chờ thanh toán / Đã thu)
    val filteredInvoices = uiState.invoices.filter { invoice ->
        when (uiState.statusFilter) {
            "UNPAID" -> !invoice.isPaid
            "PAID" -> invoice.isPaid
            else -> true
        }
    }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showGenerateInvoicesDialog = true },
                icon = {
                    if (uiState.isGenerating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = White,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Default.Add, contentDescription = null, tint = White)
                    }
                },
                text = {
                    Text(
                        if (uiState.isGenerating) "Đang tạo HĐ..." else "Tạo HĐ Tháng",
                        color = White,
                        fontWeight = FontWeight.Bold
                    )
                },
                containerColor = PrimaryGreen
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(BackgroundGray),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. THANH CÔNG CỤ LỌC (Filter Bar: Chọn Nhà Trọ & Chọn Tháng/Năm)
            item {
                InvoiceFilterBar(
                    properties = uiState.properties,
                    selectedProperty = uiState.selectedProperty,
                    selectedMonth = uiState.selectedMonth,
                    selectedYear = uiState.selectedYear,
                    onSelectProperty = { viewModel.selectProperty(it) },
                    onSelectMonthYear = { m, y -> viewModel.selectMonthYear(m, y) },
                    onOpenEditPrices = { showEditServicePriceSheet = true }
                )
            }

            // 2. Thẻ Tóm tắt Thu Chi trong kỳ (dùng Skeleton nếu đang tải và chưa có dữ liệu)
            item {
                if (uiState.isLoading && uiState.invoices.isEmpty()) {
                    com.uth.trohub.ui.components.SkeletonSummaryCard()
                } else {
                    InvoiceSummaryCard(
                        totalExpected = uiState.totalExpectedRevenue,
                        totalCollected = uiState.totalCollectedRevenue,
                        paidCount = uiState.paidCount,
                        totalCount = uiState.invoices.size,
                        formatter = formatter
                    )
                }
            }

            // 3. Bộ lọc trạng thái (Status Chips)
            if (!uiState.isLoading || uiState.invoices.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val filters = listOf(
                            Triple("ALL", "Tất cả (${uiState.invoices.size})", uiState.statusFilter == "ALL"),
                            Triple("UNPAID", "Chờ thanh toán (${uiState.invoices.size - uiState.paidCount})", uiState.statusFilter == "UNPAID"),
                            Triple("PAID", "Đã thu tiền (${uiState.paidCount})", uiState.statusFilter == "PAID")
                        )
                        filters.forEach { (key, label, isSelected) ->
                            StatusChip(
                                text = label,
                                backgroundColor = if (isSelected) PrimaryGreen else White,
                                textColor = if (isSelected) White else TextSecondary,
                                modifier = Modifier.clickable { viewModel.setStatusFilter(key) }
                            )
                        }
                    }
                }
            }

            // Thông báo thành công nếu có
            if (uiState.successMessage != null) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = LightMint),
                        shape = RoundedCornerShape(10.dp)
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
                                Text("Đóng", color = PrimaryGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            // Thông báo lỗi nếu có
            if (uiState.errorMessage != null) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = AlertBackground),
                        shape = RoundedCornerShape(10.dp)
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
                            TextButton(onClick = { viewModel.loadData(force = true) }) {
                                Text("Thử lại", color = AlertRed, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            // 4. DANH SÁCH THẺ HÓA ĐƠN CÁC PHÒNG (Áp dụng Skeleton Loading)
            if (uiState.isLoading) {
                items(3) {
                    com.uth.trohub.ui.components.SkeletonInvoiceCard()
                }
            } else if (filteredInvoices.isEmpty()) {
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
                                text = "Không có hóa đơn nào phù hợp với bộ lọc.",
                                color = TextSecondary,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(filteredInvoices) { invoice ->
                    InvoiceRoomCard(
                        invoice = invoice,
                        formatter = formatter,
                        onClick = {
                            selectedInvoiceForDetail = invoice
                            viewModel.loadInvoiceDetail(invoice.id)
                        },
                        onQuickPay = { viewModel.confirmPayment(invoice.id) },
                        onGenerateRoomInvoice = {
                            invoice.roomId?.let { rId ->
                                viewModel.generateInvoices(roomIds = listOf(rId))
                            }
                        }
                    )
                }
            }
        }
    }

    // 5. GIAO DIỆN CHỈNH SỬA BIỂU GIÁ DỊCH VỤ (BottomSheet - Yêu cầu 2)
    if (showEditServicePriceSheet) {
        EditServicePriceBottomSheet(
            servicePrices = uiState.servicePrices,
            formatter = formatter,
            onDismiss = { showEditServicePriceSheet = false },
            onSaveServicePrice = { serviceId, name, type, unit, price ->
                viewModel.updateServicePrice(serviceId, name, type, unit, price)
            },
            onAddServicePrice = { name, type, unit, price ->
                viewModel.addServicePrice(name, type, unit, price)
            },
            onDeleteServicePrice = { serviceId ->
                viewModel.deleteServicePrice(serviceId)
            }
        )
    }

    // 6. DIALOG TẠO HÓA ĐƠN TỰ ĐỘNG CHO TOÀN BỘ PHÒNG
    if (showGenerateInvoicesDialog) {
        AlertDialog(
            onDismissRequest = { showGenerateInvoicesDialog = false },
            title = {
                Text(
                    "Tạo Hóa Đơn Tự Động",
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
            },
            text = {
                Text(
                    "Hệ thống sẽ tự động tính toán tiền phòng, tiền điện, tiền nước và các phụ phí theo biểu giá hiện tại cho kỳ Tháng ${uiState.selectedMonth}/${uiState.selectedYear} cho toàn bộ các phòng đang có hợp đồng hiệu lực.\n\nBạn có muốn tiếp tục?",
                    fontSize = 14.sp,
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showGenerateInvoicesDialog = false
                        viewModel.generateInvoices()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen)
                ) {
                    Text("Tạo ngay", color = White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showGenerateInvoicesDialog = false }) {
                    Text("Hủy", color = TextSecondary)
                }
            }
        )
    }
}

/**
 * 1. Thanh công cụ lọc: Dropdown chọn Nhà Trọ & Month Picker chọn Tháng/Năm
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InvoiceFilterBar(
    properties: List<PropertyResponse>,
    selectedProperty: PropertyResponse?,
    selectedMonth: Int,
    selectedYear: Int,
    onSelectProperty: (PropertyResponse) -> Unit,
    onSelectMonthYear: (Int, Int) -> Unit,
    onOpenEditPrices: () -> Unit
) {
    var expandedPropDropdown by remember { mutableStateOf(false) }
    var showMonthPickerDialog by remember { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = White),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Dropdown chọn Nhà trọ
                ExposedDropdownMenuBox(
                    expanded = expandedPropDropdown,
                    onExpandedChange = { expandedPropDropdown = !expandedPropDropdown },
                    modifier = Modifier.weight(1.3f)
                ) {
                    OutlinedTextField(
                        value = selectedProperty?.name ?: "Khu nhà trọ",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Khu trọ", fontSize = 11.sp) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedPropDropdown) },
                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        singleLine = true
                    )
                    ExposedDropdownMenu(
                        expanded = expandedPropDropdown,
                        onDismissRequest = { expandedPropDropdown = false }
                    ) {
                        properties.forEach { prop ->
                            DropdownMenuItem(
                                text = { Text(prop.name, fontWeight = FontWeight.Medium) },
                                onClick = {
                                    onSelectProperty(prop)
                                    expandedPropDropdown = false
                                }
                            )
                        }
                    }
                }

                // Month Picker (Nút mở dialog chọn Tháng/Năm)
                OutlinedButton(
                    onClick = { showMonthPickerDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .height(56.dp)
                        .padding(top = 8.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = LightMint.copy(alpha = 0.5f))
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = PrimaryGreen, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "T$selectedMonth/$selectedYear",
                        fontWeight = FontWeight.Bold,
                        color = PrimaryGreen,
                        fontSize = 12.sp,
                        maxLines = 1
                    )
                }

                // Nút mở cấu hình giá dịch vụ
                IconButton(
                    onClick = onOpenEditPrices,
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .size(46.dp)
                        .background(LightMint, RoundedCornerShape(8.dp))
                ) {
                    Icon(Icons.Default.Tune, contentDescription = "Sửa biểu giá", tint = PrimaryGreen)
                }
            }
        }
    }

    // Dialog chọn Tháng & Năm
    if (showMonthPickerDialog) {
        MonthYearPickerDialog(
            currentMonth = selectedMonth,
            currentYear = selectedYear,
            onDismiss = { showMonthPickerDialog = false },
            onConfirm = { m, y ->
                onSelectMonthYear(m, y)
                showMonthPickerDialog = false
            }
        )
    }
}

/**
 * Thẻ hiển thị tóm tắt doanh thu dự kiến & thực tế
 */
@Composable
private fun InvoiceSummaryCard(
    totalExpected: Double,
    totalCollected: Double,
    paidCount: Int,
    totalCount: Int,
    formatter: NumberFormat
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = PrimaryGreen),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = "TỔNG TIỀN PHÒNG & DỊCH VỤ CẦN THU",
                color = White.copy(alpha = 0.85f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = try { formatter.format(totalExpected) } catch (_: Exception) { "$totalExpected đ" },
                color = White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Đã thu: ${try { formatter.format(totalCollected) } catch (_: Exception) { "$totalCollected đ" }}",
                    color = White.copy(alpha = 0.9f),
                    fontSize = 12.sp
                )
                Text(
                    text = "Tiến độ: $paidCount/$totalCount phòng",
                    color = White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * Thẻ hiển thị một hóa đơn trong danh sách (dạng Card sắc nét)
 */
@Composable
private fun InvoiceRoomCard(
    invoice: InvoiceItemUiModel,
    formatter: NumberFormat,
    onClick: () -> Unit,
    onQuickPay: () -> Unit,
    onGenerateRoomInvoice: () -> Unit = {}
) {
    val isPendingInvoice = invoice.realInvoiceId == null
    val formattedTotal = try {
        formatter.format(invoice.totalAmount)
    } catch (_: Exception) {
        "${invoice.totalAmount} đ"
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = White),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(LightMint, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = invoice.roomCode,
                        color = PrimaryGreen,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Phòng ${invoice.roomCode} - ${invoice.tenantName}",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = TextPrimary
                    )
                    Text(
                        text = if (invoice.totalBackendAmount != null) {
                            "Tổng cần thu: ${formatter.format(invoice.totalAmount)} • ${invoice.period}"
                        } else {
                            "Dự kiến • Điện: ${invoice.electricUsage.toInt()} kWh • Nước: ${invoice.waterUsage.toInt()} m³"
                        },
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                }
                StatusChip(
                    text = when {
                        invoice.isPaid -> "✓ Đã thu"
                        isPendingInvoice -> "Chưa lập HĐ"
                        else -> "Chưa thu"
                    },
                    backgroundColor = when {
                        invoice.isPaid -> LightMint
                        isPendingInvoice -> androidx.compose.ui.graphics.Color(0xFFFEF3C7)
                        else -> AlertBackground
                    },
                    textColor = when {
                        invoice.isPaid -> PrimaryGreen
                        isPendingInvoice -> androidx.compose.ui.graphics.Color(0xFFB45309)
                        else -> AlertRed
                    }
                )
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = LightMint.copy(alpha = 0.6f))
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(if (isPendingInvoice) "Tạm tính" else "Tổng cần thu", fontSize = 11.sp, color = TextSecondary)
                    Text(formattedTotal, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = PrimaryGreen)
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isPendingInvoice) {
                        OutlinedButton(
                            onClick = onGenerateRoomInvoice,
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("Lập HĐ", fontSize = 11.sp, color = PrimaryGreen)
                        }
                        Spacer(Modifier.width(8.dp))
                    } else if (!invoice.isPaid) {
                        OutlinedButton(
                            onClick = onQuickPay,
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("Thu nhanh", fontSize = 11.sp, color = PrimaryGreen)
                        }
                        Spacer(Modifier.width(8.dp))
                    }

                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Xem chi tiết",
                        tint = PrimaryGreen,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

/**
 * 2. Giao diện Chỉnh sửa biểu giá dịch vụ (BottomSheet - Yêu cầu 2)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditServicePriceBottomSheet(
    servicePrices: List<ServicePriceResponse>,
    formatter: NumberFormat,
    onDismiss: () -> Unit,
    onSaveServicePrice: (serviceId: String, name: String, type: String, unit: String, price: Double) -> Unit,
    onAddServicePrice: (name: String, type: String, unit: String?, price: Double) -> Unit,
    onDeleteServicePrice: (serviceId: String) -> Unit
) {
    var isAddingNew by remember { mutableStateOf(false) }
    var editingPrice by remember { mutableStateOf<ServicePriceResponse?>(null) }
    var deletingService by remember { mutableStateOf<ServicePriceResponse?>(null) }

    // State cho Form chỉnh sửa / thêm mới
    var formName by remember { mutableStateOf("") }
    var formType by remember { mutableStateOf("ELECTRIC") }
    var formUnit by remember { mutableStateOf("kWh") }
    var formPriceStr by remember { mutableStateOf("") }

    val quickTemplates = listOf(
        Triple("⚡ Điện sinh hoạt", "ELECTRIC", "3500"),
        Triple("💧 Nước sinh hoạt", "WATER", "20000"),
        Triple("🗑️ Rác sinh hoạt", "PER_PERSON", "30000"),
        Triple("📶 Wifi Internet", "FIXED", "100000"),
        Triple("🛵 Gửi xe máy", "PER_PERSON", "100000")
    )

    val typeOptions = listOf(
        Triple("ELECTRIC", "⚡ Theo số điện", "kWh"),
        Triple("WATER", "💧 Theo khối nước", "m³"),
        Triple("PER_PERSON", "👥 Theo đầu người", "người/tháng"),
        Triple("FIXED", "🏷️ Cố định phòng", "phòng/tháng")
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = White,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "Cài Đặt Biểu Giá Dịch Vụ",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = TextPrimary
                    )
                    Text(
                        text = "Quản lý đơn giá điện, nước, rác, wifi... cho khu trọ.",
                        fontSize = 12.sp,
                        color = TextSecondary
                    )
                }

                TextButton(
                    onClick = {
                        editingPrice = null
                        formName = ""
                        formType = "ELECTRIC"
                        formUnit = "kWh"
                        formPriceStr = ""
                        isAddingNew = !isAddingNew
                    }
                ) {
                    Icon(
                        if (isAddingNew) Icons.Default.Close else Icons.Default.Add,
                        null,
                        tint = PrimaryGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (isAddingNew) "Đóng" else "Thêm mới", color = PrimaryGreen, fontWeight = FontWeight.Bold)
                }
            }

            // Khung Form Thêm mới hoặc Chỉnh sửa dịch vụ
            if (isAddingNew || editingPrice != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = LightMint.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (isAddingNew) "Thêm Dịch Vụ Mới" else "Chỉnh Sửa: ${editingPrice!!.name}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = PrimaryGreen
                        )

                        if (isAddingNew) {
                            Text("Gợi ý nhanh:", fontSize = 11.sp, color = TextSecondary)
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                quickTemplates.forEach { (tmplName, tmplType, tmplPrice) ->
                                    Box(
                                        modifier = Modifier
                                            .background(White, RoundedCornerShape(12.dp))
                                            .clickable {
                                                formName = tmplName.substring(2).trim()
                                                formType = tmplType
                                                formPriceStr = tmplPrice
                                                formUnit = when (tmplType) {
                                                    "ELECTRIC" -> "kWh"
                                                    "WATER" -> "m³"
                                                    "PER_PERSON" -> "người/tháng"
                                                    else -> "phòng/tháng"
                                                }
                                            }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Text(tmplName, fontSize = 11.sp, color = PrimaryGreen, fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = formName,
                            onValueChange = { formName = it },
                            label = { Text("Tên dịch vụ (*)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text("Cách tính phí (*):", fontSize = 12.sp, color = TextSecondary)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            typeOptions.chunked(2).forEach { rowOptions ->
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                    rowOptions.forEach { (typeKey, typeLabel, defaultUnit) ->
                                        val isSelected = formType == typeKey
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .background(if (isSelected) PrimaryGreen else White, RoundedCornerShape(8.dp))
                                                .clickable {
                                                    formType = typeKey
                                                    formUnit = defaultUnit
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
                            value = formPriceStr,
                            onValueChange = { formPriceStr = it },
                            label = { Text("Đơn giá (VNĐ) (*)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = formUnit,
                            onValueChange = { formUnit = it },
                            label = { Text("Đơn vị tính (VD: kWh, m³, tháng)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    val price = formPriceStr.toDoubleOrNull() ?: 0.0
                                    val unitToSave = formUnit.trim().ifEmpty { "Lần" }
                                    if (isAddingNew) {
                                        onAddServicePrice(formName.trim(), formType, unitToSave, price)
                                        isAddingNew = false
                                    } else {
                                        onSaveServicePrice(editingPrice!!.id, formName.trim(), formType, unitToSave, price)
                                        editingPrice = null
                                    }
                                },
                                enabled = formName.isNotBlank() && (formPriceStr.toDoubleOrNull() ?: -1.0) >= 0,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen)
                            ) {
                                Text(if (isAddingNew) "Thêm Dịch Vụ" else "Lưu Cập Nhật")
                            }

                            OutlinedButton(
                                onClick = {
                                    isAddingNew = false
                                    editingPrice = null
                                },
                                modifier = Modifier.weight(0.5f)
                            ) {
                                Text("Hủy")
                            }
                        }
                    }
                }
            }

            // Danh sách các dịch vụ hiện có
            if (servicePrices.isEmpty() && !isAddingNew) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = LightMint.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Chưa có biểu giá dịch vụ nào được thiết lập.\nBấm '+ Thêm mới' phía trên để cài đặt!",
                            fontSize = 13.sp,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                servicePrices.forEach { service ->
                    val isCurrentEditing = editingPrice?.id == service.id
                    val (typeLabel, typeColor) = when (service.type) {
                        "ELECTRIC" -> Pair("⚡ Điện công tơ", PrimaryGreen)
                        "WATER" -> Pair("💧 Nước đồng hồ", PrimaryGreen)
                        "PER_PERSON" -> Pair("👥 Theo đầu người", PrimaryGreen)
                        "FIXED" -> Pair("🏷️ Cố định phòng", PrimaryGreen)
                        else -> Pair(service.type, PrimaryGreen)
                    }

                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isCurrentEditing) LightMint else White
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(service.name, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = TextPrimary)
                                Spacer(Modifier.height(2.dp))
                                StatusChip(
                                    text = typeLabel,
                                    backgroundColor = LightMint,
                                    textColor = typeColor
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = formatter.format(service.unitPrice),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = PrimaryGreen
                                )
                                Text("/ ${service.unit ?: "kỳ"}", fontSize = 11.sp, color = TextSecondary)
                            }
                            Spacer(Modifier.width(8.dp))
                            IconButton(
                                onClick = {
                                    isAddingNew = false
                                    editingPrice = service
                                    formName = service.name
                                    formType = service.type
                                    formUnit = service.unit ?: ""
                                    formPriceStr = service.unitPrice.toLong().toString()
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Sửa", tint = PrimaryGreen, modifier = Modifier.size(16.dp))
                            }
                            IconButton(
                                onClick = { deletingService = service },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Xóa", tint = AlertRed, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(30.dp))
        }
    }

    if (deletingService != null) {
        val s = deletingService!!
        AlertDialog(
            onDismissRequest = { deletingService = null },
            title = { Text("Xác nhận xóa dịch vụ", fontWeight = FontWeight.Bold) },
            text = { Text("Bạn có chắc muốn xóa dịch vụ '${s.name}'? Khoản phí này sẽ không còn xuất hiện trong các hóa đơn tạo sau này.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteServicePrice(s.id)
                        deletingService = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AlertRed)
                ) {
                    Text("Xóa")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingService = null }) {
                    Text("Hủy")
                }
            }
        )
    }
}

/**
 * Dialog chọn Tháng & Năm đơn giản và trực quan
 */
@Composable
private fun MonthYearPickerDialog(
    currentMonth: Int,
    currentYear: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit
) {
    var selectedMonth by remember { mutableStateOf(currentMonth) }
    var selectedYear by remember { mutableStateOf(currentYear) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Chọn Tháng & Năm", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Chọn năm
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { selectedYear-- }) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = null)
                    }
                    Text("Năm $selectedYear", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    IconButton(onClick = { selectedYear++ }) {
                        Icon(Icons.Default.ChevronRight, contentDescription = null)
                    }
                }

                // Lưới 12 tháng
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (row in 0..3) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (col in 1..3) {
                                val monthNum = row * 3 + col
                                val isSelected = monthNum == selectedMonth
                                Button(
                                    onClick = { selectedMonth = monthNum },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isSelected) PrimaryGreen else LightMint,
                                        contentColor = if (isSelected) White else TextPrimary
                                    ),
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Text("Th $monthNum", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(selectedMonth, selectedYear) }) {
                Text("Chọn")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Hủy")
            }
        }
    )
}
