package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AppUser
import com.example.data.model.JenisTransaksi
import com.example.data.model.Siswa
import com.example.data.model.Transaksi
import com.example.data.model.UiState
import com.example.ui.ActionFeedback
import com.example.ui.components.CatatTransaksiSheet
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.HeroBalanceCard
import com.example.ui.components.ProfileHeaderBar
import com.example.ui.components.TransaksiItemCard
import com.example.ui.components.formatRupiah
import com.example.ui.theme.LocalSemanticFinanceColors

private enum class GuruTab(val label: String, val icon: ImageVector) {
    SISWA("Siswa Kelas", Icons.Default.Groups),
    RIWAYAT("Riwayat Setoran", Icons.Default.History)
}

@Composable
fun GuruDashboardScreen(
    currentUser: AppUser,
    siswaState: UiState<List<Siswa>>,
    transaksiState: UiState<List<Transaksi>>,
    feedback: ActionFeedback,
    onClearFeedback: () -> Unit,
    onCatatSetoran: (siswa: Siswa, nominal: Long, tanggalMillis: Long, keterangan: String, onSuccess: () -> Unit) -> Unit,
    onSignOut: () -> Unit,
) {
    var selectedTab by remember { mutableStateOf(GuruTab.SISWA) }
    var showSetorSheet by remember { mutableStateOf(false) }
    var selectedSiswa by remember { mutableStateOf<Siswa?>(null) }

    val semanticColors = LocalSemanticFinanceColors.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedback.successMessage, feedback.errorMessage) {
        val msg = feedback.successMessage ?: feedback.errorMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            onClearFeedback()
        }
    }

    val siswaList = (siswaState as? UiState.Success)?.data.orEmpty()
    val transaksiList = (transaksiState as? UiState.Success)?.data.orEmpty()

    if (showSetorSheet) {
        CatatTransaksiSheet(
            siswaList = siswaList,
            initialSiswa = selectedSiswa,
            allowTarik = false,
            isSubmitting = feedback.isSubmitting,
            onDismiss = { showSetorSheet = false },
            onSubmit = { siswa, nominal, _, tanggalMillis, keterangan ->
                onCatatSetoran(siswa, nominal, tanggalMillis, keterangan) {
                    showSetorSheet = false
                }
            }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        GuruTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelMedium) },
                                modifier = Modifier.testTag("guru_tab_${tab.name.lowercase()}")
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
                if (useRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        GuruTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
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
                                onCopyUid = {},
                                onSignOutClick = onSignOut
                            )
                        }

                        if (currentUser.kelas.isBlank()) {
                            item {
                                EmptyStateCard(
                                    title = "Kelas Belum Ditentukan",
                                    message = "Hubungi Admin Madrasah agar menetapkan kelas yang Anda ampu sebelum mencatat setoran."
                                )
                            }
                        } else {
                            val totalSaldoKelas = siswaList.sumOf { it.saldo }
                            val totalSetorKelas = transaksiList
                                .filter { it.jenisEnum == JenisTransaksi.SETOR }
                                .sumOf { it.nominal }

                            item {
                                HeroBalanceCard(
                                    title = "Total Saldo Kelas ${currentUser.kelas}",
                                    balanceRupiah = totalSaldoKelas,
                                    subtitle = "${siswaList.size} siswa • ${transaksiList.size} transaksi tercatat",
                                    totalSetor = totalSetorKelas
                                )
                            }

                            item {
                                Button(
                                    onClick = {
                                        selectedSiswa = siswaList.firstOrNull()
                                        showSetorSheet = true
                                    },
                                    enabled = siswaList.isNotEmpty(),
                                    shape = RoundedCornerShape(18.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = semanticColors.income,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(62.dp)
                                        .testTag("guru_catat_setoran_button")
                                ) {
                                    Icon(Icons.Default.AddCircle, contentDescription = null)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Catat Setoran",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            when (selectedTab) {
                                GuruTab.SISWA -> {
                                    item {
                                        Text(
                                            text = "Daftar Siswa Kelas ${currentUser.kelas}",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                    }

                                    when (siswaState) {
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
                                                text = siswaState.message,
                                                color = MaterialTheme.colorScheme.error,
                                                style = MaterialTheme.typography.bodyLarge
                                            )
                                        }
                                        is UiState.Success -> {
                                            if (siswaList.isEmpty()) {
                                                item {
                                                    EmptyStateCard(
                                                        title = "Belum Ada Siswa di Kelas ${currentUser.kelas}",
                                                        message = "Admin Madrasah perlu menambahkan data siswa untuk kelas ini terlebih dahulu."
                                                    )
                                                }
                                            } else {
                                                items(siswaList, key = { it.id }) { siswa ->
                                                    GuruSiswaCard(
                                                        siswa = siswa,
                                                        onSetorClick = {
                                                            selectedSiswa = siswa
                                                            showSetorSheet = true
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                GuruTab.RIWAYAT -> {
                                    item {
                                        Text(
                                            text = "Riwayat Setoran Kelas ${currentUser.kelas}",
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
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
                                            if (transaksiList.isEmpty()) {
                                                item {
                                                    EmptyStateCard(
                                                        title = "Belum Ada Riwayat Setoran",
                                                        message = "Tekan tombol Catat Setoran di atas untuk mulai mencatat tabungan siswa."
                                                    )
                                                }
                                            } else {
                                                items(transaksiList, key = { it.id }) { trx ->
                                                    TransaksiItemCard(transaksi = trx)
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
    }
}

@Composable
private fun GuruSiswaCard(
    siswa: Siswa,
    onSetorClick: () -> Unit,
) {
    val semanticColors = LocalSemanticFinanceColors.current
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium,
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("guru_siswa_card_${siswa.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = siswa.nama,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "NIS: ${siswa.nis} • Kelas ${siswa.kelas}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Saldo: ${formatRupiah(siswa.saldo)}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = semanticColors.income
                )
            }

            Button(
                onClick = onSetorClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = semanticColors.income,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("guru_setor_siswa_${siswa.id}")
            ) {
                Text(
                    text = "Setor",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
