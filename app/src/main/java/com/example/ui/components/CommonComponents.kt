package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppUser
import com.example.data.model.JenisTransaksi
import com.example.data.model.Siswa
import com.example.data.model.Transaksi
import com.example.data.model.UserRole
import com.example.ui.theme.LocalSemanticFinanceColors
import com.google.firebase.Timestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatRupiah(amount: Long): String {
    val formatter = NumberFormat.getNumberInstance(Locale.forLanguageTag("id-ID"))
    return "Rp ${formatter.format(amount)}"
}

fun formatTanggal(timestamp: Timestamp?, fallback: Timestamp? = null): String {
    val date = (timestamp ?: fallback)?.toDate() ?: Date()
    val sdf = SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("id-ID"))
    return sdf.format(date)
}

fun formatTanggalMillis(millis: Long): String {
    val sdf = SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("id-ID"))
    return sdf.format(Date(millis))
}

@Composable
fun ProfileHeaderBar(
    user: AppUser,
    onCopyUid: (String) -> Unit,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboardManager = LocalClipboardManager.current
    val roleLabel = when (user.userRole) {
        UserRole.ADMIN -> "Admin Madrasah"
        UserRole.GURU -> if (user.kelas.isNotBlank()) "Guru Kelas ${user.kelas}" else "Guru Kelas"
        UserRole.ORTU -> "Orang Tua"
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.large,
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = roleLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = user.nama.ifBlank { "Pengguna" },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            clipboardManager.setText(AnnotatedString(user.uid))
                            onCopyUid(user.uid)
                        }
                        .padding(vertical = 2.dp)
                        .testTag("copy_uid_row")
                ) {
                    Text(
                        text = "UID: ${user.uid.take(10)}...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Salin UID akun",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            IconButton(
                onClick = onSignOutClick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("sign_out_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = "Keluar akun",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
fun HeroBalanceCard(
    title: String,
    balanceRupiah: Long,
    subtitle: String,
    totalSetor: Long? = null,
    totalTarik: Long? = null,
    modifier: Modifier = Modifier,
) {
    val semanticColors = LocalSemanticFinanceColors.current
    Card(
        shape = MaterialTheme.shapes.extraLarge,
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.tertiary
                        )
                    )
                )
                .padding(22.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                )
                Text(
                    text = formatRupiah(balanceRupiah),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                )

                if (totalSetor != null || totalTarik != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (totalSetor != null) {
                            Surface(
                                color = semanticColors.incomeContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "Pemasukan",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = semanticColors.onIncomeContainer
                                    )
                                    Text(
                                        text = formatRupiah(totalSetor),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = semanticColors.income,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        if (totalTarik != null) {
                            Surface(
                                color = semanticColors.expenseContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = "Pengeluaran",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = semanticColors.onExpenseContainer
                                    )
                                    Text(
                                        text = formatRupiah(totalTarik),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = semanticColors.expense,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TransaksiItemCard(
    transaksi: Transaksi,
    showStudentName: Boolean = true,
    onReceiptClick: (() -> Unit)? = null,
    receiptLabel: String = "Bukti / WA",
    onEditClick: (() -> Unit)? = null,
    onDeleteClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val semanticColors = LocalSemanticFinanceColors.current
    val isSetor = transaksi.jenisEnum == JenisTransaksi.SETOR
    val amountColor = if (isSetor) semanticColors.income else semanticColors.expense
    val badgeBg = if (isSetor) semanticColors.incomeContainer else semanticColors.expenseContainer
    val badgeTextColor =
        if (isSetor) semanticColors.onIncomeContainer else semanticColors.onExpenseContainer
    val prefix = if (isSetor) "+" else "-"

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium,
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("transaksi_card_${transaksi.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    color = badgeBg,
                    shape = CircleShape,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isSetor) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                            contentDescription = if (isSetor) "Pemasukan setoran" else "Pengeluaran penarikan",
                            tint = amountColor,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = badgeBg,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (isSetor) "Setor" else "Tarik",
                                style = MaterialTheme.typography.labelMedium,
                                color = badgeTextColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = formatTanggal(transaksi.tanggal, transaksi.createdAt),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (showStudentName) {
                        Text(
                            text = "${transaksi.nama_siswa} (${transaksi.kelas})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (transaksi.keterangan.isNotBlank()) {
                        Text(
                            text = transaksi.keterangan,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        text = "Dicatat oleh: ${transaksi.nama_guru.ifBlank { "Guru" }}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = "$prefix ${formatRupiah(transaksi.nominal)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = amountColor
                )
            }

            if (onReceiptClick != null || onEditClick != null || onDeleteClick != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onReceiptClick != null) {
                        TextButton(
                            onClick = onReceiptClick,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("bukti_transaksi_${transaksi.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ReceiptLong,
                                contentDescription = null,
                                tint = semanticColors.income,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(receiptLabel, color = semanticColors.income)
                        }
                    }
                    if (onEditClick != null) {
                        TextButton(
                            onClick = onEditClick,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("koreksi_transaksi_${transaksi.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Koreksi")
                        }
                    }
                    if (onDeleteClick != null) {
                        TextButton(
                            onClick = onDeleteClick,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("batal_transaksi_${transaksi.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Batalkan", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.large,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_savings),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .height(140.dp)
                    .fillMaxWidth(0.7f)
                    .clip(RoundedCornerShape(16.dp))
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CatatTransaksiSheet(
    siswaList: List<Siswa>,
    initialSiswa: Siswa?,
    allowTarik: Boolean,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (siswa: Siswa, nominal: Long, jenis: JenisTransaksi, tanggalMillis: Long, keterangan: String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val semanticColors = LocalSemanticFinanceColors.current

    var selectedSiswa by remember(initialSiswa, siswaList) {
        mutableStateOf(initialSiswa ?: siswaList.firstOrNull())
    }
    var siswaDropdownExpanded by remember { mutableStateOf(false) }
    var selectedJenis by remember { mutableStateOf(JenisTransaksi.SETOR) }
    var nominalText by remember { mutableStateOf("") }
    var keterangan by remember { mutableStateOf("") }
    var selectedDateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = selectedDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { selectedDateMillis = it }
                        showDatePicker = false
                    }
                ) {
                    Text("Pilih", style = MaterialTheme.typography.labelLarge)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Batal", style = MaterialTheme.typography.labelLarge)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = if (allowTarik) "Catat Transaksi Tabungan" else "Catat Setoran Siswa",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (allowTarik) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FilterChip(
                        selected = selectedJenis == JenisTransaksi.SETOR,
                        onClick = { selectedJenis = JenisTransaksi.SETOR },
                        label = {
                            Text(
                                "Setor (Pemasukan)",
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
                        leadingIcon = if (selectedJenis == JenisTransaksi.SETOR) {
                            { Icon(Icons.Default.Check, contentDescription = null) }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = semanticColors.incomeContainer,
                            selectedLabelColor = semanticColors.onIncomeContainer
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("jenis_setor_chip")
                    )
                    FilterChip(
                        selected = selectedJenis == JenisTransaksi.TARIK,
                        onClick = { selectedJenis = JenisTransaksi.TARIK },
                        label = {
                            Text(
                                "Tarik (Keluar)",
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
                        leadingIcon = if (selectedJenis == JenisTransaksi.TARIK) {
                            { Icon(Icons.Default.Check, contentDescription = null) }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = semanticColors.expenseContainer,
                            selectedLabelColor = semanticColors.onExpenseContainer
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("jenis_tarik_chip")
                    )
                }
            }

            // Student Selector
            Box {
                OutlinedButton(
                    onClick = { siswaDropdownExpanded = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("select_siswa_button")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedSiswa?.let {
                                    "${it.nama} • Kelas ${it.kelas}"
                                } ?: "Pilih Siswa",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (selectedSiswa != null) {
                                Text(
                                    text = "Saldo saat ini: ${formatRupiah(selectedSiswa!!.saldo)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(Icons.Default.ExpandMore, contentDescription = "Pilih siswa")
                    }
                }
                DropdownMenu(
                    expanded = siswaDropdownExpanded,
                    onDismissRequest = { siswaDropdownExpanded = false }
                ) {
                    siswaList.forEach { s ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "${s.nama} (${s.kelas}) — ${formatRupiah(s.saldo)}",
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            },
                            onClick = {
                                selectedSiswa = s
                                siswaDropdownExpanded = false
                            }
                        )
                    }
                }
            }

            // Nominal input
            OutlinedTextField(
                value = nominalText,
                onValueChange = { input ->
                    nominalText = input.filter { it.isDigit() }
                    validationError = null
                },
                label = { Text("Nominal (Rp)", style = MaterialTheme.typography.bodyLarge) },
                placeholder = { Text("Contoh: 20000") },
                prefix = { Text("Rp ", style = MaterialTheme.typography.titleMedium) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                textStyle = MaterialTheme.typography.titleLarge,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("nominal_input")
            )

            // Quick amount chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(5000L, 10000L, 20000L, 50000L).forEach { quick ->
                    OutlinedButton(
                        onClick = {
                            nominalText = quick.toString()
                            validationError = null
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(formatRupiah(quick), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // Date selector
            OutlinedButton(
                onClick = { showDatePicker = true },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("tanggal_picker_button")
            ) {
                Icon(Icons.Default.CalendarMonth, contentDescription = null)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Tanggal: ${formatTanggalMillis(selectedDateMillis)}",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            // Keterangan
            OutlinedTextField(
                value = keterangan,
                onValueChange = { if (it.length <= 200) keterangan = it },
                label = { Text("Keterangan", style = MaterialTheme.typography.bodyLarge) },
                placeholder = { Text("Contoh: Tabungan Jumat berkah") },
                singleLine = false,
                maxLines = 3,
                textStyle = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("keterangan_input")
            )

            if (validationError != null) {
                Text(
                    text = validationError.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            val buttonColor = if (selectedJenis == JenisTransaksi.SETOR) {
                semanticColors.income
            } else {
                semanticColors.expense
            }

            Button(
                onClick = {
                    val siswaTarget = selectedSiswa
                    val nominalVal = nominalText.toLongOrNull() ?: 0L
                    when {
                        siswaTarget == null ->
                            validationError = "Pilih siswa terlebih dahulu."
                        nominalVal <= 0L ->
                            validationError = "Masukkan nominal lebih dari Rp 0."
                        nominalVal > 100_000_000L ->
                            validationError = "Nominal maksimal Rp 100.000.000."
                        selectedJenis == JenisTransaksi.TARIK && nominalVal > siswaTarget.saldo ->
                            validationError = "Saldo siswa (${formatRupiah(siswaTarget.saldo)}) tidak mencukupi."
                        else -> onSubmit(
                            siswaTarget,
                            nominalVal,
                            selectedJenis,
                            selectedDateMillis,
                            keterangan
                        )
                    }
                },
                enabled = !isSubmitting && siswaList.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = buttonColor,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .testTag("submit_transaksi_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.5.dp
                    )
                } else {
                    Text(
                        text = if (selectedJenis == JenisTransaksi.SETOR) {
                            "Simpan Setoran"
                        } else {
                            "Simpan Penarikan"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
