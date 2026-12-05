package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.TabunganRepository
import com.example.data.model.AppUser
import com.example.data.model.Siswa
import com.example.ui.TabunganViewModel
import com.example.ui.components.formatRupiah

@Composable
fun AddEditSiswaDialog(
    initialSiswa: Siswa?,
    ortuCandidates: List<AppUser>,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirmAdd: (nis: String, nama: String, kelas: String, idOrtu: String, saldoAwal: Long) -> Unit,
    onConfirmEdit: (siswaId: String, nis: String, nama: String, kelas: String, idOrtu: String) -> Unit,
) {
    val isEdit = initialSiswa != null
    var nis by remember(initialSiswa) { mutableStateOf(initialSiswa?.nis.orEmpty()) }
    var nama by remember(initialSiswa) { mutableStateOf(initialSiswa?.nama.orEmpty()) }
    var kelas by remember(initialSiswa) { mutableStateOf(initialSiswa?.kelas.orEmpty()) }
    var idOrtu by remember(initialSiswa) {
        mutableStateOf(
            initialSiswa?.id_ortu
                ?.takeUnless { it == TabunganRepository.UNLINKED_ORTU_ID }
                .orEmpty()
        )
    }
    var saldoAwalText by remember(initialSiswa) { mutableStateOf("0") }
    var ortuPickerExpanded by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isEdit) "Edit Data Siswa" else "Tambah Siswa Baru",
                style = MaterialTheme.typography.titleLarge
            )
        },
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
                    label = { Text("UID Orang Tua (opsional)") },
                    supportingText = {
                        Text("Kosongkan jika akun orang tua belum mendaftar.")
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_siswa_id_ortu")
                )
                if (!isEdit) {
                    OutlinedTextField(
                        value = saldoAwalText,
                        onValueChange = { saldoAwalText = it.filter(Char::isDigit) },
                        label = { Text("Saldo Awal (Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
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
                    val cleanOrtu = idOrtu.trim().ifBlank { TabunganRepository.UNLINKED_ORTU_ID }
                    val saldo = saldoAwalText.toLongOrNull() ?: 0L
                    when {
                        nis.isBlank() -> errorMsg = "NIS wajib diisi."
                        nama.isBlank() -> errorMsg = "Nama siswa wajib diisi."
                        kelas.isBlank() -> errorMsg = "Kelas wajib diisi."
                        !cleanOrtu.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$")) ->
                            errorMsg = "Format UID Orang Tua tidak valid."
                        else -> {
                            if (initialSiswa != null) {
                                onConfirmEdit(initialSiswa.id, nis, nama, kelas, cleanOrtu)
                            } else {
                                onConfirmAdd(nis, nama, kelas, cleanOrtu, saldo)
                            }
                        }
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
fun ImportSiswaDialog(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirmImport: (List<TabunganRepository.SiswaImportRow>) -> Unit,
) {
    val context = LocalContext.current
    var csvText by remember { mutableStateOf("") }
    var fileError by remember { mutableStateOf<String?>(null) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val content = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader()
                    ?.use { it.readText() }
                    .orEmpty()
                    .removePrefix("\uFEFF")
                if (content.isBlank()) {
                    fileError = "File CSV yang dipilih kosong."
                } else {
                    csvText = content
                    fileError = null
                }
            } catch (e: Exception) {
                fileError = e.localizedMessage ?: "Gagal membaca file CSV."
            }
        }
    }

    val (parsedRows, parseErrors) = remember(csvText) {
        if (csvText.isBlank()) {
            emptyList<TabunganRepository.SiswaImportRow>() to emptyList()
        } else {
            TabunganViewModel.parseSiswaCsv(csvText.removePrefix("\uFEFF"))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Impor Data Siswa (CSV)", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Format kolom CSV:",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "nis,nama,kelas,id_ortu,saldo",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Mendukung pemisah koma (,) atau titik koma (;). Kolom id_ortu dan saldo boleh kosong.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            filePickerLauncher.launch(
                                arrayOf(
                                    "text/csv",
                                    "text/comma-separated-values",
                                    "text/plain",
                                    "*/*"
                                )
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("pick_csv_button")
                    ) {
                        Icon(Icons.Default.UploadFile, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Pilih File CSV")
                    }
                    TextButton(
                        onClick = {
                            fileError = null
                            csvText = "nis,nama,kelas,id_ortu,saldo\n2026001,Ahmad Zaid,1A,,50000\n2026002,Siti Fatimah,1A,,25000"
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("fill_sample_csv_button")
                    ) {
                        Text("Contoh")
                    }
                }

                OutlinedTextField(
                    value = csvText,
                    onValueChange = { csvText = it; fileError = null },
                    label = { Text("Isi Data CSV (atau tempel teks di sini)") },
                    minLines = 4,
                    maxLines = 7,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_csv_text")
                )

                if (fileError != null) {
                    Text(
                        text = fileError.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                if (parsedRows.isNotEmpty()) {
                    Text(
                        text = "${parsedRows.size} data siswa siap diimpor:",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    parsedRows.take(3).forEach { row ->
                        Text(
                            text = "• ${row.nis} — ${row.nama} (${row.kelas}) • ${formatRupiah(row.saldo)}",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (parsedRows.size > 3) {
                        Text(
                            text = "...dan ${parsedRows.size - 3} siswa lainnya.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (parseErrors.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        parseErrors.take(3).forEach { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        if (parseErrors.size > 3) {
                            Text(
                                text = "Dan ${parseErrors.size - 3} baris bermasalah lainnya.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSubmitting && parsedRows.isNotEmpty(),
                onClick = { onConfirmImport(parsedRows) },
                modifier = Modifier.testTag("confirm_import_siswa_button")
            ) {
                Text(if (parsedRows.isNotEmpty()) "Impor (${parsedRows.size})" else "Impor")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
fun NaikKelasDialog(
    siswaList: List<Siswa>,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirmNaikKelas: (siswaIds: List<String>, kelasTujuan: String) -> Unit,
) {
    val kelasOptions = remember(siswaList) {
        siswaList.map { it.kelas.trim().uppercase() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()
    }

    var selectedKelasAsal by remember(kelasOptions) {
        mutableStateOf(kelasOptions.firstOrNull().orEmpty())
    }
    var kelasTujuan by remember {
        mutableStateOf(TabunganViewModel.suggestNextClass(kelasOptions.firstOrNull().orEmpty()))
    }
    var dropdownExpanded by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val studentsInClass = remember(siswaList, selectedKelasAsal) {
        siswaList.filter { it.kelas.equals(selectedKelasAsal, ignoreCase = true) }
    }
    var selectedIds by remember(selectedKelasAsal, studentsInClass) {
        mutableStateOf(studentsInClass.map { it.id }.toSet())
    }

    LaunchedEffect(selectedKelasAsal) {
        val suggested = TabunganViewModel.suggestNextClass(selectedKelasAsal)
        if (suggested.isNotBlank()) {
            kelasTujuan = suggested
        }
        errorMsg = null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Naik Kelas Tahun Ajaran Baru", style = MaterialTheme.typography.titleLarge) },
        text = {
            if (kelasOptions.isEmpty()) {
                Text(
                    text = "Belum ada data siswa yang bisa diproses naik kelas.",
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Pilih kelas asal dan kelas tujuan. Hapus centang jika ada siswa yang tinggal kelas. Saldo dan riwayat transaksi lama tetap aman.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Box {
                        OutlinedButton(
                            onClick = { dropdownExpanded = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("dropdown_kelas_asal")
                        ) {
                            Text(
                                text = "Kelas Asal: $selectedKelasAsal (${studentsInClass.size} siswa)",
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Default.ExpandMore, contentDescription = null)
                        }
                        DropdownMenu(
                            expanded = dropdownExpanded,
                            onDismissRequest = { dropdownExpanded = false }
                        ) {
                            kelasOptions.forEach { kelas ->
                                DropdownMenuItem(
                                    text = { Text("Kelas $kelas") },
                                    onClick = {
                                        selectedKelasAsal = kelas
                                        kelasTujuan = TabunganViewModel.suggestNextClass(kelas)
                                        dropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = kelasTujuan,
                        onValueChange = { kelasTujuan = it.uppercase(); errorMsg = null },
                        label = { Text("Kelas Tujuan (contoh: 2A atau LULUS)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_kelas_tujuan")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Terpilih: ${selectedIds.size}/${studentsInClass.size} siswa",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        val allSelected = selectedIds.size == studentsInClass.size && studentsInClass.isNotEmpty()
                        TextButton(
                            onClick = {
                                selectedIds = if (allSelected) emptySet() else studentsInClass.map { it.id }.toSet()
                                errorMsg = null
                            }
                        ) {
                            Text(if (allSelected) "Kosongkan" else "Pilih Semua")
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 200.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            studentsInClass.forEachIndexed { index, siswa ->
                                val isChecked = selectedIds.contains(siswa.id)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedIds = if (isChecked) {
                                                selectedIds - siswa.id
                                            } else {
                                                selectedIds + siswa.id
                                            }
                                            errorMsg = null
                                        }
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { checked ->
                                            selectedIds = if (checked) {
                                                selectedIds + siswa.id
                                            } else {
                                                selectedIds - siswa.id
                                            }
                                            errorMsg = null
                                        }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = siswa.nama,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "NIS ${siswa.nis} • ${formatRupiah(siswa.saldo)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (index < studentsInClass.lastIndex) {
                                    HorizontalDivider()
                                }
                            }
                        }
                    }

                    if (errorMsg != null) {
                        Text(
                            text = errorMsg.orEmpty(),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSubmitting && kelasOptions.isNotEmpty() && selectedIds.isNotEmpty(),
                onClick = {
                    val cleanTarget = kelasTujuan.trim().uppercase()
                    when {
                        cleanTarget.isEmpty() ->
                            errorMsg = "Kelas tujuan wajib diisi."
                        cleanTarget.length > 20 ->
                            errorMsg = "Kelas tujuan maksimal 20 karakter."
                        cleanTarget == selectedKelasAsal ->
                            errorMsg = "Kelas tujuan harus berbeda dari kelas asal."
                        selectedIds.isEmpty() ->
                            errorMsg = "Pilih minimal satu siswa untuk naik kelas."
                        else -> onConfirmNaikKelas(selectedIds.toList(), cleanTarget)
                    }
                },
                modifier = Modifier.testTag("confirm_naik_kelas_button")
            ) {
                Text("Proses (${selectedIds.size})")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
