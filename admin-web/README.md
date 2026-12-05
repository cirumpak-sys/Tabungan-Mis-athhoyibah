# Portal Web Admin — Tabungan MIS Atthoyyibah

Folder ini berisi website Admin statis (`index.html`, `styles.css`, `app.js`) yang terhubung langsung ke project Firebase dan database Cloud Firestore yang sama dengan aplikasi Android **Tabungan MIS Atthoyyibah**:

- **Firebase Project ID**: `gen-lang-client-0708734177`
- **Firestore Database ID**: `ai-studio-android-b0bc27b5-96b3-47d2-b269-9be068f97e71`

## Cara Publikasi ke GitHub Pages (URL Publik Gratis)

1. Di AI Studio, buka menu **Settings → Push to GitHub** dan pilih repositori `cirumpak-sys/Tabungan-Mis-athhoyibah`.
2. Buka `https://github.com/cirumpak-sys/Tabungan-Mis-athhoyibah/settings/pages`, lalu pada bagian **Build and deployment → Source**, pilih **GitHub Actions**.
3. Setelah workflow selesai berjalan di tab **Actions**, URL publik Anda akan aktif di:
   `https://cirumpak-sys.github.io/Tabungan-Mis-athhoyibah/`
4. **Penting untuk Google Sign-In:** Buka Firebase Console (`gen-lang-client-0708734177`) → **Authentication → Settings → Authorized domains** → klik **Add domain** dan masukkan `cirumpak-sys.github.io`.

## Cara Menjalankan Secara Lokal

```bash
npx serve admin-web -l 5000
```
Buka `http://localhost:5000` di browser dan masuk dengan akun Google Admin (`cirumpak@gmail.com`).
