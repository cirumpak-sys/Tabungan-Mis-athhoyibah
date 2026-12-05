# Portal Web Admin — Tabungan MIS Atthoyyibah

Folder ini berisi website Admin statis (`index.html`, `styles.css`, `app.js`) yang terhubung langsung ke project Firebase dan database Cloud Firestore yang sama dengan aplikasi Android **Tabungan MIS Atthoyyibah**:

- **Firebase Project ID**: `gen-lang-client-0708734177`
- **Firestore Database ID**: `ai-studio-android-b0bc27b5-96b3-47d2-b269-9be068f97e71`

## Cara Publikasi ke GitHub Pages (URL Publik Gratis)

1. Di AI Studio, buka menu **Settings → Push to GitHub** untuk mengunggah proyek ini ke repositori GitHub Anda.
2. Buka repositori GitHub Anda → **Settings → Pages**.
3. Pada bagian **Build and deployment → Source**, pilih **GitHub Actions** (workflow `.github/workflows/deploy-admin-web.yml` sudah disiapkan di proyek ini).
4. Setelah workflow selesai berjalan di tab **Actions**, URL publik Anda akan aktif di:
   `https://<username-github>.github.io/<nama-repo>/`
5. **Penting untuk Google Sign-In:** Buka Firebase Console (`gen-lang-client-0708734177`) → **Authentication → Settings → Authorized domains** → klik **Add domain** dan masukkan `<username-github>.github.io`.

## Cara Menjalankan Secara Lokal

```bash
npx serve admin-web -l 5000
```
Buka `http://localhost:5000` di browser dan masuk dengan akun Google Admin (`cirumpak@gmail.com`).
