const { pool } = require('../config/db');

/**
 * POST /api/devices/register
 * Simpan atau perbarui fcm_token dari perangkat Android
 */
async function registerDevice(req, res, next) {
  try {
    const { fcm_token } = req.body;

    if (!fcm_token || typeof fcm_token !== 'string' || fcm_token.trim().length < 10) {
      return res.status(400).json({
        success: false,
        message: 'fcm_token tidak valid atau kosong',
      });
    }

    const cleanedToken = fcm_token.trim();

    await pool.query(
      `INSERT INTO device_tokens (fcm_token)
       VALUES (?)
       ON DUPLICATE KEY UPDATE updated_at = CURRENT_TIMESTAMP`,
      [cleanedToken]
    );

    res.json({
      success: true,
      message: 'Device FCM token berhasil didaftarkan',
    });
  } catch (err) {
    next(err);
  }
}

module.exports = {
  registerDevice,
};
