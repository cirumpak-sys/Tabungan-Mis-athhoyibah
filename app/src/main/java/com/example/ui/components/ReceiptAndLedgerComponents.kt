package com.example.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.TabunganRepository
import com.example.data.model.JenisTransaksi
import com.example.data.model.Siswa
import com.example.data.model.Transaksi
import com.example.data.model.TransaksiReceipt
import com.example.ui.theme.LocalSemanticFinanceColors

fun normalizeWhatsAppPhone(raw: String): String {
    val digits = raw.filter { it.isDigit() }
    return when {
        digits.isEmpty() -> ""
        digits.startsWith("0") -> "62" + digits.drop(1)
        digits.startsWith("8") -> "62$digits"
        else -> digits
    }
}

fun buildReceiptFromTransaksi(trx: Transaksi, siswa: Siswa?): TransaksiReceipt {
    val tanggalMs = (trx.tanggal ?: trx.createdAt)?.toDate()?.time ?: System.currentTimeMillis()
    return TransaksiReceipt(
        transaksiId = trx.id,
        siswaId = trx.id_siswa,
        nis = siswa?.nis.orEmpty(),
        namaSiswa = trx.nama_siswa.ifBlank { siswa?.nama.orEmpty() },
        kelas = trx.kelas.ifBlank { siswa?.kelas.orEmpty() },
        noHpOrtu = siswa?.no_hp_ortu.orEmpty(),
        jenis = trx.jenisEnum,
        nominal = trx.nominal,
        sisaSaldo = siswa?.saldo ?: 0L,
        tanggalMillis = tanggalMs,
        keterangan = trx.keterangan,
        namaPencatat = trx.nama_guru,
    )
}

fun buildWhatsAppReceiptMessage(receipt: TransaksiReceipt): String {
    val isSetor = receipt.jenis == JenisTransaksi.SETOR
    val jenisLabel = if (isSetor) "Saldo Masuk (Setoran)" else "Saldo Keluar (Penarikan)"
    val prefix = if (isSetor) "+" else "-"
    val ketText = receipt.keterangan.ifBlank { "-" }
    val nisText = receipt.nis.ifBlank { "-" }
    return buildString {
        appendLine("*BUKTI TRANSAKSI TABUNGAN*")
        appendLine("*MIS Atthoyyibah*")
        appendLine("------------------------")
        appendLine("Nama Siswa : ${receipt.namaSiswa}")
        appendLine("NIS        : $nisText")
        appendLine("Kelas      : ${receipt.kelas}")
        appendLine("Tanggal    : ${formatTanggalMillis(receipt.tanggalMillis)}")
        appendLine("Jenis      : $jenisLabel")
        appendLine("Nominal    : $prefix ${formatRupiah(receipt.nominal)}")
        appendLine("Keterangan : $ketText")
        appendLine("Pencatat   : ${receipt.namaPencatat.ifBlank { "Guru Kelas" }}")
        appendLine("------------------------")
        appendLine("*Sisa Saldo Sekarang : ${formatRupiah(receipt.sisaSaldo)}*")
        appendLine()
        append("Terima kasih atas kepercayaan Bapak/Ibu.")
    }
}

fun buildWhatsAppSummaryMessage(
    siswa: Siswa,
    totalSetor: Long,
    totalTarik: Long,
    latestTrx: Transaksi?,
): String {
    return buildString {
        appendLine("*LAPORAN SALDO TABUNGAN SISWA*")
        appendLine("*MIS Atthoyyibah*")
        appendLine("------------------------")
        appendLine("Nama Siswa    : ${siswa.nama}")
        appendLine("NIS           : ${siswa.nis}")
        appendLine("Kelas         : ${siswa.kelas}")
        appendLine("Total Setoran : ${formatRupiah(totalSetor)}")
        appendLine("Total Tarikan : ${formatRupiah(totalTarik)}")
        if (latestTrx != null) {
            val isSetor = latestTrx.jenisEnum == JenisTransaksi.SETOR
            val label = if (isSetor) "Setor" else "Tarik"
            val prefix = if (isSetor) "+" else "-"
            appendLine(
                "Transaksi Terakhir : $label $prefix ${formatRupiah(latestTrx.nominal)} (${formatTanggal(latestTrx.tanggal, latestTrx.createdAt)})"
            )
        }
        appendLine("------------------------")
        appendLine("*Sisa Saldo Saat Ini : ${formatRupiah(siswa.saldo)}*")
        appendLine()
        append("Terima kasih atas kepercayaan Bapak/Ibu.")
    }
}

fun sharePlainText(context: Context, title: String, message: String) {
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, message)
    }
    context.startActivity(Intent.createChooser(shareIntent, title))
}

fun openWhatsAppWithMessage(
    context: Context,
    rawPhone: String,
    message: String,
    onFallbackShare: () -> Unit = {},
) {
    val normalized = normalizeWhatsAppPhone(rawPhone)
    val encodedText = Uri.encode(message)
    val waUrl = if (normalized.length >= 8) {
        "https://wa.me/$normalized?text=$encodedText"
    } else {
        "https://wa.me/?text=$encodedText"
    }
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(waUrl))
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        onFallbackShare()
        sharePlainText(context, "Kirim Bukti Tabungan", message)
    }
}

@Composable
fun BuktiTransaksiDialog(
    receipt: TransaksiReceipt,
    canSendWhatsApp: Boolean = true,
    isSavingPhone: Boolean = false,
    onSavePhone: ((siswaId: String, newPhone: String) -> Unit)? = null,
    onCopyMessage: (String) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val semanticColors = LocalSemanticFinanceColors.current

    val isSetor = receipt.jenis == JenisTransaksi.SETOR
    val accentColor = if (isSetor) semanticColors.income else semanticColors.expense
    val containerColor = if (isSetor) semanticColors.incomeContainer else semanticColors.expenseContainer
    val onContainerColor = if (isSetor) semanticColors.onIncomeContainer else semanticColors.onExpenseContainer
    val prefix = if (isSetor) "+" else "-"
    val jenisLabel = if (isSetor) "Saldo Masuk (Setoran)" else "Saldo Keluar (Penarikan)"

    var phoneInput by remember(receipt) { mutableStateOf(receipt.noHpOrtu) }
    val normalizedPhone = normalizeWhatsAppPhone(phoneInput)
    val waMessage = remember(receipt) { buildWhatsAppReceiptMessage(receipt) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ReceiptLong,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text("Bukti Transaksi", style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = containerColor,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = jenisLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = onContainerColor
                        )
                        Text(
                            text = "$prefix ${formatRupiah(receipt.nominal)}",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ReceiptLine("Siswa", receipt.namaSiswa)
                        ReceiptLine("NIS / Kelas", "${receipt.nis.ifBlank { "-" }} • Kelas ${receipt.kelas}")
                        ReceiptLine("Tanggal", formatTanggalMillis(receipt.tanggalMillis))
                        ReceiptLine("Keterangan", receipt.keterangan.ifBlank { "-" })
                        ReceiptLine("Pencatat", receipt.namaPencatat.ifBlank { "Guru Kelas" })
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Sisa Saldo Terkini",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = formatRupiah(receipt.sisaSaldo),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = semanticColors.income
                            )
                        }
                    }
                }

                if (canSendWhatsApp) {
                    OutlinedTextField(
                        value = phoneInput,
                        onValueChange = { if (it.length <= 25) phoneInput = it },
                        label = { Text("No. WhatsApp Orang Tua (Opsional)") },
                        placeholder = { Text("Contoh: 081234567890") },
                        supportingText = {
                            Text(
                                if (normalizedPhone.length >= 8) {
                                    "Akan membuka chat wa.me/$normalizedPhone"
                                } else {
                                    "Kosongkan jika ingin memilih kontak langsung di WhatsApp."
                                }
                            )
                        },
                        leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_wa_phone_ortu")
                    )

                    if (
                        onSavePhone != null &&
                        phoneInput.trim() != receipt.noHpOrtu.trim() &&
                        receipt.siswaId.isNotBlank()
                    ) {
                        TextButton(
                            enabled = !isSavingPhone,
                            onClick = { onSavePhone(receipt.siswaId, phoneInput.trim()) },
                            modifier = Modifier.testTag("save_wa_phone_button")
                        ) {
                            Text("Simpan No. WA ke Profil ${receipt.namaSiswa}")
                        }
                    }

                    Button(
                        onClick = {
                            openWhatsAppWithMessage(
                                context = context,
                                rawPhone = phoneInput,
                                message = waMessage,
                                onFallbackShare = {
                                    onCopyMessage("WhatsApp tidak ditemukan, membuka menu bagikan.")
                                }
                            )
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = semanticColors.income,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("kirim_wa_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (normalizedPhone.length >= 8) {
                                "Kirim via WhatsApp (wa.me)"
                            } else {
                                "Kirim via WhatsApp (Pilih Kontak)"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(waMessage))
                            onCopyMessage("Teks bukti transaksi disalin.")
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("copy_receipt_button")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Salin")
                    }
                    OutlinedButton(
                        onClick = { sharePlainText(context, "Bukti Transaksi ${receipt.namaSiswa}", waMessage) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("share_receipt_button")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Bagikan")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("close_receipt_button")
            ) {
                Text("Tutup")
            }
        }
    )
}

@Composable
private fun ReceiptLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetailSiswaSheet(
    siswa: Siswa,
    transaksiList: List<Transaksi>,
    onDismiss: () -> Unit,
    onCatatTransaksi: (Siswa) -> Unit,
    onOpenReceipt: (Transaksi) -> Unit,
    onEditSiswa: ((Siswa) -> Unit)? = null,
    onKoreksiTransaksi: ((Transaksi) -> Unit)? = null,
    onDeleteTransaksi: ((Transaksi) -> Unit)? = null,
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val semanticColors = LocalSemanticFinanceColors.current

    val studentTrx = remember(transaksiList, siswa.id) {
        transaksiList.filter { it.id_siswa == siswa.id }
    }
    val totalSetor = remember(studentTrx) {
        studentTrx.filter { it.jenisEnum == JenisTransaksi.SETOR }.sumOf { it.nominal }
    }
    val totalTarik = remember(studentTrx) {
        studentTrx.filter { it.jenisEnum == JenisTransaksi.TARIK }.sumOf { it.nominal }
    }
    val isOrtuUnlinked = siswa.id_ortu.isBlank() || siswa.id_ortu == TabunganRepository.UNLINKED_ORTU_ID

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Buku Tabungan Siswa",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = siswa.nama,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "NIS ${siswa.nis} • Kelas ${siswa.kelas}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (isOrtuUnlinked) "Akun Ortu: Belum tertaut" else "Akun Ortu: Tertaut",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isOrtuUnlinked) MaterialTheme.colorScheme.tertiary else semanticColors.income
                    )
                    if (siswa.no_hp_ortu.isNotBlank()) {
                        Text(
                            text = "No. WA Ortu: ${siswa.no_hp_ortu}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (onEditSiswa != null) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onEditSiswa(siswa)
                        },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Edit")
                    }
                }
            }

            HeroBalanceCard(
                title = "Saldo Tabungan ${siswa.nama}",
                balanceRupiah = siswa.saldo,
                subtitle = "${studentTrx.size} transaksi tercatat",
                totalSetor = totalSetor,
                totalTarik = totalTarik
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        onDismiss()
                        onCatatTransaksi(siswa)
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("detail_siswa_catat_button")
                ) {
                    Icon(Icons.Default.AddCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Catat Transaksi")
                }

                OutlinedButton(
                    onClick = {
                        val msg = buildWhatsAppSummaryMessage(
                            siswa = siswa,
                            totalSetor = totalSetor,
                            totalTarik = totalTarik,
                            latestTrx = studentTrx.firstOrNull()
                        )
                        openWhatsAppWithMessage(
                            context = context,
                            rawPhone = siswa.no_hp_ortu,
                            message = msg
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("detail_siswa_kirim_wa_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Rekap WA")
                }
            }

            Text(
                text = "Riwayat Transaksi (${studentTrx.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            if (studentTrx.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            RoundedCornerShape(12.dp)
                        )
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Belum ada riwayat transaksi untuk siswa ini.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                studentTrx.forEach { trx ->
                    TransaksiItemCard(
                        transaksi = trx,
                        showStudentName = false,
                        onReceiptClick = { onOpenReceipt(trx) },
                        onEditClick = onKoreksiTransaksi?.let { cb -> { cb(trx) } },
                        onDeleteClick = onDeleteTransaksi?.let { cb -> { cb(trx) } }
                    )
                }
            }
        }
    }
}
