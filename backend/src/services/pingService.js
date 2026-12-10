const axios = require('axios');
const { pool } = require('../config/db');
const { sendMonitorAlert } = require('./fcmService');
const { checkSslCertificate } = require('./sslService');

const PING_TIMEOUT_MS = Number(process.env.PING_TIMEOUT_MS) || 10000;
const FAILURE_THRESHOLD = Number(process.env.FAILURE_THRESHOLD) || 2;

/**
 * Helper aman untuk mem-parsing kolom JSON dari MySQL/TiDB
 * (mysql2 kadang mengembalikan object langsung atau string tergantung tipe driver)
 */
function parseJsonField(value) {
  if (!value) return null;
  if (typeof value === 'object') return value;
  if (typeof value === 'string') {
    const trimmed = value.trim();
    if (!trimmed) return null;
    try {
      return JSON.parse(trimmed);
    } catch {
      return null;
    }
  }
  return null;
}

/**
 * Mengubah response data Axios menjadi string untuk pengecekan expected_keyword dan preview
 */
function stringifyResponseBody(data) {
  if (data === undefined || data === null) return '';
  if (typeof data === 'string') return data;
  try {
    return JSON.stringify(data);
  } catch {
    return String(data);
  }
}

/**
 * Melakukan HTTP check ke satu monitor, menyimpan ke ping_logs,
 * serta menerapkan logika Anti-False Alarm & FCM Alert.
 *
 * @param {object} monitor Baris dari tabel `monitors`
 * @param {object} options { includePreview?: boolean }
 */
async function checkSingleMonitor(monitor, options = {}) {
  const method = (monitor.method || 'GET').toUpperCase();
  const customHeaders = parseJsonField(monitor.headers_json) || {};
  const requestBody = method === 'POST' ? parseJsonField(monitor.body_json) : undefined;
  const expectedStatus = Number(monitor.expected_status) || 200;
  const expectedKeyword =
    monitor.expected_keyword && String(monitor.expected_keyword).trim().length > 0
      ? String(monitor.expected_keyword).trim()
      : null;

  const headers = {
    'User-Agent': 'NafPulse-Monitor/1.0',
    Accept: 'application/json, text/plain, text/html, */*',
    ...customHeaders,
  };

  let statusCode = null;
  let isUp = false;
  let errorMessage = null;
  let rawBodyText = '';

  const startTime = Date.now();
  const sslCheckPromise = checkSslCertificate(monitor.url);

  try {
    const response = await axios({
      url: monitor.url,
      method,
      headers,
      data: requestBody !== null ? requestBody : undefined,
      timeout: PING_TIMEOUT_MS,
      // Jangan throw error untuk HTTP 4xx/5xx agar kita bisa mencatat status_code secara akurat
      validateStatus: () => true,
      // Ambil sebagai text agar pencocokan keyword akurat baik untuk HTML maupun JSON
      transformResponse: [(data) => data],
      maxRedirects: 5,
    });

    const responseTimeMs = Date.now() - startTime;
    const sslInfo = await sslCheckPromise;
    statusCode = response.status;
    rawBodyText = stringifyResponseBody(response.data);

    const statusMatches = statusCode === expectedStatus;
    const keywordMatches = expectedKeyword ? rawBodyText.includes(expectedKeyword) : true;

    if (statusMatches && keywordMatches) {
      isUp = true;
      errorMessage = null;
    } else if (!statusMatches) {
      isUp = false;
      errorMessage = `Expected HTTP ${expectedStatus}, received HTTP ${statusCode} (${response.statusText || 'Error'})`;
    } else {
      isUp = false;
      errorMessage = `Keyword mismatch: "${expectedKeyword}" not found in response body`;
    }

    return await persistCheckAndHandleAlerts(monitor, {
      status_code: statusCode,
      response_time_ms: responseTimeMs,
      is_up: isUp,
      error_message: errorMessage,
      ssl_info: sslInfo,
      raw_preview: options.includePreview ? rawBodyText.slice(0, 1500) : undefined,
    });
  } catch (err) {
    const responseTimeMs = Date.now() - startTime;
    const sslInfo = await sslCheckPromise;

    if (err.code === 'ECONNABORTED' || (err.message && err.message.toLowerCase().includes('timeout'))) {
      errorMessage = `Timeout after ${PING_TIMEOUT_MS}ms`;
    } else if (err.code) {
      errorMessage = `${err.code}: ${err.message}`;
    } else {
      errorMessage = err.message || 'Network / Connection Error';
    }

    return await persistCheckAndHandleAlerts(monitor, {
      status_code: null,
      response_time_ms: responseTimeMs,
      is_up: false,
      error_message: errorMessage,
      ssl_info: sslInfo,
      raw_preview: options.includePreview ? '' : undefined,
    });
  }
}

/**
 * Menyimpan hasil ping ke tabel `ping_logs`, memperbarui `monitors`,
 * dan memicu FCM Alert (Anti-False Alarm 2x berturut-turut / Recovery).
 */
async function persistCheckAndHandleAlerts(monitor, result) {
  const previousStatus = monitor.last_status || 'PENDING';
  const previousFailures = Number(monitor.consecutive_failures) || 0;

  let newFailures = previousFailures;
  let newStatus = previousStatus;
  let alertTriggered = null;

  if (result.is_up) {
    newFailures = 0;
    newStatus = 'UP';

    if (previousStatus === 'DOWN') {
      alertTriggered = 'RECOVERY';
    }
  } else {
    newFailures = previousFailures + 1;

    // Anti-False Alarm: ubah ke DOWN & kirim FCM saat consecutive_failures mencapai threshold (2)
    // dan status sebelumnya belum DOWN.
    if (newFailures === FAILURE_THRESHOLD && previousStatus !== 'DOWN') {
      newStatus = 'DOWN';
      alertTriggered = 'DOWN';
    } else if (newFailures > FAILURE_THRESHOLD && previousStatus !== 'DOWN') {
      newStatus = 'DOWN';
      alertTriggered = 'DOWN';
    }
  }

  const [insertLogResult] = await pool.query(
    `INSERT INTO ping_logs (monitor_id, status_code, response_time_ms, is_up, error_message)
     VALUES (?, ?, ?, ?, ?)`,
    [
      monitor.id,
      result.status_code,
      result.response_time_ms,
      result.is_up ? 1 : 0,
      result.error_message,
    ]
  );

  const sslInfo = result.ssl_info || null;
  if (sslInfo) {
    await pool.query(
      `UPDATE monitors
       SET consecutive_failures = ?, last_status = ?, ssl_expires_at = ?, ssl_days_remaining = ?
       WHERE id = ?`,
      [newFailures, newStatus, sslInfo.ssl_expires_at, sslInfo.ssl_days_remaining, monitor.id]
    );
  } else {
    await pool.query(
      `UPDATE monitors
       SET consecutive_failures = ?, last_status = ?
       WHERE id = ?`,
      [newFailures, newStatus, monitor.id]
    );
  }

  if (alertTriggered) {
    // Kirim FCM tanpa memblokir error jika FCM gagal
    await sendMonitorAlert(alertTriggered, monitor, result);
  }

  return {
    log_id: insertLogResult.insertId,
    monitor_id: monitor.id,
    project_name: monitor.project_name,
    name: monitor.name,
    url: monitor.url,
    status_code: result.status_code,
    response_time_ms: result.response_time_ms,
    is_up: result.is_up,
    error_message: result.error_message,
    consecutive_failures: newFailures,
    last_status: newStatus,
    alert_triggered: alertTriggered,
    checked_at: new Date().toISOString(),
    ...(result.raw_preview !== undefined ? { response_preview: result.raw_preview } : {}),
  };
}

/**
 * Mengambil semua monitor aktif yang sudah jatuh tempo sesuai interval_min
 */
async function getDueMonitors() {
  const [rows] = await pool.query(
    `SELECT m.*
     FROM monitors m
     LEFT JOIN (
       SELECT monitor_id, MAX(checked_at) AS last_checked_at
       FROM ping_logs
       GROUP BY monitor_id
     ) pl ON pl.monitor_id = m.id
     WHERE m.is_active = TRUE
       AND (
         pl.last_checked_at IS NULL
         OR TIMESTAMPDIFF(SECOND, pl.last_checked_at, CURRENT_TIMESTAMP) >= (m.interval_min * 60 - 5)
       )
     ORDER BY m.id ASC`
  );
  return rows;
}

module.exports = {
  checkSingleMonitor,
  getDueMonitors,
  parseJsonField,
};
