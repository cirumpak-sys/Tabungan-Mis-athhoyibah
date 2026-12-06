package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SupervisorAccount
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.TabunganRepository
import com.example.data.model.AppUser
import com.example.data.model.JenisTransaksi
import com.example.data.model.Siswa
import com.example.data.model.Transaksi
import com.example.data.model.TransaksiReceipt
import com.example.data.model.UiState
import com.example.data.model.UserRole
import com.example.ui.ActionFeedback
import com.example.ui.components.BuktiTransaksiDialog
import com.example.ui.components.CatatTransaksiSheet
import com.example.ui.components.DetailSiswaSheet
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.HeroBalanceCard
import com.example.ui.components.ProfileHeaderBar
import com.example.ui.components.TransaksiItemCard
import com.example.ui.components.buildReceiptFromTransaksi
import com.example.ui.components.formatRupiah
import kotlinx.coroutines.launch

private enum class AdminTab(val label: String, val icon: ImageVector) {
    RINGKASAN("Ringkasan", Icons.Default.AccountBalance),
    SISWA("Siswa", Icons.Default.Groups),
    GURU("Guru & Akun", Icons.Default.SupervisorAccount)
}

@Composable
fun AdminDashboardScreen(
    currentUser: AppUser,
    siswaState: UiState<List<Siswa>>,
    transaksiState: UiState<List<Transaksi>>,
    allUsersState: UiState<List<AppUser>>,
    feedback: ActionFeedback,
    onClearFeedback: () -> Unit,
    onAddSiswa: (nis: String, nama: String, kelas: String, idOrtu: String, saldoAwal: Long, noHpOrtu: String, onSuccess: () -> Unit) -> Unit,
    onUpdateSiswa: (siswaId: String, nis: String, nama: String, kelas: String, idOrtu: String, noHpOrtu: String, onSuccess: () -> Unit) -> Unit,
    onSaveNoHpOrtu: (siswaId: String, noHpOrtu: String, onSuccess: () -> Unit) -> Unit,
    onImportSiswaBatch: (rows: List<TabunganRepository.SiswaImportRow>, onSuccess: () -> Unit) -> Unit,
    onNaikKelas: (siswaIds: List<String>, kelasTujuan: String, onSuccess: () -> Unit) -> Unit,
    onDeleteSiswa: (siswaId: String) -> Unit,
    onSaveUserRole: (uid: String, nama: String, role: UserRole, kelas: String, email: String?, onSuccess: () -> Unit) -> Unit,
    onDeleteUser: (uid: String) -> Unit,
    onCatatTransaksi: (siswa: Siswa, nominal: Long, jenis: JenisTransaksi, tanggalMillis: Long, keterangan: String, onSuccess: (TransaksiReceipt) -> Unit) -> Unit,
    onKoreksiTransaksi: (transaksiId: String, newNominal: Long, newJenis: JenisTransaksi, newTanggalMillis: Long, newKeterangan: String, onSuccess: () -> Unit) -> Unit,
    onDeleteTransaksi: (transaksiId: String, onSuccess: () -> Unit) -> Unit,
    onSignOut: () -> Unit,
) {
    var selectedTab by remember { mutableStateOf(AdminTab.RINGKASAN) }
    var selectedRingkasanKelas by remember { mutableStateOf("") }
    var ringkasanTransaksiQuery by remember { mutableStateOf("") }
    var ringkasanJenisFilter by remember { mutableStateOf<JenisTransaksi?>(null) }
    var siswaSearchQuery by remember { mutableStateOf("") }
    var siswaKelasFilter by remember { mutableStateOf("") }
    var onlyUnlinkedSiswa by remember { mutableStateOf(false) }
    var userSearchQuery by remember { mutableStateOf("") }
    var userRoleFilter by remember { mutableStateOf<UserRole?>(null) }

    var showTransaksiSheet by remember { mutableStateOf(false) }
    var preselectedSiswa by remember { mutableStateOf<Siswa?>(null) }
    var detailSiswaId by remember { mutableStateOf<String?>(null) }
    var activeReceipt by remember { mutableStateOf<TransaksiReceipt?>(null) }
    var showAddSiswaDialog by remember { mutableStateOf(false) }
    var editingSiswa by remember { mutableStateOf<Siswa?>(null) }
    var showImportSiswaDialog by remember { mutableStateOf(false) }
    var showNaikKelasDialog by remember { mutableStateOf(false) }
    var editingUser by remember { mutableStateOf<AppUser?>(null) }
    var showAddGuruDialog by remember { mutableStateOf(false) }
    var pendingDeleteSiswa by remember { mutableStateOf<Siswa?>(null) }
    var pendingDeleteUser by remember { mutableStateOf<AppUser?>(null) }
    var editingTransaksi by remember { mutableStateOf<Transaksi?>(null) }
    var pendingDeleteTransaksi by remember { mutableStateOf<Transaksi?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(feedback.successMessage, feedback.errorMessage) {
        val msg = feedback.successMessage ?: feedback.errorMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            onClearFeedback()
        }
    }

    val siswaList = (siswaState as? UiState.Success)?.data.orEmpty()
    val transaksiList = (transaksiState as? UiState.Success)?.data.orEmpty()
    val usersList = (allUsersState as? UiState.Success)?.data.orEmpty()
    val siswaMap = remember(siswaList) { siswaList.associateBy { it.id } }

    val ringkasanKelasOptions = remember(siswaList, transaksiList) {
        (siswaList.map { it.kelas } + transaksiList.map { it.kelas })
            .map { it.trim().uppercase() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
    }
    val activeRingkasanKelas = selectedRingkasanKelas.takeIf { it in ringkasanKelasOptions }.orEmpty()
    val ringkasanSiswaList = remember(siswaList, activeRingkasanKelas) {
        if (activeRingkasanKelas.isEmpty()) siswaList
        else siswaList.filter { it.kelas.equals(activeRingkasanKelas, ignoreCase = true) }
    }
    val ringkasanTransaksiList = remember(transaksiList, activeRingkasanKelas) {
        if (activeRingkasanKelas.isEmpty()) transaksiList
        else transaksiList.filter { it.kelas.equals(activeRingkasanKelas, ignoreCase = true) }
    }
    val filteredRingkasanTransaksiList = remember(
        ringkasanTransaksiList,
        ringkasanTransaksiQuery,
        ringkasanJenisFilter
    ) {
        val q = ringkasanTransaksiQuery.trim().lowercase()
        ringkasanTransaksiList.filter { trx ->
            val matchText = q.isEmpty() ||
                trx.nama_siswa.lowercase().contains(q) ||
                trx.keterangan.lowercase().contains(q)
            val matchJenis = ringkasanJenisFilter == null || trx.jenisEnum == ringkasanJenisFilter
            matchText && matchJenis
        }
    }

    val activeSiswaKelasFilter = siswaKelasFilter.takeIf { it in ringkasanKelasOptions }.orEmpty()
    val filteredSiswaList = remember(
        siswaList,
        siswaSearchQuery,
        activeSiswaKelasFilter,
        onlyUnlinkedSiswa
    ) {
        val q = siswaSearchQuery.trim().lowercase()
        siswaList.filter { s ->
            val matchText = q.isEmpty() ||
                s.nama.lowercase().contains(q) ||
                s.nis.lowercase().contains(q)
            val matchKelas = activeSiswaKelasFilter.isEmpty() ||
                s.kelas.equals(activeSiswaKelasFilter, ignoreCase = true)
            val isUnlinked = s.id_ortu.isBlank() || s.id_ortu == TabunganRepository.UNLINKED_ORTU_ID
            val matchLinked = !onlyUnlinkedSiswa || isUnlinked
            matchText && matchKelas && matchLinked
        }
    }

    val filteredUsersList = remember(usersList, userSearchQuery, userRoleFilter) {
        val q = userSearchQuery.trim().lowercase()
        usersList.filter { u ->
            val matchText = q.isEmpty() ||
                u.nama.lowercase().contains(q) ||
                u.kelas.lowercase().contains(q) ||
                u.email.lowercase().contains(q) ||
                u.uid.lowercase().contains(q)
            val matchRole = userRoleFilter == null || u.userRole == userRoleFilter
            matchText && matchRole
        }
    }

    val detailSiswa = detailSiswaId?.let { siswaMap[it] }

    if (showTransaksiSheet) {
        CatatTransaksiSheet(
            siswaList = siswaList,
            initialSiswa = preselectedSiswa,
            allowTarik = true,
            isSubmitting = feedback.isSubmitting,
            onDismiss = { showTransaksiSheet = false },
            onSubmit = { siswa, nominal, jenis, tanggalMillis, keterangan ->
                onCatatTransaksi(siswa, nominal, jenis, tanggalMillis, keterangan) { receipt ->
                    showTransaksiSheet = false
                    activeReceipt = receipt
                }
            }
        )
    }

    detailSiswa?.let { targetSiswa ->
        DetailSiswaSheet(
            siswa = targetSiswa,
            transaksiList = transaksiList,
            onDismiss = { detailSiswaId = null },
            onCatatTransaksi = { s ->
                preselectedSiswa = s
                showTransaksiSheet = true
            },
            onEditSiswa = { s -> editingSiswa = s },
            onOpenReceipt = { trx ->
                activeReceipt = buildReceiptFromTransaksi(trx, targetSiswa)
            },
            onKoreksiTransaksi = { trx -> editingTransaksi = trx },
            onDeleteTransaksi = { trx -> pendingDeleteTransaksi = trx }
        )
    }

    activeReceipt?.let { receipt ->
        BuktiTransaksiDialog(
            receipt = receipt,
            canSendWhatsApp = true,
            isSavingPhone = feedback.isSubmitting,
            onSavePhone = { siswaId, newPhone ->
                onSaveNoHpOrtu(siswaId, newPhone) {
                    activeReceipt = receipt.copy(noHpOrtu = newPhone)
                }
            },
            onCopyMessage = { msg ->
                scope.launch { snackbarHostState.showSnackbar(msg) }
            },
            onDismiss = { activeReceipt = null }
        )
    }

    if (showAddSiswaDialog || editingSiswa != null) {
        AddEditSiswaDialog(
            initialSiswa = editingSiswa,
            existingSiswaList = siswaList,
            ortuCandidates = usersList.filter { it.userRole == UserRole.ORTU },
            isSubmitting = feedback.isSubmitting,
            onDismiss = {
                showAddSiswaDialog = false
                editingSiswa = null
            },
            onConfirmAdd = { nis, nama, kelas, idOrtu, saldoAwal, noHpOrtu ->
                onAddSiswa(nis, nama, kelas, idOrtu, saldoAwal, noHpOrtu) {
                    showAddSiswaDialog = false
                }
            },
            onConfirmEdit = { siswaId, nis, nama, kelas, idOrtu, noHpOrtu ->
                onUpdateSiswa(siswaId, nis, nama, kelas, idOrtu, noHpOrtu) {
                    editingSiswa = null
                }
            }
        )
    }

    if (showImportSiswaDialog) {
        val existingNisSet = remember(siswaList) {
            siswaList.map { it.nis.trim() }.filter { it.isNotEmpty() }.toSet()
        }
        ImportSiswaDialog(
            existingNis = existingNisSet,
            isSubmitting = feedback.isSubmitting,
            onDismiss = { showImportSiswaDialog = false },
            onConfirmImport = { rows ->
                onImportSiswaBatch(rows) {
                    showImportSiswaDialog = false
                }
            }
        )
    }

    if (showNaikKelasDialog) {
        NaikKelasDialog(
            siswaList = siswaList,
            isSubmitting = feedback.isSubmitting,
            onDismiss = { showNaikKelasDialog = false },
            onConfirmNaikKelas = { siswaIds, kelasTujuan ->
                onNaikKelas(siswaIds, kelasTujuan) {
                    showNaikKelasDialog = false
                }
            }
        )
    }

    if (showAddGuruDialog || editingUser != null) {
        SaveUserRoleDialog(
            initialUser = editingUser,
            isSubmitting = feedback.isSubmitting,
            onDismiss = {
                showAddGuruDialog = false
                editingUser = null
            },
            onConfirm = { uid, nama, role, kelas, email ->
                onSaveUserRole(uid, nama, role, kelas, email) {
                    showAddGuruDialog = false
                    editingUser = null
                }
            }
        )
    }

    pendingDeleteSiswa?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteSiswa = null },
            title = { Text("Hapus Data Siswa?") },
            text = {
                Text(
                    "Siswa ${target.nama} (Kelas ${target.kelas}) dengan saldo ${formatRupiah(target.saldo)} akan dihapus dari daftar.",
                    style = MaterialTheme.typography.bodyLarge
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSiswa(target.id)
                        pendingDeleteSiswa = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteSiswa = null }) { Text("Batal") }
            }
        )
    }

    pendingDeleteUser?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteUser = null },
            title = { Text("Hapus Akun Pengguna?") },
            text = {
                Text(
                    "Akun ${target.nama} (${target.userRole.displayLabel}) akan dihapus.",
                    style = MaterialTheme.typography.bodyLarge
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteUser(target.uid)
                        pendingDeleteUser = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteUser = null }) { Text("Batal") }
            }
        )
    }

    editingTransaksi?.let { target ->
        KoreksiTransaksiDialog(
            transaksi = target,
            isSubmitting = feedback.isSubmitting,
            onDismiss = { editingTransaksi = null },
            onConfirm = { trxId, newNominal, newJenis, newTanggalMillis, newKet ->
                onKoreksiTransaksi(trxId, newNominal, newJenis, newTanggalMillis, newKet) {
                    editingTransaksi = null
                }
            }
        )
    }

    pendingDeleteTransaksi?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTransaksi = null },
            title = { Text("Batalkan Transaksi?") },
            text = {
                Text(
                    "Transaksi ${target.jenisEnum.displayLabel} sebesar ${formatRupiah(target.nominal)} milik ${target.nama_siswa} akan dihapus dan saldo siswa otomatis disesuaikan.",
                    style = MaterialTheme.typography.bodyLarge
                )
            },
            confirmButton = {
                Button(
                    enabled = !feedback.isSubmitting,
                    onClick = {
                        onDeleteTransaksi(target.id) {
                            pendingDeleteTransaksi = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Batalkan Transaksi")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTransaksi = null }) { Text("Tutup") }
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
                        AdminTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelMedium) },
                                modifier = Modifier.testTag("admin_tab_${tab.name.lowercase()}")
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
                        AdminTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("admin_rail_${tab.name.lowercase()}")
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

                        when (selectedTab) {
                            AdminTab.RINGKASAN -> {
                                val totalSaldo = ringkasanSiswaList.sumOf { it.saldo }
                                val totalSetor = ringkasanTransaksiList
                                    .filter { it.jenisEnum == JenisTransaksi.SETOR }
                                    .sumOf { it.nominal }
                                val totalTarik = ringkasanTransaksiList
                                    .filter { it.jenisEnum == JenisTransaksi.TARIK }
                                    .sumOf { it.nominal }
                                val jumlahGuru = usersList.count { it.userRole == UserRole.GURU }

                                if (ringkasanKelasOptions.isNotEmpty()) {
                                    item {
                                        LazyRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            item {
                                                FilterChip(
                                                    selected = activeRingkasanKelas.isEmpty(),
                                                    onClick = { selectedRingkasanKelas = "" },
                                                    label = { Text("Semua Kelas") },
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("ringkasan_filter_semua")
                                                )
                                            }
                                            items(ringkasanKelasOptions) { kelas ->
                                                FilterChip(
                                                    selected = activeRingkasanKelas == kelas,
                                                    onClick = { selectedRingkasanKelas = kelas },
                                                    label = { Text("Kelas $kelas") },
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("ringkasan_filter_kelas_$kelas")
                                                )
                                            }
                                        }
                                    }
                                }

                                item {
                                    HeroBalanceCard(
                                        title = if (activeRingkasanKelas.isEmpty()) {
                                            "Total Saldo Seluruh Sekolah"
                                        } else {
                                            "Total Saldo Kelas $activeRingkasanKelas"
                                        },
                                        balanceRupiah = totalSaldo,
                                        subtitle = if (activeRingkasanKelas.isEmpty()) {
                                            "${siswaList.size} siswa • $jumlahGuru guru aktif"
                                        } else {
                                            "${ringkasanSiswaList.size} siswa di Kelas $activeRingkasanKelas"
                                        },
                                        totalSetor = totalSetor,
                                        totalTarik = totalTarik
                                    )
                                }

                                item {
                                    Button(
                                        onClick = {
                                            preselectedSiswa = ringkasanSiswaList.firstOrNull() ?: siswaList.firstOrNull()
                                            showTransaksiSheet = true
                                        },
                                        enabled = siswaList.isNotEmpty(),
                                        shape = RoundedCornerShape(16.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(58.dp)
                                            .testTag("admin_catat_transaksi_button")
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = if (siswaList.isEmpty()) {
                                                "Tambahkan Siswa untuk Mulai Transaksi"
                                            } else {
                                                "Catat Setoran / Penarikan"
                                            },
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }

                                item {
                                    Text(
                                        text = if (activeRingkasanKelas.isEmpty()) {
                                            "Riwayat Transaksi Sekolah"
                                        } else {
                                            "Riwayat Transaksi Kelas $activeRingkasanKelas"
                                        },
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                }

                                if (ringkasanTransaksiList.isNotEmpty()) {
                                    item {
                                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedTextField(
                                                value = ringkasanTransaksiQuery,
                                                onValueChange = { ringkasanTransaksiQuery = it },
                                                placeholder = { Text("Cari nama siswa atau keterangan...") },
                                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                                trailingIcon = if (ringkasanTransaksiQuery.isNotEmpty()) {
                                                    {
                                                        IconButton(onClick = { ringkasanTransaksiQuery = "" }) {
                                                            Icon(Icons.Default.Clear, contentDescription = "Hapus pencarian")
                                                        }
                                                    }
                                                } else null,
                                                singleLine = true,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("admin_search_transaksi")
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                FilterChip(
                                                    selected = ringkasanJenisFilter == null,
                                                    onClick = { ringkasanJenisFilter = null },
                                                    label = { Text("Semua") },
                                                    modifier = Modifier.minimumInteractiveComponentSize()
                                                )
                                                FilterChip(
                                                    selected = ringkasanJenisFilter == JenisTransaksi.SETOR,
                                                    onClick = { ringkasanJenisFilter = JenisTransaksi.SETOR },
                                                    label = { Text("Setor") },
                                                    modifier = Modifier.minimumInteractiveComponentSize()
                                                )
                                                FilterChip(
                                                    selected = ringkasanJenisFilter == JenisTransaksi.TARIK,
                                                    onClick = { ringkasanJenisFilter = JenisTransaksi.TARIK },
                                                    label = { Text("Tarik") },
                                                    modifier = Modifier.minimumInteractiveComponentSize()
                                                )
                                            }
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
                                        ) {
                                            CircularProgressIndicator()
                                        }
                                    }
                                    is UiState.Error -> item {
                                        Text(
                                            text = transaksiState.message,
                                            color = MaterialTheme.colorScheme.error,
                                            style = MaterialTheme.typography.bodyLarge
                                        )
                                    }
                                    is UiState.Success -> {
                                        if (ringkasanTransaksiList.isEmpty()) {
                                            item {
                                                EmptyStateCard(
                                                    title = "Belum Ada Transaksi",
                                                    message = if (activeRingkasanKelas.isEmpty()) {
                                                        "Catat setoran pertama siswa atau tambahkan guru kelas untuk mulai mengelola tabungan."
                                                    } else {
                                                        "Belum ada transaksi yang tercatat untuk Kelas $activeRingkasanKelas."
                                                    }
                                                )
                                            }
                                        } else if (filteredRingkasanTransaksiList.isEmpty()) {
                                            item {
                                                EmptyStateCard(
                                                    title = "Transaksi Tidak Ditemukan",
                                                    message = "Tidak ada transaksi yang cocok dengan filter atau pencarian."
                                                )
                                            }
                                        } else {
                                            items(filteredRingkasanTransaksiList, key = { it.id }) { trx ->
                                                TransaksiItemCard(
                                                    transaksi = trx,
                                                    onReceiptClick = {
                                                        activeReceipt = buildReceiptFromTransaksi(trx, siswaMap[trx.id_siswa])
                                                    },
                                                    onEditClick = { editingTransaksi = trx },
                                                    onDeleteClick = { pendingDeleteTransaksi = trx }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            AdminTab.SISWA -> {
                                item {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Button(
                                            onClick = {
                                                editingSiswa = null
                                                showAddSiswaDialog = true
                                            },
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(56.dp)
                                                .testTag("admin_tambah_siswa_button")
                                        ) {
                                            Icon(Icons.Default.PersonAdd, contentDescription = null)
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = "Tambah Data Siswa",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { showImportSiswaDialog = true },
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("admin_import_csv_button")
                                            ) {
                                                Icon(Icons.Default.UploadFile, contentDescription = null)
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Impor CSV", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                            OutlinedButton(
                                                onClick = { showNaikKelasDialog = true },
                                                enabled = siswaList.isNotEmpty(),
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .testTag("admin_naik_kelas_button")
                                            ) {
                                                Icon(Icons.AutoMirrored.Filled.TrendingUp, contentDescription = null)
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Naik Kelas", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
                                        }

                                        if (siswaList.isNotEmpty()) {
                                            OutlinedTextField(
                                                value = siswaSearchQuery,
                                                onValueChange = { siswaSearchQuery = it },
                                                placeholder = { Text("Cari nama atau NIS siswa...") },
                                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                                trailingIcon = if (siswaSearchQuery.isNotEmpty()) {
                                                    {
                                                        IconButton(onClick = { siswaSearchQuery = "" }) {
                                                            Icon(Icons.Default.Clear, contentDescription = "Hapus pencarian")
                                                        }
                                                    }
                                                } else null,
                                                singleLine = true,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("admin_search_siswa")
                                            )

                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                item {
                                                    FilterChip(
                                                        selected = activeSiswaKelasFilter.isEmpty() && !onlyUnlinkedSiswa,
                                                        onClick = {
                                                            siswaKelasFilter = ""
                                                            onlyUnlinkedSiswa = false
                                                        },
                                                        label = { Text("Semua (${siswaList.size})") },
                                                        modifier = Modifier.minimumInteractiveComponentSize()
                                                    )
                                                }
                                                item {
                                                    FilterChip(
                                                        selected = onlyUnlinkedSiswa,
                                                        onClick = { onlyUnlinkedSiswa = !onlyUnlinkedSiswa },
                                                        label = { Text("Belum Tertaut") },
                                                        modifier = Modifier.minimumInteractiveComponentSize()
                                                    )
                                                }
                                                items(ringkasanKelasOptions) { kelas ->
                                                    FilterChip(
                                                        selected = activeSiswaKelasFilter == kelas,
                                                        onClick = {
                                                            siswaKelasFilter = if (activeSiswaKelasFilter == kelas) "" else kelas
                                                        },
                                                        label = { Text("Kelas $kelas") },
                                                        modifier = Modifier.minimumInteractiveComponentSize()
                                                    )
                                                }
                                            }
                                        }
                                    }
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
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                    is UiState.Success -> {
                                        if (siswaList.isEmpty()) {
                                            item {
                                                EmptyStateCard(
                                                    title = "Belum Ada Data Siswa",
                                                    message = "Tekan Tambah Data Siswa atau Impor CSV untuk mendaftarkan siswa madrasah."
                                                )
                                            }
                                        } else if (filteredSiswaList.isEmpty()) {
                                            item {
                                                EmptyStateCard(
                                                    title = "Siswa Tidak Ditemukan",
                                                    message = "Tidak ada siswa yang sesuai dengan filter atau pencarian."
                                                )
                                            }
                                        } else {
                                            items(filteredSiswaList, key = { it.id }) { siswa ->
                                                AdminSiswaCard(
                                                    siswa = siswa,
                                                    onDetailClick = { detailSiswaId = siswa.id },
                                                    onTransaksiClick = {
                                                        preselectedSiswa = siswa
                                                        showTransaksiSheet = true
                                                    },
                                                    onEditClick = { editingSiswa = siswa },
                                                    onDeleteClick = { pendingDeleteSiswa = siswa }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            AdminTab.GURU -> {
                                item {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Button(
                                            onClick = {
                                                editingUser = null
                                                showAddGuruDialog = true
                                            },
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(56.dp)
                                                .testTag("admin_tambah_guru_button")
                                        ) {
                                            Icon(Icons.Default.School, contentDescription = null)
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = "Tambah / Atur Guru & Peran",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }

                                        if (usersList.isNotEmpty()) {
                                            OutlinedTextField(
                                                value = userSearchQuery,
                                                onValueChange = { userSearchQuery = it },
                                                placeholder = { Text("Cari nama, kelas, email, atau UID...") },
                                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                                trailingIcon = if (userSearchQuery.isNotEmpty()) {
                                                    {
                                                        IconButton(onClick = { userSearchQuery = "" }) {
                                                            Icon(Icons.Default.Clear, contentDescription = "Hapus pencarian")
                                                        }
                                                    }
                                                } else null,
                                                singleLine = true,
                                                shape = RoundedCornerShape(14.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("admin_search_user")
                                            )

                                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                item {
                                                    FilterChip(
                                                        selected = userRoleFilter == null,
                                                        onClick = { userRoleFilter = null },
                                                        label = { Text("Semua (${usersList.size})") },
                                                        modifier = Modifier.minimumInteractiveComponentSize()
                                                    )
                                                }
                                                items(UserRole.entries) { roleOption ->
                                                    FilterChip(
                                                        selected = userRoleFilter == roleOption,
                                                        onClick = {
                                                            userRoleFilter = if (userRoleFilter == roleOption) null else roleOption
                                                        },
                                                        label = { Text(roleOption.displayLabel) },
                                                        modifier = Modifier.minimumInteractiveComponentSize()
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                when (allUsersState) {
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
                                            text = allUsersState.message,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                    is UiState.Success -> {
                                        if (usersList.isEmpty()) {
                                            item {
                                                EmptyStateCard(
                                                    title = "Belum Ada Pengguna Lain",
                                                    message = "Guru atau Orang Tua yang sudah masuk dengan Google akan muncul di sini."
                                                )
                                            }
                                        } else if (filteredUsersList.isEmpty()) {
                                            item {
                                                EmptyStateCard(
                                                    title = "Pengguna Tidak Ditemukan",
                                                    message = "Tidak ada pengguna yang cocok dengan filter atau pencarian."
                                                )
                                            }
                                        } else {
                                            items(filteredUsersList, key = { it.uid }) { user ->
                                                AdminUserCard(
                                                    user = user,
                                                    isSelf = user.uid == currentUser.uid,
                                                    onEditClick = { editingUser = user },
                                                    onDeleteClick = { pendingDeleteUser = user }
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
}

@Composable
private fun AdminSiswaCard(
    siswa: Siswa,
    onDetailClick: () -> Unit,
    onTransaksiClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    val isOrtuUnlinked = siswa.id_ortu.isBlank() || siswa.id_ortu == TabunganRepository.UNLINKED_ORTU_ID
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium,
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onDetailClick)
            .testTag("admin_siswa_card_${siswa.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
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
                        text = if (isOrtuUnlinked) "Orang Tua: Belum tertaut" else "ID Orang Tua: ${siswa.id_ortu}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isOrtuUnlinked) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (siswa.no_hp_ortu.isNotBlank()) {
                        Text(
                            text = "WA Ortu: ${siswa.no_hp_ortu}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    text = formatRupiah(siswa.saldo),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onTransaksiClick,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Catat Transaksi", style = MaterialTheme.typography.labelLarge)
                }
                IconButton(
                    onClick = onEditClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("edit_siswa_${siswa.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit siswa ${siswa.nama}",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("delete_siswa_${siswa.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Hapus siswa ${siswa.nama}",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminUserCard(
    user: AppUser,
    isSelf: Boolean,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    val roleLabel = when (user.userRole) {
        UserRole.ADMIN -> "Admin"
        UserRole.GURU -> "Guru Kelas ${user.kelas}"
        UserRole.ORTU -> "Orang Tua"
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium,
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_user_card_${user.uid}")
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
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = roleLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = user.nama,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (user.email.isNotBlank()) {
                    Text(
                        text = user.email,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "UID: ${user.uid}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onEditClick,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Ubah peran ${user.nama}",
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            if (!isSelf) {
                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Hapus akun ${user.nama}",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}



@Composable
private fun SaveUserRoleDialog(
    initialUser: AppUser?,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (uid: String, nama: String, role: UserRole, kelas: String, email: String?) -> Unit,
) {
    var uid by remember(initialUser) { mutableStateOf(initialUser?.uid.orEmpty()) }
    var nama by remember(initialUser) { mutableStateOf(initialUser?.nama.orEmpty()) }
    var role by remember(initialUser) { mutableStateOf(initialUser?.userRole ?: UserRole.GURU) }
    var kelas by remember(initialUser) { mutableStateOf(initialUser?.kelas.orEmpty()) }
    var email by remember(initialUser) { mutableStateOf(initialUser?.email.orEmpty()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialUser == null) "Tambah Guru / Pengguna" else "Atur Peran Pengguna",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = uid,
                    onValueChange = { if (initialUser == null) uid = it; errorMsg = null },
                    enabled = initialUser == null,
                    label = { Text("UID Firebase Pengguna") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_user_uid")
                )
                OutlinedTextField(
                    value = nama,
                    onValueChange = { nama = it; errorMsg = null },
                    label = { Text("Nama Lengkap") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_user_nama")
                )
                Text("Pilih Peran:", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    UserRole.entries.forEach { option ->
                        FilterChip(
                            selected = role == option,
                            onClick = { role = option; errorMsg = null },
                            label = {
                                Text(
                                    when (option) {
                                        UserRole.ADMIN -> "Admin"
                                        UserRole.GURU -> "Guru"
                                        UserRole.ORTU -> "Ortu"
                                    }
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (role == UserRole.GURU) {
                    OutlinedTextField(
                        value = kelas,
                        onValueChange = { kelas = it.uppercase(); errorMsg = null },
                        label = { Text("Kelas yang Diampu (contoh: 1A)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_user_kelas")
                    )
                }
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email (opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(
                        text = errorMsg.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSubmitting,
                onClick = {
                    when {
                        uid.isBlank() -> errorMsg = "UID pengguna wajib diisi."
                        nama.isBlank() -> errorMsg = "Nama pengguna wajib diisi."
                        role == UserRole.GURU && kelas.isBlank() ->
                            errorMsg = "Kelas wajib diisi untuk Guru Kelas."
                        else -> onConfirm(uid, nama, role, kelas, email)
                    }
                },
                modifier = Modifier.testTag("simpan_user_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
