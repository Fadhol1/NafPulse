const { pool } = require('../config/db');
const { admin, isFirebaseReady } = require('../config/firebase');

const ANDROID_CHANNEL_ID = 'nafpulse_critical_alerts';

/**
 * Mengambil semua FCM token aktif dari tabel device_tokens
 */
async function getAllDeviceTokens() {
  const [rows] = await pool.query('SELECT fcm_token FROM device_tokens');
  return rows.map((r) => r.fcm_token).filter(Boolean);
}

/**
 * Menghapus FCM token yang sudah tidak valid / uninstalled
 */
async function removeInvalidTokens(tokens) {
  if (!tokens || tokens.length === 0) return;
  try {
    await pool.query('DELETE FROM device_tokens WHERE fcm_token IN (?)', [tokens]);
    console.log(`[FCM] Cleaned up ${tokens.length} invalid/expired device token(s).`);
  } catch (err) {
    console.error('[FCM] Failed to clean invalid tokens:', err.message);
  }
}

/**
 * Mengirim Push Notification High-Priority ke seluruh perangkat Android terdaftar
 * @param {'DOWN' | 'RECOVERY'} alertType
 * @param {object} monitor
 * @param {object} checkResult
 */
async function sendMonitorAlert(alertType, monitor, checkResult) {
  if (!isFirebaseReady()) {
    console.warn(`[FCM] Skipping ${alertType} push alert for "${monitor.name}" (Firebase not configured).`);
    return { sent: 0, skipped: true };
  }

  const tokens = await getAllDeviceTokens();
  if (tokens.length === 0) {
    console.info(`[FCM] No registered Android devices to receive ${alertType} alert.`);
    return { sent: 0, skipped: false };
  }

  const isDown = alertType === 'DOWN';
  const title = isDown
    ? `🚨 [DOWN] ${monitor.project_name} - ${monitor.name}`
    : `✅ [ONLINE] ${monitor.project_name} - ${monitor.name}`;

  const body = isDown
    ? `Target tidak merespons normal (${checkResult.error_message || `HTTP ${checkResult.status_code}`}). URL: ${monitor.url}`
    : `Target kembali ONLINE (${checkResult.response_time_ms} ms, HTTP ${checkResult.status_code}).`;

  const message = {
    tokens,
    notification: {
      title,
      body,
    },
    data: {
      alert_type: alertType,
      monitor_id: String(monitor.id),
      project_name: String(monitor.project_name || ''),
      monitor_name: String(monitor.name || ''),
      url: String(monitor.url || ''),
      status_code: checkResult.status_code != null ? String(checkResult.status_code) : '',
      response_time_ms: String(checkResult.response_time_ms || 0),
      error_message: String(checkResult.error_message || ''),
      title,
      body,
      checked_at: new Date().toISOString(),
    },
    android: {
      priority: 'high',
      ttl: 3600 * 1000,
      notification: {
        channelId: ANDROID_CHANNEL_ID,
        priority: 'max',
        defaultSound: true,
        defaultVibrateTimings: true,
        visibility: 'public',
      },
    },
  };

  try {
    const response = await admin.messaging().sendEachForMulticast(message);
    const invalidTokens = [];

    response.responses.forEach((res, idx) => {
      if (!res.success && res.error) {
        const code = res.error.code;
        if (
          code === 'messaging/registration-token-not-registered' ||
          code === 'messaging/invalid-registration-token'
        ) {
          invalidTokens.push(tokens[idx]);
        } else {
          console.error(`[FCM] Error sending to token #${idx}:`, code, res.error.message);
        }
      }
    });

    if (invalidTokens.length > 0) {
      await removeInvalidTokens(invalidTokens);
    }

    console.log(
      `[FCM] ${alertType} alert dispatched for "${monitor.project_name} / ${monitor.name}" -> ${response.successCount}/${tokens.length} delivered.`
    );

    return {
      sent: response.successCount,
      failed: response.failureCount,
    };
  } catch (error) {
    console.error('[FCM] Multicast dispatch failed:', error.message);
    return { sent: 0, error: error.message };
  }
}

module.exports = {
  sendMonitorAlert,
};
