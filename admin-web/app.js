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
  getDocs,
  getFirestore,
  onSnapshot,
  query,
  runTransaction,
  serverTimestamp,
  setDoc,
  Timestamp,
  updateDoc,
  where,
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
  if (typeof modalDetailSiswa !== "undefined" && modalDetailSiswa.open && activeDetailSiswaId) {
    renderDetailSiswaModal(activeDetailSiswaId);
  }
}

function renderStats() {
  const kelasFilter = document.getElementById("filter-kelas-ringkasan").value;
  const scopedSiswa = kelasFilter
    ? state.siswa.filter((s) => (s.kelas || "").toUpperCase() === kelasFilter)
    : state.siswa;
  const scopedTransaksi = kelasFilter
    ? state.transaksi.filter((t) => (t.kelas || "").toUpperCase() === kelasFilter)
    : state.transaksi;

  const totalSaldo = scopedSiswa.reduce((acc, s) => acc + (Number(s.saldo) || 0), 0);
  const setorList = scopedTransaksi.filter((t) => t.jenis === "setor");
  const tarikList = scopedTransaksi.filter((t) => t.jenis === "tarik");
  const totalSetor = setorList.reduce((acc, t) => acc + (Number(t.nominal) || 0), 0);
  const totalTarik = tarikList.reduce((acc, t) => acc + (Number(t.nominal) || 0), 0);

  document.getElementById("stat-hero-label").textContent = kelasFilter
    ? `Total Saldo Kelas ${kelasFilter}`
    : "Total Saldo Seluruh Sekolah";
  document.getElementById("stat-total-saldo").textContent = formatRupiah(totalSaldo);
  document.getElementById("stat-total-meta").textContent = kelasFilter
    ? `${scopedSiswa.length} siswa di Kelas ${kelasFilter}`
    : `${state.siswa.length} siswa terdaftar`;
  document.getElementById("stat-total-setor").textContent = formatRupiah(totalSetor);
  document.getElementById("stat-count-setor").textContent = `${setorList.length} transaksi setoran`;
  document.getElementById("stat-total-tarik").textContent = formatRupiah(totalTarik);
  document.getElementById("stat-count-tarik").textContent = `${tarikList.length} transaksi penarikan`;

  if (kelasFilter) {
    const classGurus = state.users.filter(
      (u) => u.role === "guru" && (u.kelas || "").toUpperCase() === kelasFilter
    );
    document.getElementById("stat-users-label").textContent = `Wali / Guru Kelas ${kelasFilter}`;
    document.getElementById("stat-users-summary").textContent = classGurus.length
      ? classGurus.map((g) => g.nama).join(", ")
      : "Belum diatur";
    document.getElementById("stat-users-meta").textContent = `${classGurus.length} guru kelas aktif`;
  } else {
    const guruCount = state.users.filter((u) => u.role === "guru").length;
    const ortuCount = state.users.filter((u) => u.role === "ortu").length;
    document.getElementById("stat-users-label").textContent = "Guru & Orang Tua";
    document.getElementById("stat-users-summary").textContent = `${guruCount} / ${ortuCount}`;
    document.getElementById("stat-users-meta").textContent = "Guru Kelas / Orang Tua";
  }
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

  const actionTd = document.createElement("td");
  const actions = document.createElement("div");
  actions.className = "row-actions";

  const btnBukti = document.createElement("button");
  btnBukti.type = "button";
  btnBukti.className = "btn btn-ghost btn-sm";
  btnBukti.textContent = "Bukti / WA";
  btnBukti.addEventListener("click", () => openBuktiTransaksiModal(buildReceiptFromTransaksi(t)));

  const btnEdit = document.createElement("button");
  btnEdit.type = "button";
  btnEdit.className = "btn btn-outline btn-sm";
  btnEdit.textContent = "Koreksi";
  btnEdit.addEventListener("click", () => openKoreksiTransaksiModal(t));

  const btnCancel = document.createElement("button");
  btnCancel.type = "button";
  btnCancel.className = "btn btn-danger btn-sm";
  btnCancel.textContent = "Batalkan";
  btnCancel.addEventListener("click", () => cancelTransaksiRecord(t));

  actions.append(btnBukti, btnEdit, btnCancel);
  actionTd.appendChild(actions);
  tr.appendChild(actionTd);
  return tr;
}

function renderRecentTransaksi() {
  const kelasFilter = document.getElementById("filter-kelas-ringkasan").value;
  document.getElementById("recent-transaksi-title").textContent = kelasFilter
    ? `Transaksi Terbaru — Kelas ${kelasFilter}`
    : "Transaksi Terbaru";

  const tbody = document.getElementById("recent-transaksi-body");
  tbody.replaceChildren();
  const scoped = kelasFilter
    ? state.transaksi.filter((t) => (t.kelas || "").toUpperCase() === kelasFilter)
    : state.transaksi;
  const top = scoped.slice(0, 12);
  if (!top.length) {
    tbody.appendChild(
      emptyRow(
        8,
        kelasFilter
          ? `Belum ada transaksi tercatat di Kelas ${kelasFilter}.`
          : "Belum ada transaksi tercatat."
      )
    );
    return;
  }
  top.forEach((t) => tbody.appendChild(buildTransaksiRow(t)));
}

function populateClassFilter() {
  const classes = [
    ...new Set(
      [...state.siswa.map((s) => s.kelas), ...state.transaksi.map((t) => t.kelas)]
        .map((c) => (c || "").trim().toUpperCase())
        .filter(Boolean)
    ),
  ].sort();

  ["filter-kelas-siswa", "filter-kelas-ringkasan", "filter-kelas-transaksi"].forEach((selectId) => {
    const select = document.getElementById(selectId);
    const currentVal = select.value;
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
  });
}

function renderSiswaTable() {
  const tbody = document.getElementById("siswa-table-body");
  tbody.replaceChildren();
  const q = document.getElementById("search-siswa").value.trim().toLowerCase();
  const kelasFilter = document.getElementById("filter-kelas-siswa").value;
  const onlyUnlinked = document.getElementById("filter-unlinked-siswa").checked;
  const userMap = new Map(state.users.map((u) => [u.uid, u]));

  const filtered = state.siswa.filter((s) => {
    const matchText =
      !q ||
      (s.nama || "").toLowerCase().includes(q) ||
      (s.nis || "").toLowerCase().includes(q) ||
      (s.no_hp_ortu || "").toLowerCase().includes(q);
    const matchClass = !kelasFilter || (s.kelas || "").toUpperCase() === kelasFilter;
    const isUnlinked = !s.id_ortu || s.id_ortu === UNLINKED_ORTU_ID;
    const matchLinked = !onlyUnlinked || isUnlinked;
    return matchText && matchClass && matchLinked;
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
      const ortuLine = document.createElement("div");
      ortuLine.textContent = ortuUser
        ? `${ortuUser.nama} (${s.id_ortu.slice(0, 8)}...)`
        : s.id_ortu;
      ortuTd.appendChild(ortuLine);
    }
    if (s.no_hp_ortu) {
      const waLine = document.createElement("div");
      waLine.className = "muted-sm";
      waLine.textContent = `WA: ${s.no_hp_ortu}`;
      ortuTd.appendChild(waLine);
    }
    tr.appendChild(ortuTd);
    tr.appendChild(tdText(formatRupiah(s.saldo), "amount-income"));

    const actionTd = document.createElement("td");
    const actions = document.createElement("div");
    actions.className = "row-actions";

    const btnLedger = document.createElement("button");
    btnLedger.type = "button";
    btnLedger.className = "btn btn-ghost btn-sm";
    btnLedger.textContent = "Buku";
    btnLedger.addEventListener("click", () => openDetailSiswaModal(s.id));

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

    actions.append(btnLedger, btnTrx, btnEdit, btnDel);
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
  const kelasFilter = document.getElementById("filter-kelas-transaksi").value;
  const jenisFilter = document.getElementById("filter-jenis-transaksi").value;

  const filtered = state.transaksi.filter((t) => {
    const matchText =
      !q ||
      (t.nama_siswa || "").toLowerCase().includes(q) ||
      (t.keterangan || "").toLowerCase().includes(q);
    const matchKelas = !kelasFilter || (t.kelas || "").toUpperCase() === kelasFilter;
    const matchJenis = !jenisFilter || t.jenis === jenisFilter;
    return matchText && matchKelas && matchJenis;
  });

  if (!filtered.length) {
    tbody.appendChild(emptyRow(8, "Tidak ada transaksi yang cocok."));
    return;
  }
  filtered.forEach((t) => tbody.appendChild(buildTransaksiRow(t)));
}

// Search & Filter Listeners
document.getElementById("filter-kelas-ringkasan").addEventListener("change", () => {
  renderStats();
  renderRecentTransaksi();
});
document.getElementById("search-siswa").addEventListener("input", renderSiswaTable);
document.getElementById("filter-kelas-siswa").addEventListener("change", renderSiswaTable);
document.getElementById("filter-unlinked-siswa").addEventListener("change", renderSiswaTable);
document.getElementById("search-guru").addEventListener("input", renderGuruTable);
document.getElementById("search-ortu").addEventListener("input", renderOrtuTable);
document.getElementById("search-transaksi").addEventListener("input", renderTransaksiTable);
document.getElementById("filter-kelas-transaksi").addEventListener("change", renderTransaksiTable);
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
    document.getElementById("siswa-no-hp-ortu").value = existingSiswa.no_hp_ortu || "";
    document.getElementById("field-saldo-awal").classList.add("hidden");
  } else {
    document.getElementById("modal-siswa-title").textContent = "Tambah Data Siswa";
    document.getElementById("siswa-doc-id").value = "";
    document.getElementById("form-siswa").reset();
    document.getElementById("siswa-no-hp-ortu").value = "";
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
  const noHpOrtu = document.getElementById("siswa-no-hp-ortu").value.trim().slice(0, 25);
  const saldo = Number.parseInt(document.getElementById("siswa-saldo").value || "0", 10);

  if (!nis || !nama || !kelas || !ID_REGEX.test(idOrtu)) {
    siswaFormError.textContent = "Pastikan NIS, Nama, Kelas terisi dan UID Orang Tua berformat valid.";
    siswaFormError.classList.remove("hidden");
    return;
  }

  try {
    const dupQuery = query(collection(db, "siswa"), where("nis", "==", nis));
    const dupSnap = await getDocs(dupQuery);
    const collision = dupSnap.docs.find((d) => d.id !== docId);
    if (collision) {
      siswaFormError.textContent = `NIS "${nis}" sudah terdaftar untuk ${collision.data().nama || "siswa lain"}.`;
      siswaFormError.classList.remove("hidden");
      return;
    }

    if (docId) {
      await updateDoc(doc(db, "siswa", docId), {
        nis,
        nama,
        kelas,
        id_ortu: idOrtu,
        no_hp_ortu: noHpOrtu,
        updatedAt: serverTimestamp(),
      });

      const trxSnap = await getDocs(query(collection(db, "transaksi"), where("id_siswa", "==", docId)));
      const docsToSync = trxSnap.docs.filter((d) => {
        const data = d.data();
        return data.id_ortu !== idOrtu || data.nama_siswa !== nama;
      });

      for (let i = 0; i < docsToSync.length; i += MAX_BATCH_SIZE) {
        const chunk = docsToSync.slice(i, i + MAX_BATCH_SIZE);
        const batch = writeBatch(db);
        chunk.forEach((trxDoc) => {
          batch.update(trxDoc.ref, {
            id_ortu: idOrtu,
            nama_siswa: nama,
          });
        });
        await batch.commit();
      }

      showToast(
        docsToSync.length > 0
          ? `Data siswa diperbarui (${docsToSync.length} riwayat transaksi ikut disinkronkan).`
          : "Data siswa berhasil diperbarui."
      );
    } else {
      const ref = doc(collection(db, "siswa"));
      await setDoc(ref, {
        nis,
        nama,
        kelas,
        id_ortu: idOrtu,
        no_hp_ortu: noHpOrtu,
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
    const receipt = await runTransaction(db, async (tx) => {
      const fresh = await tx.get(siswaRef);
      if (!fresh.exists()) throw new Error("Data siswa tidak ditemukan.");
      const freshData = fresh.data();
      const currentSaldo = Number(freshData.saldo) || 0;
      if (jenis === "tarik" && currentSaldo < nominal) {
        throw new Error(`Saldo siswa (${formatRupiah(currentSaldo)}) tidak mencukupi.`);
      }
      const nextSaldo = jenis === "setor" ? currentSaldo + nominal : currentSaldo - nominal;
      const freshNama = freshData.nama || siswaObj.nama;
      const freshKelas = freshData.kelas || siswaObj.kelas;
      const freshIdOrtu = freshData.id_ortu || siswaObj.id_ortu;

      tx.update(siswaRef, {
        saldo: nextSaldo,
        updatedAt: serverTimestamp(),
      });
      tx.set(trxRef, {
        id_siswa: siswaObj.id,
        nama_siswa: freshNama,
        kelas: freshKelas,
        id_ortu: freshIdOrtu,
        tanggal: Timestamp.fromDate(tanggalDate),
        nominal,
        jenis,
        keterangan,
        id_guru: state.currentUser.uid,
        nama_guru: state.currentUser.nama,
        createdAt: serverTimestamp(),
      });

      return {
        transaksiId: trxRef.id,
        siswaId: siswaObj.id,
        nis: freshData.nis || siswaObj.nis || "",
        namaSiswa: freshNama,
        kelas: freshKelas,
        noHpOrtu: freshData.no_hp_ortu || siswaObj.no_hp_ortu || "",
        jenis,
        nominal,
        sisaSaldo: nextSaldo,
        tanggalDate,
        keterangan,
        namaPencatat: state.currentUser.nama,
      };
    });

    showToast(`Transaksi ${jenis} berhasil dicatat.`);
    modalTransaksi.close();
    openBuktiTransaksiModal(receipt);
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
  const rows = [["NIS", "Nama", "Kelas", "UID Orang Tua", "Saldo (Rp)", "No. WA Ortu"]];
  state.siswa.forEach((s) =>
    rows.push([s.nis, s.nama, s.kelas, s.id_ortu, s.saldo, s.no_hp_ortu || ""])
  );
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
  const existingNis = new Set(state.siswa.map((s) => (s.nis || "").trim()).filter(Boolean));
  const seenInCsv = new Set();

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
    const noHpOrtu = (cols[5] || "").trim().slice(0, 25);

    if (!nis || nis.length > 30) {
      errors.push(`Baris ${index + 1}: NIS wajib 1-30 karakter.`);
    } else if (existingNis.has(nis)) {
      errors.push(`Baris ${index + 1}: NIS ${nis} sudah terdaftar di sistem (dilewati).`);
    } else if (seenInCsv.has(nis)) {
      errors.push(`Baris ${index + 1}: NIS ${nis} duplikat di dalam CSV (dilewati).`);
    } else if (!nama || nama.length > 80) {
      errors.push(`Baris ${index + 1}: Nama siswa wajib 1-80 karakter.`);
    } else if (!kelas || kelas.length > 20) {
      errors.push(`Baris ${index + 1}: Kelas wajib 1-20 karakter.`);
    } else if (!ID_REGEX.test(idOrtu)) {
      errors.push(`Baris ${index + 1}: UID Orang Tua tidak valid.`);
    } else if (!Number.isFinite(saldo) || saldo < 0 || saldo > 1000000000) {
      errors.push(`Baris ${index + 1}: Saldo tidak valid.`);
    } else {
      seenInCsv.add(nis);
      rows.push({ nis, nama, kelas, id_ortu: idOrtu, saldo, no_hp_ortu: noHpOrtu });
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
    tr.appendChild(tdText(r.no_hp_ortu || "-"));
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
    ["nis", "nama", "kelas", "id_ortu", "saldo", "no_hp_ortu"],
    ["2026001", "Ahmad Zaid", "1A", "", "50000", "081234567890"],
    ["2026002", "Siti Fatimah", "1A", "", "25000", ""],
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
    const existingSnap = await getDocs(collection(db, "siswa"));
    const existingNis = new Set(
      existingSnap.docs.map((d) => (d.data().nis || "").trim()).filter(Boolean)
    );
    const collision = parsedImportRows.find((r) => existingNis.has(r.nis));
    if (collision) {
      throw new Error(`NIS "${collision.nis}" (${collision.nama}) sudah terdaftar di database.`);
    }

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
          no_hp_ortu: row.no_hp_ortu || "",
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

// PDF Report Helpers & Modal
const modalPdfReport = document.getElementById("modal-pdf-report");
const pdfScopeSelect = document.getElementById("pdf-scope");
const pdfKelasWrap = document.getElementById("pdf-kelas-wrap");
const pdfSiswaWrap = document.getElementById("pdf-siswa-wrap");
const pdfKelasSelect = document.getElementById("pdf-kelas-select");
const pdfSiswaSelect = document.getElementById("pdf-siswa-select");
const pdfDateStartInput = document.getElementById("pdf-date-start");
const pdfDateEndInput = document.getElementById("pdf-date-end");
const pdfPreviewSummary = document.getElementById("pdf-preview-summary");
const pdfFormError = document.getElementById("pdf-form-error");

function formatInputDate(dateObj) {
  const y = dateObj.getFullYear();
  const m = String(dateObj.getMonth() + 1).padStart(2, "0");
  const d = String(dateObj.getDate()).padStart(2, "0");
  return `${y}-${m}-${d}`;
}

function formatReadableInputDate(dateStr) {
  if (!dateStr) return "-";
  const d = new Date(`${dateStr}T00:00:00`);
  if (Number.isNaN(d.getTime())) return dateStr;
  return d.toLocaleDateString("id-ID", {
    day: "2-digit",
    month: "short",
    year: "numeric",
  });
}

function setPdfDatePreset(preset) {
  const now = new Date();
  let start = new Date(now.getFullYear(), now.getMonth(), 1);
  const end = new Date(now.getFullYear(), now.getMonth(), now.getDate());

  if (preset === "30d") {
    start = new Date(end);
    start.setDate(start.getDate() - 29);
  } else if (preset === "year") {
    start = new Date(now.getFullYear(), 0, 1);
  } else if (preset === "all") {
    start = new Date(2020, 0, 1);
  }
  pdfDateStartInput.value = formatInputDate(start);
  pdfDateEndInput.value = formatInputDate(end);
  updatePdfPreviewSummary();
}

function getTransaksiMillis(t) {
  const ts = t.tanggal || t.createdAt;
  if (!ts) return 0;
  if (typeof ts.toMillis === "function") return ts.toMillis();
  if (typeof ts.toDate === "function") return ts.toDate().getTime();
  return 0;
}

function computePdfReportData() {
  const scope = pdfScopeSelect.value;
  const startStr = pdfDateStartInput.value;
  const endStr = pdfDateEndInput.value;
  const startMs = startStr ? new Date(`${startStr}T00:00:00`).getTime() : 0;
  const endMs = endStr ? new Date(`${endStr}T23:59:59.999`).getTime() : Number.MAX_SAFE_INTEGER;

  const periodTrx = state.transaksi.filter((t) => {
    const ms = getTransaksiMillis(t);
    return ms >= startMs && ms <= endMs;
  });

  if (scope === "siswa") {
    const siswaId = pdfSiswaSelect.value;
    const siswaObj = state.siswa.find((s) => s.id === siswaId) || null;
    const trxList = siswaObj ? periodTrx.filter((t) => t.id_siswa === siswaObj.id) : [];
    const totalSetor = trxList
      .filter((t) => t.jenis === "setor")
      .reduce((acc, t) => acc + (Number(t.nominal) || 0), 0);
    const totalTarik = trxList
      .filter((t) => t.jenis === "tarik")
      .reduce((acc, t) => acc + (Number(t.nominal) || 0), 0);

    return {
      scope: "siswa",
      siswaObj,
      siswaList: siswaObj ? [siswaObj] : [],
      trxList,
      totalSaldo: siswaObj ? Number(siswaObj.saldo) || 0 : 0,
      totalSetor,
      totalTarik,
      startStr,
      endStr,
    };
  }

  const selectedKelas = pdfKelasSelect.value;
  const siswaList =
    selectedKelas && selectedKelas !== "ALL"
      ? state.siswa.filter((s) => (s.kelas || "").toUpperCase() === selectedKelas)
      : [...state.siswa];
  const trxList =
    selectedKelas && selectedKelas !== "ALL"
      ? periodTrx.filter((t) => (t.kelas || "").toUpperCase() === selectedKelas)
      : periodTrx;

  const totalSaldo = siswaList.reduce((acc, s) => acc + (Number(s.saldo) || 0), 0);
  const totalSetor = trxList
    .filter((t) => t.jenis === "setor")
    .reduce((acc, t) => acc + (Number(t.nominal) || 0), 0);
  const totalTarik = trxList
    .filter((t) => t.jenis === "tarik")
    .reduce((acc, t) => acc + (Number(t.nominal) || 0), 0);

  return {
    scope: "kelas",
    selectedKelas,
    siswaList,
    trxList,
    totalSaldo,
    totalSetor,
    totalTarik,
    startStr,
    endStr,
  };
}

function updatePdfPreviewSummary() {
  pdfFormError.classList.add("hidden");
  const startStr = pdfDateStartInput.value;
  const endStr = pdfDateEndInput.value;
  if (startStr && endStr && startStr > endStr) {
    pdfPreviewSummary.textContent = "Tanggal mulai tidak boleh melebihi tanggal akhir.";
    return;
  }

  const report = computePdfReportData();
  pdfPreviewSummary.replaceChildren();

  const line1 = document.createElement("div");
  const strong = document.createElement("strong");
  strong.textContent =
    report.scope === "siswa"
      ? `Ringkasan Siswa: ${report.siswaObj ? report.siswaObj.nama : "-"}`
      : report.selectedKelas === "ALL"
        ? `Ringkasan Semua Kelas (${report.siswaList.length} siswa)`
        : `Ringkasan Kelas ${report.selectedKelas} (${report.siswaList.length} siswa)`;
  line1.appendChild(strong);

  const line2 = document.createElement("div");
  line2.className = "muted-sm";
  line2.textContent =
    `Periode ${formatReadableInputDate(report.startStr)} s/d ${formatReadableInputDate(report.endStr)} • ` +
    `${report.trxList.length} transaksi • Setor: ${formatRupiah(report.totalSetor)} • ` +
    `Tarik: ${formatRupiah(report.totalTarik)} • Saldo Saat Ini: ${formatRupiah(report.totalSaldo)}`;

  pdfPreviewSummary.append(line1, line2);
}

function syncPdfScopeVisibility() {
  const isSiswa = pdfScopeSelect.value === "siswa";
  pdfKelasWrap.classList.toggle("hidden", isSiswa);
  pdfSiswaWrap.classList.toggle("hidden", !isSiswa);
  updatePdfPreviewSummary();
}

function openPdfReportModal() {
  pdfFormError.classList.add("hidden");
  const classes = [
    ...new Set(
      [...state.siswa.map((s) => s.kelas), ...state.transaksi.map((t) => t.kelas)]
        .map((c) => (c || "").trim().toUpperCase())
        .filter(Boolean)
    ),
  ].sort();

  pdfKelasSelect.replaceChildren();
  const allOpt = document.createElement("option");
  allOpt.value = "ALL";
  allOpt.textContent = `Semua Kelas (${state.siswa.length} siswa)`;
  pdfKelasSelect.appendChild(allOpt);
  classes.forEach((cls) => {
    const count = state.siswa.filter((s) => (s.kelas || "").toUpperCase() === cls).length;
    const opt = document.createElement("option");
    opt.value = cls;
    opt.textContent = `Kelas ${cls} (${count} siswa)`;
    pdfKelasSelect.appendChild(opt);
  });

  const activeRingkasanKelas = document.getElementById("filter-kelas-ringkasan").value;
  pdfKelasSelect.value =
    activeRingkasanKelas && classes.includes(activeRingkasanKelas) ? activeRingkasanKelas : "ALL";

  pdfSiswaSelect.replaceChildren();
  if (!state.siswa.length) {
    const opt = document.createElement("option");
    opt.value = "";
    opt.textContent = "Belum ada data siswa";
    pdfSiswaSelect.appendChild(opt);
  } else {
    state.siswa.forEach((s) => {
      const opt = document.createElement("option");
      opt.value = s.id;
      opt.textContent = `${s.nama} — Kelas ${s.kelas} (NIS ${s.nis})`;
      pdfSiswaSelect.appendChild(opt);
    });
  }

  if (!pdfDateStartInput.value || !pdfDateEndInput.value) {
    setPdfDatePreset("month");
  }
  syncPdfScopeVisibility();
  modalPdfReport.showModal();
}

document.getElementById("btn-open-pdf-ringkasan").addEventListener("click", openPdfReportModal);
document.getElementById("btn-open-pdf-transaksi").addEventListener("click", openPdfReportModal);
document.getElementById("btn-cancel-pdf-report").addEventListener("click", () => modalPdfReport.close());

pdfScopeSelect.addEventListener("change", syncPdfScopeVisibility);
pdfKelasSelect.addEventListener("change", updatePdfPreviewSummary);
pdfSiswaSelect.addEventListener("change", updatePdfPreviewSummary);
pdfDateStartInput.addEventListener("change", updatePdfPreviewSummary);
pdfDateEndInput.addEventListener("change", updatePdfPreviewSummary);

document.getElementById("btn-pdf-preset-month").addEventListener("click", () => setPdfDatePreset("month"));
document.getElementById("btn-pdf-preset-30d").addEventListener("click", () => setPdfDatePreset("30d"));
document.getElementById("btn-pdf-preset-year").addEventListener("click", () => setPdfDatePreset("year"));
document.getElementById("btn-pdf-preset-all").addEventListener("click", () => setPdfDatePreset("all"));

function generatePrintableFallback(report) {
  const win = window.open("", "_blank", "width=900,height=700");
  if (!win) {
    throw new Error("Pop-up diblokir browser. Izinkan pop-up untuk mencetak PDF.");
  }
  const docHtml = win.document;
  docHtml.open();
  docHtml.write("<!DOCTYPE html><html lang='id'><head><meta charset='UTF-8'/><title>Laporan Tabungan</title><style>body{font-family:sans-serif;padding:24px;color:#12211a}h1,h2,h3{margin:0 0 8px}p{margin:4px 0}table{width:100%;border-collapse:collapse;margin:14px 0;font-size:13px}th,td{border:1px solid #cbd5e1;padding:6px 8px;text-align:left}th{background:#eef4ef}</style></head><body></body></html>");
  docHtml.close();

  const body = docHtml.body;
  const h1 = docHtml.createElement("h2");
  h1.textContent = "TABUNGAN MIS ATTHOYYIBAH";
  const h2 = docHtml.createElement("h3");
  h2.textContent = report.scope === "siswa"
    ? `Laporan Tabungan Siswa: ${report.siswaObj.nama}`
    : report.selectedKelas === "ALL"
      ? "Laporan Tabungan Seluruh Kelas"
      : `Laporan Tabungan Kelas ${report.selectedKelas}`;
  const meta = docHtml.createElement("p");
  meta.textContent = `Periode: ${formatReadableInputDate(report.startStr)} s/d ${formatReadableInputDate(report.endStr)} | Saldo: ${formatRupiah(report.totalSaldo)} | Setor: ${formatRupiah(report.totalSetor)} | Tarik: ${formatRupiah(report.totalTarik)}`;
  body.append(h1, h2, meta);

  const table = docHtml.createElement("table");
  const thead = docHtml.createElement("thead");
  const headTr = docHtml.createElement("tr");
  ["No", "Tanggal", "Siswa", "Kelas", "Jenis", "Nominal", "Keterangan", "Pencatat"].forEach((col) => {
    const th = docHtml.createElement("th");
    th.textContent = col;
    headTr.appendChild(th);
  });
  thead.appendChild(headTr);
  const tbody = docHtml.createElement("tbody");
  report.trxList.forEach((t, idx) => {
    const tr = docHtml.createElement("tr");
    [
      String(idx + 1),
      formatDate(t.tanggal || t.createdAt),
      t.nama_siswa || "-",
      t.kelas || "-",
      t.jenis === "setor" ? "Setor" : "Tarik",
      formatRupiah(t.nominal),
      t.keterangan || "-",
      t.nama_guru || "-",
    ].forEach((val) => {
      const td = docHtml.createElement("td");
      td.textContent = val;
      tr.appendChild(td);
    });
    tbody.appendChild(tr);
  });
  table.append(thead, tbody);
  body.appendChild(table);
  win.focus();
  win.print();
}

function generatePdfDocument(report) {
  const jsPDFClass = window.jspdf?.jsPDF;
  if (!jsPDFClass) {
    generatePrintableFallback(report);
    return;
  }

  const pdf = new jsPDFClass({ orientation: "portrait", unit: "mm", format: "a4" });
  if (typeof pdf.autoTable !== "function") {
    generatePrintableFallback(report);
    return;
  }
  const pageWidth = pdf.internal.pageSize.getWidth();
  const printedDate = new Date().toLocaleDateString("id-ID", {
    day: "2-digit",
    month: "long",
    year: "numeric",
  });

  // Header
  pdf.setFillColor(11, 110, 79);
  pdf.rect(14, 12, pageWidth - 28, 22, "F");
  pdf.setTextColor(255, 255, 255);
  pdf.setFont("helvetica", "bold");
  pdf.setFontSize(14);
  pdf.text("TABUNGAN MIS ATTHOYYIBAH", 18, 21);
  pdf.setFont("helvetica", "normal");
  pdf.setFontSize(10);
  pdf.text(
    report.scope === "siswa"
      ? "Laporan Rekapitulasi Tabungan Per Siswa"
      : "Laporan Rekapitulasi Tabungan Per Kelas",
    18,
    28
  );

  // Metadata & Summary
  pdf.setTextColor(18, 33, 26);
  pdf.setFontSize(10);
  let y = 42;
  const periodeLabel = `${formatReadableInputDate(report.startStr)} s/d ${formatReadableInputDate(report.endStr)}`;

  if (report.scope === "siswa") {
    const s = report.siswaObj;
    pdf.setFont("helvetica", "bold");
    pdf.text(`Nama Siswa : ${s.nama}`, 14, y);
    pdf.setFont("helvetica", "normal");
    pdf.text(`NIS / Kelas  : ${s.nis} / Kelas ${s.kelas}`, 14, y + 6);
    pdf.text(`Periode       : ${periodeLabel}`, 14, y + 12);
    pdf.text(`Dicetak       : ${printedDate} (${state.currentUser?.nama || "Admin"})`, 14, y + 18);
    y += 26;
  } else {
    const kelasLabel = report.selectedKelas === "ALL" ? "Semua Kelas" : `Kelas ${report.selectedKelas}`;
    pdf.setFont("helvetica", "bold");
    pdf.text(`Cakupan     : ${kelasLabel} (${report.siswaList.length} siswa)`, 14, y);
    pdf.setFont("helvetica", "normal");
    pdf.text(`Periode      : ${periodeLabel}`, 14, y + 6);
    pdf.text(`Dicetak      : ${printedDate} (${state.currentUser?.nama || "Admin"})`, 14, y + 12);
    y += 20;
  }

  // Summary Box
  pdf.setDrawColor(213, 226, 217);
  pdf.setFillColor(238, 244, 239);
  pdf.roundedRect(14, y, pageWidth - 28, 18, 2, 2, "FD");
  pdf.setFont("helvetica", "bold");
  pdf.setFontSize(9.5);
  pdf.text(`Saldo Saat Ini: ${formatRupiah(report.totalSaldo)}`, 18, y + 7);
  pdf.setTextColor(21, 128, 61);
  pdf.text(`Setoran (Periode): ${formatRupiah(report.totalSetor)}`, 18, y + 14);
  pdf.setTextColor(220, 38, 38);
  pdf.text(`Penarikan (Periode): ${formatRupiah(report.totalTarik)}`, pageWidth / 2 + 4, y + 14);
  pdf.setTextColor(18, 33, 26);
  pdf.text(`Jumlah Transaksi: ${report.trxList.length}`, pageWidth / 2 + 4, y + 7);
  y += 25;

  const hasAutoTable = typeof pdf.autoTable === "function";

  if (report.scope === "kelas" && hasAutoTable) {
    pdf.setFont("helvetica", "bold");
    pdf.setFontSize(10.5);
    pdf.text("1. Rekapitulasi Saldo Siswa", 14, y);

    const siswaRows = report.siswaList.map((s, idx) => {
      const sTrx = report.trxList.filter((t) => t.id_siswa === s.id);
      const sSetor = sTrx.filter((t) => t.jenis === "setor").reduce((a, t) => a + (Number(t.nominal) || 0), 0);
      const sTarik = sTrx.filter((t) => t.jenis === "tarik").reduce((a, t) => a + (Number(t.nominal) || 0), 0);
      return [
        String(idx + 1),
        s.nis || "-",
        s.nama || "-",
        s.kelas || "-",
        formatRupiah(sSetor),
        formatRupiah(sTarik),
        formatRupiah(s.saldo),
      ];
    });

    pdf.autoTable({
      startY: y + 3,
      head: [["No", "NIS", "Nama Siswa", "Kelas", "Setor (Periode)", "Tarik (Periode)", "Saldo Akhir"]],
      body: siswaRows.length ? siswaRows : [["-", "-", "Tidak ada siswa", "-", "-", "-", "-"]],
      styles: { fontSize: 8.5, cellPadding: 2.5 },
      headStyles: { fillColor: [11, 110, 79], textColor: 255 },
      margin: { left: 14, right: 14 },
    });

    y = (pdf.lastAutoTable?.finalY || y + 20) + 9;
  }

  if (hasAutoTable) {
    if (y > 250) {
      pdf.addPage();
      y = 18;
    }
    pdf.setFont("helvetica", "bold");
    pdf.setFontSize(10.5);
    pdf.text(
      report.scope === "kelas" ? "2. Rincian Transaksi Periode" : "Rincian Transaksi Periode",
      14,
      y
    );

    const trxRows = report.trxList.map((t, idx) => [
      String(idx + 1),
      formatDate(t.tanggal || t.createdAt),
      ...(report.scope === "kelas" ? [t.nama_siswa || "-", t.kelas || "-"] : []),
      t.jenis === "setor" ? "Setor" : "Tarik",
      formatRupiah(t.nominal),
      t.keterangan || "-",
      t.nama_guru || "-",
    ]);

    const headRow =
      report.scope === "kelas"
        ? [["No", "Tanggal", "Siswa", "Kelas", "Jenis", "Nominal", "Keterangan", "Pencatat"]]
        : [["No", "Tanggal", "Jenis", "Nominal", "Keterangan", "Pencatat"]];

    pdf.autoTable({
      startY: y + 3,
      head: headRow,
      body: trxRows.length
        ? trxRows
        : [[
            "-",
            "-",
            ...(report.scope === "kelas" ? ["Belum ada transaksi di periode ini", "-"] : []),
            "-",
            "-",
            report.scope === "siswa" ? "Belum ada transaksi di periode ini" : "-",
            "-",
          ]],
      styles: { fontSize: 8.5, cellPadding: 2.5 },
      headStyles: { fillColor: [11, 110, 79], textColor: 255 },
      margin: { left: 14, right: 14 },
    });
  }

  const slug =
    report.scope === "siswa"
      ? `laporan-siswa-${(report.siswaObj.nama || "siswa").toLowerCase().replace(/[^a-z0-9]+/g, "-")}`
      : report.selectedKelas === "ALL"
        ? "laporan-semua-kelas"
        : `laporan-kelas-${report.selectedKelas.toLowerCase().replace(/[^a-z0-9]+/g, "-")}`;
  pdf.save(`${slug}-${report.startStr}_${report.endStr}.pdf`);
}

document.getElementById("form-pdf-report").addEventListener("submit", (e) => {
  e.preventDefault();
  pdfFormError.classList.add("hidden");

  const startStr = pdfDateStartInput.value;
  const endStr = pdfDateEndInput.value;
  if (!startStr || !endStr || startStr > endStr) {
    pdfFormError.textContent = "Rentang tanggal tidak valid. Pastikan Dari Tanggal <= Sampai Tanggal.";
    pdfFormError.classList.remove("hidden");
    return;
  }

  const report = computePdfReportData();
  if (report.scope === "siswa" && !report.siswaObj) {
    pdfFormError.textContent = "Pilih siswa terlebih dahulu.";
    pdfFormError.classList.remove("hidden");
    return;
  }

  try {
    generatePdfDocument(report);
    showToast("Laporan PDF berhasil dibuat.");
    modalPdfReport.close();
  } catch (err) {
    pdfFormError.textContent = err?.message || "Gagal membuat laporan PDF.";
    pdfFormError.classList.remove("hidden");
  }
});

// Koreksi & Batalkan Transaksi
const modalKoreksiTrx = document.getElementById("modal-koreksi-transaksi");
const koreksiTrxMeta = document.getElementById("koreksi-trx-meta");
const koreksiTrxError = document.getElementById("koreksi-trx-error");

function openKoreksiTransaksiModal(trx) {
  koreksiTrxError.classList.add("hidden");
  document.getElementById("koreksi-trx-id").value = trx.id;
  koreksiTrxMeta.textContent = `${trx.nama_siswa || "-"} (Kelas ${trx.kelas || "-"}) — Saldo siswa akan otomatis disesuaikan.`;
  document.getElementById("koreksi-trx-jenis").value = trx.jenis || "setor";
  document.getElementById("koreksi-trx-nominal").value = Number(trx.nominal) || "";
  const dt = (trx.tanggal || trx.createdAt)?.toDate?.() || new Date();
  document.getElementById("koreksi-trx-tanggal").value = formatInputDate(dt);
  document.getElementById("koreksi-trx-keterangan").value = trx.keterangan || "";
  modalKoreksiTrx.showModal();
}

document.getElementById("btn-cancel-koreksi-trx").addEventListener("click", () => {
  modalKoreksiTrx.close();
});

document.getElementById("form-koreksi-transaksi").addEventListener("submit", async (e) => {
  e.preventDefault();
  koreksiTrxError.classList.add("hidden");

  const trxId = document.getElementById("koreksi-trx-id").value.trim();
  const newJenis = document.getElementById("koreksi-trx-jenis").value;
  const newNominal = Number.parseInt(document.getElementById("koreksi-trx-nominal").value || "0", 10);
  const tanggalVal = document.getElementById("koreksi-trx-tanggal").value;
  const newKeterangan = document.getElementById("koreksi-trx-keterangan").value.trim().slice(0, 200);

  if (!trxId || !Number.isFinite(newNominal) || newNominal <= 0 || newNominal > 100000000) {
    koreksiTrxError.textContent = "Nominal harus antara Rp 1 hingga Rp 100.000.000.";
    koreksiTrxError.classList.remove("hidden");
    return;
  }

  const tanggalDate = tanggalVal ? new Date(`${tanggalVal}T09:00:00`) : new Date();
  const trxRef = doc(db, "transaksi", trxId);

  try {
    await runTransaction(db, async (tx) => {
      const trxSnap = await tx.get(trxRef);
      if (!trxSnap.exists()) throw new Error("Data transaksi tidak ditemukan.");

      const trxData = trxSnap.data();
      const oldNominal = Number(trxData.nominal) || 0;
      const oldJenis = trxData.jenis === "tarik" ? "tarik" : "setor";
      const siswaId = trxData.id_siswa;

      if (siswaId && ID_REGEX.test(siswaId)) {
        const siswaRef = doc(db, "siswa", siswaId);
        const siswaSnap = await tx.get(siswaRef);
        if (siswaSnap.exists()) {
          const currentSaldo = Number(siswaSnap.data().saldo) || 0;
          const oldDelta = oldJenis === "setor" ? -oldNominal : oldNominal;
          const newDelta = newJenis === "setor" ? newNominal : -newNominal;
          const adjustedSaldo = currentSaldo + oldDelta + newDelta;

          if (adjustedSaldo < 0) {
            throw new Error("Koreksi ditolak karena saldo siswa akan menjadi negatif.");
          }
          if (adjustedSaldo > 1000000000) {
            throw new Error("Saldo siswa melebihi batas maksimal.");
          }
          tx.update(siswaRef, {
            saldo: adjustedSaldo,
            updatedAt: serverTimestamp(),
          });
        }
      }

      tx.update(trxRef, {
        jenis: newJenis,
        nominal: newNominal,
        tanggal: Timestamp.fromDate(tanggalDate),
        keterangan: newKeterangan,
      });
    });

    showToast("Transaksi berhasil dikoreksi dan saldo disesuaikan.");
    modalKoreksiTrx.close();
  } catch (err) {
    koreksiTrxError.textContent = err?.message || "Gagal mengoreksi transaksi.";
    koreksiTrxError.classList.remove("hidden");
  }
});

async function cancelTransaksiRecord(trx) {
  const label = trx.jenis === "tarik" ? "Penarikan" : "Setoran";
  if (
    !confirm(
      `Batalkan transaksi ${label} ${formatRupiah(trx.nominal)} milik "${trx.nama_siswa}"?\nSaldo siswa akan otomatis disesuaikan kembali.`
    )
  ) {
    return;
  }

  const trxRef = doc(db, "transaksi", trx.id);
  try {
    await runTransaction(db, async (tx) => {
      const trxSnap = await tx.get(trxRef);
      if (!trxSnap.exists()) return;

      const trxData = trxSnap.data();
      const oldNominal = Number(trxData.nominal) || 0;
      const oldJenis = trxData.jenis === "tarik" ? "tarik" : "setor";
      const siswaId = trxData.id_siswa;

      if (siswaId && ID_REGEX.test(siswaId)) {
        const siswaRef = doc(db, "siswa", siswaId);
        const siswaSnap = await tx.get(siswaRef);
        if (siswaSnap.exists()) {
          const currentSaldo = Number(siswaSnap.data().saldo) || 0;
          const revertDelta = oldJenis === "setor" ? -oldNominal : oldNominal;
          const adjustedSaldo = currentSaldo + revertDelta;

          if (adjustedSaldo < 0) {
            throw new Error(
              `Tidak dapat membatalkan setoran karena saldo siswa (${formatRupiah(currentSaldo)}) sudah lebih kecil dari nominal transaksi.`
            );
          }
          if (adjustedSaldo > 1000000000) {
            throw new Error("Saldo siswa melebihi batas maksimal.");
          }
          tx.update(siswaRef, {
            saldo: adjustedSaldo,
            updatedAt: serverTimestamp(),
          });
        }
      }

      tx.delete(trxRef);
    });

    showToast("Transaksi dibatalkan dan saldo siswa disesuaikan.");
  } catch (err) {
    showToast(`Gagal membatalkan transaksi: ${err?.message || err}`);
  }
}

// WhatsApp (wa.me), Bukti Transaksi, & Buku Tabungan Siswa
const modalDetailSiswa = document.getElementById("modal-detail-siswa");
const detailSiswaTrxBody = document.getElementById("detail-siswa-trx-body");
let activeDetailSiswaId = null;

const modalBuktiTransaksi = document.getElementById("modal-bukti-transaksi");
const buktiWaPhoneInput = document.getElementById("bukti-wa-phone");
const buktiWaHint = document.getElementById("bukti-wa-hint");
const buktiSavePhoneWrap = document.getElementById("bukti-save-phone-wrap");
const btnSaveBuktiWaPhone = document.getElementById("btn-save-bukti-wa-phone");
let activeReceipt = null;

function normalizeWhatsAppPhone(raw) {
  const digits = String(raw || "").replace(/\D/g, "");
  if (!digits) return "";
  if (digits.startsWith("0")) return `62${digits.slice(1)}`;
  if (digits.startsWith("8")) return `62${digits}`;
  return digits;
}

function buildWhatsAppUrl(rawPhone, message) {
  const normalized = normalizeWhatsAppPhone(rawPhone);
  const encoded = encodeURIComponent(message);
  return normalized.length >= 8
    ? `https://wa.me/${normalized}?text=${encoded}`
    : `https://wa.me/?text=${encoded}`;
}

function buildReceiptFromTransaksi(trx) {
  const siswaObj = state.siswa.find((s) => s.id === trx.id_siswa) || null;
  const dt = (trx.tanggal || trx.createdAt)?.toDate?.() || new Date();
  return {
    transaksiId: trx.id,
    siswaId: trx.id_siswa || "",
    nis: siswaObj?.nis || "",
    namaSiswa: trx.nama_siswa || siswaObj?.nama || "-",
    kelas: trx.kelas || siswaObj?.kelas || "-",
    noHpOrtu: siswaObj?.no_hp_ortu || "",
    jenis: trx.jenis === "tarik" ? "tarik" : "setor",
    nominal: Number(trx.nominal) || 0,
    sisaSaldo: siswaObj ? Number(siswaObj.saldo) || 0 : 0,
    tanggalDate: dt,
    keterangan: trx.keterangan || "",
    namaPencatat: trx.nama_guru || "Admin",
  };
}

function formatReceiptDate(dateObj) {
  const d = dateObj instanceof Date && !Number.isNaN(dateObj.getTime()) ? dateObj : new Date();
  return d.toLocaleDateString("id-ID", {
    day: "2-digit",
    month: "short",
    year: "numeric",
  });
}

function buildWhatsAppReceiptMessage(receipt) {
  const isSetor = receipt.jenis === "setor";
  const jenisLabel = isSetor ? "Saldo Masuk (Setoran)" : "Saldo Keluar (Penarikan)";
  const prefix = isSetor ? "+" : "-";
  return [
    "*BUKTI TRANSAKSI TABUNGAN*",
    "*MIS Atthoyyibah*",
    "------------------------",
    `Nama Siswa : ${receipt.namaSiswa}`,
    `NIS        : ${receipt.nis || "-"}`,
    `Kelas      : ${receipt.kelas || "-"}`,
    `Tanggal    : ${formatReceiptDate(receipt.tanggalDate)}`,
    `Jenis      : ${jenisLabel}`,
    `Nominal    : ${prefix} ${formatRupiah(receipt.nominal)}`,
    `Keterangan : ${receipt.keterangan || "-"}`,
    `Pencatat   : ${receipt.namaPencatat || "Admin"}`,
    "------------------------",
    `*Sisa Saldo Sekarang : ${formatRupiah(receipt.sisaSaldo)}*`,
    "",
    "Terima kasih atas kepercayaan Bapak/Ibu.",
  ].join("\n");
}

function buildWhatsAppSummaryMessage(siswaObj, totalSetor, totalTarik, latestTrx) {
  const lines = [
    "*LAPORAN SALDO TABUNGAN SISWA*",
    "*MIS Atthoyyibah*",
    "------------------------",
    `Nama Siswa    : ${siswaObj.nama || "-"}`,
    `NIS           : ${siswaObj.nis || "-"}`,
    `Kelas         : ${siswaObj.kelas || "-"}`,
    `Total Setoran : ${formatRupiah(totalSetor)}`,
    `Total Tarikan : ${formatRupiah(totalTarik)}`,
  ];
  if (latestTrx) {
    const isSetor = latestTrx.jenis === "setor";
    const label = isSetor ? "Setor" : "Tarik";
    const prefix = isSetor ? "+" : "-";
    lines.push(
      `Transaksi Terakhir : ${label} ${prefix} ${formatRupiah(latestTrx.nominal)} (${formatDate(latestTrx.tanggal || latestTrx.createdAt)})`
    );
  }
  lines.push(
    "------------------------",
    `*Sisa Saldo Saat Ini : ${formatRupiah(siswaObj.saldo)}*`,
    "",
    "Terima kasih atas kepercayaan Bapak/Ibu."
  );
  return lines.join("\n");
}

function syncBuktiWaPhoneHint() {
  if (!activeReceipt) return;
  const raw = buktiWaPhoneInput.value;
  const normalized = normalizeWhatsAppPhone(raw);
  buktiWaHint.textContent =
    normalized.length >= 8
      ? `Akan membuka chat wa.me/${normalized}`
      : "Kosongkan jika ingin memilih kontak langsung di WhatsApp.";
  const changed = raw.trim() !== (activeReceipt.noHpOrtu || "").trim();
  buktiSavePhoneWrap.classList.toggle("hidden", !changed || !activeReceipt.siswaId);
}

function openBuktiTransaksiModal(receipt) {
  activeReceipt = receipt;
  const isSetor = receipt.jenis === "setor";
  const banner = document.getElementById("bukti-banner");
  banner.className = `receipt-banner ${isSetor ? "income" : "expense"}`;
  document.getElementById("bukti-jenis-label").textContent = isSetor
    ? "Saldo Masuk (Setoran)"
    : "Saldo Keluar (Penarikan)";
  document.getElementById("bukti-nominal").textContent =
    `${isSetor ? "+" : "-"} ${formatRupiah(receipt.nominal)}`;
  document.getElementById("bukti-siswa").textContent = receipt.namaSiswa || "-";
  document.getElementById("bukti-nis-kelas").textContent =
    `${receipt.nis || "-"} • Kelas ${receipt.kelas || "-"}`;
  document.getElementById("bukti-tanggal").textContent = formatReceiptDate(receipt.tanggalDate);
  document.getElementById("bukti-keterangan").textContent = receipt.keterangan || "-";
  document.getElementById("bukti-pencatat").textContent = receipt.namaPencatat || "Admin";
  document.getElementById("bukti-sisa-saldo").textContent = formatRupiah(receipt.sisaSaldo);

  buktiWaPhoneInput.value = receipt.noHpOrtu || "";
  syncBuktiWaPhoneHint();
  modalBuktiTransaksi.showModal();
}

buktiWaPhoneInput.addEventListener("input", syncBuktiWaPhoneHint);

btnSaveBuktiWaPhone.addEventListener("click", async () => {
  if (!activeReceipt || !activeReceipt.siswaId) return;
  const nextPhone = buktiWaPhoneInput.value.trim().slice(0, 25);
  btnSaveBuktiWaPhone.disabled = true;
  try {
    await updateDoc(doc(db, "siswa", activeReceipt.siswaId), {
      no_hp_ortu: nextPhone,
      updatedAt: serverTimestamp(),
    });
    activeReceipt.noHpOrtu = nextPhone;
    syncBuktiWaPhoneHint();
    showToast("Nomor WhatsApp orang tua disimpan ke profil siswa.");
  } catch (err) {
    showToast(`Gagal menyimpan nomor WA: ${err?.message || err}`);
  } finally {
    btnSaveBuktiWaPhone.disabled = false;
  }
});

document.getElementById("btn-kirim-bukti-wa").addEventListener("click", () => {
  if (!activeReceipt) return;
  const url = buildWhatsAppUrl(buktiWaPhoneInput.value, buildWhatsAppReceiptMessage(activeReceipt));
  window.open(url, "_blank", "noopener,noreferrer");
});

document.getElementById("btn-copy-bukti-wa").addEventListener("click", async () => {
  if (!activeReceipt) return;
  try {
    await navigator.clipboard.writeText(buildWhatsAppReceiptMessage(activeReceipt));
    showToast("Teks bukti transaksi disalin.");
  } catch {
    showToast("Gagal menyalin teks ke clipboard.");
  }
});

document.getElementById("btn-close-bukti-transaksi").addEventListener("click", () => {
  modalBuktiTransaksi.close();
});

function renderDetailSiswaModal(siswaId) {
  const s = state.siswa.find((item) => item.id === siswaId);
  if (!s) {
    modalDetailSiswa.close();
    activeDetailSiswaId = null;
    return;
  }
  const studentTrx = state.transaksi.filter((t) => t.id_siswa === s.id);
  const totalSetor = studentTrx
    .filter((t) => t.jenis === "setor")
    .reduce((acc, t) => acc + (Number(t.nominal) || 0), 0);
  const totalTarik = studentTrx
    .filter((t) => t.jenis === "tarik")
    .reduce((acc, t) => acc + (Number(t.nominal) || 0), 0);
  const isLinked = s.id_ortu && s.id_ortu !== UNLINKED_ORTU_ID;

  document.getElementById("detail-siswa-nama").textContent = s.nama || "-";
  document.getElementById("detail-siswa-meta").textContent =
    `NIS ${s.nis || "-"} • Kelas ${s.kelas || "-"} • ` +
    `${isLinked ? "Ortu Tertaut" : "Ortu Belum Tertaut"}` +
    (s.no_hp_ortu ? ` • WA: ${s.no_hp_ortu}` : "");
  document.getElementById("detail-siswa-saldo").textContent = formatRupiah(s.saldo);
  document.getElementById("detail-siswa-setor").textContent = formatRupiah(totalSetor);
  document.getElementById("detail-siswa-tarik").textContent = formatRupiah(totalTarik);

  detailSiswaTrxBody.replaceChildren();
  if (!studentTrx.length) {
    detailSiswaTrxBody.appendChild(emptyRow(5, "Belum ada riwayat transaksi untuk siswa ini."));
  } else {
    studentTrx.forEach((t) => {
      const tr = document.createElement("tr");
      tr.appendChild(tdText(formatDate(t.tanggal || t.createdAt)));
      const isSetor = t.jenis === "setor";
      const badgeTd = document.createElement("td");
      const badge = document.createElement("span");
      badge.className = `badge ${isSetor ? "badge-income" : "badge-expense"}`;
      badge.textContent = isSetor ? "Setor" : "Tarik";
      badgeTd.appendChild(badge);
      tr.appendChild(badgeTd);

      tr.appendChild(
        tdText(`${isSetor ? "+" : "-"} ${formatRupiah(t.nominal)}`, isSetor ? "amount-income" : "amount-expense")
      );
      tr.appendChild(tdText(t.keterangan || "-"));

      const actTd = document.createElement("td");
      const acts = document.createElement("div");
      acts.className = "row-actions";

      const btnBukti = document.createElement("button");
      btnBukti.type = "button";
      btnBukti.className = "btn btn-ghost btn-sm";
      btnBukti.textContent = "Bukti / WA";
      btnBukti.addEventListener("click", () => openBuktiTransaksiModal(buildReceiptFromTransaksi(t)));

      const btnEdit = document.createElement("button");
      btnEdit.type = "button";
      btnEdit.className = "btn btn-outline btn-sm";
      btnEdit.textContent = "Koreksi";
      btnEdit.addEventListener("click", () => openKoreksiTransaksiModal(t));

      acts.append(btnBukti, btnEdit);
      actTd.appendChild(acts);
      tr.appendChild(actTd);
      detailSiswaTrxBody.appendChild(tr);
    });
  }
}

function openDetailSiswaModal(siswaId) {
  activeDetailSiswaId = siswaId;
  renderDetailSiswaModal(siswaId);
  modalDetailSiswa.showModal();
}

document.getElementById("btn-detail-siswa-edit").addEventListener("click", () => {
  const s = state.siswa.find((item) => item.id === activeDetailSiswaId);
  if (!s) return;
  modalDetailSiswa.close();
  openSiswaModal(s);
});

document.getElementById("btn-detail-siswa-trx").addEventListener("click", () => {
  const id = activeDetailSiswaId;
  if (!id) return;
  modalDetailSiswa.close();
  openTransaksiModal(id);
});

document.getElementById("btn-detail-siswa-wa").addEventListener("click", () => {
  const s = state.siswa.find((item) => item.id === activeDetailSiswaId);
  if (!s) return;
  const studentTrx = state.transaksi.filter((t) => t.id_siswa === s.id);
  const totalSetor = studentTrx
    .filter((t) => t.jenis === "setor")
    .reduce((acc, t) => acc + (Number(t.nominal) || 0), 0);
  const totalTarik = studentTrx
    .filter((t) => t.jenis === "tarik")
    .reduce((acc, t) => acc + (Number(t.nominal) || 0), 0);
  const msg = buildWhatsAppSummaryMessage(s, totalSetor, totalTarik, studentTrx[0] || null);
  window.open(buildWhatsAppUrl(s.no_hp_ortu || "", msg), "_blank", "noopener,noreferrer");
});

document.getElementById("btn-close-detail-siswa").addEventListener("click", () => {
  activeDetailSiswaId = null;
  modalDetailSiswa.close();
});
