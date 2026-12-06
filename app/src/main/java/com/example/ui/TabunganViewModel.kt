package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.TabunganRepository
import com.example.data.model.AppUser
import com.example.data.model.JenisTransaksi
import com.example.data.model.Siswa
import com.example.data.model.Transaksi
import com.example.data.model.TransaksiReceipt
import com.example.data.model.UiState
import com.example.data.model.UserRole
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ActionFeedback(
    val isSubmitting: Boolean = false,
    val successMessage: String? = null,
    val errorMessage: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class TabunganViewModel(
    private val repository: TabunganRepository,
    private val currentUserId: String,
) : ViewModel() {

    private val _isProfileReady = MutableStateFlow(false)

    private val _profileBootError = MutableStateFlow<String?>(null)
    val profileBootError: StateFlow<String?> = _profileBootError.asStateFlow()

    private val _feedback = MutableStateFlow(ActionFeedback())
    val feedback: StateFlow<ActionFeedback> = _feedback.asStateFlow()

    val userProfileState: StateFlow<UiState<AppUser?>> =
        repository.observeUserProfile(currentUserId)
            .asUiState("Gagal memuat profil pengguna.")

    private val readyUserProfileState: Flow<UiState<AppUser?>> =
        kotlinx.coroutines.flow.combine(_isProfileReady, userProfileState) { ready, profileState ->
            if (!ready) UiState.Loading else profileState
        }

    val siswaState: StateFlow<UiState<List<Siswa>>> =
        readyUserProfileState
            .flatMapLatest { state ->
                when (state) {
                    is UiState.Loading -> flowOf(UiState.Loading)
                    is UiState.Error -> flowOf(UiState.Error(state.message))
                    is UiState.Success -> {
                        val user = state.data
                        if (user == null) {
                            flowOf(UiState.Loading)
                        } else {
                            when (user.userRole) {
                                UserRole.ADMIN -> repository.observeAllSiswa(currentUserId)
                                    .toUiStateFlow("Gagal memuat data siswa.")
                                UserRole.GURU -> {
                                    if (user.kelas.isBlank()) {
                                        flowOf(UiState.Success(emptyList()))
                                    } else {
                                        repository.observeSiswaByKelas(currentUserId, user.kelas)
                                            .toUiStateFlow("Gagal memuat siswa kelas ${user.kelas}.")
                                    }
                                }
                                UserRole.ORTU -> repository.observeSiswaByOrtu(currentUserId)
                                    .toUiStateFlow("Gagal memuat data anak.")
                            }
                        }
                    }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val transaksiState: StateFlow<UiState<List<Transaksi>>> =
        readyUserProfileState
            .flatMapLatest { state ->
                when (state) {
                    is UiState.Loading -> flowOf(UiState.Loading)
                    is UiState.Error -> flowOf(UiState.Error(state.message))
                    is UiState.Success -> {
                        val user = state.data
                        if (user == null) {
                            flowOf(UiState.Loading)
                        } else {
                            when (user.userRole) {
                                UserRole.ADMIN -> repository.observeAllTransaksi(currentUserId)
                                    .toUiStateFlow("Gagal memuat riwayat transaksi.")
                                UserRole.GURU -> {
                                    if (user.kelas.isBlank()) {
                                        flowOf(UiState.Success(emptyList()))
                                    } else {
                                        repository.observeTransaksiByKelas(currentUserId, user.kelas)
                                            .toUiStateFlow("Gagal memuat riwayat setoran kelas ${user.kelas}.")
                                    }
                                }
                                UserRole.ORTU -> repository.observeTransaksiByOrtu(currentUserId)
                                    .toUiStateFlow("Gagal memuat riwayat transaksi anak.")
                            }
                        }
                    }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val allUsersState: StateFlow<UiState<List<AppUser>>> =
        readyUserProfileState
            .flatMapLatest { state ->
                when (state) {
                    is UiState.Loading -> flowOf(UiState.Loading)
                    is UiState.Error -> flowOf(UiState.Error(state.message))
                    is UiState.Success -> {
                        val user = state.data
                        if (user == null) {
                            flowOf(UiState.Loading)
                        } else if (user.userRole == UserRole.ADMIN) {
                            repository.observeAllUsers(currentUserId)
                                .toUiStateFlow("Gagal memuat daftar guru dan pengguna.")
                        } else {
                            flowOf(UiState.Success(emptyList()))
                        }
                    }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    init {
        ensureProfile()
    }

    fun ensureProfile() {
        val firebaseUser = Firebase.auth.currentUser ?: return
        if (firebaseUser.uid != currentUserId) return
        viewModelScope.launch {
            _profileBootError.value = null
            _isProfileReady.value = false
            repository.ensureCurrentUserProfile(firebaseUser)
                .onSuccess {
                    _isProfileReady.value = true
                }
                .onFailure { error ->
                    _profileBootError.value =
                        error.localizedMessage ?: "Gagal menyiapkan profil akun."
                }
        }
    }

    fun clearFeedback() {
        _feedback.value = _feedback.value.copy(successMessage = null, errorMessage = null)
    }

    fun saveUserRole(
        targetUid: String,
        nama: String,
        role: UserRole,
        kelas: String,
        email: String?,
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _feedback.value = ActionFeedback(isSubmitting = true)
            repository.saveUserRole(targetUid, nama, role, kelas, email)
                .onSuccess {
                    _feedback.value = ActionFeedback(
                        isSubmitting = false,
                        successMessage = "Data ${role.displayLabel} berhasil disimpan."
                    )
                    onSuccess()
                }
                .onFailure { err ->
                    _feedback.value = ActionFeedback(
                        isSubmitting = false,
                        errorMessage = err.localizedMessage ?: "Gagal menyimpan data pengguna."
                    )
                }
        }
    }

    fun deleteUser(targetUid: String) {
        viewModelScope.launch {
            _feedback.value = ActionFeedback(isSubmitting = true)
            repository.deleteUser(targetUid)
                .onSuccess {
                    _feedback.value = ActionFeedback(
                        isSubmitting = false,
                        successMessage = "Akun pengguna berhasil dihapus."
                    )
                }
                .onFailure { err ->
                    _feedback.value = ActionFeedback(
                        isSubmitting = false,
                        errorMessage = err.localizedMessage ?: "Gagal menghapus pengguna."
                    )
                }
        }
    }

    fun addSiswa(
        nis: String,
        nama: String,
        kelas: String,
        idOrtu: String,
        saldoAwal: Long,
        noHpOrtu: String = "",
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _feedback.value = ActionFeedback(isSubmitting = true)
            repository.addSiswa(nis, nama, kelas, idOrtu, saldoAwal, noHpOrtu)
                .onSuccess {
                    _feedback.value = ActionFeedback(
                        isSubmitting = false,
                        successMessage = "Data siswa berhasil ditambahkan."
                    )
                    onSuccess()
                }
                .onFailure { err ->
                    _feedback.value = ActionFeedback(
                        isSubmitting = false,
                        errorMessage = err.localizedMessage ?: "Gagal menambahkan siswa."
                    )
                }
        }
    }

    fun deleteSiswa(siswaId: String) {
        viewModelScope.launch {
            _feedback.value = ActionFeedback(isSubmitting = true)
            repository.deleteSiswa(siswaId)
                .onSuccess {
                    _feedback.value = ActionFeedback(
                        isSubmitting = false,
                        successMessage = "Data siswa berhasil dihapus."
                    )
                }
                .onFailure { err ->
                    _feedback.value = ActionFeedback(
                        isSubmitting = false,
                        errorMessage = err.localizedMessage ?: "Gagal menghapus siswa."
                    )
                }
        }
    }

    fun updateSiswa(
        siswaId: String,
        nis: String,
        nama: String,
        kelas: String,
        idOrtu: String,
        noHpOrtu: String = "",
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _feedback.value = ActionFeedback(isSubmitting = true)
            repository.updateSiswa(siswaId, nis, nama, kelas, idOrtu, noHpOrtu)
                .onSuccess { syncedCount ->
                    val msg = if (syncedCount > 0) {
                        "Data siswa diperbarui ($syncedCount riwayat transaksi ikut disinkronkan)."
                    } else {
                        "Data siswa berhasil diperbarui."
                    }
                    _feedback.value = ActionFeedback(
                        isSubmitting = false,
                        successMessage = msg
                    )
                    onSuccess()
                }
                .onFailure { err ->
                    _feedback.value = ActionFeedback(
                        isSubmitting = false,
                        errorMessage = err.localizedMessage ?: "Gagal memperbarui siswa."
                    )
                }
        }
    }

    fun updateSiswaNoHpOrtu(
        siswaId: String,
        noHpOrtu: String,
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _feedback.value = ActionFeedback(isSubmitting = true)
            repository.updateSiswaNoHpOrtu(siswaId, noHpOrtu)
                .onSuccess {
                    _feedback.value = ActionFeedback(
                        isSubmitting = false,
                        successMessage = "Nomor WhatsApp orang tua disimpan."
                    )
                    onSuccess()
                }
                .onFailure { err ->
                    _feedback.value = ActionFeedback(
                        isSubmitting = false,
                        errorMessage = err.localizedMessage ?: "Gagal menyimpan nomor WhatsApp."
                    )
                }
        }
    }

    fun importSiswaBatch(
        rows: List<TabunganRepository.SiswaImportRow>,
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _feedback.value = ActionFeedback(isSubmitting = true)
            repository.importSiswaBatch(rows)
                .onSuccess { count ->
                    _feedback.value = ActionFeedback(
                        isSubmitting = false,
                        successMessage = "$count data siswa berhasil diimpor."
                    )
                    onSuccess()
                }
                .onFailure { err ->
                    _feedback.value = ActionFeedback(
                        isSubmitting = false,
                        errorMessage = err.localizedMessage ?: "Gagal mengimpor data siswa."
                    )
                }
        }
    }

    fun naikKelas(
        siswaIds: List<String>,
        kelasTujuan: String,
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _feedback.value = ActionFeedback(isSubmitting = true)
            repository.naikKelasBatch(siswaIds, kelasTujuan)
                .onSuccess { count ->
                    _feedback.value = ActionFeedback(
                        isSubmitting = false,
                        successMessage = "$count siswa berhasil naik ke kelas ${kelasTujuan.trim().uppercase()}."
                    )
                    onSuccess()
                }
                .onFailure { err ->
                    _feedback.value = ActionFeedback(
                        isSubmitting = false,
                        errorMessage = err.localizedMessage ?: "Gagal memproses naik kelas."
                    )
                }
        }
    }

    companion object {
        fun parseSiswaCsv(
            rawText: String,
            existingNis: Set<String> = emptySet(),
        ): Pair<List<TabunganRepository.SiswaImportRow>, List<String>> {
            val rows = mutableListOf<TabunganRepository.SiswaImportRow>()
            val errors = mutableListOf<String>()
            val seenNis = HashSet<String>()
            val lines = rawText.lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toList()

            if (lines.isEmpty()) {
                return emptyList<TabunganRepository.SiswaImportRow>() to listOf("Teks CSV masih kosong.")
            }

            val delimiter = if (lines.first().count { it == ';' } > lines.first().count { it == ',' }) ';' else ','
            lines.forEachIndexed { index, line ->
                val cols = splitCsvLine(line, delimiter)
                val firstCol = cols.getOrNull(0)?.trim().orEmpty()
                val secondCol = cols.getOrNull(1)?.trim().orEmpty()
                if (index == 0 && (firstCol.equals("nis", ignoreCase = true) || secondCol.equals("nama", ignoreCase = true))) {
                    return@forEachIndexed
                }
                val nis = firstCol
                val nama = secondCol
                val kelas = cols.getOrNull(2)?.trim()?.uppercase().orEmpty()
                val idOrtu = cols.getOrNull(3)?.trim().orEmpty().ifBlank { TabunganRepository.UNLINKED_ORTU_ID }
                val saldoRaw = cols.getOrNull(4)?.trim()?.filter(Char::isDigit).orEmpty()
                val saldo = saldoRaw.toLongOrNull() ?: 0L
                val noHpOrtu = cols.getOrNull(5)?.trim()?.take(25).orEmpty()

                when {
                    nis.isEmpty() || nis.length > 30 ->
                        errors.add("Baris ${index + 1}: NIS wajib 1-30 karakter.")
                    existingNis.contains(nis) ->
                        errors.add("Baris ${index + 1}: NIS $nis sudah terdaftar di sistem (dilewati).")
                    !seenNis.add(nis) ->
                        errors.add("Baris ${index + 1}: NIS $nis duplikat di dalam CSV (dilewati).")
                    nama.isEmpty() || nama.length > 80 ->
                        errors.add("Baris ${index + 1}: Nama siswa wajib 1-80 karakter.")
                    kelas.isEmpty() || kelas.length > 20 ->
                        errors.add("Baris ${index + 1}: Kelas wajib 1-20 karakter.")
                    !idOrtu.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$")) ->
                        errors.add("Baris ${index + 1}: UID Orang Tua tidak valid.")
                    else -> rows.add(TabunganRepository.SiswaImportRow(nis, nama, kelas, idOrtu, saldo, noHpOrtu))
                }
            }
            return rows to errors
        }

        private fun splitCsvLine(line: String, delimiter: Char): List<String> {
            val result = mutableListOf<String>()
            val current = StringBuilder()
            var inQuotes = false
            var i = 0
            while (i < line.length) {
                val ch = line[i]
                when {
                    ch == '"' -> {
                        if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                            current.append('"')
                            i++
                        } else {
                            inQuotes = !inQuotes
                        }
                    }
                    ch == delimiter && !inQuotes -> {
                        result.add(current.toString())
                        current.clear()
                    }
                    else -> current.append(ch)
                }
                i++
            }
            result.add(current.toString())
            return result
        }

        fun suggestNextClass(currentClass: String): String {
            val trimmed = currentClass.trim().uppercase()
            val match = Regex("^([1-6])(.*)$").find(trimmed) ?: return ""
            val grade = match.groupValues[1].toIntOrNull() ?: return ""
            val suffix = match.groupValues[2]
            return if (grade >= 6) "LULUS" else "${grade + 1}$suffix"
        }
    }

    fun catatTransaksi(
        siswa: Siswa,
        nominal: Long,
        jenis: JenisTransaksi,
        tanggalMillis: Long,
        keterangan: String,
        pencatatNama: String,
        onSuccess: (TransaksiReceipt) -> Unit = {},
    ) {
        viewModelScope.launch {
            _feedback.value = ActionFeedback(isSubmitting = true)
            repository.catatTransaksi(
                siswa = siswa,
                nominal = nominal,
                jenis = jenis,
                tanggalMillis = tanggalMillis,
                keterangan = keterangan,
                pencatatNama = pencatatNama
            )
                .onSuccess { receipt ->
                    val label = if (jenis == JenisTransaksi.SETOR) "Setoran" else "Penarikan"
                    _feedback.value = ActionFeedback(
                        isSubmitting = false,
                        successMessage = "$label untuk ${siswa.nama} berhasil dicatat."
                    )
                    onSuccess(receipt)
                }
                .onFailure { err ->
                    _feedback.value = ActionFeedback(
                        isSubmitting = false,
                        errorMessage = err.localizedMessage ?: "Gagal mencatat transaksi."
                    )
                }
        }
    }

    fun koreksiTransaksi(
        transaksiId: String,
        newNominal: Long,
        newJenis: JenisTransaksi,
        newTanggalMillis: Long,
        newKeterangan: String,
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _feedback.value = ActionFeedback(isSubmitting = true)
            repository.koreksiTransaksi(
                transaksiId = transaksiId,
                newNominal = newNominal,
                newJenis = newJenis,
                newTanggalMillis = newTanggalMillis,
                newKeterangan = newKeterangan
            )
                .onSuccess {
                    _feedback.value = ActionFeedback(
                        isSubmitting = false,
                        successMessage = "Transaksi berhasil dikoreksi dan saldo disesuaikan."
                    )
                    onSuccess()
                }
                .onFailure { err ->
                    _feedback.value = ActionFeedback(
                        isSubmitting = false,
                        errorMessage = err.localizedMessage ?: "Gagal mengoreksi transaksi."
                    )
                }
        }
    }

    fun deleteTransaksi(
        transaksiId: String,
        onSuccess: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _feedback.value = ActionFeedback(isSubmitting = true)
            repository.deleteTransaksi(transaksiId)
                .onSuccess {
                    _feedback.value = ActionFeedback(
                        isSubmitting = false,
                        successMessage = "Transaksi dibatalkan dan saldo siswa telah disesuaikan."
                    )
                    onSuccess()
                }
                .onFailure { err ->
                    _feedback.value = ActionFeedback(
                        isSubmitting = false,
                        errorMessage = err.localizedMessage ?: "Gagal membatalkan transaksi."
                    )
                }
        }
    }

    private fun <T> Flow<T>.toUiStateFlow(errorLabel: String): Flow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = TabunganRepository.unwrapFirestoreException(error)
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(UiState.Error(rootError.localizedMessage ?: errorLabel))
            }

    private fun <T> Flow<T>.asUiState(errorLabel: String): StateFlow<UiState<T>> =
        this.toUiStateFlow(errorLabel)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )
}
