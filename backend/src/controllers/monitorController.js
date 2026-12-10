const { pool } = require('../config/db');
const { checkSingleMonitor, parseJsonField } = require('../services/pingService');

/**
 * Menormalkan input JSON (bisa berupa object, string JSON valid, atau kosong/null)
 * Mengembalikan string JSON valid untuk disimpan ke kolom JSON MySQL/TiDB, atau null.
 */
function normalizeJsonInput(raw, fieldName) {
  if (raw === undefined || raw === null || raw === '') {
    return null;
  }
  if (typeof raw === 'object') {
    return JSON.stringify(raw);
  }
  if (typeof raw === 'string') {
    const trimmed = raw.trim();
    if (!trimmed) return null;
    try {
      const parsed = JSON.parse(trimmed);
      if (typeof parsed !== 'object' || parsed === null) {
        throw new Error(`${fieldName} harus berupa JSON object valid`);
      }
      return JSON.stringify(parsed);
    } catch (err) {
      const validationError = new Error(`Format JSON tidak valid pada ${fieldName}: ${err.message}`);
      validationError.statusCode = 400;
      throw validationError;
    }
  }
  return null;
}

/**
 * Mengubah baris monitor dari DB agar tipe boolean/number/JSON string konsisten untuk Android Gson
 */
function formatMonitorRow(row) {
  const parsedHeaders = parseJsonField(row.headers_json);
  const parsedBody = parseJsonField(row.body_json);

  return {
    id: Number(row.id),
    project_name: row.project_name,
    name: row.name,
    url: row.url,
    method: row.method || 'GET',
    headers_json: parsedHeaders ? JSON.stringify(parsedHeaders, null, 2) : null,
    body_json: parsedBody ? JSON.stringify(parsedBody, null, 2) : null,
    expected_status: Number(row.expected_status ?? 200),
    expected_keyword: row.expected_keyword || null,
    interval_min: Number(row.interval_min ?? 5),
    consecutive_failures: Number(row.consecutive_failures ?? 0),
    last_status: row.last_status || 'PENDING',
    is_active: Boolean(row.is_active),
    ssl_expires_at: row.ssl_expires_at || null,
    ssl_days_remaining:
      row.ssl_days_remaining != null ? Number(row.ssl_days_remaining) : null,
    created_at: row.created_at,
    last_latency_ms: row.last_latency_ms != null ? Number(row.last_latency_ms) : null,
    last_status_code: row.last_status_code != null ? Number(row.last_status_code) : null,
    last_checked_at: row.last_checked_at || null,
    uptime_24h:
      row.uptime_24h != null ? Number(Number(row.uptime_24h).toFixed(2)) : 100.0,
  };
}

/**
 * Query semua monitor beserta latensi terakhir & persentase uptime 24 jam
 */
async function fetchEnrichedMonitors(filterId = null) {
  const params = [];
  let whereClause = '';
  if (filterId !== null) {
    whereClause = 'WHERE m.id = ?';
    params.push(filterId);
  }

  const [rows] = await pool.query(
    `SELECT
       m.*,
       latest.response_time_ms AS last_latency_ms,
       latest.status_code AS last_status_code,
       latest.checked_at AS last_checked_at,
       stats24.uptime_24h
     FROM monitors m
     LEFT JOIN (
       SELECT pl1.monitor_id, pl1.response_time_ms, pl1.status_code, pl1.checked_at
       FROM ping_logs pl1
       INNER JOIN (
         SELECT monitor_id, MAX(id) AS max_id
         FROM ping_logs
         GROUP BY monitor_id
       ) pl2 ON pl1.id = pl2.max_id
     ) latest ON latest.monitor_id = m.id
     LEFT JOIN (
       SELECT
         monitor_id,
         (SUM(CASE WHEN is_up = 1 THEN 1 ELSE 0 END) * 100.0 / COUNT(*)) AS uptime_24h
       FROM ping_logs
       WHERE checked_at >= (CURRENT_TIMESTAMP - INTERVAL 24 HOUR)
       GROUP BY monitor_id
     ) stats24 ON stats24.monitor_id = m.id
     ${whereClause}
     ORDER BY m.project_name ASC, m.name ASC`,
    params
  );

  return rows.map(formatMonitorRow);
}

/**
 * GET /api/dashboard
 * Ringkasan global + daftar monitor dikelompokkan berdasarkan project_name
 */
async function getDashboard(req, res, next) {
  try {
    const monitors = await fetchEnrichedMonitors();

    const totalMonitors = monitors.length;
    const activeMonitors = monitors.filter((m) => m.is_active).length;
    const upCount = monitors.filter((m) => m.is_active && m.last_status === 'UP').length;
    const downCount = monitors.filter((m) => m.is_active && m.last_status === 'DOWN').length;
    const pendingCount = monitors.filter((m) => m.is_active && m.last_status === 'PENDING').length;
    const sslWarningCount = monitors.filter(
      (m) => m.is_active && m.ssl_days_remaining !== null && m.ssl_days_remaining <= 14
    ).length;

    const monitorsWithLatency = monitors.filter(
      (m) => m.is_active && m.last_latency_ms !== null && m.last_latency_ms > 0
    );
    const avgResponseTimeMs =
      monitorsWithLatency.length > 0
        ? Math.round(
            monitorsWithLatency.reduce((acc, m) => acc + m.last_latency_ms, 0) /
              monitorsWithLatency.length
          )
        : 0;

    let globalStatus = 'HEALTHY';
    let globalMessage = 'Semua Sistem Normal';

    if (totalMonitors === 0) {
      globalStatus = 'EMPTY';
      globalMessage = 'Belum Ada Target Monitor';
    } else if (downCount > 0) {
      globalStatus = 'DEGRADED';
      globalMessage = `${downCount} Layanan Bermasalah`;
    } else if (upCount === 0 && pendingCount > 0) {
      globalStatus = 'PENDING';
      globalMessage = 'Menunggu Pengecekan Pertama';
    }

    // Kelompokkan per project_name
    const projectMap = new Map();
    for (const monitor of monitors) {
      const key = monitor.project_name || 'Uncategorized';
      if (!projectMap.has(key)) {
        projectMap.set(key, {
          project_name: key,
          up_count: 0,
          down_count: 0,
          total_count: 0,
          monitors: [],
        });
      }
      const group = projectMap.get(key);
      group.total_count += 1;
      if (monitor.is_active && monitor.last_status === 'UP') group.up_count += 1;
      if (monitor.is_active && monitor.last_status === 'DOWN') group.down_count += 1;
      group.monitors.push(monitor);
    }

    res.json({
      success: true,
      summary: {
        total_monitors: totalMonitors,
        active_monitors: activeMonitors,
        up_count: upCount,
        down_count: downCount,
        pending_count: pendingCount,
        ssl_warning_count: sslWarningCount,
        avg_response_time_ms: avgResponseTimeMs,
        global_status: globalStatus,
        global_message: globalMessage,
      },
      projects: Array.from(projectMap.values()),
    });
  } catch (err) {
    next(err);
  }
}

/**
 * GET /api/monitors/:id
 * Ambil detail satu monitor
 */
async function getMonitorById(req, res, next) {
  try {
    const id = Number(req.params.id);
    const monitors = await fetchEnrichedMonitors(id);
    if (monitors.length === 0) {
      return res.status(404).json({ success: false, message: 'Monitor tidak ditemukan' });
    }
    res.json({ success: true, monitor: monitors[0] });
  } catch (err) {
    next(err);
  }
}

/**
 * POST /api/monitors
 * Tambah target monitor baru
 */
async function createMonitor(req, res, next) {
  try {
    const {
      project_name,
      name,
      url,
      method = 'GET',
      headers_json = null,
      body_json = null,
      expected_status = 200,
      expected_keyword = null,
      interval_min = 5,
      is_active = true,
    } = req.body;

    if (!project_name || !String(project_name).trim()) {
      return res.status(400).json({ success: false, message: 'project_name wajib diisi' });
    }
    if (!name || !String(name).trim()) {
      return res.status(400).json({ success: false, message: 'name wajib diisi' });
    }
    if (!url || !/^https?:\/\/.+/i.test(String(url).trim())) {
      return res
        .status(400)
        .json({ success: false, message: 'URL wajib valid dan diawali http:// atau https://' });
    }

    const upperMethod = String(method).toUpperCase();
    if (!['GET', 'POST'].includes(upperMethod)) {
      return res.status(400).json({ success: false, message: 'Method harus GET atau POST' });
    }

    const normalizedHeaders = normalizeJsonInput(headers_json, 'headers_json');
    const normalizedBody = normalizeJsonInput(body_json, 'body_json');
    const parsedExpectedStatus = Number(expected_status) || 200;
    const parsedInterval = Math.max(1, Number(interval_min) || 5);
    const cleanedKeyword =
      expected_keyword && String(expected_keyword).trim().length > 0
        ? String(expected_keyword).trim()
        : null;

    const [insertRes] = await pool.query(
      `INSERT INTO monitors
       (project_name, name, url, method, headers_json, body_json, expected_status, expected_keyword, interval_min, is_active)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
      [
        String(project_name).trim(),
        String(name).trim(),
        String(url).trim(),
        upperMethod,
        normalizedHeaders,
        normalizedBody,
        parsedExpectedStatus,
        cleanedKeyword,
        parsedInterval,
        is_active ? 1 : 0,
      ]
    );

    const newId = insertRes.insertId;

    // Lakukan initial check bila aktif agar status langsung terisi di Dashboard
    if (is_active) {
      const [rawRows] = await pool.query('SELECT * FROM monitors WHERE id = ?', [newId]);
      if (rawRows.length > 0) {
        try {
          await checkSingleMonitor(rawRows[0]);
        } catch (pingErr) {
          console.warn('[API] Initial ping check failed on monitor creation:', pingErr.message);
        }
      }
    }

    const [createdMonitor] = await fetchEnrichedMonitors(newId);

    res.status(201).json({
      success: true,
      message: 'Target monitor berhasil ditambahkan',
      monitor: createdMonitor,
    });
  } catch (err) {
    next(err);
  }
}

/**
 * PUT /api/monitors/:id
 * Edit target monitor atau toggle is_active
 */
async function updateMonitor(req, res, next) {
  try {
    const id = Number(req.params.id);
    const [existingRows] = await pool.query('SELECT * FROM monitors WHERE id = ?', [id]);
    if (existingRows.length === 0) {
      return res.status(404).json({ success: false, message: 'Monitor tidak ditemukan' });
    }

    const existing = existingRows[0];
    const body = req.body;

    const projectName =
      body.project_name !== undefined ? String(body.project_name).trim() : existing.project_name;
    const name = body.name !== undefined ? String(body.name).trim() : existing.name;
    const url = body.url !== undefined ? String(body.url).trim() : existing.url;
    const method =
      body.method !== undefined ? String(body.method).toUpperCase() : existing.method;

    if (!projectName || !name) {
      return res
        .status(400)
        .json({ success: false, message: 'project_name dan name tidak boleh kosong' });
    }
    if (!/^https?:\/\/.+/i.test(url)) {
      return res
        .status(400)
        .json({ success: false, message: 'URL wajib diawali http:// atau https://' });
    }
    if (!['GET', 'POST'].includes(method)) {
      return res.status(400).json({ success: false, message: 'Method harus GET atau POST' });
    }

    const headersJson =
      body.headers_json !== undefined
        ? normalizeJsonInput(body.headers_json, 'headers_json')
        : existing.headers_json
        ? typeof existing.headers_json === 'string'
          ? existing.headers_json
          : JSON.stringify(existing.headers_json)
        : null;

    const bodyJson =
      body.body_json !== undefined
        ? normalizeJsonInput(body.body_json, 'body_json')
        : existing.body_json
        ? typeof existing.body_json === 'string'
          ? existing.body_json
          : JSON.stringify(existing.body_json)
        : null;

    const expectedStatus =
      body.expected_status !== undefined
        ? Number(body.expected_status) || 200
        : existing.expected_status;

    const expectedKeyword =
      body.expected_keyword !== undefined
        ? body.expected_keyword && String(body.expected_keyword).trim().length > 0
          ? String(body.expected_keyword).trim()
          : null
        : existing.expected_keyword;

    const intervalMin =
      body.interval_min !== undefined
        ? Math.max(1, Number(body.interval_min) || 5)
        : existing.interval_min;

    const isActive =
      body.is_active !== undefined ? Boolean(body.is_active) : Boolean(existing.is_active);

    await pool.query(
      `UPDATE monitors
       SET project_name = ?,
           name = ?,
           url = ?,
           method = ?,
           headers_json = ?,
           body_json = ?,
           expected_status = ?,
           expected_keyword = ?,
           interval_min = ?,
           is_active = ?
       WHERE id = ?`,
      [
        projectName,
        name,
        url,
        method,
        headersJson,
        bodyJson,
        expectedStatus,
        expectedKeyword,
        intervalMin,
        isActive ? 1 : 0,
        id,
      ]
    );

    const [updatedMonitor] = await fetchEnrichedMonitors(id);
    res.json({
      success: true,
      message: 'Monitor berhasil diperbarui',
      monitor: updatedMonitor,
    });
  } catch (err) {
    next(err);
  }
}

/**
 * DELETE /api/monitors/:id
 * Hapus monitor beserta ping_logs (ON DELETE CASCADE)
 */
async function deleteMonitor(req, res, next) {
  try {
    const id = Number(req.params.id);
    const [result] = await pool.query('DELETE FROM monitors WHERE id = ?', [id]);
    if (result.affectedRows === 0) {
      return res.status(404).json({ success: false, message: 'Monitor tidak ditemukan' });
    }
    res.json({
      success: true,
      message: 'Monitor berhasil dihapus',
    });
  } catch (err) {
    next(err);
  }
}

/**
 * POST /api/monitors/:id/ping-now
 * Trigger pengecekan manual detik itu juga & kembalikan hasil + preview response
 */
async function pingMonitorNow(req, res, next) {
  try {
    const id = Number(req.params.id);
    const [rows] = await pool.query('SELECT * FROM monitors WHERE id = ?', [id]);
    if (rows.length === 0) {
      return res.status(404).json({ success: false, message: 'Monitor tidak ditemukan' });
    }

    const result = await checkSingleMonitor(rows[0], { includePreview: true });
    const [updatedMonitor] = await fetchEnrichedMonitors(id);

    res.json({
      success: true,
      result,
      monitor: updatedMonitor,
    });
  } catch (err) {
    next(err);
  }
}

/**
 * GET /api/monitors/:id/logs
 * Ambil 50 log terakhir untuk grafik latensi & riwayat error Android
 */
async function getMonitorLogs(req, res, next) {
  try {
    const id = Number(req.params.id);
    const limit = Math.min(100, Math.max(1, Number(req.query.limit) || 50));

    const monitors = await fetchEnrichedMonitors(id);
    if (monitors.length === 0) {
      return res.status(404).json({ success: false, message: 'Monitor tidak ditemukan' });
    }

    const [logRows] = await pool.query(
      `SELECT id, monitor_id, status_code, response_time_ms, is_up, error_message, checked_at
       FROM ping_logs
       WHERE monitor_id = ?
       ORDER BY checked_at DESC, id DESC
       LIMIT ?`,
      [id, limit]
    );

    const logs = logRows.map((row) => ({
      id: Number(row.id),
      monitor_id: Number(row.monitor_id),
      status_code: row.status_code != null ? Number(row.status_code) : null,
      response_time_ms: Number(row.response_time_ms ?? 0),
      is_up: Boolean(row.is_up),
      error_message: row.error_message || null,
      checked_at: row.checked_at,
    }));

    res.json({
      success: true,
      monitor: monitors[0],
      logs,
    });
  } catch (err) {
    next(err);
  }
}

/**
 * DELETE /api/monitors/:id/logs
 * Hapus histori log untuk satu monitor (opsional query ?older_than_days=N)
 */
async function clearMonitorLogs(req, res, next) {
  try {
    const id = Number(req.params.id);
    const olderThanDays = Number(req.query.older_than_days) || 0;

    const [existing] = await pool.query('SELECT id FROM monitors WHERE id = ?', [id]);
    if (existing.length === 0) {
      return res.status(404).json({ success: false, message: 'Monitor tidak ditemukan' });
    }

    let result;
    if (olderThanDays > 0) {
      [result] = await pool.query(
        `DELETE FROM ping_logs
         WHERE monitor_id = ?
           AND checked_at < (CURRENT_TIMESTAMP - INTERVAL ? DAY)`,
        [id, olderThanDays]
      );
    } else {
      [result] = await pool.query('DELETE FROM ping_logs WHERE monitor_id = ?', [id]);
    }

    res.json({
      success: true,
      deleted_count: result.affectedRows,
      message:
        olderThanDays > 0
          ? `${result.affectedRows} log lebih dari ${olderThanDays} hari berhasil dihapus`
          : `${result.affectedRows} histori log berhasil dihapus`,
    });
  } catch (err) {
    next(err);
  }
}

/**
 * DELETE /api/logs
 * Hapus histori log global dari semua monitor (opsional query ?older_than_days=N)
 */
async function clearAllLogs(req, res, next) {
  try {
    const olderThanDays = Number(req.query.older_than_days) || 0;

    let result;
    if (olderThanDays > 0) {
      [result] = await pool.query(
        `DELETE FROM ping_logs
         WHERE checked_at < (CURRENT_TIMESTAMP - INTERVAL ? DAY)`,
        [olderThanDays]
      );
    } else {
      [result] = await pool.query('DELETE FROM ping_logs');
    }

    res.json({
      success: true,
      deleted_count: result.affectedRows,
      message:
        olderThanDays > 0
          ? `${result.affectedRows} log lebih dari ${olderThanDays} hari berhasil dibersihkan`
          : `Semua ${result.affectedRows} histori log berhasil dibersihkan`,
    });
  } catch (err) {
    next(err);
  }
}

/**
 * GET /api/incidents
 * Riwayat downtime / error global dari seluruh monitor
 */
async function getGlobalIncidents(req, res, next) {
  try {
    const limit = Math.min(200, Math.max(1, Number(req.query.limit) || 50));

    const [rows] = await pool.query(
      `SELECT
         pl.id,
         pl.monitor_id,
         m.project_name,
         m.name AS monitor_name,
         m.url,
         m.method,
         m.last_status AS monitor_last_status,
         pl.status_code,
         pl.response_time_ms,
         pl.error_message,
         pl.checked_at
       FROM ping_logs pl
       INNER JOIN monitors m ON m.id = pl.monitor_id
       WHERE pl.is_up = 0
       ORDER BY pl.checked_at DESC, pl.id DESC
       LIMIT ?`,
      [limit]
    );

    const [countRows] = await pool.query(
      `SELECT COUNT(*) AS total_24h
       FROM ping_logs
       WHERE is_up = 0
         AND checked_at >= (CURRENT_TIMESTAMP - INTERVAL 24 HOUR)`
    );

    const [downRows] = await pool.query(
      `SELECT COUNT(*) AS active_down_count
       FROM monitors
       WHERE is_active = 1 AND last_status = 'DOWN'`
    );

    const incidents = rows.map((row) => ({
      id: Number(row.id),
      monitor_id: Number(row.monitor_id),
      project_name: row.project_name,
      monitor_name: row.monitor_name,
      url: row.url,
      method: row.method || 'GET',
      monitor_last_status: row.monitor_last_status || 'PENDING',
      status_code: row.status_code != null ? Number(row.status_code) : null,
      response_time_ms: Number(row.response_time_ms ?? 0),
      error_message: row.error_message || 'Unknown error',
      checked_at: row.checked_at,
    }));

    res.json({
      success: true,
      total_24h: Number(countRows[0]?.total_24h ?? 0),
      active_down_count: Number(downRows[0]?.active_down_count ?? 0),
      incidents,
    });
  } catch (err) {
    next(err);
  }
}

module.exports = {
  getDashboard,
  getMonitorById,
  createMonitor,
  updateMonitor,
  deleteMonitor,
  pingMonitorNow,
  getMonitorLogs,
  clearMonitorLogs,
  clearAllLogs,
  getGlobalIncidents,
};
