const fs = require('fs');
const path = require('path');
const mysql = require('mysql2/promise');

const enableSsl = (process.env.TIDB_ENABLE_SSL || 'true').toLowerCase() !== 'false';

let sslConfig = undefined;
if (enableSsl) {
  sslConfig = {
    minVersion: 'TLSv1.2',
    rejectUnauthorized: true,
  };

  if (process.env.TIDB_CA_PATH) {
    const resolvedCa = path.resolve(process.cwd(), process.env.TIDB_CA_PATH);
    if (fs.existsSync(resolvedCa)) {
      sslConfig.ca = fs.readFileSync(resolvedCa, 'utf8');
    } else {
      console.warn(`[DB] Warning: TIDB_CA_PATH not found at ${resolvedCa}. Falling back to system CA.`);
    }
  }
}

const pool = mysql.createPool({
  host: process.env.TIDB_HOST || '127.0.0.1',
  port: Number(process.env.TIDB_PORT) || 4000,
  user: process.env.TIDB_USER || 'root',
  password: process.env.TIDB_PASSWORD || '',
  database: process.env.TIDB_DATABASE || 'nafpulse',
  ssl: sslConfig,
  waitForConnections: true,
  connectionLimit: 10,
  queueLimit: 0,
  enableKeepAlive: true,
  keepAliveInitialDelay: 10000,
  timezone: 'Z',
});

async function verifyDatabaseConnection() {
  const connection = await pool.getConnection();
  try {
    await connection.query('SELECT 1');
    console.log('[DB] Successfully connected to TiDB/MySQL cluster.');
  } finally {
    connection.release();
  }
}

/**
 * Auto-migrasi ringan agar kolom baru (SSL expiry) otomatis ditambahkan
 * pada database yang sudah ada tanpa perlu menjalankan ALTER TABLE manual.
 */
async function ensureSchemaUpgrades() {
  const connection = await pool.getConnection();
  try {
    const [columns] = await connection.query(
      `SELECT COLUMN_NAME
       FROM INFORMATION_SCHEMA.COLUMNS
       WHERE TABLE_SCHEMA = DATABASE()
         AND TABLE_NAME = 'monitors'
         AND COLUMN_NAME IN ('ssl_expires_at', 'ssl_days_remaining')`
    );

    const existing = new Set(columns.map((c) => c.COLUMN_NAME));
    if (!existing.has('ssl_expires_at')) {
      await connection.query(
        `ALTER TABLE monitors ADD COLUMN ssl_expires_at TIMESTAMP NULL AFTER is_active`
      );
      console.log('[DB] Migrated: added column monitors.ssl_expires_at');
    }
    if (!existing.has('ssl_days_remaining')) {
      await connection.query(
        `ALTER TABLE monitors ADD COLUMN ssl_days_remaining INT NULL AFTER ssl_expires_at`
      );
      console.log('[DB] Migrated: added column monitors.ssl_days_remaining');
    }
  } catch (err) {
    console.warn('[DB] Schema upgrade check skipped:', err.message);
  } finally {
    connection.release();
  }
}

module.exports = {
  pool,
  verifyDatabaseConnection,
  ensureSchemaUpgrades,
};
