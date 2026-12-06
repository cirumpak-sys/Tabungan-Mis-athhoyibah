package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole(val wireValue: String, val displayLabel: String) {
    ADMIN("admin", "Admin Madrasah"),
    GURU("guru", "Guru Kelas"),
    ORTU("ortu", "Orang Tua");

    companion object {
        fun fromWire(raw: String?): UserRole {
            return entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: ORTU
        }
    }
}

enum class JenisTransaksi(val wireValue: String, val displayLabel: String) {
    SETOR("setor", "Setor"),
    TARIK("tarik", "Tarik");

    companion object {
        fun fromWire(raw: String?): JenisTransaksi {
            return entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: SETOR
        }
    }
}

@Keep
@IgnoreExtraProperties
data class AppUser(
    @DocumentId val id: String = "",
    val uid: String = "",
    val role: String = "ortu",
    val nama: String = "",
    val email: String = "",
    val kelas: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val userRole: UserRole
        get() = UserRole.fromWire(role)
}

@Keep
@IgnoreExtraProperties
data class Siswa(
    @DocumentId val id: String = "",
    val nis: String = "",
    val nama: String = "",
    val kelas: String = "",
    val id_ortu: String = "",
    val no_hp_ortu: String = "",
    val saldo: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Transaksi(
    @DocumentId val id: String = "",
    val id_siswa: String = "",
    val nama_siswa: String = "",
    val kelas: String = "",
    val id_ortu: String = "",
    val tanggal: Timestamp? = null,
    val nominal: Long = 0L,
    val jenis: String = "setor",
    val keterangan: String = "",
    val id_guru: String = "",
    val nama_guru: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val jenisEnum: JenisTransaksi
        get() = JenisTransaksi.fromWire(jenis)
}

data class TransaksiReceipt(
    val transaksiId: String,
    val siswaId: String,
    val nis: String,
    val namaSiswa: String,
    val kelas: String,
    val noHpOrtu: String,
    val jenis: JenisTransaksi,
    val nominal: Long,
    val sisaSaldo: Long,
    val tanggalMillis: Long,
    val keterangan: String,
    val namaPencatat: String,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
