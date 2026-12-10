# NafPulse — Real-time Uptime & API Endpoint Monitor

**NafPulse** adalah sistem pemantau uptime web & REST API pribadi berbasis **Android (Kotlin + Jetpack Compose Material 3)** dan **Backend Worker (Node.js + Express + TiDB Cloud + Firebase Cloud Messaging)**.

---

## Fitur Utama

1. **Cron Uptime Worker (`node-cron` setiap menit)**
   - Memeriksa semua target aktif (`is_active = TRUE`) sesuai jadwal `interval_min` (`1`, `3`, `5`, `15` menit).
   - Mendukung metode `GET` & `POST`, custom `headers_json` (misal Bearer Token), dan `body_json`.
   - **Validasi Ganda (Anti-Silent DB Failure)**: Dianggap `UP` hanya jika HTTP Status sesuai `expected_status` **DAN** `expected_keyword` ditemukan di response body.
2. **Anti-False Alarm & FCM High-Priority Alert**
   - Status baru berubah menjadi `DOWN` dan mengirim Push Notification kritis ke HP Android jika gagal **2x berturut-turut** (`consecutive_failures == 2`).
   - Otomatis mengirim Push Notification **Recovery** (`Target kembali ONLINE`) saat layanan pulih dari status `DOWN`.
3. **Android App Modern Developer Dark/Navy Theme**
   - **DashboardScreen**: Ringkasan global (`Semua Sistem Normal` / `X Layanan Bermasalah`), kartu metrik (`Total UP`, `Total DOWN`, `Avg Latency`), pengelompokan per `project_name`, uptime 24 jam, pull-to-refresh, dan tombol cepat **Ping Now**.
   - **MonitorDetailScreen**: Grafik garis `Canvas` custom untuk tren latensi 30–50 pengecekan terakhir, tombol **Test Ping Sekarang** lengkap dengan *Raw Response Preview*, toggle aktif/jeda, dan riwayat error/downtime.
   - **AddMonitorScreen**: Form tambah & edit target dengan chip pilihan `project_name`, validasi JSON headers/body, interval selector, dan keyword checker.
   - **Dynamic Server Config**: URL Backend Worker & API Secret Key bisa diubah langsung dari ikon **Settings** di pojok kanan atas aplikasi tanpa perlu build ulang APK.

---

## Struktur Folder Project

```text
NafPulse/
├── backend/
│   ├── .env.example
│   ├── package.json
│   ├── schema.sql
│   └── src/
│       ├── server.js
│       ├── config/
│       │   ├── db.js                  # Koneksi pool SSL TLSv1.2 ke TiDB Cloud
│       │   └── firebase.js            # Inisialisasi Firebase Admin SDK
│       ├── controllers/
│       │   ├── monitorController.js   # Dashboard, CRUD, Ping-Now, Logs
│       │   └── deviceController.js    # Registrasi FCM token Android
│       ├── routes/
│       │   └── apiRoutes.js           # Definisi endpoint /api/*
│       ├── services/
│       │   ├── pingService.js         # Axios checker + Anti-false alarm logic
│       │   └── fcmService.js          # Pengiriman multicast FCM & cleanup token
│       └── workers/
│           └── cronWorker.js          # Scheduler node-cron tiap menit
└── android/
    ├── build.gradle.kts
    ├── settings.gradle.kts
    ├── gradle/libs.versions.toml
    └── app/
        ├── build.gradle.kts
        ├── google-services.json.example
        └── src/main/
            ├── AndroidManifest.xml
            └── java/com/naufal/nafpulse/
                ├── NafPulseApplication.kt
                ├── MainActivity.kt
                ├── data/
                │   ├── local/AppPreferences.kt
                │   ├── model/Models.kt
                │   ├── remote/{ApiClient.kt, NafPulseApi.kt}
                │   └── repository/MonitorRepository.kt
                ├── fcm/{NafPulseMessagingService.kt, NotificationHelper.kt}
                └── ui/
                    ├── theme/{Color.kt, Type.kt, Theme.kt}
                    ├── components/{LatencyChart.kt, StatusComponents.kt}
                    ├── dashboard/{DashboardScreen.kt, DashboardViewModel.kt}
                    ├── detail/{MonitorDetailScreen.kt, MonitorDetailViewModel.kt}
                    ├── form/{AddMonitorScreen.kt, AddMonitorViewModel.kt}
                    └── navigation/NafPulseNavGraph.kt
```

---

## Panduan Menjalankan Backend (Node.js + TiDB)

1. **Siapkan Database TiDB Cloud**:
   - Buat cluster Serverless di TiDB Cloud, lalu jalankan seluruh isi file `backend/schema.sql` pada SQL Editor TiDB (atau via MySQL client).
2. **Siapkan Firebase Admin SDK (FCM)**:
   - Buka **Firebase Console -> Project Settings -> Service accounts -> Generate new private key**.
   - Simpan file JSON tersebut sebagai `backend/serviceAccountKey.json` (atau isi variabel `FIREBASE_PROJECT_ID`, `FIREBASE_CLIENT_EMAIL`, `FIREBASE_PRIVATE_KEY` di `.env`).
3. **Konfigurasi Environment & Jalankan**:
   ```bash
   cd backend
   cp .env.example .env
   # Edit .env sesuai kredensial TiDB Cloud & Firebase milikmu
   npm install
   npm run dev
   ```

### Daftar Endpoint REST API

| Method | Endpoint | Deskripsi |
| :--- | :--- | :--- |
| `GET` | `/api/dashboard` | Ringkasan global + daftar monitor per `project_name`, latensi terakhir & uptime 24 jam |
| `POST` | `/api/monitors` | Tambah target monitor baru (+ auto initial check) |
| `GET` | `/api/monitors/:id` | Ambil detail satu monitor |
| `PUT` | `/api/monitors/:id` | Edit target monitor atau toggle `is_active` |
| `DELETE` | `/api/monitors/:id` | Hapus monitor beserta seluruh log (`ON DELETE CASCADE`) |
| `POST` | `/api/monitors/:id/ping-now` | Trigger pengecekan manual detik itu juga + raw response preview |
| `GET` | `/api/monitors/:id/logs` | Ambil 50 log terakhir untuk grafik latensi Android |
| `POST` | `/api/devices/register` | Simpan/update `fcm_token` dari perangkat Android |

---

## Panduan Menjalankan Aplikasi Android

1. Buka Android Studio, pilih **Open** dan arahkan ke folder `android/`.
2. *(Untuk mengaktifkan Push Notification FCM)*:
   - Daftarkan aplikasi Android dengan package name **`com.naufal.nafpulse`** di project Firebase yang sama dengan Backend.
   - Unduh `google-services.json` dan letakkan di `android/app/google-services.json` (plugin Google Services akan otomatis aktif saat file tersebut terdeteksi).
   - Catatan: Aplikasi tetap dapat di-build dan dijalankan tanpa error meskipun `google-services.json` belum ditambahkan.
3. Jalankan aplikasi di Emulator atau HP fisik:
   - Default URL pada emulator adalah `http://10.0.2.2:3000/`.
   - Jika memakai HP fisik atau VPS/Cloud, ketuk ikon **Settings (Gear)** di pojok kanan atas `DashboardScreen` lalu masukkan URL Backend milikmu (misal `http://192.168.1.10:3000/` atau `https://nafpulse.domainmu.com/`).
