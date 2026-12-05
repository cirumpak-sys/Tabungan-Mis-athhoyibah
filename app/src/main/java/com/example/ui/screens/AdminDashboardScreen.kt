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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SupervisorAccount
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppUser
import com.example.data.model.JenisTransaksi
import com.example.data.model.Siswa
import com.example.data.model.Transaksi
import com.example.data.model.UiState
import com.example.data.model.UserRole
import com.example.ui.ActionFeedback
import com.example.ui.components.CatatTransaksiSheet
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.HeroBalanceCard
import com.example.ui.components.ProfileHeaderBar
import com.example.ui.components.TransaksiItemCard
import com.example.ui.components.formatRupiah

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
    onAddSiswa: (nis: String, nama: String, kelas: String, idOrtu: String, saldoAwal: Long, onSuccess: () -> Unit) -> Unit,
    onDeleteSiswa: (siswaId: String) -> Unit,
    onSaveUserRole: (uid: String, nama: String, role: UserRole, kelas: String, email: String?, onSuccess: () -> Unit) -> Unit,
    onDeleteUser: (uid: String) -> Unit,
    onCatatTransaksi: (siswa: Siswa, nominal: Long, jenis: JenisTransaksi, tanggalMillis: Long, keterangan: String, onSuccess: () -> Unit) -> Unit,
    onSignOut: () -> Unit,
) {
    var selectedTab by remember { mutableStateOf(AdminTab.RINGKASAN) }
    var showTransaksiSheet by remember { mutableStateOf(false) }
    var preselectedSiswa by remember { mutableStateOf<Siswa?>(null) }
    var showAddSiswaDialog by remember { mutableStateOf(false) }
    var editingUser by remember { mutableStateOf<AppUser?>(null) }
    var showAddGuruDialog by remember { mutableStateOf(false) }
    var pendingDeleteSiswa by remember { mutableStateOf<Siswa?>(null) }
    var pendingDeleteUser by remember { mutableStateOf<AppUser?>(null) }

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
    val usersList = (allUsersState as? UiState.Success)?.data.orEmpty()

    if (showTransaksiSheet) {
        CatatTransaksiSheet(
            siswaList = siswaList,
            initialSiswa = preselectedSiswa,
            allowTarik = true,
            isSubmitting = feedback.isSubmitting,
            onDismiss = { showTransaksiSheet = false },
            onSubmit = { siswa, nominal, jenis, tanggalMillis, keterangan ->
                onCatatTransaksi(siswa, nominal, jenis, tanggalMillis, keterangan) {
                    showTransaksiSheet = false
                }
            }
        )
    }

    if (showAddSiswaDialog) {
        AddSiswaDialog(
            ortuCandidates = usersList.filter { it.userRole == UserRole.ORTU },
            isSubmitting = feedback.isSubmitting,
            onDismiss = { showAddSiswaDialog = false },
            onConfirm = { nis, nama, kelas, idOrtu, saldoAwal ->
                onAddSiswa(nis, nama, kelas, idOrtu, saldoAwal) {
                    showAddSiswaDialog = false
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
                                val totalSaldoSekolah = siswaList.sumOf { it.saldo }
                                val totalSetor = transaksiList
                                    .filter { it.jenisEnum == JenisTransaksi.SETOR }
                                    .sumOf { it.nominal }
                                val totalTarik = transaksiList
                                    .filter { it.jenisEnum == JenisTransaksi.TARIK }
                                    .sumOf { it.nominal }
                                val jumlahGuru = usersList.count { it.userRole == UserRole.GURU }

                                item {
                                    HeroBalanceCard(
                                        title = "Total Saldo Seluruh Sekolah",
                                        balanceRupiah = totalSaldoSekolah,
                                        subtitle = "${siswaList.size} siswa • $jumlahGuru guru aktif",
                                        totalSetor = totalSetor,
                                        totalTarik = totalTarik
                                    )
                                }

                                item {
                                    Button(
                                        onClick = {
                                            preselectedSiswa = siswaList.firstOrNull()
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
                                        text = "Riwayat Transaksi Sekolah",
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
                                        if (transaksiList.isEmpty()) {
                                            item {
                                                EmptyStateCard(
                                                    title = "Belum Ada Transaksi",
                                                    message = "Catat setoran pertama siswa atau tambahkan guru kelas untuk mulai mengelola tabungan."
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

                            AdminTab.SISWA -> {
                                item {
                                    Button(
                                        onClick = { showAddSiswaDialog = true },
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
                                                    message = "Tekan tombol Tambah Data Siswa untuk mendaftarkan siswa dan menautkan UID Orang Tua."
                                                )
                                            }
                                        } else {
                                            items(siswaList, key = { it.id }) { siswa ->
                                                AdminSiswaCard(
                                                    siswa = siswa,
                                                    onTransaksiClick = {
                                                        preselectedSiswa = siswa
                                                        showTransaksiSheet = true
                                                    },
                                                    onDeleteClick = { pendingDeleteSiswa = siswa }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            AdminTab.GURU -> {
                                item {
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
                                        } else {
                                            items(usersList, key = { it.uid }) { user ->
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
    onTransaksiClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium,
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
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
                        text = "ID Orang Tua: ${siswa.id_ortu}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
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
                horizontalArrangement = Arrangement.spacedBy(10.dp),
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
private fun AddSiswaDialog(
    ortuCandidates: List<AppUser>,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (nis: String, nama: String, kelas: String, idOrtu: String, saldoAwal: Long) -> Unit,
) {
    var nis by remember { mutableStateOf("") }
    var nama by remember { mutableStateOf("") }
    var kelas by remember { mutableStateOf("") }
    var idOrtu by remember { mutableStateOf("") }
    var saldoAwalText by remember { mutableStateOf("0") }
    var ortuPickerExpanded by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Siswa Baru", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = nis,
                    onValueChange = { nis = it; errorMsg = null },
                    label = { Text("NIS") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_siswa_nis")
                )
                OutlinedTextField(
                    value = nama,
                    onValueChange = { nama = it; errorMsg = null },
                    label = { Text("Nama Lengkap Siswa") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_siswa_nama")
                )
                OutlinedTextField(
                    value = kelas,
                    onValueChange = { kelas = it.uppercase(); errorMsg = null },
                    label = { Text("Kelas (contoh: 1A)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_siswa_kelas")
                )

                if (ortuCandidates.isNotEmpty()) {
                    Box {
                        OutlinedButton(
                            onClick = { ortuPickerExpanded = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Pilih dari Daftar Orang Tua", modifier = Modifier.weight(1f))
                            Icon(Icons.Default.ExpandMore, contentDescription = null)
                        }
                        DropdownMenu(
                            expanded = ortuPickerExpanded,
                            onDismissRequest = { ortuPickerExpanded = false }
                        ) {
                            ortuCandidates.forEach { ortu ->
                                DropdownMenuItem(
                                    text = { Text("${ortu.nama} (${ortu.email.ifBlank { ortu.uid.take(8) }})") },
                                    onClick = {
                                        idOrtu = ortu.uid
                                        ortuPickerExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = idOrtu,
                    onValueChange = { idOrtu = it; errorMsg = null },
                    label = { Text("UID Orang Tua (id_ortu)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_siswa_id_ortu")
                )
                OutlinedTextField(
                    value = saldoAwalText,
                    onValueChange = { saldoAwalText = it.filter(Char::isDigit) },
                    label = { Text("Saldo Awal (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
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
                    val saldo = saldoAwalText.toLongOrNull() ?: 0L
                    when {
                        nis.isBlank() -> errorMsg = "NIS wajib diisi."
                        nama.isBlank() -> errorMsg = "Nama siswa wajib diisi."
                        kelas.isBlank() -> errorMsg = "Kelas wajib diisi."
                        idOrtu.isBlank() -> errorMsg = "UID Orang Tua wajib diisi."
                        else -> onConfirm(nis, nama, kelas, idOrtu, saldo)
                    }
                },
                modifier = Modifier.testTag("simpan_siswa_button")
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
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
