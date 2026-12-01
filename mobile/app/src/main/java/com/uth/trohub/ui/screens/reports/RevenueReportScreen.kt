package com.uth.trohub.ui.screens.reports

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.uth.trohub.data.model.ContractResponse
import com.uth.trohub.data.model.MonthlyRevenueSummary
import com.uth.trohub.ui.components.AppTopBar
import com.uth.trohub.ui.theme.AlertBackground
import com.uth.trohub.ui.theme.AlertRed
import com.uth.trohub.ui.theme.BackgroundGray
import com.uth.trohub.ui.theme.BorderSubtle
import com.uth.trohub.ui.theme.LightMint
import com.uth.trohub.ui.theme.PrimaryGreen
import com.uth.trohub.ui.theme.TextPrimary
import com.uth.trohub.ui.theme.TextSecondary
import com.uth.trohub.ui.theme.White
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

@Composable
fun RevenueReportScreen(
    viewModel: RevenueReportViewModel = viewModel(),
    onBackClick: () -> Unit = {},
    onOpenInvoices: () -> Unit = {},
    onExportReport: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val now = LocalDate.now()
    val formatter = NumberFormat.getCurrencyInstance(Locale("vi", "VN"))

    val formattedMonthly = try {
        formatter.format(uiState.totalMonthlyRevenue)
    } catch (_: Exception) {
        "${uiState.totalMonthlyRevenue} đ"
    }

    val formattedDeposit = try {
        formatter.format(uiState.totalDeposit)
    } catch (_: Exception) {
        "${uiState.totalDeposit} đ"
    }

    Scaffold(
        topBar = { AppTopBar(title = "Báo Cáo Doanh Thu", onBackClick = onBackClick) },
        containerColor = BackgroundGray
    ) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (uiState.errorMessage != null) {
                Card(colors = CardDefaults.cardColors(containerColor = AlertBackground), shape = RoundedCornerShape(12.dp)) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(uiState.errorMessage ?: "", color = AlertRed, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = { viewModel.loadData() }) {
                            Text("Thử lại", color = AlertRed)
                        }
                    }
                }
            }

            PeriodCard(propertyName = uiState.propertyName, currentMonth = now.monthValue, currentYear = now.year)

            if (uiState.isLoading && uiState.totalRooms == 0 && uiState.activeContracts.isEmpty()) {
                com.uth.trohub.ui.components.SkeletonSummaryCard()
                com.uth.trohub.ui.components.SkeletonListCard()
                com.uth.trohub.ui.components.SkeletonListCard()
            } else {
                RevenueOverview(
                    totalMonthly = formattedMonthly,
                    totalDeposit = formattedDeposit
                )
                RevenueIndicators(
                    occupancyRate = uiState.occupancyRate,
                    occupied = uiState.occupiedRooms,
                    total = uiState.totalRooms,
                    activeCount = uiState.activeContracts.size
                )

                if (uiState.monthlyData.isNotEmpty()) {
                    MonthlyBreakdownSection(
                        monthlyData = uiState.monthlyData,
                        formatter = formatter
                    )
                }

                RecentContractsSection(
                    contracts = uiState.activeContracts,
                    formatter = formatter,
                    onOpenInvoices = onOpenInvoices
                )
                ExportReportButton(onExportReport)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun PeriodCard(propertyName: String, currentMonth: Int, currentYear: Int) {
    Card(colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(32.dp).background(LightMint, RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.CalendarMonth, null, tint = PrimaryGreen, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Text("KHU TRỌ: ${propertyName.uppercase()}", color = TextSecondary, fontSize = 10.sp)
                    Text("Kỳ thu: Tháng $currentMonth/$currentYear", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
private fun RevenueOverview(totalMonthly: String, totalDeposit: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OverviewCard("DỰ KIẾN THÁNG", totalMonthly, "Từ các hợp đồng hiệu lực", false, Modifier.weight(1f))
        OverviewCard("TIỀN CỌC ĐANG GIỮ", totalDeposit, "Bảo đảm hợp đồng", false, Modifier.weight(1f))
    }
}

@Composable
private fun OverviewCard(title: String, value: String, subtitle: String, isAlert: Boolean, modifier: Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(12.dp)) {
        Column(Modifier.padding(13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = if (isAlert) AlertRed else TextSecondary, fontSize = 10.sp, modifier = Modifier.weight(1f))
                Box(Modifier.size(8.dp).background(if (isAlert) AlertRed else PrimaryGreen, RoundedCornerShape(4.dp)))
            }
            Spacer(Modifier.height(10.dp))
            Text(value, color = if (isAlert) AlertRed else PrimaryGreen, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(subtitle, color = TextSecondary, fontSize = 10.sp)
        }
    }
}

@Composable
private fun RevenueIndicators(occupancyRate: Int, occupied: Int, total: Int, activeCount: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Indicator("Tỉ lệ lấp đầy", "$occupancyRate% ($occupied/$total phòng)", Modifier.weight(1f))
        Indicator("Hợp đồng hoạt động", "$activeCount khách đang thuê", Modifier.weight(1f))
    }
}

@Composable
private fun Indicator(title: String, value: String, modifier: Modifier) {
    Column(modifier.background(LightMint, RoundedCornerShape(8.dp)).padding(10.dp)) {
        Text(title, color = TextSecondary, fontSize = 10.sp)
        Spacer(Modifier.height(4.dp))
        Text(value, color = PrimaryGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

@Composable
private fun RecentContractsSection(
    contracts: List<ContractResponse>,
    formatter: NumberFormat,
    onOpenInvoices: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Hợp đồng thu tiền gần nhất", color = TextPrimary, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(
                text = "Xem tất cả",
                color = PrimaryGreen,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.clickable(onClick = onOpenInvoices)
            )
        }

        if (contracts.isEmpty()) {
            Card(colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                Text("Chưa có hợp đồng nào đang hiệu lực.", color = TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(16.dp))
            }
        } else {
            contracts.forEach { contract ->
                val rentFormatted = try { formatter.format(contract.monthlyRent ?: 0.0) } catch (_: Exception) { "${contract.monthlyRent} đ" }
                Card(
                    colors = CardDefaults.cardColors(containerColor = White),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenInvoices)
                ) {
                    Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(38.dp).background(LightMint, RoundedCornerShape(9.dp)), contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Filled.ReceiptLong, null, tint = PrimaryGreen, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Phòng ${contract.roomCode ?: contract.roomId.take(6)} - ${contract.tenantName ?: "Khách"}", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("Ký từ: ${contract.startDate}", color = TextSecondary, fontSize = 11.sp)
                        }
                        Text(rentFormatted, color = PrimaryGreen, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = TextSecondary, modifier = Modifier.padding(start = 5.dp).size(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ExportReportButton(onExportReport: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = White), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth().clickable(onClick = onExportReport)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Icon(Icons.Default.Download, null, tint = PrimaryGreen, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(7.dp))
            Text("Xuất báo cáo (Excel / PDF)", color = PrimaryGreen, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        }
    }
}

@Composable
private fun MonthlyBreakdownSection(
    monthlyData: List<MonthlyRevenueSummary>,
    formatter: NumberFormat
) {
    val defaultIndex = remember(monthlyData) {
        val lastActive = monthlyData.indexOfLast { it.totalRevenue > 0.0 || it.totalPaid > 0.0 }
        if (lastActive >= 0) lastActive else (monthlyData.lastIndex).coerceAtLeast(0)
    }
    var selectedIndex by remember(monthlyData) { mutableIntStateOf(defaultIndex) }
    LaunchedEffect(monthlyData) {
        if (selectedIndex !in monthlyData.indices) {
            selectedIndex = defaultIndex
        }
    }

    val rawMax = monthlyData.maxOfOrNull { maxOf(it.totalRevenue, it.totalPaid) } ?: 0.0
    val chartMax = remember(rawMax) { computeNiceAxisMax(rawMax) }
    val totalAllBilled = monthlyData.sumOf { it.totalRevenue }
    val totalAllPaid = monthlyData.sumOf { it.totalPaid }
    val collectPercent = if (totalAllBilled > 0.0) {
        ((totalAllPaid * 100.0) / totalAllBilled).roundToInt().coerceIn(0, 100)
    } else 0

    Card(
        colors = CardDefaults.cardColors(containerColor = White),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .background(LightMint, RoundedCornerShape(9.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.BarChart, contentDescription = null, tint = PrimaryGreen, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            "Biểu đồ doanh thu các tháng",
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                        Text(
                            "${monthlyData.size} tháng gần nhất • Chạm cột xem chi tiết",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = LightMint
                ) {
                    Text(
                        text = "Đã thu $collectPercent%",
                        color = PrimaryGreen,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Legend
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ChartLegendItem(color = Color(0xFFA7F3D0), label = "Tổng hóa đơn")
                ChartLegendItem(color = PrimaryGreen, label = "Thực thu")
            }

            // Vertical Bar Chart Area
            val barAreaHeight = 144.dp
            val headerSpaceAboveBars = 24.dp // 4.dp column top padding + 16.dp label + 4.dp spacer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.Top
            ) {
                // Y-axis scale labels aligned to bar area
                Column(
                    modifier = Modifier
                        .width(42.dp)
                        .padding(top = headerSpaceAboveBars - 6.dp)
                        .height(barAreaHeight + 12.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = if (rawMax > 0.0) formatCompactVnd(chartMax) else "0",
                        fontSize = 10.sp,
                        color = TextSecondary,
                        maxLines = 1
                    )
                    Text(
                        text = if (rawMax > 0.0) formatCompactVnd(chartMax / 2.0) else "",
                        fontSize = 10.sp,
                        color = TextSecondary,
                        maxLines = 1
                    )
                    Text(
                        text = "0",
                        fontSize = 10.sp,
                        color = TextSecondary,
                        maxLines = 1
                    )
                }

                Spacer(Modifier.width(6.dp))

                // Grid lines + Bars
                Box(modifier = Modifier.weight(1f)) {
                    // Horizontal grid lines matching barAreaHeight
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = headerSpaceAboveBars)
                            .height(barAreaHeight)
                    ) {
                        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                        val gridColor = Color(0xFFE2E8F0)
                        listOf(0f, size.height * 0.5f, size.height).forEachIndexed { idx, y ->
                            drawLine(
                                color = gridColor,
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = if (idx == 2) 2f else 1.5f,
                                pathEffect = if (idx == 2) null else dashEffect
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        monthlyData.forEachIndexed { index, month ->
                            val isSelected = index == selectedIndex
                            val totalTarget = if (chartMax > 0.0) (month.totalRevenue / chartMax).toFloat().coerceIn(0f, 1f) else 0f
                            val paidTarget = if (chartMax > 0.0) (month.totalPaid / chartMax).toFloat().coerceIn(0f, 1f) else 0f

                            val animatedTotal by animateFloatAsState(
                                targetValue = totalTarget,
                                animationSpec = tween(durationMillis = 450),
                                label = "totalBar_$index"
                            )
                            val animatedPaid by animateFloatAsState(
                                targetValue = paidTarget,
                                animationSpec = tween(durationMillis = 550),
                                label = "paidBar_$index"
                            )

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) LightMint.copy(alpha = 0.5f) else Color.Transparent)
                                    .clickable { selectedIndex = index }
                                    .padding(vertical = 4.dp, horizontal = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                // Value label above column
                                Text(
                                    text = if (month.totalRevenue > 0.0) formatCompactVnd(month.totalRevenue) else "-",
                                    fontSize = 10.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected && month.totalRevenue > 0.0) PrimaryGreen else TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Clip,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.height(16.dp)
                                )
                                Spacer(Modifier.height(4.dp))

                                // Bar column track
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(barAreaHeight),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    if (month.totalRevenue <= 0.0 && month.totalPaid <= 0.0) {
                                        Box(
                                            modifier = Modifier
                                                .width(24.dp)
                                                .height(4.dp)
                                                .background(Color(0xFFE2E8F0), RoundedCornerShape(2.dp))
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .width(if (isSelected) 28.dp else 24.dp)
                                                .fillMaxHeight(animatedTotal.coerceAtLeast(0.04f))
                                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                                .background(if (isSelected) Color(0xFF86EFAC) else Color(0xFFA7F3D0))
                                                .then(
                                                    if (isSelected) Modifier.border(
                                                        1.dp,
                                                        PrimaryGreen.copy(alpha = 0.65f),
                                                        RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)
                                                    ) else Modifier
                                                ),
                                            contentAlignment = Alignment.BottomCenter
                                        ) {
                                            if (paidTarget > 0f) {
                                                val paidFractionOfBilled = if (animatedTotal > 0f) {
                                                    (animatedPaid / animatedTotal).coerceIn(0f, 1f)
                                                } else 0f
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .fillMaxHeight(paidFractionOfBilled)
                                                        .background(
                                                            color = if (isSelected) PrimaryGreen else PrimaryGreen.copy(alpha = 0.85f),
                                                            shape = RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp)
                                                        )
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(Modifier.height(6.dp))

                                // X-axis month label
                                Text(
                                    text = formatShortMonthLabel(month.period),
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) PrimaryGreen else TextPrimary,
                                    maxLines = 1
                                )
                                Box(
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(width = if (isSelected) 16.dp else 0.dp, height = 3.dp)
                                        .background(PrimaryGreen, CircleShape)
                                )
                            }
                        }
                    }
                }
            }

            // Selected Month Detail Strip
            val selectedMonth = monthlyData.getOrNull(selectedIndex)
            if (selectedMonth != null) {
                val unpaid = selectedMonth.totalUnpaid.takeIf { it > 0.0 }
                    ?: (selectedMonth.totalRevenue - selectedMonth.totalPaid).coerceAtLeast(0.0)
                val monthRatio = if (selectedMonth.totalRevenue > 0.0) {
                    (selectedMonth.totalPaid / selectedMonth.totalRevenue).toFloat().coerceIn(0f, 1f)
                } else 0f

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = BackgroundGray,
                    border = BorderStroke(1.dp, BorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Chi tiết ${formatFullMonthLabel(selectedMonth.period)}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                            Text(
                                text = if (selectedMonth.invoiceCount > 0) "${selectedMonth.invoiceCount} hóa đơn" else if (selectedMonth.totalRevenue > 0.0) "Có phát sinh" else "Chưa phát sinh",
                                fontSize = 11.sp,
                                color = TextSecondary
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MonthMetricCell(
                                label = "Tổng hóa đơn",
                                value = formatVnd(selectedMonth.totalRevenue, formatter),
                                valueColor = TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            MonthMetricCell(
                                label = "Đã thu",
                                value = formatVnd(selectedMonth.totalPaid, formatter),
                                valueColor = PrimaryGreen,
                                modifier = Modifier.weight(1f)
                            )
                            MonthMetricCell(
                                label = "Còn nợ",
                                value = formatVnd(unpaid, formatter),
                                valueColor = if (unpaid > 0.0) AlertRed else TextSecondary,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        val animatedMonthRatio by animateFloatAsState(
                            targetValue = monthRatio,
                            animationSpec = tween(durationMillis = 400),
                            label = "monthProgress"
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color(0xFFE2E8F0))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(animatedMonthRatio)
                                    .background(PrimaryGreen, RoundedCornerShape(3.dp))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartLegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(color, RoundedCornerShape(3.dp))
        )
        Spacer(Modifier.width(5.dp))
        Text(label, fontSize = 11.sp, color = TextSecondary)
    }
}

@Composable
private fun MonthMetricCell(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(label, fontSize = 10.sp, color = TextSecondary, maxLines = 1)
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun formatVnd(amount: Double, formatter: NumberFormat): String {
    return try {
        formatter.format(amount)
    } catch (_: Exception) {
        "${amount.roundToInt()} đ"
    }
}

private fun computeNiceAxisMax(rawMax: Double): Double {
    if (rawMax <= 0.0) return 1_000_000.0
    val step = when {
        rawMax >= 20_000_000.0 -> 5_000_000.0
        rawMax >= 5_000_000.0 -> 2_000_000.0
        rawMax >= 1_000_000.0 -> 500_000.0
        else -> 200_000.0
    }
    return ceil((rawMax * 1.1) / step) * step
}

private fun formatCompactVnd(amount: Double): String {
    if (amount <= 0.0) return "0"
    return when {
        amount >= 1_000_000.0 -> {
            val millions = amount / 1_000_000.0
            if (millions % 1.0 < 0.05 || millions >= 10.0) {
                "${millions.roundToInt()}tr"
            } else {
                String.format(Locale("vi", "VN"), "%.1ftr", millions).replace(".0", "")
            }
        }
        amount >= 1_000.0 -> "${(amount / 1_000.0).roundToInt()}k"
        else -> "${amount.roundToInt()}"
    }
}

private fun formatShortMonthLabel(period: String): String {
    return try {
        val parts = period.split("-")
        if (parts.size >= 2) "T${parts[1].toInt()}" else period
    } catch (_: Exception) {
        period
    }
}

private fun formatFullMonthLabel(period: String): String {
    return try {
        val parts = period.split("-")
        if (parts.size >= 2) "tháng ${parts[1].toInt()}/${parts[0]}" else period
    } catch (_: Exception) {
        period
    }
}
