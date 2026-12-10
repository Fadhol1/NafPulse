const cron = require('node-cron');
const { pool } = require('../config/db');
const { getDueMonitors, checkSingleMonitor } = require('../services/pingService');

let isRunningCycle = false;

async function pruneOldPingLogs() {
  const retentionDays = Number(process.env.LOG_RETENTION_DAYS ?? 14);
  if (!Number.isFinite(retentionDays) || retentionDays <= 0) {
    return;
  }

  try {
    const [result] = await pool.query(
      `DELETE FROM ping_logs
       WHERE checked_at < (CURRENT_TIMESTAMP - INTERVAL ? DAY)`,
      [retentionDays]
    );
    if (result.affectedRows > 0) {
      console.log(
        `[CRON] Auto-cleanup removed ${result.affectedRows} ping log(s) older than ${retentionDays} day(s).`
      );
    }
  } catch (error) {
    console.error('[CRON] Auto-cleanup ping logs failed:', error.message);
  }
}

async function runMonitoringCycle() {
  if (isRunningCycle) {
    console.warn('[CRON] Previous monitoring cycle is still in progress. Skipping overlapping tick.');
    return { checked: 0, skipped: true };
  }

  isRunningCycle = true;
  let checkedCount = 0;
  try {
    const dueMonitors = await getDueMonitors();
    if (dueMonitors.length === 0) {
      return { checked: 0, skipped: false };
    }

    checkedCount = dueMonitors.length;
    console.log(`[CRON] Checking ${dueMonitors.length} due monitor(s)...`);

    // Jalankan secara paralel terkontrol (concurrency batch 10) agar cepat namun aman untuk koneksi DB/network
    const CONCURRENCY_LIMIT = 10;
    for (let i = 0; i < dueMonitors.length; i += CONCURRENCY_LIMIT) {
      const batch = dueMonitors.slice(i, i + CONCURRENCY_LIMIT);
      await Promise.allSettled(
        batch.map(async (monitor) => {
          const res = await checkSingleMonitor(monitor);
          const badge = res.is_up ? 'UP' : 'DOWN/FAIL';
          console.log(
            `[PING] [${badge}] ${monitor.project_name} / ${monitor.name} -> ${res.status_code || 'ERR'} (${res.response_time_ms}ms)`
          );
        })
      );
    }
    return { checked: checkedCount, skipped: false };
  } catch (error) {
    console.error('[CRON] Monitoring cycle encountered an error:', error.message);
    throw error;
  } finally {
    isRunningCycle = false;
  }
}

function startCronWorker() {
  const schedule = process.env.CRON_SCHEDULE || '* * * * *';

  if (!cron.validate(schedule)) {
    console.error(`[CRON] Invalid CRON_SCHEDULE "${schedule}". Falling back to "* * * * *".`);
  }

  const effectiveSchedule = cron.validate(schedule) ? schedule : '* * * * *';

  const task = cron.schedule(effectiveSchedule, () => {
    runMonitoringCycle();
  });

  // Auto-cleanup log harian pada jam 03:00
  const retentionDays = Number(process.env.LOG_RETENTION_DAYS ?? 14);
  if (Number.isFinite(retentionDays) && retentionDays > 0) {
    cron.schedule('0 3 * * *', () => {
      pruneOldPingLogs();
    });
    console.log(`[CRON] Auto-cleanup ping_logs enabled (retention: ${retentionDays} days, daily at 03:00).`);
  }

  console.log(`[CRON] Background Uptime Worker scheduled ("${effectiveSchedule}").`);
  return task;
}

module.exports = {
  startCronWorker,
  runMonitoringCycle,
  pruneOldPingLogs,
};
