package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AppUser
import com.example.data.model.JenisTransaksi
import com.example.data.model.Siswa
import com.example.data.model.Transaksi
import com.example.data.model.TransaksiReceipt
import com.example.data.model.UiState
import com.example.ui.components.BuktiTransaksiDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.HeroBalanceCard
import com.example.ui.components.ProfileHeaderBar
import com.example.ui.components.TransaksiItemCard
import com.example.ui.components.buildReceiptFromTransaksi
import kotlinx.coroutines.launch

@Composable
fun OrtuDashboardScreen(
    currentUser: AppUser,
    siswaState: UiState<List<Siswa>>,
    transaksiState: UiState<List<Transaksi>>,
    onSignOut: () -> Unit,
) {
    val clipboardManager = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var selectedChildId by remember { mutableStateOf<String?>(null) }
    var jenisFilter by remember { mutableStateOf<JenisTransaksi?>(null) }
    var activeReceipt by remember { mutableStateOf<TransaksiReceipt?>(null) }

    val children = (siswaState as? UiState.Success)?.data.orEmpty()
    val allTransactions = (transaksiState as? UiState.Success)?.data.orEmpty()
    val childrenMap = remember(children) { children.associateBy { it.id } }

    val activeChild = children.firstOrNull { it.id == selectedChildId } ?: children.firstOrNull()
    val childTransactions = remember(allTransactions, activeChild, children.size) {
        if (activeChild != null && children.size > 1) {
            allTransactions.filter { it.id_siswa == activeChild.id }
        } else {
            allTransactions
        }
    }
    val filteredTransactions = remember(childTransactions, jenisFilter) {
        val jf = jenisFilter
        if (jf == null) childTransactions
        else childTransactions.filter { it.jenisEnum == jf }
    }

    activeReceipt?.let { receipt ->
        BuktiTransaksiDialog(
            receipt = receipt,
            canSendWhatsApp = false,
            onCopyMessage = { msg ->
                scope.launch { snackbarHostState.showSnackbar(msg) }
            },
            onDismiss = { activeReceipt = null }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    ProfileHeaderBar(
                        user = currentUser,
                        onCopyUid = {
                            scope.launch {
                                snackbarHostState.showSnackbar("UID akun disalin ke papan klip.")
                            }
                        },
                        onSignOutClick = onSignOut
                    )
                }

                item {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Visibility,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "Mode Hanya Baca — Pantau saldo dan riwayat tabungan anak Anda secara langsung.",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                when (siswaState) {
                    is UiState.Loading -> item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }

                    is UiState.Error -> item {
                        Text(
                            text = siswaState.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }

                    is UiState.Success -> {
                        if (children.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    title = "Data Anak Belum Tertaut",
                                    message = "Berikan UID akun Anda di bawah ini kepada Admin Madrasah untuk menautkan data tabungan anak Anda."
                                )
                            }
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surface
                                    ),
                                    shape = MaterialTheme.shapes.large,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(18.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "UID Akun Orang Tua Anda",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = currentUser.uid,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                clipboardManager.setText(AnnotatedString(currentUser.uid))
                                                scope.launch {
                                                    snackbarHostState.showSnackbar("UID berhasil disalin.")
                                                }
                                            },
                                            modifier = Modifier.testTag("ortu_copy_uid_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.ContentCopy,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Salin UID")
                                        }
                                    }
                                }
                            }
                        } else {
                            if (children.size > 1) {
                                item {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(children, key = { it.id }) { child ->
                                            FilterChip(
                                                selected = activeChild?.id == child.id,
                                                onClick = { selectedChildId = child.id },
                                                label = {
                                                    Text(
                                                        "${child.nama} (${child.kelas})",
                                                        style = MaterialTheme.typography.labelLarge
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            val displayedChild = activeChild!!
                            val totalSetor = childTransactions
                                .filter { it.jenisEnum == JenisTransaksi.SETOR }
                                .sumOf { it.nominal }
                            val totalTarik = childTransactions
                                .filter { it.jenisEnum == JenisTransaksi.TARIK }
                                .sumOf { it.nominal }

                            item {
                                HeroBalanceCard(
                                    title = "Saldo ${displayedChild.nama}",
                                    balanceRupiah = displayedChild.saldo,
                                    subtitle = "NIS: ${displayedChild.nis} • Kelas ${displayedChild.kelas}",
                                    totalSetor = totalSetor,
                                    totalTarik = totalTarik
                                )
                            }

                            item {
                                Text(
                                    text = "Riwayat Transaksi Anak",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }

                            if (childTransactions.isNotEmpty()) {
                                item {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        FilterChip(
                                            selected = jenisFilter == null,
                                            onClick = { jenisFilter = null },
                                            label = { Text("Semua") },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        )
                                        FilterChip(
                                            selected = jenisFilter == JenisTransaksi.SETOR,
                                            onClick = { jenisFilter = JenisTransaksi.SETOR },
                                            label = { Text("Setor") },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        )
                                        FilterChip(
                                            selected = jenisFilter == JenisTransaksi.TARIK,
                                            onClick = { jenisFilter = JenisTransaksi.TARIK },
                                            label = { Text("Tarik") },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        )
                                    }
                                }
                            }

                            when (transaksiState) {
                                is UiState.Loading -> item {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(24.dp),
                                        contentAlignment = Alignment.Center
                                    ) { CircularProgressIndicator() }
                                }
                                is UiState.Error -> item {
                                    Text(
                                        text = transaksiState.message,
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                }
                                is UiState.Success -> {
                                    if (childTransactions.isEmpty()) {
                                        item {
                                            EmptyStateCard(
                                                title = "Belum Ada Transaksi",
                                                message = "Riwayat setoran dan penarikan tabungan ${displayedChild.nama} akan muncul di sini."
                                            )
                                        }
                                    } else if (filteredTransactions.isEmpty()) {
                                        item {
                                            EmptyStateCard(
                                                title = "Tidak Ada Transaksi",
                                                message = "Belum ada transaksi ${jenisFilter?.displayLabel ?: ""} untuk ${displayedChild.nama}."
                                            )
                                        }
                                    } else {
                                        items(filteredTransactions, key = { it.id }) { trx ->
                                            TransaksiItemCard(
                                                transaksi = trx,
                                                showStudentName = false,
                                                onReceiptClick = {
                                                    activeReceipt = buildReceiptFromTransaksi(
                                                        trx,
                                                        childrenMap[trx.id_siswa] ?: displayedChild
                                                    )
                                                },
                                                receiptLabel = "Lihat Bukti"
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
    }
}
