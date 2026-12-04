# Kembar — aplikasi clone Android (mirip MochiCloner)

Kembar menjalankan beberapa salinan aplikasi yang sama di satu HP. Setiap clone punya data sendiri, jadi kamu bisa login dengan akun berbeda di tiap clone.

Engine virtualisasinya memakai **[NewBlackbox](https://github.com/ALEX5402/NewBlackbox)**. Engine ini open-source (lisensi Apache-2.0), tidak butuh root, dan mendukung Android 5 sampai 14+. Kembar adalah lapisan UI di atas engine tersebut.

## Fitur

- Pilih aplikasi terinstal (ada kolom pencarian), lalu clone.
- Satu aplikasi bisa di-clone sampai 20 kali: Clone 1, Clone 2, dan seterusnya. Data tiap clone terpisah total.
- Ketuk clone untuk membuka. Tekan lama untuk membuka menu: pasang/lepas Google Play Services di clone, atau hapus clone.
- Saat pertama dibuka, Kembar meminta izin penyimpanan ("Akses semua file" di Android 11+). Izin ini wajib, karena tanpanya game di dalam clone gagal mengunduh data.

## Struktur

```
Kembar/
├── setup_engine.sh        # memasang modul app ke repo NewBlackbox
└── app/                   # modul aplikasi (Java, tanpa library AndroidX)
    └── src/main/java/id/pras/kembar/
        ├── App.java                 # inisialisasi engine
        ├── engine/CloneEngine.java  # SATU-SATUNYA kelas yang memanggil API engine
        ├── data/                    # daftar clone (SharedPreferences, JSON)
        └── ui/                      # MainActivity (daftar clone), PickAppActivity (pilih app)
```

Cara kerjanya: clone ke-N = aplikasi yang sama, di-install ke **user virtual** `userId = N-1` di dalam engine.

## Cara build (macOS)

Yang perlu disiapkan: Android Studio terbaru, **JDK 21**, Android SDK 35, dan **NDK 29.0.13846066**. NDK dibutuhkan engine untuk compile kode native. Instal NDK lewat Android Studio → Settings → Android SDK → SDK Tools → NDK (Side by side).

**Cara termudah:** push ke GitHub. Workflow `.github/workflows/build-apk.yml` akan mem-build APK, lalu hasilnya muncul di tab **Releases**.

Kalau mau build di Mac sendiri:

1. Clone repo ini, lalu jalankan:
   ```bash
   NEWBLACKBOX_REF=89b59836c66f173756a4ae258cf379a957649820 ./setup_engine.sh
   ```
   Script ini akan:
   - clone NewBlackbox ke `../NewBlackbox`,
   - memindahkan modul demo bawaannya ke `app_demo_backup/`,
   - memasang modul `app` Kembar di tempatnya,
   - menyesuaikan nama modul engine secara otomatis.
2. Buka folder `NewBlackbox` di Android Studio, lalu tunggu Gradle sync selesai.
3. Colokkan HP (USB debugging aktif), lalu Run konfigurasi **app**. Bisa juga lewat terminal:
   ```bash
   cd ../NewBlackbox
   ./gradlew :app:assembleDebug
   # APK: app/build/outputs/apk/debug/app-debug.apk
   ```

Tips: sebelum memasang Kembar, coba build demo bawaan NewBlackbox dulu. Kalau demo-nya sudah bisa jalan, berarti toolchain-mu sudah benar.

## Kalau ada error

| Gejala | Penyebab & solusi |
|---|---|
| Compile error di `CloneEngine.java` | Nama method/kelas engine berubah di versi NewBlackbox terbaru. Cek `Docs.md` di repo NewBlackbox, lalu sesuaikan **hanya** file ini. Nama paket engine yang dipakai: `top.niunaijun.blackbox`. |
| `Project ':Bcore' not found` | Jalankan ulang `./setup_engine.sh`, atau ganti `project(':Bcore')` di `app/build.gradle` dengan nama modul engine yang ada di `settings.gradle`. |
| Error `compileSdk` / `minSdk` | Samakan nilainya di `app/build.gradle` dengan yang ada di `app_demo_backup/build.gradle`. |
| Clone gagal dibuka di Android 14/15 | Coba ganti `targetSdk` agar sama dengan modul demo. Lihat juga issue di repo NewBlackbox. |
| Game 64-bit tidak mau jalan | Pastikan APK Kembar memuat library `arm64-v8a`. Setting ABI ikut modul engine. |

## Keamanan

### Hasil scan engine NewBlackbox (commit `89b5983`, 5 Des 2026)

- **Dimatikan, kirim log ke pihak ketiga.** Kalau terjadi crash, engine bawaan mengunggah seluruh logcat beserta info perangkat ke `logs-sender-api.vercel.app`. Kembar mematikannya dua lapis: `getLogSenderChatId()` di `CloneEngine.java` mengembalikan `null`, dan `setup_engine.sh` mem-patch nilai default di engine.
- **Dimatikan, perekaman logcat ke `Download/logs`.** Engine bawaan merekam logcat (termasuk log dari aplikasi clone) ke folder publik setiap aplikasi dibuka. Pemanggilan `startLogcat()` di-patch oleh `setup_engine.sh`. Build langsung gagal kalau patch ini tidak berhasil diterapkan.
- **Tidak ada endpoint jaringan lain** di kode engine. Satu-satunya koneksi jaringan ada di `LogSender`.
- **Biner bawaan yang tidak bisa diverifikasi dari source:** `libdobby.a` (library hook Dobby, sudah di-compile), `assets/junit.jar`, dan `assets/empty.jar`. Gradle wrapper divalidasi otomatis di CI.
- **Permission banyak.** Engine mendeklarasikan sekitar 320 permission. Ini memang desainnya: aplikasi host harus memegang semua izin yang mungkin diminta aplikasi yang di-clone.

### Catatan umum

- **Isolasi clone terbatas.** Semua clone berjalan di bawah UID Android milik Kembar. Artinya, Android tidak memisahkan clone satu dengan yang lain, maupun clone dengan Kembar; yang memisahkan hanya engine. Jangan clone m-banking, e-wallet, atau aplikasi berisi data sensitif.
- **Pin engine.** Workflow sudah dikunci ke commit yang discan. Kalau mau naik versi, review dulu perubahannya, lalu ganti `NEWBLACKBOX_REF`.
- **GitHub Actions** sudah dikunci ke commit SHA. Job build hanya punya izin baca.
- **Signature.** APK debug dari GitHub ditandatangani dengan kunci acak di setiap build. Jadi untuk update, versi lama harus di-uninstall dulu, dan data clone ikut hilang. Untuk pemakaian jangka panjang, buat keystore sendiri dan simpan di GitHub Secrets.
- **Verifikasi.** Setiap release menyertakan `SHA256SUMS.txt`. Cocokkan dengan APK yang kamu unduh sebelum meng-install.

## Tips untuk game (misalnya eFootball)

1. Berikan izin "Akses semua file" untuk Kembar.
2. Tekan lama clone, lalu pilih **Pasang Google Play Services**. Ini dibutuhkan untuk login Google dan untuk download data game.
3. Pastikan ruang kosong cukup. Game besar bisa butuh beberapa GB **per clone**.
4. Tutup clone, lalu buka lagi.

## Catatan penting

- **Aplikasi asli harus tetap terinstal.** Clone dibuat dari aplikasi yang sudah ada di HP.
- **Tidak ada jaminan semua aplikasi jalan.** Aplikasi yang memeriksa integritas atau lingkungan, seperti m-banking dan sebagian game online, bisa menolak berjalan di dalam engine, atau malah memblokir akunnya.
- **Ketentuan layanan.** Sebagian aplikasi dan game melarang multi-akun. Pakai dengan risiko sendiri.
- **Lisensi.** NewBlackbox berlisensi Apache-2.0. Kalau Kembar disebarkan, sertakan file LICENSE dan NOTICE milik engine.
