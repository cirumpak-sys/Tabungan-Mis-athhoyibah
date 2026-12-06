package com.example.data

import android.content.Context
import com.example.R
import com.example.data.model.AppUser
import com.example.data.model.JenisTransaksi
import com.example.data.model.Siswa
import com.example.data.model.Transaksi
import com.example.data.model.TransaksiReceipt
import com.example.data.model.UserRole
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date

class TabunganRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")
    }

    private fun isValidFirestoreId(id: String): Boolean {
        return id.length in 1..128 && id.matches(Regex("^[a-zA-Z0-9_\\-]+$"))
    }

    suspend fun ensureCurrentUserProfile(firebaseUser: FirebaseUser): Result<AppUser> {
        val uid = firebaseUser.uid
        val docPath = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                val existing = snapshot.toObject(
                    AppUser::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: AppUser(uid = uid)
                Result.success(existing)
            } else {
                val isBootstrappedAdmin =
                    firebaseUser.email == BOOTSTRAPPED_ADMIN_EMAIL && firebaseUser.isEmailVerified
                val defaultRole = if (isBootstrappedAdmin) UserRole.ADMIN else UserRole.ORTU
                val displayName = firebaseUser.displayName?.trim()?.takeIf { it.isNotEmpty() }
                    ?.take(80)
                    ?: firebaseUser.email?.substringBefore("@")?.take(80)
                    ?: "Pengguna Baru"

                val payload = mutableMapOf<String, Any>(
                    "uid" to uid,
                    "role" to defaultRole.wireValue,
                    "nama" to displayName,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                firebaseUser.email?.trim()?.takeIf { it.isNotEmpty() }?.let {
                    payload["email"] = it.take(120)
                }

                docRef.set(payload).await()
                val created = docRef.get().await().toObject(
                    AppUser::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: AppUser(
                    id = uid,
                    uid = uid,
                    role = defaultRole.wireValue,
                    nama = displayName,
                    email = firebaseUser.email.orEmpty()
                )
                Result.success(created)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeUserProfile(uid: String): Flow<AppUser?> = flow {
        require(uid.isNotBlank()) { "UID tidak boleh kosong" }
        val path = "users/$uid"
        db.collection("users").document(uid)
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    snap.toObject(
                        AppUser::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                } else {
                    null
                }
            }
            .catch { error ->
                val firestoreError = unwrapFirestoreException(error)
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(exceptionToLog, OperationType.GET, path)
                }
                throw error
            }
            .collect { emit(it) }
    }

    // --- ADMIN STREAMS ---
    fun observeAllUsers(currentUid: String): Flow<List<AppUser>> =
        observeQueryList(
            path = "users",
            currentUid = currentUid,
            queryProvider = { db.collection("users") },
            mapper = { snap ->
                snap.toObjects(
                    AppUser::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedBy { it.nama.lowercase() }
            }
        )

    fun observeAllSiswa(currentUid: String): Flow<List<Siswa>> =
        observeQueryList(
            path = "siswa",
            currentUid = currentUid,
            queryProvider = { db.collection("siswa") },
            mapper = { snap ->
                snap.toObjects(
                    Siswa::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedWith(compareBy<Siswa> { it.kelas }.thenBy { it.nama.lowercase() })
            }
        )

    fun observeAllTransaksi(currentUid: String): Flow<List<Transaksi>> =
        observeQueryList(
            path = "transaksi",
            currentUid = currentUid,
            queryProvider = { db.collection("transaksi") },
            mapper = { snap ->
                snap.toObjects(
                    Transaksi::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.tanggal ?: it.createdAt ?: Timestamp(0, 0) }
            }
        )

    // --- GURU STREAMS (scoped strictly to kelas) ---
    fun observeSiswaByKelas(currentUid: String, kelas: String): Flow<List<Siswa>> =
        observeQueryList(
            path = "siswa",
            currentUid = currentUid,
            queryProvider = { db.collection("siswa").whereEqualTo("kelas", kelas) },
            mapper = { snap ->
                snap.toObjects(
                    Siswa::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedBy { it.nama.lowercase() }
            }
        )

    fun observeTransaksiByKelas(currentUid: String, kelas: String): Flow<List<Transaksi>> =
        observeQueryList(
            path = "transaksi",
            currentUid = currentUid,
            queryProvider = { db.collection("transaksi").whereEqualTo("kelas", kelas) },
            mapper = { snap ->
                snap.toObjects(
                    Transaksi::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.tanggal ?: it.createdAt ?: Timestamp(0, 0) }
            }
        )

    // --- ORANG TUA STREAMS (scoped strictly to id_ortu, read-only) ---
    fun observeSiswaByOrtu(ortuUid: String): Flow<List<Siswa>> =
        observeQueryList(
            path = "siswa",
            currentUid = ortuUid,
            queryProvider = { db.collection("siswa").whereEqualTo("id_ortu", ortuUid) },
            mapper = { snap ->
                snap.toObjects(
                    Siswa::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedBy { it.nama.lowercase() }
            }
        )

    fun observeTransaksiByOrtu(ortuUid: String): Flow<List<Transaksi>> =
        observeQueryList(
            path = "transaksi",
            currentUid = ortuUid,
            queryProvider = { db.collection("transaksi").whereEqualTo("id_ortu", ortuUid) },
            mapper = { snap ->
                snap.toObjects(
                    Transaksi::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.tanggal ?: it.createdAt ?: Timestamp(0, 0) }
            }
        )

    // --- ADMIN MUTATIONS ---
    suspend fun saveUserRole(
        targetUid: String,
        nama: String,
        role: UserRole,
        kelas: String,
        email: String? = null,
    ): Result<Unit> {
        val cleanUid = targetUid.trim()
        val cleanNama = nama.trim()
        val cleanKelas = kelas.trim().uppercase()
        val cleanEmail = email?.trim()?.takeIf { it.isNotEmpty() }
        val docPath = "users/$cleanUid"
        return try {
            requireUserId()
            require(isValidFirestoreId(cleanUid)) {
                "UID hanya boleh berisi huruf, angka, garis bawah, atau tanda hubung (1-128 karakter)."
            }
            require(cleanNama.length in 1..80) { "Nama harus 1 hingga 80 karakter." }
            if (role == UserRole.GURU) {
                require(cleanKelas.length in 1..20) { "Kelas wajib diisi untuk Guru Kelas." }
            }
            if (cleanEmail != null) {
                require(cleanEmail.length <= 120) { "Email maksimal 120 karakter." }
            }

            val docRef = db.collection("users").document(cleanUid)
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val updatePayload = mutableMapOf<String, Any>(
                    "role" to role.wireValue,
                    "nama" to cleanNama,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (role == UserRole.GURU) {
                    updatePayload["kelas"] = cleanKelas
                } else {
                    updatePayload["kelas"] = FieldValue.delete()
                }
                if (cleanEmail != null) {
                    updatePayload["email"] = cleanEmail
                }
                docRef.update(updatePayload).await()
            } else {
                val createPayload = mutableMapOf<String, Any>(
                    "uid" to cleanUid,
                    "role" to role.wireValue,
                    "nama" to cleanNama,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                if (role == UserRole.GURU) {
                    createPayload["kelas"] = cleanKelas
                }
                if (cleanEmail != null) {
                    createPayload["email"] = cleanEmail
                }
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteUser(targetUid: String): Result<Unit> {
        val docPath = "users/$targetUid"
        return try {
            val currentUid = requireUserId()
            require(isValidFirestoreId(targetUid)) { "UID tidak valid." }
            require(targetUid != currentUid) { "Tidak dapat menghapus akun Admin yang sedang aktif." }
            db.collection("users").document(targetUid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addSiswa(
        nis: String,
        nama: String,
        kelas: String,
        idOrtu: String,
        saldoAwal: Long,
        noHpOrtu: String = "",
    ): Result<Unit> {
        val cleanNis = nis.trim()
        val cleanNama = nama.trim()
        val cleanKelas = kelas.trim().uppercase()
        val cleanOrtu = idOrtu.trim().ifBlank { UNLINKED_ORTU_ID }
        val cleanNoHp = noHpOrtu.trim().take(25)
        val docRef = db.collection("siswa").document()
        return try {
            requireUserId()
            require(cleanNis.length in 1..30) { "NIS harus 1 hingga 30 karakter." }
            require(cleanNama.length in 1..80) { "Nama siswa harus 1 hingga 80 karakter." }
            require(cleanKelas.length in 1..20) { "Kelas harus 1 hingga 20 karakter." }
            require(isValidFirestoreId(cleanOrtu)) {
                "UID Orang Tua (id_ortu) tidak valid."
            }
            require(saldoAwal in 0L..1_000_000_000L) { "Saldo awal harus >= 0." }

            val duplicateSnap = db.collection("siswa")
                .whereEqualTo("nis", cleanNis)
                .limit(1)
                .get()
                .await()
            if (!duplicateSnap.isEmpty) {
                val existingName = duplicateSnap.documents.first().getString("nama").orEmpty()
                throw IllegalArgumentException("NIS \"$cleanNis\" sudah terdaftar untuk $existingName.")
            }

            val payload = mutableMapOf<String, Any>(
                "nis" to cleanNis,
                "nama" to cleanNama,
                "kelas" to cleanKelas,
                "id_ortu" to cleanOrtu,
                "saldo" to saldoAwal,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (cleanNoHp.isNotEmpty()) {
                payload["no_hp_ortu"] = cleanNoHp
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteSiswa(siswaId: String): Result<Unit> {
        val docPath = "siswa/$siswaId"
        return try {
            requireUserId()
            require(isValidFirestoreId(siswaId)) { "ID siswa tidak valid." }
            db.collection("siswa").document(siswaId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateSiswa(
        siswaId: String,
        nis: String,
        nama: String,
        kelas: String,
        idOrtu: String,
        noHpOrtu: String = "",
    ): Result<Int> {
        val cleanNis = nis.trim()
        val cleanNama = nama.trim()
        val cleanKelas = kelas.trim().uppercase()
        val cleanOrtu = idOrtu.trim().ifBlank { UNLINKED_ORTU_ID }
        val cleanNoHp = noHpOrtu.trim().take(25)
        val docPath = "siswa/$siswaId"
        return try {
            requireUserId()
            require(isValidFirestoreId(siswaId)) { "ID siswa tidak valid." }
            require(cleanNis.length in 1..30) { "NIS harus 1 hingga 30 karakter." }
            require(cleanNama.length in 1..80) { "Nama siswa harus 1 hingga 80 karakter." }
            require(cleanKelas.length in 1..20) { "Kelas harus 1 hingga 20 karakter." }
            require(isValidFirestoreId(cleanOrtu)) { "UID Orang Tua (id_ortu) tidak valid." }

            val duplicateSnap = db.collection("siswa")
                .whereEqualTo("nis", cleanNis)
                .get()
                .await()
            val collision = duplicateSnap.documents.firstOrNull { it.id != siswaId }
            if (collision != null) {
                val otherName = collision.getString("nama").orEmpty()
                throw IllegalArgumentException("NIS \"$cleanNis\" sudah digunakan oleh $otherName.")
            }

            db.collection("siswa").document(siswaId).update(
                mapOf(
                    "nis" to cleanNis,
                    "nama" to cleanNama,
                    "kelas" to cleanKelas,
                    "id_ortu" to cleanOrtu,
                    "no_hp_ortu" to cleanNoHp,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            val trxSnap = db.collection("transaksi")
                .whereEqualTo("id_siswa", siswaId)
                .get()
                .await()
            val docsToSync = trxSnap.documents.filter { doc ->
                doc.getString("id_ortu") != cleanOrtu || doc.getString("nama_siswa") != cleanNama
            }

            docsToSync.chunked(MAX_BATCH_SIZE).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { trxDoc ->
                    batch.update(
                        trxDoc.reference,
                        mapOf(
                            "id_ortu" to cleanOrtu,
                            "nama_siswa" to cleanNama,
                        )
                    )
                }
                batch.commit().await()
            }

            Result.success(docsToSync.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateSiswaNoHpOrtu(siswaId: String, noHpOrtu: String): Result<Unit> {
        val cleanNoHp = noHpOrtu.trim().take(25)
        val docPath = "siswa/$siswaId"
        return try {
            requireUserId()
            require(isValidFirestoreId(siswaId)) { "ID siswa tidak valid." }
            db.collection("siswa").document(siswaId).update(
                mapOf(
                    "no_hp_ortu" to cleanNoHp,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun importSiswaBatch(rows: List<SiswaImportRow>): Result<Int> {
        return try {
            requireUserId()
            require(rows.isNotEmpty()) { "Tidak ada data siswa valid untuk diimpor." }

            val existingNis = db.collection("siswa")
                .get()
                .await()
                .documents
                .mapNotNull { it.getString("nis")?.trim() }
                .filter { it.isNotEmpty() }
                .toHashSet()
            val seenInBatch = HashSet<String>()

            val validated = rows.map { row ->
                val cleanNis = row.nis.trim()
                val cleanNama = row.nama.trim()
                val cleanKelas = row.kelas.trim().uppercase()
                val cleanOrtu = row.idOrtu.trim().ifBlank { UNLINKED_ORTU_ID }
                val cleanNoHp = row.noHpOrtu.trim().take(25)
                require(cleanNis.length in 1..30) { "NIS tidak valid: ${row.nis}" }
                require(!existingNis.contains(cleanNis)) {
                    "NIS \"$cleanNis\" (${row.nama}) sudah terdaftar di sistem."
                }
                require(seenInBatch.add(cleanNis)) {
                    "NIS \"$cleanNis\" duplikat di dalam file CSV."
                }
                require(cleanNama.length in 1..80) { "Nama tidak valid: ${row.nama}" }
                require(cleanKelas.length in 1..20) { "Kelas tidak valid: ${row.kelas}" }
                require(isValidFirestoreId(cleanOrtu)) { "UID Orang Tua tidak valid: $cleanOrtu" }
                require(row.saldo in 0L..1_000_000_000L) { "Saldo tidak valid untuk ${row.nama}" }
                SiswaImportRow(cleanNis, cleanNama, cleanKelas, cleanOrtu, row.saldo, cleanNoHp)
            }

            validated.chunked(MAX_BATCH_SIZE).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { item ->
                    val ref = db.collection("siswa").document()
                    val payload = mutableMapOf<String, Any>(
                        "nis" to item.nis,
                        "nama" to item.nama,
                        "kelas" to item.kelas,
                        "id_ortu" to item.idOrtu,
                        "saldo" to item.saldo,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                    if (item.noHpOrtu.isNotEmpty()) {
                        payload["no_hp_ortu"] = item.noHpOrtu
                    }
                    batch.set(ref, payload)
                }
                batch.commit().await()
            }
            Result.success(validated.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "siswa")
            Result.failure(e)
        }
    }

    suspend fun naikKelasBatch(siswaIds: List<String>, kelasTujuan: String): Result<Int> {
        val cleanTujuan = kelasTujuan.trim().uppercase()
        return try {
            requireUserId()
            require(siswaIds.isNotEmpty()) { "Pilih minimal satu siswa untuk naik kelas." }
            require(cleanTujuan.length in 1..20) { "Kelas tujuan harus 1 hingga 20 karakter." }
            siswaIds.forEach { id ->
                require(isValidFirestoreId(id)) { "ID siswa tidak valid: $id" }
            }

            siswaIds.chunked(MAX_BATCH_SIZE).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { siswaId ->
                    val ref = db.collection("siswa").document(siswaId)
                    batch.update(
                        ref,
                        mapOf(
                            "kelas" to cleanTujuan,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(siswaIds.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "siswa")
            Result.failure(e)
        }
    }

    // --- TRANSAKSI (SETOR / TARIK) ---
    suspend fun catatTransaksi(
        siswa: Siswa,
        nominal: Long,
        jenis: JenisTransaksi,
        tanggalMillis: Long,
        keterangan: String,
        pencatatNama: String,
    ): Result<TransaksiReceipt> {
        val cleanKet = keterangan.trim().take(200)
        val cleanPencatat = pencatatNama.trim().takeIf { it.isNotEmpty() }?.take(80) ?: "Guru Kelas"
        val transaksiRef = db.collection("transaksi").document()
        return try {
            val uid = requireUserId()
            require(isValidFirestoreId(siswa.id)) { "Data siswa tidak valid." }
            require(nominal in 1L..100_000_000L) { "Nominal harus antara Rp 1 dan Rp 100.000.000." }

            val siswaRef = db.collection("siswa").document(siswa.id)
            val tanggalTimestamp = Timestamp(Date(tanggalMillis))

            val receipt = db.runTransaction { transaction ->
                val freshSiswaSnap = transaction.get(siswaRef)
                if (!freshSiswaSnap.exists()) {
                    throw IllegalStateException("Data siswa tidak ditemukan.")
                }
                val currentSaldo = freshSiswaSnap.getLong("saldo") ?: 0L
                val newSaldo = when (jenis) {
                    JenisTransaksi.SETOR -> currentSaldo + nominal
                    JenisTransaksi.TARIK -> {
                        if (currentSaldo < nominal) {
                            throw IllegalArgumentException(
                                "Saldo siswa tidak mencukupi untuk penarikan ini."
                            )
                        }
                        currentSaldo - nominal
                    }
                }
                val freshNama = freshSiswaSnap.getString("nama")?.takeIf { it.isNotBlank() } ?: siswa.nama
                val freshNis = freshSiswaSnap.getString("nis")?.takeIf { it.isNotBlank() } ?: siswa.nis
                val freshKelas = freshSiswaSnap.getString("kelas")?.takeIf { it.isNotBlank() } ?: siswa.kelas
                val freshOrtu = freshSiswaSnap.getString("id_ortu")?.takeIf { it.isNotBlank() } ?: siswa.id_ortu
                val freshNoHp = freshSiswaSnap.getString("no_hp_ortu").orEmpty()

                transaction.update(
                    siswaRef,
                    mapOf(
                        "saldo" to newSaldo,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )

                val transaksiPayload = mapOf(
                    "id_siswa" to siswa.id,
                    "nama_siswa" to freshNama,
                    "kelas" to freshKelas,
                    "id_ortu" to freshOrtu,
                    "tanggal" to tanggalTimestamp,
                    "nominal" to nominal,
                    "jenis" to jenis.wireValue,
                    "keterangan" to cleanKet,
                    "id_guru" to uid,
                    "nama_guru" to cleanPencatat,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
                transaction.set(transaksiRef, transaksiPayload)

                TransaksiReceipt(
                    transaksiId = transaksiRef.id,
                    siswaId = siswa.id,
                    nis = freshNis,
                    namaSiswa = freshNama,
                    kelas = freshKelas,
                    noHpOrtu = freshNoHp,
                    jenis = jenis,
                    nominal = nominal,
                    sisaSaldo = newSaldo,
                    tanggalMillis = tanggalMillis,
                    keterangan = cleanKet,
                    namaPencatat = cleanPencatat,
                )
            }.await()

            Result.success(receipt)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, transaksiRef.path)
            Result.failure(e)
        }
    }

    suspend fun koreksiTransaksi(
        transaksiId: String,
        newNominal: Long,
        newJenis: JenisTransaksi,
        newTanggalMillis: Long,
        newKeterangan: String,
    ): Result<Unit> {
        val cleanKet = newKeterangan.trim().take(200)
        val docPath = "transaksi/$transaksiId"
        return try {
            requireUserId()
            require(isValidFirestoreId(transaksiId)) { "ID transaksi tidak valid." }
            require(newNominal in 1L..100_000_000L) { "Nominal harus antara Rp 1 dan Rp 100.000.000." }

            val trxRef = db.collection("transaksi").document(transaksiId)
            val tanggalTimestamp = Timestamp(Date(newTanggalMillis))

            db.runTransaction { transaction ->
                val trxSnap = transaction.get(trxRef)
                if (!trxSnap.exists()) {
                    throw IllegalStateException("Data transaksi tidak ditemukan.")
                }

                val oldNominal = trxSnap.getLong("nominal") ?: 0L
                val oldJenis = JenisTransaksi.fromWire(trxSnap.getString("jenis"))
                val siswaId = trxSnap.getString("id_siswa").orEmpty()

                if (isValidFirestoreId(siswaId)) {
                    val siswaRef = db.collection("siswa").document(siswaId)
                    val siswaSnap = transaction.get(siswaRef)
                    if (siswaSnap.exists()) {
                        val currentSaldo = siswaSnap.getLong("saldo") ?: 0L
                        val oldDelta = if (oldJenis == JenisTransaksi.SETOR) -oldNominal else oldNominal
                        val newDelta = if (newJenis == JenisTransaksi.SETOR) newNominal else -newNominal
                        val adjustedSaldo = currentSaldo + oldDelta + newDelta

                        if (adjustedSaldo < 0L) {
                            throw IllegalArgumentException(
                                "Koreksi ditolak karena saldo siswa akan menjadi negatif."
                            )
                        }
                        if (adjustedSaldo > 1_000_000_000L) {
                            throw IllegalArgumentException("Saldo siswa melebihi batas maksimal.")
                        }
                        transaction.update(
                            siswaRef,
                            mapOf(
                                "saldo" to adjustedSaldo,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        )
                    }
                }

                transaction.update(
                    trxRef,
                    mapOf(
                        "nominal" to newNominal,
                        "jenis" to newJenis.wireValue,
                        "tanggal" to tanggalTimestamp,
                        "keterangan" to cleanKet,
                    )
                )
                null
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTransaksi(transaksiId: String): Result<Unit> {
        val docPath = "transaksi/$transaksiId"
        return try {
            requireUserId()
            require(isValidFirestoreId(transaksiId)) { "ID transaksi tidak valid." }

            val trxRef = db.collection("transaksi").document(transaksiId)
            db.runTransaction { transaction ->
                val trxSnap = transaction.get(trxRef)
                if (!trxSnap.exists()) {
                    return@runTransaction null
                }

                val oldNominal = trxSnap.getLong("nominal") ?: 0L
                val oldJenis = JenisTransaksi.fromWire(trxSnap.getString("jenis"))
                val siswaId = trxSnap.getString("id_siswa").orEmpty()

                if (isValidFirestoreId(siswaId)) {
                    val siswaRef = db.collection("siswa").document(siswaId)
                    val siswaSnap = transaction.get(siswaRef)
                    if (siswaSnap.exists()) {
                        val currentSaldo = siswaSnap.getLong("saldo") ?: 0L
                        val revertDelta = if (oldJenis == JenisTransaksi.SETOR) -oldNominal else oldNominal
                        val adjustedSaldo = currentSaldo + revertDelta

                        if (adjustedSaldo < 0L) {
                            throw IllegalArgumentException(
                                "Tidak dapat membatalkan transaksi karena saldo siswa saat ini tidak mencukupi."
                            )
                        }
                        if (adjustedSaldo > 1_000_000_000L) {
                            throw IllegalArgumentException("Saldo siswa melebihi batas maksimal.")
                        }
                        transaction.update(
                            siswaRef,
                            mapOf(
                                "saldo" to adjustedSaldo,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        )
                    }
                }

                transaction.delete(trxRef)
                null
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun <T> observeQueryList(
        path: String,
        currentUid: String,
        queryProvider: () -> com.google.firebase.firestore.Query,
        mapper: (com.google.firebase.firestore.QuerySnapshot) -> List<T>,
    ): Flow<List<T>> = flow {
        require(currentUid.isNotBlank()) { "Pengguna belum masuk." }
        queryProvider()
            .snapshots()
            .map(mapper)
            .catch { error ->
                val firestoreError = unwrapFirestoreException(error)
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == currentUid) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
                throw error
            }
            .collect { emit(it) }
    }

    data class SiswaImportRow(
        val nis: String,
        val nama: String,
        val kelas: String,
        val idOrtu: String,
        val saldo: Long,
        val noHpOrtu: String = "",
    )

    companion object {
        private const val BOOTSTRAPPED_ADMIN_EMAIL = "cirumpak@gmail.com"
        const val UNLINKED_ORTU_ID = "belum_tertaut"
        private const val MAX_BATCH_SIZE = 450

        fun unwrapFirestoreException(error: Throwable): FirebaseFirestoreException? {
            return generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
        }
    }
}
