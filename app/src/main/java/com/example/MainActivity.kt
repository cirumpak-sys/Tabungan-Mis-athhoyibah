package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.AuthScreen
import com.example.auth.signOut
import com.example.data.TabunganRepository
import com.example.data.model.JenisTransaksi
import com.example.data.model.UiState
import com.example.data.model.UserRole
import com.example.ui.TabunganViewModel
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.GuruDashboardScreen
import com.example.ui.screens.OrtuDashboardScreen
import com.example.ui.theme.TabunganMiTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TabunganMiTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            AuthenticatedTabunganContent(currentUserId = user.uid)
        }
    }
}

@Composable
private fun AuthenticatedTabunganContent(currentUserId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: TabunganViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                TabunganViewModel(
                    repository = TabunganRepository(db),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val userProfileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val profileBootError by viewModel.profileBootError.collectAsStateWithLifecycle()
    val siswaState by viewModel.siswaState.collectAsStateWithLifecycle()
    val transaksiState by viewModel.transaksiState.collectAsStateWithLifecycle()
    val allUsersState by viewModel.allUsersState.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()

    val performSignOut: () -> Unit = {
        signOut(credentialManager = credentialManager, scope = scope)
    }

    if (profileBootError != null) {
        ErrorWithRetryScreen(
            message = profileBootError.orEmpty(),
            onRetry = { viewModel.ensureProfile() },
            onSignOut = performSignOut
        )
        return
    }

    when (val profile = userProfileState) {
        is UiState.Loading -> LoadingAccountScreen()
        is UiState.Error -> ErrorWithRetryScreen(
            message = profile.message,
            onRetry = { viewModel.ensureProfile() },
            onSignOut = performSignOut
        )
        is UiState.Success -> {
            val appUser = profile.data
            if (appUser == null) {
                LoadingAccountScreen()
            } else {
                when (appUser.userRole) {
                    UserRole.ADMIN -> AdminDashboardScreen(
                        currentUser = appUser,
                        siswaState = siswaState,
                        transaksiState = transaksiState,
                        allUsersState = allUsersState,
                        feedback = feedback,
                        onClearFeedback = viewModel::clearFeedback,
                        onAddSiswa = viewModel::addSiswa,
                        onUpdateSiswa = viewModel::updateSiswa,
                        onSaveNoHpOrtu = viewModel::updateSiswaNoHpOrtu,
                        onImportSiswaBatch = viewModel::importSiswaBatch,
                        onNaikKelas = viewModel::naikKelas,
                        onDeleteSiswa = viewModel::deleteSiswa,
                        onSaveUserRole = viewModel::saveUserRole,
                        onDeleteUser = viewModel::deleteUser,
                        onCatatTransaksi = { siswa, nominal, jenis, tanggalMillis, keterangan, onSuccess ->
                            viewModel.catatTransaksi(
                                siswa = siswa,
                                nominal = nominal,
                                jenis = jenis,
                                tanggalMillis = tanggalMillis,
                                keterangan = keterangan,
                                pencatatNama = appUser.nama,
                                onSuccess = onSuccess
                            )
                        },
                        onKoreksiTransaksi = viewModel::koreksiTransaksi,
                        onDeleteTransaksi = viewModel::deleteTransaksi,
                        onSignOut = performSignOut
                    )

                    UserRole.GURU -> GuruDashboardScreen(
                        currentUser = appUser,
                        siswaState = siswaState,
                        transaksiState = transaksiState,
                        feedback = feedback,
                        onClearFeedback = viewModel::clearFeedback,
                        onCatatSetoran = { siswa, nominal, tanggalMillis, keterangan, onSuccess ->
                            viewModel.catatTransaksi(
                                siswa = siswa,
                                nominal = nominal,
                                jenis = JenisTransaksi.SETOR,
                                tanggalMillis = tanggalMillis,
                                keterangan = keterangan,
                                pencatatNama = appUser.nama,
                                onSuccess = onSuccess
                            )
                        },
                        onSaveNoHpOrtu = viewModel::updateSiswaNoHpOrtu,
                        onSignOut = performSignOut
                    )

                    UserRole.ORTU -> OrtuDashboardScreen(
                        currentUser = appUser,
                        siswaState = siswaState,
                        transaksiState = transaksiState,
                        onSignOut = performSignOut
                    )
                }
            }
        }
    }
}

@Composable
private fun LoadingAccountScreen() {
    Scaffold { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator()
                Text(
                    text = "Memuat akun dan peran Anda...",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}

@Composable
private fun ErrorWithRetryScreen(
    message: String,
    onRetry: () -> Unit,
    onSignOut: () -> Unit,
) {
    Scaffold { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Gagal Memuat Profil",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.error
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyLarge
                )
                Spacer(modifier = Modifier.height(4.dp))
                Button(onClick = onRetry) {
                    Text("Coba Lagi")
                }
                Button(onClick = onSignOut) {
                    Text("Keluar Akun")
                }
            }
        }
    }
}
