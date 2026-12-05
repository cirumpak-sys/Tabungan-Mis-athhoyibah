import { initializeApp } from "https://www.gstatic.com/firebasejs/11.6.0/firebase-app.js";
import {
  getAuth,
  getRedirectResult,
  GoogleAuthProvider,
  onAuthStateChanged,
  signInWithPopup,
  signInWithRedirect,
  signOut,
} from "https://www.gstatic.com/firebasejs/11.6.0/firebase-auth.js";
import {
  collection,
  deleteDoc,
  deleteField,
  doc,
  getDoc,
  getFirestore,
  onSnapshot,
  runTransaction,
  serverTimestamp,
  setDoc,
  Timestamp,
  updateDoc,
  writeBatch,
} from "https://www.gstatic.com/firebasejs/11.6.0/firebase-firestore.js";

// Konfigurasi project Firebase yang sama dengan aplikasi Android Tabungan MI
const firebaseConfig = {
  apiKey: "AIzaSyBLgUhvJ1F_POZJFjmPHY2W5xKVFYcKRuk",
  authDomain: "gen-lang-client-0708734177.firebaseapp.com",
  projectId: "gen-lang-client-0708734177",
  storageBucket: "gen-lang-client-0708734177.firebasestorage.app",
  messagingSenderId: "1087393691677",
};

const FIRESTORE_DATABASE_ID = "ai-studio-android-b0bc27b5-96b3-47d2-b269-9be068f97e71";
const BOOTSTRAPPED_ADMIN_EMAIL = "cirumpak@gmail.com";
const ID_REGEX = /^[a-zA-Z0-9_-]{1,128}$/;
const UNLINKED_ORTU_ID = "belum_tertaut";
const MAX_BATCH_SIZE = 450;

const app = initializeApp(firebaseConfig);
const auth = getAuth(app);
const db = getFirestore(app, FIRESTORE_DATABASE_ID);

// State
const state = {
  currentUser: null,
  users: [],
  siswa: [],
  transaksi: [],
  unsubscribes: [],
};

// DOM References
const authView = document.getElementById("auth-view");
const deniedView = document.getElementById("denied-view");
const appView = document.getElementById("app-view");
const authError = document.getElementById("auth-error");
const deniedUid = document.getElementById("denied-uid");
const toastEl = document.getElementById("toast");

const pageTitle = document.getElementById("page-title");
const pageSubtitle = document.getElementById("page-subtitle");

// Formatting helpers
function formatRupiah(amount) {
  const num = Number(amount) || 0;
  return "Rp " + num.toLocaleString("id-ID");
}

function formatDate(ts) {
  if (!ts || typeof ts.toDate !== "function") return "-";
  return ts.toDate().toLocaleDateString("id-ID", {
    day: "2-digit",
    month: "short",
    year: "numeric",
  });
}

function showToast(message) {
  toastEl.textContent = message;
  toastEl.classList.remove("hidden");
  clearTimeout(showToast.timer);
  showToast.timer = setTimeout(() => toastEl.classList.add("hidden"), 3500);
}

function tdText(text, className = "") {
  const td = document.createElement("td");
  if (className) td.className = className;
  td.textContent = text;
  return td;
}

function emptyRow(colspan, message) {
  const tr = document.createElement("tr");
  const td = document.createElement("td");
  td.colSpan = colspan;
  td.className = "muted";
  td.style.textAlign = "center";
  td.textContent = message;
  tr.appendChild(td);
  return tr;
}

function stopListeners() {
  state.unsubscribes.forEach((u) => u());
  state.unsubscribes = [];
  state.users = [];
  state.siswa = [];
  state.transaksi = [];
}

// Navigation
const TAB_META = {
  ringkasan: ["Ringkasan Sekolah", "Pantau saldo tabungan seluruh siswa Madrasah Ibtidaiyah"],
  siswa: ["Data Siswa", "Tambah, ubah, hapus data siswa serta tautkan UID Orang Tua"],
  guru: ["Data Guru Kelas", "Kelola guru pengampu kelas yang berhak mencatat setoran"],
  ortu: ["Data Orang Tua", "Lihat akun orang tua dan anak-anak yang tertaut"],
  transaksi: ["Riwayat Transaksi", "Seluruh catatan setoran (hijau) dan penarikan (merah)"],
};

function switchTab(tabName) {
  document.querySelectorAll(".nav-item").forEach((btn) => {
    btn.classList.toggle("active", btn.dataset.tab === tabName);
  });
  document.querySelectorAll(".tab-panel").forEach((panel) => {
    panel.classList.toggle("hidden", panel.id !== `tab-${tabName}`);
  });
  const [title, sub] = TAB_META[tabName] || TAB_META.ringkasan;
  pageTitle.textContent = title;
  pageSubtitle.textContent = sub;
}

document.querySelectorAll(".nav-item").forEach((btn) => {
  btn.addEventListener("click", () => switchTab(btn.dataset.tab));
});
document.querySelectorAll("[data-jump]").forEach((btn) => {
  btn.addEventListener("click", () => switchTab(btn.dataset.jump));
});

// Auth Handlers
getRedirectResult(auth).catch((err) => {
  if (err?.code === "auth/unauthorized-domain") {
    authError.textContent =
      `Domain "${window.location.hostname}" belum diizinkan. Tambahkan domain ini di Firebase Console → Authentication → Settings → Authorized domains.`;
    authError.classList.remove("hidden");
  }
});

document.getElementById("btn-google-signin").addEventListener("click", async () => {
  authError.classList.add("hidden");
  const provider = new GoogleAuthProvider();
  try {
    await signInWithPopup(auth, provider);
  } catch (err) {
    if (err?.code === "auth/popup-blocked") {
      await signInWithRedirect(auth, provider);
      return;
    }
    if (err?.code === "auth/unauthorized-domain") {
      authError.textContent =
        `Domain "${window.location.hostname}" belum diizinkan. Tambahkan domain ini di Firebase Console → Authentication → Settings → Authorized domains.`;
    } else {
      authError.textContent = err?.message || "Gagal masuk dengan Google.";
    }
    authError.classList.remove("hidden");
  }
});

async function handleSignOut() {
  stopListeners();
  await signOut(auth);
}
document.getElementById("btn-signout").addEventListener("click", handleSignOut);
document.getElementById("btn-denied-signout").addEventListener("click", handleSignOut);

onAuthStateChanged(auth, async (firebaseUser) => {
  stopListeners();
  if (!firebaseUser) {
    state.currentUser = null;
    authView.classList.remove("hidden");
    deniedView.classList.add("hidden");
    appView.classList.add("hidden");
    return;
  }

  try {
    const userRef = doc(db, "users", firebaseUser.uid);
    const snap = await getDoc(userRef);
    let profile = snap.exists() ? snap.data() : null;

    if (!profile) {
      const isBootAdmin =
        firebaseUser.email === BOOTSTRAPPED_ADMIN_EMAIL && firebaseUser.emailVerified;
      const role = isBootAdmin ? "admin" : "ortu";
      const nama =
        (firebaseUser.displayName || firebaseUser.email?.split("@")[0] || "Pengguna").slice(0, 80);

      const payload = {
        uid: firebaseUser.uid,
        role,
        nama,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      };
      if (firebaseUser.email) {
        payload.email = firebaseUser.email.slice(0, 120);
      }
      await setDoc(userRef, payload);
      profile = { uid: firebaseUser.uid, role, nama, email: firebaseUser.email || "" };
    }

    const isAdminUser =
      profile.role === "admin" ||
      (firebaseUser.email === BOOTSTRAPPED_ADMIN_EMAIL && firebaseUser.emailVerified);

    if (!isAdminUser) {
      authView.classList.add("hidden");
      appView.classList.add("hidden");
      deniedUid.textContent = firebaseUser.uid;
      deniedView.classList.remove("hidden");
      return;
    }

    state.currentUser = {
      uid: firebaseUser.uid,
      nama: profile.nama || firebaseUser.displayName || "Admin Madrasah",
      email: profile.email || firebaseUser.email || "",
    };

    document.getElementById("admin-name").textContent = state.currentUser.nama;
    document.getElementById("admin-email").textContent = state.currentUser.email;

    authView.classList.add("hidden");
    deniedView.classList.add("hidden");
    appView.classList.remove("hidden");

    startAdminListeners();
  } catch (err) {
    authError.textContent = `Gagal memverifikasi akun: ${err?.message || err}`;
    authError.classList.remove("hidden");
    authView.classList.remove("hidden");
    appView.classList.add("hidden");
  }
});

function startAdminListeners() {
  const u1 = onSnapshot(
    collection(db, "users"),
    (snap) => {
      state.users = snap.docs
        .map((d) => ({ id: d.id, ...d.data() }))
        .sort((a, b) => (a.nama || "").localeCompare(b.nama || ""));
      renderAll();
    },
    (err) => showToast(`Error memuat pengguna: ${err.message}`)
  );

  const u2 = onSnapshot(
    collection(db, "siswa"),
    (snap) => {
      state.siswa = snap.docs
        .map((d) => ({ id: d.id, ...d.data() }))
        .sort((a, b) =>
          (a.kelas || "").localeCompare(b.kelas || "") ||
          (a.nama || "").localeCompare(b.nama || "")
        );
      renderAll();
    },
    (err) => showToast(`Error memuat siswa: ${err.message}`)
  );

  const u3 = onSnapshot(
    collection(db, "transaksi"),
    (snap) => {
      state.transaksi = snap.docs
        .map((d) => ({ id: d.id, ...d.data() }))
        .sort((a, b) => {
          const ta = a.tanggal?.toMillis?.() || a.createdAt?.toMillis?.() || 0;
          const tb = b.tanggal?.toMillis?.() || b.createdAt?.toMillis?.() || 0;
          return tb - ta;
        });
      renderAll();
    },
    (err) => showToast(`Error memuat transaksi: ${err.message}`)
  );

  state.unsubscribes.push(u1, u2, u3);
}

// Rendering
function renderAll() {
  renderStats();
  renderRecentTransaksi();
  renderSiswaTable();
  renderGuruTable();
  renderOrtuTable();
  renderTransaksiTable();
  populateClassFilter();
}

function renderStats() {
  const totalSaldo = state.siswa.reduce((acc, s) => acc + (Number(s.saldo) || 0), 0);
  const setorList = state.transaksi.filter((t) => t.jenis === "setor");
  const tarikList = state.transaksi.filter((t) => t.jenis === "tarik");
  const totalSetor = setorList.reduce((acc, t) => acc + (Number(t.nominal) || 0), 0);
  const totalTarik = tarikList.reduce((acc, t) => acc + (Number(t.nominal) || 0), 0);
  const guruCount = state.users.filter((u) => u.role === "guru").length;
  const ortuCount = state.users.filter((u) => u.role === "ortu").length;

  document.getElementById("stat-total-saldo").textContent = formatRupiah(totalSaldo);
  document.getElementById("stat-total-meta").textContent = `${state.siswa.length} siswa terdaftar`;
  document.getElementById("stat-total-setor").textContent = formatRupiah(totalSetor);
  document.getElementById("stat-count-setor").textContent = `${setorList.length} transaksi setoran`;
  document.getElementById("stat-total-tarik").textContent = formatRupiah(totalTarik);
  document.getElementById("stat-count-tarik").textContent = `${tarikList.length} transaksi penarikan`;
  document.getElementById("stat-users-summary").textContent = `${guruCount} / ${ortuCount}`;
}

function buildTransaksiRow(t) {
  const tr = document.createElement("tr");
  tr.appendChild(tdText(formatDate(t.tanggal || t.createdAt)));
  tr.appendChild(tdText(t.nama_siswa || "-"));
  tr.appendChild(tdText(t.kelas || "-"));

  const jenisTd = document.createElement("td");
  const badge = document.createElement("span");
  const isSetor = t.jenis === "setor";
  badge.className = `badge ${isSetor ? "badge-income" : "badge-expense"}`;
  badge.textContent = isSetor ? "Setor" : "Tarik";
  jenisTd.appendChild(badge);
  tr.appendChild(jenisTd);

  tr.appendChild(
    tdText(
      `${isSetor ? "+" : "-"} ${formatRupiah(t.nominal)}`,
      isSetor ? "amount-income" : "amount-expense"
    )
  );
  tr.appendChild(tdText(t.keterangan || "-"));
  tr.appendChild(tdText(t.nama_guru || "-"));
  return tr;
}

function renderRecentTransaksi() {
  const tbody = document.getElementById("recent-transaksi-body");
  tbody.replaceChildren();
  const top = state.transaksi.slice(0, 8);
  if (!top.length) {
    tbody.appendChild(emptyRow(7, "Belum ada transaksi tercatat."));
    return;
  }
  top.forEach((t) => tbody.appendChild(buildTransaksiRow(t)));
}

function populateClassFilter() {
  const select = document.getElementById("filter-kelas-siswa");
  const currentVal = select.value;
  const classes = [...new Set(state.siswa.map((s) => s.kelas).filter(Boolean))].sort();
  select.replaceChildren();
  const allOpt = document.createElement("option");
  allOpt.value = "";
  allOpt.textContent = "Semua Kelas";
  select.appendChild(allOpt);
  classes.forEach((cls) => {
    const opt = document.createElement("option");
    opt.value = cls;
    opt.textContent = `Kelas ${cls}`;
    select.appendChild(opt);
  });
  select.value = classes.includes(currentVal) ? currentVal : "";
}

function renderSiswaTable() {
  const tbody = document.getElementById("siswa-table-body");
  tbody.replaceChildren();
  const q = document.getElementById("search-siswa").value.trim().toLowerCase();
  const kelasFilter = document.getElementById("filter-kelas-siswa").value;
  const userMap = new Map(state.users.map((u) => [u.uid, u]));

  const filtered = state.siswa.filter((s) => {
    const matchText =
      !q ||
      (s.nama || "").toLowerCase().includes(q) ||
      (s.nis || "").toLowerCase().includes(q);
    const matchClass = !kelasFilter || s.kelas === kelasFilter;
    return matchText && matchClass;
  });

  if (!filtered.length) {
    tbody.appendChild(emptyRow(6, "Tidak ada data siswa yang cocok."));
    return;
  }

  filtered.forEach((s) => {
    const tr = document.createElement("tr");
    tr.appendChild(tdText(s.nis || "-"));
    tr.appendChild(tdText(s.nama || "-"));
    tr.appendChild(tdText(s.kelas || "-"));

    const ortuTd = document.createElement("td");
    if (!s.id_ortu || s.id_ortu === UNLINKED_ORTU_ID) {
      const badge = document.createElement("span");
      badge.className = "badge badge-warning";
      badge.textContent = "Belum tertaut";
      ortuTd.appendChild(badge);
    } else {
      const ortuUser = userMap.get(s.id_ortu);
      ortuTd.textContent = ortuUser
        ? `${ortuUser.nama} (${s.id_ortu.slice(0, 8)}...)`
        : s.id_ortu;
    }
    tr.appendChild(ortuTd);
    tr.appendChild(tdText(formatRupiah(s.saldo), "amount-income"));

    const actionTd = document.createElement("td");
    const actions = document.createElement("div");
    actions.className = "row-actions";

    const btnTrx = document.createElement("button");
    btnTrx.type = "button";
    btnTrx.className = "btn btn-income btn-sm";
    btnTrx.textContent = "Transaksi";
    btnTrx.addEventListener("click", () => openTransaksiModal(s.id));

    const btnEdit = document.createElement("button");
    btnEdit.type = "button";
    btnEdit.className = "btn btn-outline btn-sm";
    btnEdit.textContent = "Edit";
    btnEdit.addEventListener("click", () => openSiswaModal(s));

    const btnDel = document.createElement("button");
    btnDel.type = "button";
    btnDel.className = "btn btn-danger btn-sm";
    btnDel.textContent = "Hapus";
    btnDel.addEventListener("click", () => deleteSiswaRecord(s));

    actions.append(btnTrx, btnEdit, btnDel);
    actionTd.appendChild(actions);
    tr.appendChild(actionTd);
    tbody.appendChild(tr);
  });
}

function renderGuruTable() {
  const tbody = document.getElementById("guru-table-body");
  tbody.replaceChildren();
  const q = document.getElementById("search-guru").value.trim().toLowerCase();

  const filtered = state.users
    .filter((u) => u.role === "guru")
    .filter(
      (u) =>
        !q ||
        (u.nama || "").toLowerCase().includes(q) ||
        (u.kelas || "").toLowerCase().includes(q) ||
        (u.email || "").toLowerCase().includes(q)
    );

  if (!filtered.length) {
    tbody.appendChild(emptyRow(5, "Belum ada data Guru Kelas."));
    return;
  }

  filtered.forEach((u) => {
    const tr = document.createElement("tr");
    tr.appendChild(tdText(u.nama || "-"));

    const kelasTd = document.createElement("td");
    const badge = document.createElement("span");
    badge.className = "badge badge-neutral";
    badge.textContent = `Kelas ${u.kelas || "-"}`;
    kelasTd.appendChild(badge);
    tr.appendChild(kelasTd);

    tr.appendChild(tdText(u.email || "-"));

    const uidTd = document.createElement("td");
    const code = document.createElement("code");
    code.className = "uid-short";
    code.textContent = u.uid;
    uidTd.appendChild(code);
    tr.appendChild(uidTd);

    const actionTd = document.createElement("td");
    const actions = document.createElement("div");
    actions.className = "row-actions";

    const btnEdit = document.createElement("button");
    btnEdit.type = "button";
    btnEdit.className = "btn btn-outline btn-sm";
    btnEdit.textContent = "Edit";
    btnEdit.addEventListener("click", () => openUserModal(u));

    const btnDel = document.createElement("button");
    btnDel.type = "button";
    btnDel.className = "btn btn-danger btn-sm";
    btnDel.textContent = "Hapus";
    btnDel.addEventListener("click", () => deleteUserRecord(u));

    actions.append(btnEdit, btnDel);
    actionTd.appendChild(actions);
    tr.appendChild(actionTd);
    tbody.appendChild(tr);
  });
}

function renderOrtuTable() {
  const tbody = document.getElementById("ortu-table-body");
  tbody.replaceChildren();
  const q = document.getElementById("search-ortu").value.trim().toLowerCase();

  const filtered = state.users
    .filter((u) => u.role === "ortu")
    .filter(
      (u) =>
        !q ||
        (u.nama || "").toLowerCase().includes(q) ||
        (u.email || "").toLowerCase().includes(q) ||
        (u.uid || "").toLowerCase().includes(q)
    );

  if (!filtered.length) {
    tbody.appendChild(emptyRow(6, "Belum ada akun Orang Tua terdaftar."));
    return;
  }

  filtered.forEach((u) => {
    const children = state.siswa.filter((s) => s.id_ortu === u.uid);
    const totalSaldo = children.reduce((acc, c) => acc + (Number(c.saldo) || 0), 0);
    const childrenNames = children.length
      ? children.map((c) => `${c.nama} (${c.kelas})`).join(", ")
      : "Belum tertaut";

    const tr = document.createElement("tr");
    tr.appendChild(tdText(u.nama || "-"));
    tr.appendChild(tdText(u.email || "-"));
    tr.appendChild(tdText(childrenNames));
    tr.appendChild(tdText(formatRupiah(totalSaldo), "amount-income"));

    const uidTd = document.createElement("td");
    const code = document.createElement("code");
    code.className = "uid-short";
    code.textContent = u.uid;
    uidTd.appendChild(code);
    tr.appendChild(uidTd);

    const actionTd = document.createElement("td");
    const actions = document.createElement("div");
    actions.className = "row-actions";

    const btnCopy = document.createElement("button");
    btnCopy.type = "button";
    btnCopy.className = "btn btn-ghost btn-sm";
    btnCopy.textContent = "Salin UID";
    btnCopy.addEventListener("click", async () => {
      await navigator.clipboard.writeText(u.uid);
      showToast("UID Orang Tua disalin.");
    });

    const btnEdit = document.createElement("button");
    btnEdit.type = "button";
    btnEdit.className = "btn btn-outline btn-sm";
    btnEdit.textContent = "Atur Peran";
    btnEdit.addEventListener("click", () => openUserModal(u));

    const btnDel = document.createElement("button");
    btnDel.type = "button";
    btnDel.className = "btn btn-danger btn-sm";
    btnDel.textContent = "Hapus";
    btnDel.addEventListener("click", () => deleteUserRecord(u));

    actions.append(btnCopy, btnEdit, btnDel);
    actionTd.appendChild(actions);
    tr.appendChild(actionTd);
    tbody.appendChild(tr);
  });
}

function renderTransaksiTable() {
  const tbody = document.getElementById("transaksi-table-body");
  tbody.replaceChildren();
  const q = document.getElementById("search-transaksi").value.trim().toLowerCase();
  const jenisFilter = document.getElementById("filter-jenis-transaksi").value;

  const filtered = state.transaksi.filter((t) => {
    const matchText =
      !q ||
      (t.nama_siswa || "").toLowerCase().includes(q) ||
      (t.keterangan || "").toLowerCase().includes(q);
    const matchJenis = !jenisFilter || t.jenis === jenisFilter;
    return matchText && matchJenis;
  });

  if (!filtered.length) {
    tbody.appendChild(emptyRow(7, "Tidak ada transaksi yang cocok."));
    return;
  }
  filtered.forEach((t) => tbody.appendChild(buildTransaksiRow(t)));
}

// Search & Filter Listeners
document.getElementById("search-siswa").addEventListener("input", renderSiswaTable);
document.getElementById("filter-kelas-siswa").addEventListener("change", renderSiswaTable);
document.getElementById("search-guru").addEventListener("input", renderGuruTable);
document.getElementById("search-ortu").addEventListener("input", renderOrtuTable);
document.getElementById("search-transaksi").addEventListener("input", renderTransaksiTable);
document.getElementById("filter-jenis-transaksi").addEventListener("change", renderTransaksiTable);

// Modal: Siswa (Create & Edit)
const modalSiswa = document.getElementById("modal-siswa");
const siswaOrtuPicker = document.getElementById("siswa-ortu-picker");
const siswaFormError = document.getElementById("siswa-form-error");

function openSiswaModal(existingSiswa = null) {
  siswaFormError.classList.add("hidden");
  siswaOrtuPicker.replaceChildren();
  const placeholder = document.createElement("option");
  placeholder.value = "";
  placeholder.textContent = "-- Pilih dari daftar orang tua --";
  siswaOrtuPicker.appendChild(placeholder);

  state.users
    .filter((u) => u.role === "ortu")
    .forEach((u) => {
      const opt = document.createElement("option");
      opt.value = u.uid;
      opt.textContent = `${u.nama} (${u.email || u.uid.slice(0, 8)})`;
      siswaOrtuPicker.appendChild(opt);
    });

  if (existingSiswa) {
    document.getElementById("modal-siswa-title").textContent = "Edit Data Siswa";
    document.getElementById("siswa-doc-id").value = existingSiswa.id;
    document.getElementById("siswa-nis").value = existingSiswa.nis || "";
    document.getElementById("siswa-nama").value = existingSiswa.nama || "";
    document.getElementById("siswa-kelas").value = existingSiswa.kelas || "";
    document.getElementById("siswa-id-ortu").value =
      existingSiswa.id_ortu === UNLINKED_ORTU_ID ? "" : existingSiswa.id_ortu || "";
    document.getElementById("field-saldo-awal").classList.add("hidden");
  } else {
    document.getElementById("modal-siswa-title").textContent = "Tambah Data Siswa";
    document.getElementById("siswa-doc-id").value = "";
    document.getElementById("form-siswa").reset();
    document.getElementById("siswa-saldo").value = "0";
    document.getElementById("field-saldo-awal").classList.remove("hidden");
  }
  modalSiswa.showModal();
}

siswaOrtuPicker.addEventListener("change", (e) => {
  if (e.target.value) {
    document.getElementById("siswa-id-ortu").value = e.target.value;
  }
});

document.getElementById("btn-open-siswa").addEventListener("click", () => openSiswaModal(null));
document.getElementById("btn-cancel-siswa").addEventListener("click", () => modalSiswa.close());

document.getElementById("form-siswa").addEventListener("submit", async (e) => {
  e.preventDefault();
  siswaFormError.classList.add("hidden");

  const docId = document.getElementById("siswa-doc-id").value.trim();
  const nis = document.getElementById("siswa-nis").value.trim();
  const nama = document.getElementById("siswa-nama").value.trim();
  const kelas = document.getElementById("siswa-kelas").value.trim().toUpperCase();
  const idOrtu = document.getElementById("siswa-id-ortu").value.trim() || UNLINKED_ORTU_ID;
  const saldo = Number.parseInt(document.getElementById("siswa-saldo").value || "0", 10);

  if (!nis || !nama || !kelas || !ID_REGEX.test(idOrtu)) {
    siswaFormError.textContent = "Pastikan NIS, Nama, Kelas terisi dan UID Orang Tua berformat valid.";
    siswaFormError.classList.remove("hidden");
    return;
  }

  try {
    if (docId) {
      await updateDoc(doc(db, "siswa", docId), {
        nis,
        nama,
        kelas,
        id_ortu: idOrtu,
        updatedAt: serverTimestamp(),
      });
      showToast("Data siswa berhasil diperbarui.");
    } else {
      const ref = doc(collection(db, "siswa"));
      await setDoc(ref, {
        nis,
        nama,
        kelas,
        id_ortu: idOrtu,
        saldo: Number.isFinite(saldo) && saldo >= 0 ? saldo : 0,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      });
      showToast("Data siswa berhasil ditambahkan.");
    }
    modalSiswa.close();
  } catch (err) {
    siswaFormError.textContent = err?.message || "Gagal menyimpan data siswa.";
    siswaFormError.classList.remove("hidden");
  }
});

async function deleteSiswaRecord(siswa) {
  if (!confirm(`Hapus siswa "${siswa.nama}" (Kelas ${siswa.kelas})?`)) return;
  try {
    await deleteDoc(doc(db, "siswa", siswa.id));
    showToast("Data siswa dihapus.");
  } catch (err) {
    showToast(`Gagal menghapus siswa: ${err.message}`);
  }
}

// Modal: User / Guru / Ortu
const modalUser = document.getElementById("modal-user");
const userFormError = document.getElementById("user-form-error");
const userRoleSelect = document.getElementById("user-role");
const fieldUserKelas = document.getElementById("field-user-kelas");

function syncKelasVisibility() {
  fieldUserKelas.classList.toggle("hidden", userRoleSelect.value !== "guru");
}
userRoleSelect.addEventListener("change", syncKelasVisibility);

function openUserModal(existingUser = null, defaultRole = "guru") {
  userFormError.classList.add("hidden");
  const uidInput = document.getElementById("user-uid");

  if (existingUser) {
    document.getElementById("modal-user-title").textContent = "Edit Pengguna & Peran";
    document.getElementById("user-edit-mode").value = "edit";
    uidInput.value = existingUser.uid;
    uidInput.disabled = true;
    document.getElementById("user-nama").value = existingUser.nama || "";
    userRoleSelect.value = existingUser.role || "ortu";
    document.getElementById("user-kelas").value = existingUser.kelas || "";
    document.getElementById("user-email").value = existingUser.email || "";
  } else {
    document.getElementById("modal-user-title").textContent = "Tambah Guru / Pengguna";
    document.getElementById("user-edit-mode").value = "create";
    document.getElementById("form-user").reset();
    uidInput.disabled = false;
    userRoleSelect.value = defaultRole;
  }
  syncKelasVisibility();
  modalUser.showModal();
}

document.getElementById("btn-open-user").addEventListener("click", () => openUserModal(null, "guru"));
document.getElementById("btn-add-guru-quick").addEventListener("click", () => openUserModal(null, "guru"));
document.getElementById("btn-add-ortu-quick").addEventListener("click", () => openUserModal(null, "ortu"));
document.getElementById("btn-cancel-user").addEventListener("click", () => modalUser.close());

document.getElementById("form-user").addEventListener("submit", async (e) => {
  e.preventDefault();
  userFormError.classList.add("hidden");

  const uid = document.getElementById("user-uid").value.trim();
  const nama = document.getElementById("user-nama").value.trim();
  const role = userRoleSelect.value;
  const kelas = document.getElementById("user-kelas").value.trim().toUpperCase();
  const email = document.getElementById("user-email").value.trim();

  if (!ID_REGEX.test(uid) || !nama) {
    userFormError.textContent = "UID dan Nama wajib diisi dengan format valid.";
    userFormError.classList.remove("hidden");
    return;
  }
  if (role === "guru" && !kelas) {
    userFormError.textContent = "Kelas wajib diisi untuk Guru Kelas.";
    userFormError.classList.remove("hidden");
    return;
  }

  try {
    const ref = doc(db, "users", uid);
    const snap = await getDoc(ref);
    if (snap.exists()) {
      const updatePayload = {
        role,
        nama,
        kelas: role === "guru" ? kelas : deleteField(),
        updatedAt: serverTimestamp(),
      };
      if (email) updatePayload.email = email;
      await updateDoc(ref, updatePayload);
    } else {
      const createPayload = {
        uid,
        role,
        nama,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp(),
      };
      if (role === "guru") createPayload.kelas = kelas;
      if (email) createPayload.email = email;
      await setDoc(ref, createPayload);
    }
    showToast("Data pengguna berhasil disimpan.");
    modalUser.close();
  } catch (err) {
    userFormError.textContent = err?.message || "Gagal menyimpan data pengguna.";
    userFormError.classList.remove("hidden");
  }
});

async function deleteUserRecord(user) {
  if (user.uid === state.currentUser?.uid) {
    showToast("Tidak dapat menghapus akun Admin yang sedang aktif.");
    return;
  }
  if (!confirm(`Hapus akun "${user.nama}" (${user.role})?`)) return;
  try {
    await deleteDoc(doc(db, "users", user.uid));
    showToast("Akun pengguna dihapus.");
  } catch (err) {
    showToast(`Gagal menghapus pengguna: ${err.message}`);
  }
}

// Modal: Transaksi (Setor / Tarik)
const modalTransaksi = document.getElementById("modal-transaksi");
const trxSiswaSelect = document.getElementById("trx-siswa");
const trxFormError = document.getElementById("trx-form-error");

function openTransaksiModal(preselectSiswaId = null) {
  trxFormError.classList.add("hidden");
  trxSiswaSelect.replaceChildren();
  if (!state.siswa.length) {
    showToast("Tambahkan data siswa terlebih dahulu.");
    return;
  }

  state.siswa.forEach((s) => {
    const opt = document.createElement("option");
    opt.value = s.id;
    opt.textContent = `${s.nama} (Kelas ${s.kelas}) — ${formatRupiah(s.saldo)}`;
    trxSiswaSelect.appendChild(opt);
  });
  if (preselectSiswaId) trxSiswaSelect.value = preselectSiswaId;

  document.getElementById("trx-nominal").value = "";
  document.getElementById("trx-keterangan").value = "";
  document.getElementById("trx-tanggal").value = new Date().toISOString().slice(0, 10);
  modalTransaksi.showModal();
}

document.getElementById("btn-open-transaksi").addEventListener("click", () => openTransaksiModal(null));
document.getElementById("btn-cancel-trx").addEventListener("click", () => modalTransaksi.close());

document.getElementById("form-transaksi").addEventListener("submit", async (e) => {
  e.preventDefault();
  trxFormError.classList.add("hidden");

  const siswaId = trxSiswaSelect.value;
  const siswaObj = state.siswa.find((s) => s.id === siswaId);
  const jenis = document.getElementById("trx-jenis").value;
  const nominal = Number.parseInt(document.getElementById("trx-nominal").value || "0", 10);
  const tanggalVal = document.getElementById("trx-tanggal").value;
  const keterangan = document.getElementById("trx-keterangan").value.trim().slice(0, 200);

  if (!siswaObj || !Number.isFinite(nominal) || nominal <= 0 || nominal > 100000000) {
    trxFormError.textContent = "Pilih siswa dan masukkan nominal antara Rp 1 hingga Rp 100.000.000.";
    trxFormError.classList.remove("hidden");
    return;
  }

  const tanggalDate = tanggalVal ? new Date(`${tanggalVal}T09:00:00`) : new Date();
  const siswaRef = doc(db, "siswa", siswaObj.id);
  const trxRef = doc(collection(db, "transaksi"));

  try {
    await runTransaction(db, async (tx) => {
      const fresh = await tx.get(siswaRef);
      if (!fresh.exists()) throw new Error("Data siswa tidak ditemukan.");
      const currentSaldo = Number(fresh.data().saldo) || 0;
      if (jenis === "tarik" && currentSaldo < nominal) {
        throw new Error(`Saldo siswa (${formatRupiah(currentSaldo)}) tidak mencukupi.`);
      }
      const nextSaldo = jenis === "setor" ? currentSaldo + nominal : currentSaldo - nominal;

      tx.update(siswaRef, {
        saldo: nextSaldo,
        updatedAt: serverTimestamp(),
      });
      tx.set(trxRef, {
        id_siswa: siswaObj.id,
        nama_siswa: siswaObj.nama,
        kelas: siswaObj.kelas,
        id_ortu: siswaObj.id_ortu,
        tanggal: Timestamp.fromDate(tanggalDate),
        nominal,
        jenis,
        keterangan,
        id_guru: state.currentUser.uid,
        nama_guru: state.currentUser.nama,
        createdAt: serverTimestamp(),
      });
    });

    showToast(`Transaksi ${jenis} berhasil dicatat.`);
    modalTransaksi.close();
  } catch (err) {
    trxFormError.textContent = err?.message || "Gagal mencatat transaksi.";
    trxFormError.classList.remove("hidden");
  }
});

// CSV Export Helpers
function downloadCsv(filename, rows) {
  const escapeCell = (val) => `"${String(val ?? "").replace(/"/g, '""')}"`;
  const csv = rows.map((row) => row.map(escapeCell).join(",")).join("\n");
  const blob = new Blob([csv], { type: "text/csv;charset=utf-8;" });
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = filename;
  a.click();
  URL.revokeObjectURL(url);
}

document.getElementById("btn-export-siswa").addEventListener("click", () => {
  const rows = [["NIS", "Nama", "Kelas", "UID Orang Tua", "Saldo (Rp)"]];
  state.siswa.forEach((s) => rows.push([s.nis, s.nama, s.kelas, s.id_ortu, s.saldo]));
  downloadCsv("data-siswa-tabungan-mi.csv", rows);
});

document.getElementById("btn-export-transaksi").addEventListener("click", () => {
  const rows = [["Tanggal", "Siswa", "Kelas", "Jenis", "Nominal (Rp)", "Keterangan", "Pencatat"]];
  state.transaksi.forEach((t) =>
    rows.push([
      formatDate(t.tanggal || t.createdAt),
      t.nama_siswa,
      t.kelas,
      t.jenis,
      t.nominal,
      t.keterangan,
      t.nama_guru,
    ])
  );
  downloadCsv("riwayat-transaksi-tabungan-mi.csv", rows);
});

// CSV Import Siswa Helpers & Modal
const modalImportSiswa = document.getElementById("modal-import-siswa");
const importCsvFileInput = document.getElementById("import-csv-file");
const importCsvTextArea = document.getElementById("import-csv-text");
const importCsvSummary = document.getElementById("import-csv-summary");
const importCsvErrors = document.getElementById("import-csv-errors");
const importPreviewWrap = document.getElementById("import-preview-wrap");
const importPreviewBody = document.getElementById("import-preview-body");
const btnSubmitImportSiswa = document.getElementById("btn-submit-import-siswa");
let parsedImportRows = [];

function splitCsvLine(line, delimiter) {
  const result = [];
  let current = "";
  let inQuotes = false;
  for (let i = 0; i < line.length; i++) {
    const ch = line[i];
    if (ch === '"') {
      if (inQuotes && line[i + 1] === '"') {
        current += '"';
        i++;
      } else {
        inQuotes = !inQuotes;
      }
    } else if (ch === delimiter && !inQuotes) {
      result.push(current);
      current = "";
    } else {
      current += ch;
    }
  }
  result.push(current);
  return result;
}

function parseSiswaCsv(rawText) {
  const cleaned = String(rawText || "").replace(/^\uFEFF/, "");
  const lines = cleaned
    .split(/\r?\n/)
    .map((l) => l.trim())
    .filter((l) => l.length > 0);

  if (!lines.length) {
    return { rows: [], errors: [] };
  }

  const semiCount = (lines[0].match(/;/g) || []).length;
  const commaCount = (lines[0].match(/,/g) || []).length;
  const delimiter = semiCount > commaCount ? ";" : ",";

  const rows = [];
  const errors = [];

  lines.forEach((line, index) => {
    const cols = splitCsvLine(line, delimiter);
    const col0 = (cols[0] || "").trim();
    const col1 = (cols[1] || "").trim();
    if (index === 0 && (col0.toLowerCase() === "nis" || col1.toLowerCase() === "nama")) {
      return;
    }

    const nis = col0;
    const nama = col1;
    const kelas = (cols[2] || "").trim().toUpperCase();
    const idOrtu = (cols[3] || "").trim() || UNLINKED_ORTU_ID;
    const saldoDigits = (cols[4] || "").replace(/\D/g, "");
    const saldo = saldoDigits ? Number.parseInt(saldoDigits, 10) : 0;

    if (!nis || nis.length > 30) {
      errors.push(`Baris ${index + 1}: NIS wajib 1-30 karakter.`);
    } else if (!nama || nama.length > 80) {
      errors.push(`Baris ${index + 1}: Nama siswa wajib 1-80 karakter.`);
    } else if (!kelas || kelas.length > 20) {
      errors.push(`Baris ${index + 1}: Kelas wajib 1-20 karakter.`);
    } else if (!ID_REGEX.test(idOrtu)) {
      errors.push(`Baris ${index + 1}: UID Orang Tua tidak valid.`);
    } else if (!Number.isFinite(saldo) || saldo < 0 || saldo > 1000000000) {
      errors.push(`Baris ${index + 1}: Saldo tidak valid.`);
    } else {
      rows.push({ nis, nama, kelas, id_ortu: idOrtu, saldo });
    }
  });

  return { rows, errors };
}

function updateImportPreview() {
  const { rows, errors } = parseSiswaCsv(importCsvTextArea.value);
  parsedImportRows = rows;
  btnSubmitImportSiswa.disabled = rows.length === 0;
  btnSubmitImportSiswa.textContent = rows.length ? `Impor ${rows.length} Siswa` : "Impor Siswa";

  importCsvSummary.textContent = rows.length
    ? `${rows.length} data siswa valid siap diimpor.`
    : importCsvTextArea.value.trim()
      ? "Belum ada baris valid yang siap diimpor."
      : "";

  if (errors.length) {
    const shown = errors.slice(0, 4).join(" | ");
    importCsvErrors.textContent =
      errors.length > 4 ? `${shown} (+${errors.length - 4} baris lain)` : shown;
    importCsvErrors.classList.remove("hidden");
  } else {
    importCsvErrors.classList.add("hidden");
  }

  importPreviewBody.replaceChildren();
  if (!rows.length) {
    importPreviewWrap.classList.add("hidden");
    return;
  }

  importPreviewWrap.classList.remove("hidden");
  rows.slice(0, 50).forEach((r) => {
    const tr = document.createElement("tr");
    tr.appendChild(tdText(r.nis));
    tr.appendChild(tdText(r.nama));
    tr.appendChild(tdText(r.kelas));
    tr.appendChild(tdText(r.id_ortu === UNLINKED_ORTU_ID ? "Belum tertaut" : r.id_ortu));
    tr.appendChild(tdText(formatRupiah(r.saldo), "amount-income"));
    importPreviewBody.appendChild(tr);
  });
}

document.getElementById("btn-open-import-siswa").addEventListener("click", () => {
  importCsvFileInput.value = "";
  importCsvTextArea.value = "";
  parsedImportRows = [];
  updateImportPreview();
  modalImportSiswa.showModal();
});

document.getElementById("btn-cancel-import-siswa").addEventListener("click", () => {
  modalImportSiswa.close();
});

document.getElementById("btn-download-csv-template").addEventListener("click", () => {
  downloadCsv("template-import-siswa.csv", [
    ["nis", "nama", "kelas", "id_ortu", "saldo"],
    ["2026001", "Ahmad Zaid", "1A", "", "50000"],
    ["2026002", "Siti Fatimah", "1A", "", "25000"],
  ]);
});

importCsvFileInput.addEventListener("change", async (e) => {
  const file = e.target.files?.[0];
  if (!file) return;
  try {
    importCsvTextArea.value = await file.text();
    updateImportPreview();
  } catch (err) {
    importCsvErrors.textContent = `Gagal membaca file: ${err?.message || err}`;
    importCsvErrors.classList.remove("hidden");
  }
});

importCsvTextArea.addEventListener("input", updateImportPreview);

document.getElementById("form-import-siswa").addEventListener("submit", async (e) => {
  e.preventDefault();
  if (!parsedImportRows.length) return;
  btnSubmitImportSiswa.disabled = true;

  try {
    for (let i = 0; i < parsedImportRows.length; i += MAX_BATCH_SIZE) {
      const chunk = parsedImportRows.slice(i, i + MAX_BATCH_SIZE);
      const batch = writeBatch(db);
      chunk.forEach((row) => {
        const ref = doc(collection(db, "siswa"));
        batch.set(ref, {
          nis: row.nis,
          nama: row.nama,
          kelas: row.kelas,
          id_ortu: row.id_ortu,
          saldo: row.saldo,
          createdAt: serverTimestamp(),
          updatedAt: serverTimestamp(),
        });
      });
      await batch.commit();
    }
    showToast(`${parsedImportRows.length} data siswa berhasil diimpor.`);
    modalImportSiswa.close();
  } catch (err) {
    importCsvErrors.textContent = err?.message || "Gagal mengimpor data siswa.";
    importCsvErrors.classList.remove("hidden");
    btnSubmitImportSiswa.disabled = false;
  }
});

// Naik Kelas Helpers & Modal
const modalNaikKelas = document.getElementById("modal-naik-kelas");
const naikKelasAsalSelect = document.getElementById("naik-kelas-asal");
const naikKelasTujuanInput = document.getElementById("naik-kelas-tujuan");
const naikKelasListEl = document.getElementById("naik-kelas-list");
const naikKelasCountEl = document.getElementById("naik-kelas-count");
const naikKelasErrorEl = document.getElementById("naik-kelas-error");
const btnSubmitNaikKelas = document.getElementById("btn-submit-naik-kelas");

function suggestNextClass(currentClass) {
  const trimmed = String(currentClass || "").trim().toUpperCase();
  const match = /^([1-6])(.*)$/.exec(trimmed);
  if (!match) return "";
  const grade = Number.parseInt(match[1], 10);
  const suffix = match[2] || "";
  return grade >= 6 ? "LULUS" : `${grade + 1}${suffix}`;
}

function updateNaikKelasCounter() {
  const checkboxes = naikKelasListEl.querySelectorAll('input[type="checkbox"]');
  const checkedCount = Array.from(checkboxes).filter((cb) => cb.checked).length;
  naikKelasCountEl.textContent = `${checkedCount}/${checkboxes.length} siswa terpilih`;
  btnSubmitNaikKelas.disabled = checkedCount === 0;
  btnSubmitNaikKelas.textContent = checkedCount > 0 ? `Proses (${checkedCount} Siswa)` : "Proses Naik Kelas";
}

function renderNaikKelasChecklist(kelasAsal) {
  naikKelasListEl.replaceChildren();
  const students = state.siswa.filter((s) => (s.kelas || "").toUpperCase() === kelasAsal);
  if (!students.length) {
    const empty = document.createElement("div");
    empty.className = "muted-sm";
    empty.style.padding = "12px";
    empty.textContent = "Tidak ada siswa di kelas ini.";
    naikKelasListEl.appendChild(empty);
    updateNaikKelasCounter();
    return;
  }

  students.forEach((s) => {
    const label = document.createElement("label");
    label.className = "checklist-item";

    const cb = document.createElement("input");
    cb.type = "checkbox";
    cb.checked = true;
    cb.value = s.id;
    cb.addEventListener("change", () => {
      naikKelasErrorEl.classList.add("hidden");
      updateNaikKelasCounter();
    });

    const info = document.createElement("div");
    const nameDiv = document.createElement("div");
    nameDiv.style.fontWeight = "600";
    nameDiv.textContent = s.nama;

    const metaDiv = document.createElement("div");
    metaDiv.className = "checklist-meta";
    metaDiv.textContent = `NIS ${s.nis} • Saldo ${formatRupiah(s.saldo)}`;

    info.append(nameDiv, metaDiv);
    label.append(cb, info);
    naikKelasListEl.appendChild(label);
  });

  updateNaikKelasCounter();
}

document.getElementById("btn-open-naik-kelas").addEventListener("click", () => {
  naikKelasErrorEl.classList.add("hidden");
  const classes = [...new Set(state.siswa.map((s) => (s.kelas || "").trim().toUpperCase()).filter(Boolean))].sort();
  if (!classes.length) {
    showToast("Belum ada data siswa untuk diproses naik kelas.");
    return;
  }

  naikKelasAsalSelect.replaceChildren();
  classes.forEach((cls) => {
    const count = state.siswa.filter((s) => (s.kelas || "").toUpperCase() === cls).length;
    const opt = document.createElement("option");
    opt.value = cls;
    opt.textContent = `Kelas ${cls} (${count} siswa)`;
    naikKelasAsalSelect.appendChild(opt);
  });

  const firstClass = classes[0];
  naikKelasAsalSelect.value = firstClass;
  naikKelasTujuanInput.value = suggestNextClass(firstClass);
  renderNaikKelasChecklist(firstClass);
  modalNaikKelas.showModal();
});

naikKelasAsalSelect.addEventListener("change", (e) => {
  naikKelasErrorEl.classList.add("hidden");
  const selectedClass = e.target.value;
  naikKelasTujuanInput.value = suggestNextClass(selectedClass);
  renderNaikKelasChecklist(selectedClass);
});

document.getElementById("btn-naik-select-all").addEventListener("click", () => {
  naikKelasListEl.querySelectorAll('input[type="checkbox"]').forEach((cb) => {
    cb.checked = true;
  });
  updateNaikKelasCounter();
});

document.getElementById("btn-naik-clear-all").addEventListener("click", () => {
  naikKelasListEl.querySelectorAll('input[type="checkbox"]').forEach((cb) => {
    cb.checked = false;
  });
  updateNaikKelasCounter();
});

document.getElementById("btn-cancel-naik-kelas").addEventListener("click", () => {
  modalNaikKelas.close();
});

document.getElementById("form-naik-kelas").addEventListener("submit", async (e) => {
  e.preventDefault();
  naikKelasErrorEl.classList.add("hidden");

  const kelasAsal = naikKelasAsalSelect.value.trim().toUpperCase();
  const kelasTujuan = naikKelasTujuanInput.value.trim().toUpperCase();
  const selectedIds = Array.from(
    naikKelasListEl.querySelectorAll('input[type="checkbox"]:checked')
  ).map((cb) => cb.value);

  if (!kelasTujuan || kelasTujuan.length > 20) {
    naikKelasErrorEl.textContent = "Kelas tujuan wajib diisi (1-20 karakter).";
    naikKelasErrorEl.classList.remove("hidden");
    return;
  }
  if (kelasTujuan === kelasAsal) {
    naikKelasErrorEl.textContent = "Kelas tujuan harus berbeda dari kelas asal.";
    naikKelasErrorEl.classList.remove("hidden");
    return;
  }
  if (!selectedIds.length) {
    naikKelasErrorEl.textContent = "Pilih minimal satu siswa untuk naik kelas.";
    naikKelasErrorEl.classList.remove("hidden");
    return;
  }

  btnSubmitNaikKelas.disabled = true;
  try {
    for (let i = 0; i < selectedIds.length; i += MAX_BATCH_SIZE) {
      const chunk = selectedIds.slice(i, i + MAX_BATCH_SIZE);
      const batch = writeBatch(db);
      chunk.forEach((siswaId) => {
        batch.update(doc(db, "siswa", siswaId), {
          kelas: kelasTujuan,
          updatedAt: serverTimestamp(),
        });
      });
      await batch.commit();
    }
    showToast(`${selectedIds.length} siswa berhasil naik ke kelas ${kelasTujuan}.`);
    modalNaikKelas.close();
  } catch (err) {
    naikKelasErrorEl.textContent = err?.message || "Gagal memproses naik kelas.";
    naikKelasErrorEl.classList.remove("hidden");
    updateNaikKelasCounter();
  }
});
