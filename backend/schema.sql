-- =====================================================
-- NafPulse Database Schema (TiDB / MySQL 8.0 Compatible)
-- =====================================================

CREATE DATABASE IF NOT EXISTS nafpulse
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE nafpulse;

-- 1. Tabel monitors: Daftar web & REST API endpoint yang dipantau
CREATE TABLE IF NOT EXISTS monitors (
    id INT AUTO_INCREMENT PRIMARY KEY,
    project_name VARCHAR(100) NOT NULL COMMENT 'Misal: PastiASN, Kejaksaan OKU, Portfolio',
    name VARCHAR(150) NOT NULL COMMENT 'Misal: Web Utama, API Monitoring Perkara',
    url TEXT NOT NULL,
    method ENUM('GET', 'POST') NOT NULL DEFAULT 'GET',
    headers_json JSON NULL COMMENT 'Opsional: Bearer Token / Custom Headers JSON object',
    body_json JSON NULL COMMENT 'Opsional: Request payload JSON jika method POST',
    expected_status INT NOT NULL DEFAULT 200,
    expected_keyword VARCHAR(255) NULL COMMENT 'Teks/key JSON wajib ada di response body',
    interval_min INT NOT NULL DEFAULT 5,
    consecutive_failures INT NOT NULL DEFAULT 0,
    last_status ENUM('UP', 'DOWN', 'PENDING') NOT NULL DEFAULT 'PENDING',
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    ssl_expires_at TIMESTAMP NULL COMMENT 'Waktu kedaluwarsa sertifikat SSL untuk target HTTPS',
    ssl_days_remaining INT NULL COMMENT 'Sisa hari aktif sertifikat SSL',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_monitors_active (is_active),
    INDEX idx_monitors_project (project_name),
    INDEX idx_monitors_status (last_status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 2. Tabel ping_logs: Riwayat pengecekan & latensi tiap monitor
CREATE TABLE IF NOT EXISTS ping_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    monitor_id INT NOT NULL,
    status_code INT NULL,
    response_time_ms INT NOT NULL DEFAULT 0,
    is_up BOOLEAN NOT NULL,
    error_message TEXT NULL,
    checked_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_ping_logs_monitor
        FOREIGN KEY (monitor_id) REFERENCES monitors(id)
        ON DELETE CASCADE,
    INDEX idx_ping_logs_monitor_checked (monitor_id, checked_at DESC),
    INDEX idx_ping_logs_checked_at (checked_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 3. Tabel device_tokens: Daftar FCM token perangkat Android
CREATE TABLE IF NOT EXISTS device_tokens (
    id INT AUTO_INCREMENT PRIMARY KEY,
    fcm_token VARCHAR(255) NOT NULL UNIQUE,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- =====================================================
-- Optional Seed Data (Contoh Target)
-- =====================================================
-- INSERT INTO monitors (project_name, name, url, method, expected_status, expected_keyword, interval_min)
-- VALUES
-- ('PastiASN', 'Web Utama PastiASN', 'https://pastiasn.example.com', 'GET', 200, 'PastiASN', 3),
-- ('Kejaksaan OKU', 'API Monitoring Perkara', 'https://api.kejari-oku.example.com/health', 'GET', 200, '"db":"connected"', 1),
-- ('Portfolio', 'Landing Page Naufal', 'https://naufal.dev', 'GET', 200, NULL, 5);
