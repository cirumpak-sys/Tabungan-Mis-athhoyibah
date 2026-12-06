const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_uid_01";
const GURU_1A_UID = "guru_1a_uid_02";
const ORTU_A_UID = "ortu_a_uid_03";
const ORTU_B_UID = "ortu_b_uid_04";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

async function seedRolesAndStudents() {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ADMIN_UID).set({
      uid: ADMIN_UID,
      role: "admin",
      nama: "Kepala Madrasah",
      email: "admin@madrasah.sch.id",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(GURU_1A_UID).set({
      uid: GURU_1A_UID,
      role: "guru",
      nama: "Ustadzah Aisyah",
      kelas: "1A",
      email: "aisyah@madrasah.sch.id",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(ORTU_A_UID).set({
      uid: ORTU_A_UID,
      role: "ortu",
      nama: "Bapak Ahmad",
      email: "ahmad@example.com",
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(ORTU_B_UID).set({
      uid: ORTU_B_UID,
      role: "ortu",
      nama: "Ibu Fatimah",
      email: "fatimah@example.com",
      createdAt: now,
      updatedAt: now,
    });

    await db.collection("siswa").doc("siswa_1a").set({
      nis: "2026001",
      nama: "Zaid Ahmad",
      kelas: "1A",
      id_ortu: ORTU_A_UID,
      saldo: 50000,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("siswa").doc("siswa_2b").set({
      nis: "2026002",
      nama: "Maryam Fatimah",
      kelas: "2B",
      id_ortu: ORTU_B_UID,
      saldo: 75000,
      createdAt: now,
      updatedAt: now,
    });

    await db.collection("transaksi").doc("trx_1a").set({
      id_siswa: "siswa_1a",
      nama_siswa: "Zaid Ahmad",
      kelas: "1A",
      id_ortu: ORTU_A_UID,
      tanggal: now,
      nominal: 50000,
      jenis: "setor",
      keterangan: "Setoran awal",
      id_guru: GURU_1A_UID,
      nama_guru: "Ustadzah Aisyah",
      createdAt: now,
    });
    await db.collection("transaksi").doc("trx_2b").set({
      id_siswa: "siswa_2b",
      nama_siswa: "Maryam Fatimah",
      kelas: "2B",
      id_ortu: ORTU_B_UID,
      tanggal: now,
      nominal: 75000,
      jenis: "setor",
      keterangan: "Setoran kelas 2B",
      id_guru: ADMIN_UID,
      nama_guru: "Kepala Madrasah",
      createdAt: now,
    });
  });
}

test("Unauthenticated users are denied across all collections", async () => {
  await seedRolesAndStudents();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").get());
  await assertFails(unauthDb.collection("siswa").get());
  await assertFails(unauthDb.collection("transaksi").get());
  await assertFails(unauthDb.collection("siswa").doc("siswa_1a").get());
});

test("User self-registration only allows ortu unless bootstrapped admin with verified email", async () => {
  const now = new Date(Date.now() - 1000);
  const newOrtuDb = testEnv.authenticatedContext("new_user_1").firestore();

  // Allowed: self-register as ortu without kelas
  await assertSucceeds(
    newOrtuDb.collection("users").doc("new_user_1").set({
      uid: "new_user_1",
      role: "ortu",
      nama: "Wali Murid Baru",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Denied: privilege escalation to admin or guru
  const attackerDb = testEnv.authenticatedContext("attacker_1").firestore();
  await assertFails(
    attackerDb.collection("users").doc("attacker_1").set({
      uid: "attacker_1",
      role: "admin",
      nama: "Hacker",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    attackerDb.collection("users").doc("attacker_1").set({
      uid: "attacker_1",
      role: "guru",
      kelas: "1A",
      nama: "Fake Guru",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Denied: spoofed admin email with email_verified = false
  const spoofDb = testEnv
    .authenticatedContext("spoof_1", {
      email: "cirumpak@gmail.com",
      email_verified: false,
    })
    .firestore();
  await assertFails(
    spoofDb.collection("users").doc("spoof_1").set({
      uid: "spoof_1",
      role: "admin",
      nama: "Spoofed Admin",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Allowed: verified bootstrapped admin
  const realBootDb = testEnv
    .authenticatedContext("boot_admin", {
      email: "cirumpak@gmail.com",
      email_verified: true,
    })
    .firestore();
  await assertSucceeds(
    realBootDb.collection("users").doc("boot_admin").set({
      uid: "boot_admin",
      role: "admin",
      nama: "Admin Utama",
      email: "cirumpak@gmail.com",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Admin can read and write all users, siswa, and transaksi", async () => {
  await seedRolesAndStudents();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(adminDb.collection("users").get());
  await assertSucceeds(adminDb.collection("siswa").get());
  await assertSucceeds(adminDb.collection("transaksi").get());

  // Admin creates a new guru & new student
  await assertSucceeds(
    adminDb.collection("users").doc("guru_2b_uid").set({
      uid: "guru_2b_uid",
      role: "guru",
      nama: "Ustadz Bilal",
      kelas: "2B",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    adminDb.collection("siswa").doc("siswa_3a").set({
      nis: "2026003",
      nama: "Umar",
      kelas: "3A",
      id_ortu: ORTU_A_UID,
      saldo: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  // Admin can record tarik transaction
  await assertSucceeds(
    adminDb.collection("transaksi").doc("trx_tarik_1").set({
      id_siswa: "siswa_1a",
      nama_siswa: "Zaid Ahmad",
      kelas: "1A",
      id_ortu: ORTU_A_UID,
      tanggal: now,
      nominal: 10000,
      jenis: "tarik",
      keterangan: "Penarikan buku",
      id_guru: ADMIN_UID,
      nama_guru: "Kepala Madrasah",
      createdAt: now,
    })
  );
});

test("Guru can only read/write students and setor transactions for their own class", async () => {
  await seedRolesAndStudents();
  const guruDb = testEnv.authenticatedContext(GURU_1A_UID).firestore();
  const now = new Date(Date.now() - 1000);

  // Filtered queries matching Kotlin repository succeed
  await assertSucceeds(
    guruDb.collection("siswa").where("kelas", "==", "1A").get()
  );
  await assertSucceeds(
    guruDb.collection("transaksi").where("kelas", "==", "1A").get()
  );

  // Unfiltered or other-class queries fail
  await assertFails(guruDb.collection("siswa").get());
  await assertFails(
    guruDb.collection("siswa").where("kelas", "==", "2B").get()
  );
  await assertFails(guruDb.collection("transaksi").get());
  await assertFails(
    guruDb.collection("transaksi").where("kelas", "==", "2B").get()
  );
  await assertFails(guruDb.collection("siswa").doc("siswa_2b").get());

  // Guru records setor for own class (1A) via batch (saldo increment + transaksi create)
  const batch = guruDb.batch();
  batch.update(guruDb.collection("siswa").doc("siswa_1a"), {
    saldo: 70000,
    updatedAt: now,
  });
  batch.set(guruDb.collection("transaksi").doc("trx_guru_1"), {
    id_siswa: "siswa_1a",
    nama_siswa: "Zaid Ahmad",
    kelas: "1A",
    id_ortu: ORTU_A_UID,
    tanggal: now,
    nominal: 20000,
    jenis: "setor",
    keterangan: "Tabungan Jumat",
    id_guru: GURU_1A_UID,
    nama_guru: "Ustadzah Aisyah",
    createdAt: now,
  });
  await assertSucceeds(batch.commit());

  // Denied: Guru cannot record tarik
  await assertFails(
    guruDb.collection("transaksi").doc("trx_guru_tarik").set({
      id_siswa: "siswa_1a",
      nama_siswa: "Zaid Ahmad",
      kelas: "1A",
      id_ortu: ORTU_A_UID,
      tanggal: now,
      nominal: 5000,
      jenis: "tarik",
      keterangan: "Coba tarik",
      id_guru: GURU_1A_UID,
      nama_guru: "Ustadzah Aisyah",
      createdAt: now,
    })
  );

  // Denied: Guru cannot record setor for class 2B
  await assertFails(
    guruDb.collection("transaksi").doc("trx_guru_other_class").set({
      id_siswa: "siswa_2b",
      nama_siswa: "Maryam Fatimah",
      kelas: "2B",
      id_ortu: ORTU_B_UID,
      tanggal: now,
      nominal: 10000,
      jenis: "setor",
      keterangan: "Kelas lain",
      id_guru: GURU_1A_UID,
      nama_guru: "Ustadzah Aisyah",
      createdAt: now,
    })
  );

  // Allowed: Guru can update parent WhatsApp number for own class without changing saldo
  await assertSucceeds(
    guruDb.collection("siswa").doc("siswa_1a").update({
      no_hp_ortu: "6281234567890",
      updatedAt: now,
    })
  );

  // Denied: Guru cannot decrease student saldo or delete transactions
  await assertFails(
    guruDb.collection("siswa").doc("siswa_1a").update({
      saldo: 1000,
      updatedAt: now,
    })
  );
  await assertFails(guruDb.collection("transaksi").doc("trx_1a").delete());
});

test("Orang Tua can only read their own child's data and transactions (read-only)", async () => {
  await seedRolesAndStudents();
  const ortuADb = testEnv.authenticatedContext(ORTU_A_UID).firestore();
  const now = new Date(Date.now() - 1000);

  // Filtered queries for own children succeed
  await assertSucceeds(
    ortuADb.collection("siswa").where("id_ortu", "==", ORTU_A_UID).get()
  );
  await assertSucceeds(
    ortuADb.collection("transaksi").where("id_ortu", "==", ORTU_A_UID).get()
  );
  await assertSucceeds(ortuADb.collection("siswa").doc("siswa_1a").get());

  // Cross-parent or unfiltered queries fail
  await assertFails(ortuADb.collection("siswa").get());
  await assertFails(
    ortuADb.collection("siswa").where("id_ortu", "==", ORTU_B_UID).get()
  );
  await assertFails(ortuADb.collection("siswa").doc("siswa_2b").get());
  await assertFails(ortuADb.collection("transaksi").doc("trx_2b").get());

  // Read-only enforcement: writes fail
  await assertFails(
    ortuADb.collection("siswa").doc("siswa_1a").update({
      saldo: 999999,
      updatedAt: now,
    })
  );
  await assertFails(
    ortuADb.collection("transaksi").doc("trx_ortu_hack").set({
      id_siswa: "siswa_1a",
      nama_siswa: "Zaid Ahmad",
      kelas: "1A",
      id_ortu: ORTU_A_UID,
      tanggal: now,
      nominal: 10000,
      jenis: "setor",
      keterangan: "Self deposit",
      id_guru: ORTU_A_UID,
      nama_guru: "Bapak Ahmad",
      createdAt: now,
    })
  );
});

test("Shadow update and ghost field attacks are rejected", async () => {
  await seedRolesAndStudents();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(
    adminDb.collection("siswa").doc("siswa_ghost").set({
      id: "siswa_ghost", // forbidden @DocumentId field in payload
      nis: "2026099",
      nama: "Ghost",
      kelas: "1A",
      id_ortu: ORTU_A_UID,
      saldo: 0,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    adminDb.collection("transaksi").doc("trx_future").set({
      id_siswa: "siswa_1a",
      nama_siswa: "Zaid Ahmad",
      kelas: "1A",
      id_ortu: ORTU_A_UID,
      tanggal: now,
      nominal: 10000,
      jenis: "setor",
      keterangan: "Future createdAt",
      id_guru: ADMIN_UID,
      nama_guru: "Kepala Madrasah",
      createdAt: new Date(Date.now() + 60000),
    })
  );
});
