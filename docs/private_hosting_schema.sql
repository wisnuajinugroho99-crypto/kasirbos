-- ============================================================================
-- KASIR KU — PRIVATE HOSTING DATABASE SCHEMA (mahika.mitraweb.it)
-- Compatible with MySQL 8.0+ / MariaDB 10.6+ (InnoDB, utf8mb4)
-- Also portable to PostgreSQL 15+ (see notes where BIGINT/TINYINT differ)
-- ============================================================================

SET NAMES utf8mb4;
SET time_zone = '+07:00';

-- ----------------------------------------------------------------------------
-- 1. CORE AUTH, STORE & POS ENTITIES (15 Sync Tables)
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS users (
    id                VARCHAR(64)  NOT NULL,
    nama              VARCHAR(150) NOT NULL,
    username          VARCHAR(150) NOT NULL,
    password          VARCHAR(255) NOT NULL, -- Store bcrypt/argon2 hash for Admin logins
    role              VARCHAR(32)  NOT NULL DEFAULT 'Kasir', -- 'Admin' | 'Owner' | 'Kasir' | 'Karyawan'
    email             VARCHAR(190) NOT NULL DEFAULT '',
    foto_url          TEXT         NOT NULL,
    no_telepon        VARCHAR(32)  NOT NULL, -- Normalized 628xxxxxxxxxx or 08xxxxxxxxxx
    phone_normalized  VARCHAR(32)  NOT NULL DEFAULT '', -- Canonical 628xxxxxxxxxx for unique enforcement
    token_kasir       VARCHAR(64)  NOT NULL DEFAULT '', -- 1-tap employee login token
    store_id          VARCHAR(64)  NOT NULL DEFAULT 'DEFAULT_STORE',
    otp_code          VARCHAR(12)  NULL DEFAULT NULL, -- 6-digit email OTP
    otp_expires_at    DATETIME     NULL DEFAULT NULL, -- Masa berlaku OTP (10 menit)
    is_verified       TINYINT(1)   NOT NULL DEFAULT 1, -- 0 = menunggu verifikasi OTP email, 1 = terverifikasi
    updated_at_ms     BIGINT       NOT NULL DEFAULT 0,
    created_at        TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_users_username (username),
    UNIQUE KEY uq_users_phone_normalized (phone_normalized),
    KEY idx_users_email (email),
    KEY idx_users_token_kasir (token_kasir),
    KEY idx_users_verified (is_verified),
    KEY idx_users_updated (updated_at_ms)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Migrasi untuk database lama:
-- ALTER TABLE `users`
--   ADD COLUMN IF NOT EXISTS `otp_code` VARCHAR(12) NULL DEFAULT NULL AFTER `store_id`,
--   ADD COLUMN IF NOT EXISTS `otp_expires_at` DATETIME NULL DEFAULT NULL AFTER `otp_code`,
--   ADD COLUMN IF NOT EXISTS `is_verified` TINYINT(1) NOT NULL DEFAULT 1 AFTER `otp_expires_at`;

CREATE TABLE IF NOT EXISTS auth_otps (
    id                BIGINT       NOT NULL AUTO_INCREMENT,
    email             VARCHAR(190) NOT NULL,
    phone_628         VARCHAR(32)  NOT NULL,
    otp_code          VARCHAR(12)  NOT NULL,
    expires_at_ms     BIGINT       NOT NULL,
    used_at_ms        BIGINT       NULL,
    created_at        TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    KEY idx_auth_otps_lookup (phone_628, email, otp_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS store_settings (
    id                  INT          NOT NULL DEFAULT 1,
    nama_warung         VARCHAR(150) NOT NULL DEFAULT 'Kasir KU',
    alamat              TEXT         NOT NULL,
    no_telepon          VARCHAR(32)  NOT NULL DEFAULT '',
    catatan_struk       TEXT         NOT NULL,
    logo_url            TEXT         NOT NULL,
    printer_modul       VARCHAR(16)  NOT NULL DEFAULT 'v1', -- 'v1' | 'v2'
    printer_tipe        VARCHAR(32)  NOT NULL DEFAULT 'Bluetooth',
    kertas_ukuran       VARCHAR(16)  NOT NULL DEFAULT '58mm', -- '58mm' | '80mm'
    tampil_alamat       TINYINT(1)   NOT NULL DEFAULT 1,
    tampil_telp         TINYINT(1)   NOT NULL DEFAULT 1,
    service_fee_enabled TINYINT(1)   NOT NULL DEFAULT 0,
    service_fee_name    VARCHAR(80)  NOT NULL DEFAULT 'Biaya Layanan',
    service_fee_type    VARCHAR(16)  NOT NULL DEFAULT 'NOMINAL', -- 'NOMINAL' | 'PERCENT'
    service_fee_value   BIGINT       NOT NULL DEFAULT 0,
    tax_enabled         TINYINT(1)   NOT NULL DEFAULT 0,
    tax_name            VARCHAR(80)  NOT NULL DEFAULT 'Pajak',
    tax_percent         DOUBLE       NOT NULL DEFAULT 0,
    updated_at_ms       BIGINT       NOT NULL DEFAULT 0,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS products (
    id             VARCHAR(64)  NOT NULL,
    kode_barcode   VARCHAR(80)  NOT NULL DEFAULT '',
    nama_produk    VARCHAR(200) NOT NULL,
    kategori       VARCHAR(100) NOT NULL DEFAULT 'Umum',
    harga_beli     BIGINT       NOT NULL DEFAULT 0,
    harga_jual     BIGINT       NOT NULL DEFAULT 0,
    stok           INT          NOT NULL DEFAULT 0, -- -1 = Unlimited Stock
    satuan         VARCHAR(32)  NOT NULL DEFAULT 'pcs',
    foto_url       TEXT         NOT NULL,
    expired_date   VARCHAR(32)  NOT NULL DEFAULT '', -- YYYY-MM-DD
    updated_at_ms  BIGINT       NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_products_barcode (kode_barcode),
    KEY idx_products_updated (updated_at_ms)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS customers (
    id              VARCHAR(64)  NOT NULL,
    nama            VARCHAR(150) NOT NULL,
    no_telepon      VARCHAR(32)  NOT NULL DEFAULT '',
    alamat          TEXT         NOT NULL,
    catatan         TEXT         NOT NULL,
    total_transaksi INT          NOT NULL DEFAULT 0,
    total_belanja   BIGINT       NOT NULL DEFAULT 0,
    total_hutang    BIGINT       NOT NULL DEFAULT 0,
    loyalty_points  INT          NOT NULL DEFAULT 0,
    credit_balance  BIGINT       NOT NULL DEFAULT 0,
    tier_override   VARCHAR(32)  NOT NULL DEFAULT '',
    updated_at_ms   BIGINT       NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_customers_phone (no_telepon),
    KEY idx_customers_updated (updated_at_ms)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS transactions (
    id_transaksi     VARCHAR(64)  NOT NULL,
    tanggal          VARCHAR(16)  NOT NULL, -- YYYY-MM-DD
    waktu            VARCHAR(16)  NOT NULL, -- HH:mm
    kasir            VARCHAR(120) NOT NULL,
    metode_pesanan   VARCHAR(64)  NOT NULL DEFAULT 'Bayar Langsung',
    metode_bayar     VARCHAR(64)  NOT NULL DEFAULT 'Tunai',
    total_harga      BIGINT       NOT NULL DEFAULT 0,
    bayar            BIGINT       NOT NULL DEFAULT 0,
    kembalian        BIGINT       NOT NULL DEFAULT 0,
    status           VARCHAR(32)  NOT NULL DEFAULT 'Selesai', -- 'Selesai' | 'Pending' | 'Hutang' | 'Digabung'
    detail_item_json LONGTEXT     NOT NULL, -- JSON items, customer metadata & split_payments
    customer_id      VARCHAR(64)  NULL,
    updated_at_ms    BIGINT       NOT NULL DEFAULT 0,
    PRIMARY KEY (id_transaksi),
    KEY idx_trx_tanggal (tanggal),
    KEY idx_trx_status (status),
    KEY idx_trx_customer (customer_id),
    KEY idx_trx_updated (updated_at_ms)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS cash_flows (
    id_kas           VARCHAR(64)  NOT NULL,
    tanggal          VARCHAR(16)  NOT NULL,
    waktu            VARCHAR(16)  NOT NULL,
    jenis_transaksi  VARCHAR(32)  NOT NULL, -- 'Masuk' | 'Keluar'
    metode           VARCHAR(32)  NOT NULL DEFAULT 'Tunai',
    nominal          BIGINT       NOT NULL DEFAULT 0,
    keterangan       TEXT         NOT NULL,
    input_oleh       VARCHAR(120) NOT NULL DEFAULT '',
    updated_at_ms    BIGINT       NOT NULL DEFAULT 0,
    PRIMARY KEY (id_kas),
    KEY idx_cash_flows_tanggal (tanggal),
    KEY idx_cash_flows_updated (updated_at_ms)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS suppliers (
    id               VARCHAR(64)  NOT NULL,
    nama             VARCHAR(150) NOT NULL,
    kontak           VARCHAR(120) NOT NULL DEFAULT '',
    no_telepon       VARCHAR(32)  NOT NULL DEFAULT '',
    alamat           TEXT         NOT NULL,
    kategori_pasokan VARCHAR(100) NOT NULL DEFAULT '',
    catatan          TEXT         NOT NULL,
    updated_at_ms    BIGINT       NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_suppliers_updated (updated_at_ms)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS stock_movements (
    id             VARCHAR(64)  NOT NULL,
    product_id     VARCHAR(64)  NOT NULL,
    nama_produk    VARCHAR(200) NOT NULL,
    jenis          VARCHAR(32)  NOT NULL, -- 'MASUK' | 'KELUAR' | 'PENJUALAN' | 'RETUR' | 'OPNAME'
    qty_perubahan  INT          NOT NULL DEFAULT 0,
    stok_sebelum   INT          NOT NULL DEFAULT 0,
    stok_sesudah   INT          NOT NULL DEFAULT 0,
    harga_satuan   BIGINT       NOT NULL DEFAULT 0,
    supplier_id    VARCHAR(64)  NOT NULL DEFAULT '',
    supplier_nama  VARCHAR(150) NOT NULL DEFAULT '',
    no_referensi   VARCHAR(80)  NOT NULL DEFAULT '',
    catatan        TEXT         NOT NULL,
    tanggal        VARCHAR(16)  NOT NULL,
    waktu          VARCHAR(16)  NOT NULL,
    petugas        VARCHAR(120) NOT NULL DEFAULT '',
    updated_at_ms  BIGINT       NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_stock_mov_product (product_id),
    KEY idx_stock_mov_updated (updated_at_ms)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS stock_opname (
    id             VARCHAR(64)  NOT NULL,
    tanggal        VARCHAR(16)  NOT NULL,
    waktu          VARCHAR(16)  NOT NULL,
    product_id     VARCHAR(64)  NOT NULL,
    nama_produk    VARCHAR(200) NOT NULL,
    stok_sistem    INT          NOT NULL DEFAULT 0,
    stok_fisik     INT          NOT NULL DEFAULT 0,
    selisih        INT          NOT NULL DEFAULT 0,
    nilai_selisih  BIGINT       NOT NULL DEFAULT 0,
    catatan        TEXT         NOT NULL,
    petugas        VARCHAR(120) NOT NULL DEFAULT '',
    updated_at_ms  BIGINT       NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_stock_opname_updated (updated_at_ms)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS product_discounts (
    product_id     VARCHAR(64)  NOT NULL,
    product_name   VARCHAR(200) NOT NULL,
    discount_type  VARCHAR(16)  NOT NULL DEFAULT 'PERCENT', -- 'PERCENT' | 'NOMINAL'
    discount_value BIGINT       NOT NULL DEFAULT 0,
    active         TINYINT(1)   NOT NULL DEFAULT 1,
    updated_at_ms  BIGINT       NOT NULL DEFAULT 0,
    PRIMARY KEY (product_id),
    KEY idx_discounts_updated (updated_at_ms)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS activity_logs (
    id             VARCHAR(64)  NOT NULL,
    user_id        VARCHAR(64)  NOT NULL DEFAULT '',
    user_name      VARCHAR(150) NOT NULL DEFAULT '',
    user_role      VARCHAR(32)  NOT NULL DEFAULT '',
    category       VARCHAR(64)  NOT NULL DEFAULT '',
    action_title   VARCHAR(200) NOT NULL DEFAULT '',
    description    TEXT         NOT NULL,
    tanggal        VARCHAR(16)  NOT NULL,
    waktu          VARCHAR(16)  NOT NULL,
    created_at_ms  BIGINT       NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_activity_created (created_at_ms)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS tutup_kasir (
    id                   VARCHAR(64)  NOT NULL,
    tanggal              VARCHAR(16)  NOT NULL,
    waktu                VARCHAR(16)  NOT NULL,
    kasir                VARCHAR(120) NOT NULL,
    modal_awal           BIGINT       NOT NULL DEFAULT 0,
    penjualan_tunai      BIGINT       NOT NULL DEFAULT 0,
    penjualan_non_tunai  BIGINT       NOT NULL DEFAULT 0,
    kas_masuk_tunai      BIGINT       NOT NULL DEFAULT 0,
    kas_keluar_tunai     BIGINT       NOT NULL DEFAULT 0,
    kas_seharusnya       BIGINT       NOT NULL DEFAULT 0,
    kas_fisik            BIGINT       NOT NULL DEFAULT 0,
    selisih              BIGINT       NOT NULL DEFAULT 0,
    total_transaksi      INT          NOT NULL DEFAULT 0,
    catatan              TEXT         NOT NULL,
    created_at_ms        BIGINT       NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_tutup_kasir_created (created_at_ms)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS promo_vouchers (
    id             VARCHAR(64)  NOT NULL,
    code           VARCHAR(64)  NOT NULL,
    name           VARCHAR(150) NOT NULL,
    discount_type  VARCHAR(16)  NOT NULL DEFAULT 'PERCENT',
    discount_value BIGINT       NOT NULL DEFAULT 0,
    min_purchase   BIGINT       NOT NULL DEFAULT 0,
    max_discount   BIGINT       NOT NULL DEFAULT 0,
    quota          INT          NOT NULL DEFAULT 0,
    used_count     INT          NOT NULL DEFAULT 0,
    expiry_date    VARCHAR(32)  NOT NULL DEFAULT '',
    min_tier       VARCHAR(32)  NOT NULL DEFAULT 'REGULER',
    active         TINYINT(1)   NOT NULL DEFAULT 1,
    updated_at_ms  BIGINT       NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE KEY uq_promo_vouchers_code (code),
    KEY idx_vouchers_updated (updated_at_ms)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS sales_returns (
    id                    VARCHAR(64)  NOT NULL,
    transaction_id        VARCHAR(64)  NOT NULL,
    customer_id           VARCHAR(64)  NULL,
    customer_name         VARCHAR(150) NOT NULL DEFAULT '',
    customer_phone        VARCHAR(32)  NOT NULL DEFAULT '',
    tanggal               VARCHAR(16)  NOT NULL,
    waktu                 VARCHAR(16)  NOT NULL,
    kasir                 VARCHAR(120) NOT NULL DEFAULT '',
    resolution_mode       VARCHAR(48)  NOT NULL DEFAULT 'REFUND_CASH',
    payment_method        VARCHAR(32)  NOT NULL DEFAULT 'Tunai',
    alasan                VARCHAR(200) NOT NULL DEFAULT '',
    catatan               TEXT         NOT NULL,
    returned_items_json   LONGTEXT     NOT NULL,
    exchange_items_json   LONGTEXT     NOT NULL,
    total_return_value    BIGINT       NOT NULL DEFAULT 0,
    total_exchange_value  BIGINT       NOT NULL DEFAULT 0,
    net_adjustment_amount BIGINT       NOT NULL DEFAULT 0,
    stock_restored_count  INT          NOT NULL DEFAULT 0,
    created_at_ms         BIGINT       NOT NULL DEFAULT 0,
    updated_at_ms         BIGINT       NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_returns_trx (transaction_id),
    KEY idx_returns_updated (updated_at_ms)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS custom_items_history (
    id               VARCHAR(64)  NOT NULL,
    nama_produk      VARCHAR(200) NOT NULL,
    satuan           VARCHAR(32)  NOT NULL DEFAULT 'pcs',
    harga_terakhir   BIGINT       NOT NULL DEFAULT 0,
    usage_count      INT          NOT NULL DEFAULT 1,
    last_used_at_ms  BIGINT       NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    KEY idx_custom_items_used (last_used_at_ms)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 2. COIN & CLOUD QUOTA ENGINE TABLES (Pusat Coin / Billing Server)
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS coin_clients (
    no_wa               VARCHAR(32)  NOT NULL, -- Canonical 08xxxxxxxxxx
    phone_628           VARCHAR(32)  NOT NULL DEFAULT '', -- Canonical 628xxxxxxxxxx
    coin_free           INT          NOT NULL DEFAULT 300,
    coin_reguler        INT          NOT NULL DEFAULT 0,
    coin_cadangan       INT          NOT NULL DEFAULT 100,
    cadangan_terpakai   INT          NOT NULL DEFAULT 0,
    is_unlimited        TINYINT(1)   NOT NULL DEFAULT 0,
    unlimited_until     VARCHAR(32)  NOT NULL DEFAULT '',
    stop_next_day       TINYINT(1)   NOT NULL DEFAULT 0,
    is_blocked_next_day TINYINT(1)   NOT NULL DEFAULT 0,
    blocked_until       VARCHAR(32)  NULL,
    server_code         VARCHAR(64)  NOT NULL DEFAULT 'KASIRKU-OFFICIAL-01',
    device_id           VARCHAR(128) NULL DEFAULT NULL,
    updated_at          TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (no_wa),
    KEY idx_coin_clients_device (device_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS coin_packages (
    id                     VARCHAR(64)  NOT NULL,
    name                   VARCHAR(150) NOT NULL,
    package_type           VARCHAR(24)  NOT NULL DEFAULT 'COIN', -- 'COIN' | 'UNLIMITED' | 'NEGO'
    coin_amount            INT          NOT NULL DEFAULT 0,
    duration_months        INT          NOT NULL DEFAULT 0,
    price_idr              BIGINT       NOT NULL DEFAULT 0,
    description            TEXT         NOT NULL,
    service_fee_percent    DOUBLE       NOT NULL DEFAULT 0,
    tax_percent            DOUBLE       NOT NULL DEFAULT 0,
    discount_percent       DOUBLE       NOT NULL DEFAULT 0,
    promo_active           TINYINT(1)   NOT NULL DEFAULT 0,
    promo_poster_url       TEXT         NOT NULL,
    promo_interval_minutes INT          NOT NULL DEFAULT 15,
    is_active              TINYINT(1)   NOT NULL DEFAULT 1,
    sort_order             INT          NOT NULL DEFAULT 0,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS coin_orders (
    order_code      VARCHAR(64)  NOT NULL,
    no_wa           VARCHAR(32)  NOT NULL,
    package_id      VARCHAR(64)  NOT NULL,
    package_name    VARCHAR(150) NOT NULL,
    package_type    VARCHAR(24)  NOT NULL DEFAULT 'COIN',
    coin_amount     INT          NOT NULL DEFAULT 0,
    duration_months INT          NOT NULL DEFAULT 0,
    amount_idr      BIGINT       NOT NULL DEFAULT 0,
    qr_payload      TEXT         NOT NULL,
    status          VARCHAR(24)  NOT NULL DEFAULT 'PENDING', -- 'PENDING' | 'PAID' | 'APPROVED' | 'CANCELLED'
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    processed_at    TIMESTAMP    NULL,
    PRIMARY KEY (order_code),
    KEY idx_coin_orders_wa (no_wa, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS coin_mutations (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    no_wa         VARCHAR(32)  NOT NULL,
    ref_code      VARCHAR(96)  NOT NULL,
    action_type   VARCHAR(32)  NOT NULL, -- 'TRANSAKSI' | 'EKSPOR' | 'TOPUP' | 'ADD_KARYAWAN' | 'REGISTER_CLOUD'
    coins_delta   INT          NOT NULL,
    note          TEXT         NOT NULL,
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uq_coin_mutations_ref (no_wa, ref_code, action_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
