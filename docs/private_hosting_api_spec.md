# Spesifikasi REST API & Panduan Hosting Pribadi — Kasir KU (`mahika.mitraweb.it`)

Dokumen ini mendefinisikan kontrak REST API, autentikasi (termasuk **Nomor HP wajib & tersinkron langsung**), skema data, WebSocket koin, serta panduan deploy server pada domain **`https://mahika.mitraweb.it`** beserta pembuatan build **APK** & **AAB**.

---

## 1. Konfigurasi Dasar & Header Keamanan

- **Base URL**: `https://mahika.mitraweb.it`
- **WebSocket Coin**: `wss://mahika.mitraweb.it/ws/coin?no_wa={phone08}&server_code={serverCode}`
- **Header Standar Request**:
  - `Accept: application/json`
  - `Content-Type: application/json; charset=utf-8` (atau `multipart/form-data` untuk upload)
  - `Authorization: Bearer <token>` *(dikembalikan saat register/login/kasir-login)*
  - `X-Client-Key: <API_CLIENT_KEY>` *(opsional/direkomendasikan dari `.env`)*
  - `X-Server-Code: KASIRKU-OFFICIAL-01`
  - `X-App-Signature: 889a7f31-kasirku-client-v1`

---

## 2. Endpoint Autentikasi & Registrasi Akun + Nomor HP

### A. `GET /api/health`
Digunakan untuk uji koneksi & background Keep-Alive worker (`ServerKeepAliveWorker`).
- **Response `200 OK`**:
```json
{
  "ok": true,
  "status": "healthy",
  "service": "kasirku-private-api",
  "timestamp": "2026-12-11T07:15:00+07:00"
}
```

### B. `POST /api/auth/send-otp`
Mengirim kode OTP verifikasi ke WhatsApp / Email sebelum pendaftaran selesai.
- **Request**:
```json
{
  "email": "owner@toko.id",
  "phone": "6281234567890",
  "no_telepon": "081234567890"
}
```
- **Response `200 OK`**:
```json
{
  "success": true,
  "message": "Kode OTP berhasil dikirim ke WhatsApp 081234567890."
}
```

### C. `POST /api/auth/register` *(Wajib Nomor HP & Sinkron Langsung)*
Mendaftarkan akun Owner/Admin baru, memvalidasi & menormalisasi Nomor HP (`628...` dan `08...`), menyimpan ke tabel `users` (`no_telepon`, `phone_normalized`) dan `store_settings`, serta mem-provision akun awal `coin_clients` (300 Free Coin + 100 Cadangan Coin).
- **Request**:
```json
{
  "name": "Budi Santoso",
  "nama": "Budi Santoso",
  "store_name": "Toko Maju Jaya",
  "nama_warung": "Toko Maju Jaya",
  "email": "budi@tokomaju.id",
  "phone": "6281234567890",
  "no_telepon": "6281234567890",
  "phone_local": "081234567890",
  "password": "passwordKuat123",
  "otp_code": "123456"
}
```
- **Validasi Server**:
  1. Tolak dengan HTTP `422` jika `phone` / `no_telepon` kosong atau tidak sesuai format Indonesia (`^(628|08)[0-9]{7,12}$`).
  2. Normalisasi ke `628...` (`phone_normalized`) dan tolak dengan HTTP `409` jika nomor HP atau email sudah terdaftar.
  3. Verifikasi `otp_code` terhadap `auth_otps` (jika OTP diaktifkan).
- **Response `201 Created` / `200 OK`**:
```json
{
  "token": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "coin_phone": "081234567890",
  "message": "Pendaftaran berhasil dan tersinkron ke server mahika.mitraweb.it.",
  "user": {
    "id": "USR-OWNER-001",
    "nama": "Budi Santoso",
    "username": "budi@tokomaju.id",
    "role": "Admin",
    "email": "budi@tokomaju.id",
    "no_telepon": "6281234567890",
    "foto_url": "",
    "token_kasir": ""
  },
  "store_settings": {
    "id": 1,
    "nama_warung": "Toko Maju Jaya",
    "alamat": "",
    "no_telepon": "081234567890",
    "catatan_struk": "Terima kasih telah berbelanja!"
  }
}
```

### D. `POST /api/auth/login`
Login Admin / Karyawan dengan email, username, atau Nomor HP + password.
- **Request**:
```json
{
  "identifier": "081234567890",
  "username": "081234567890",
  "password": "passwordKuat123"
}
```
- **Response `200 OK`**: Struktur sama seperti `/api/auth/register`.

### E. `POST /api/auth/kasir-login`
Login 1-klik karyawan menggunakan token kasir (`token_kasir`).
- **Request**: `{ "token_kasir": "KASIR-889900" }`
- **Response `200 OK`**: Struktur sama seperti `/api/auth/register` dengan `user.role = "Kasir"`.

---

## 3. Endpoint Sinkronisasi Data POS (`/api/sync/{table}`)

Nilai `{table}` yang didukung:
`users`, `store_settings`, `products`, `customers`, `transactions`, `cash_flows`, `suppliers`, `stock_movements`, `stock_opname`, `product_discounts`, `activity_logs`, `tutup_kasir`, `promo_vouchers`, `sales_returns`, `custom_items_history`.

| Method & Path | Query / Body | Fungsi Client |
|---|---|---|
| `GET /api/sync/{table}` | `?updated_after_ms=1765000000000` (opsional delta pull) | Mengembalikan `{ "rows": [...] }` atau array JSON langsung |
| `POST /api/sync/{table}/upsert` | `{ "rows": [ {...}, ... ] }` (max 150/batch) | `INSERT ... ON DUPLICATE KEY UPDATE` |
| `POST /api/sync/{table}/delete` | `{ "id_column": "id", "ids": ["ID1", "ID2"] }` | Hapus batch berdasarkan primary key |
| `DELETE /api/sync/{table}` | — | Reset data tabel (digunakan pada Reset Saldo) |
| `POST /api/sync/products/adjust-stock` | `{ "product_id": "PRD-1", "delta": -2 }` | Penyesuaian stok atomik (`stok = GREATEST(0, stok + delta)`, abaikan jika `stok = -1`) |

---

## 4. Endpoint Media Storage (`/api/storage/upload`)

- **`POST /api/storage/upload`** (`multipart/form-data`):
  - Fields: `folder` (`kasir-images`), `file` (JPEG/PNG).
  - **Response `200 OK`**:
```json
{
  "url": "https://mahika.mitraweb.it/uploads/kasir-images/prd_1765123456.jpg"
}
```

---

## 5. Endpoint Coin Server (`/api/coin/*`)

| Method & Path | Payload / Query | Keterangan |
|---|---|---|
| `GET /api/coin/status` | `?no_wa=081234567890` | Mengembalikan `{ client, payment_info, recent_orders, server_time_jakarta }` |
| `GET /api/coin/packages` | — | Daftar paket Coin / Unlimited / Nego untuk top-up |
| `POST /api/coin/consume` | `{ "no_wa": "081234567890", "ref_code": "TRX-100" }` | Potong 1 koin transaksi (idempoten by `ref_code`) |
| `POST /api/coin/consume-action` | `{ "no_wa": "081234567890", "action_type": "EKSPOR", "ref_code": "..." }` | Potong koin fitur (`EKSPOR`, `ADD_KARYAWAN`, `REGISTER_CLOUD`) |
| `POST /api/coin/orders` | `{ "no_wa": "081234567890", "package_id": "pkg-600" }` | Buat order top-up QRIS/Transfer |
| `WS /ws/coin` | `?no_wa=081234567890&server_code=...` | Push realtime status saldo & status top-up |

---

## 6. Variabel Konfigurasi (`.env`)

Buat file `.env` di root proyek Android (salin dari `.env.example`, jangan commit ke git publik):

```dotenv
API_BASE_URL=https://mahika.mitraweb.it
VITE_API_BASE_URL=https://mahika.mitraweb.it
API_CLIENT_KEY=isi_dengan_client_key_server_anda
```

Catatan:
- `GEMINI_API_KEY` **tidak perlu** diisi karena AI Logic menggunakan Firebase AI Logic (`Firebase.ai` + App Check).
- URL API & key dibaca otomatis oleh Gradle ke `BuildConfig.API_BASE_URL`, `BuildConfig.VITE_API_BASE_URL`, dan `BuildConfig.API_CLIENT_KEY`.

---

## 7. Checklist Deploy Hosting Pribadi (`mahika.mitraweb.it`)

1. Buat database MySQL/MariaDB di panel hosting (`mahika.mitraweb.it`), lalu import `/docs/private_hosting_schema.sql`.
2. Deploy aplikasi backend (Node.js/Express, PHP/Laravel, atau Go) di subdomain/root `https://mahika.mitraweb.it` yang mengimplementasikan seluruh endpoint pada Bagian 2–5 serta meng-host Web POS statis dari `/web/index.html` di root `/` atau `/web/`.
3. Aktifkan SSL/TLS (HTTPS wajib di Android 9+ dan Google Sites embed) serta izinkan header CORS (`Authorization`, `Content-Type`, `X-Client-Key`, `X-Server-Code`, `X-App-Signature`) dan Upgrade WebSocket pada Nginx/Apache untuk `/ws/coin`.
4. Uji endpoint kesehatan: `curl -i https://mahika.mitraweb.it/api/health`.
