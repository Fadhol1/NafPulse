require('dotenv').config();

const express = require('express');
const cors = require('cors');
const { verifyDatabaseConnection, ensureSchemaUpgrades } = require('./config/db');
const { initFirebase } = require('./config/firebase');
const apiRoutes = require('./routes/apiRoutes');
const { startCronWorker, runMonitoringCycle, pruneOldPingLogs } = require('./workers/cronWorker');

const app = express();
const PORT = Number(process.env.PORT) || 3000;

// Inisialisasi Firebase sekali saat cold start
initFirebase();

let schemaUpgradePromise = null;
function ensureSchemaOnce() {
  if (!schemaUpgradePromise) {
    schemaUpgradePromise = ensureSchemaUpgrades().catch((err) => {
      schemaUpgradePromise = null;
      console.warn('[DB] Lazy schema check warning:', err.message);
    });
  }
  return schemaUpgradePromise;
}

// Middleware
app.use(cors());
app.use(express.json({ limit: '1mb' }));

// Pastikan skema DB up-to-date saat serverless cold start (Vercel)
app.use(async (req, res, next) => {
  await ensureSchemaOnce();
  next();
});

// Root & Health check endpoint
app.get('/', (req, res) => {
  res.json({
    service: 'NafPulse Backend Worker',
    status: 'ok',
    mode: process.env.VERCEL ? 'serverless' : 'standalone',
    timestamp: new Date().toISOString(),
  });
});

app.get('/health', (req, res) => {
  res.json({
    service: 'NafPulse Backend Worker',
    status: 'ok',
    mode: process.env.VERCEL ? 'serverless' : 'standalone',
    timestamp: new Date().toISOString(),
  });
});

// Endpoint Cron HTTP untuk trigger dari cron-job.org / Vercel Cron
app.get('/api/cron/tick', async (req, res, next) => {
  try {
    const cronSecret = process.env.CRON_SECRET;
    if (cronSecret && cronSecret.trim() !== '') {
      const provided = req.query.secret || req.headers['x-cron-secret'];
      if (provided !== cronSecret) {
        return res.status(401).json({ success: false, message: 'Unauthorized cron trigger' });
      }
    }

    const result = await runMonitoringCycle();

    // Jalankan auto-cleanup log harian saat jam 03:00 WIB (20:00 UTC)
    const now = new Date();
    if (now.getUTCHours() === 20 && now.getUTCMinutes() < 2) {
      await pruneOldPingLogs();
    }

    res.json({
      success: true,
      ...result,
      timestamp: now.toISOString(),
    });
  } catch (err) {
    next(err);
  }
});

// Main REST API
app.use('/api', apiRoutes);

// 404 Handler
app.use((req, res) => {
  res.status(404).json({
    success: false,
    message: `Endpoint ${req.method} ${req.originalUrl} tidak ditemukan`,
  });
});

// Global Error Handler
app.use((err, req, res, next) => {
  const statusCode = err.statusCode || 500;
  console.error(`[ERROR] ${req.method} ${req.originalUrl}:`, err.message);
  res.status(statusCode).json({
    success: false,
    message: err.message || 'Terjadi kesalahan internal pada server',
  });
});

async function bootstrap() {
  try {
    await verifyDatabaseConnection();
    await ensureSchemaOnce();
  } catch (dbErr) {
    console.error(
      '[DB] Gagal terhubung ke TiDB saat startup (pastikan file .env sudah dikonfigurasi):',
      dbErr.message
    );
  }

  startCronWorker();

  app.listen(PORT, '0.0.0.0', () => {
    console.log(`=================================================`);
    console.log(`🚀 NafPulse Backend running on port ${PORT}`);
    console.log(`📡 REST API Base URL: http://0.0.0.0:${PORT}/api`);
    console.log(`=================================================`);
  });
}

// Hanya jalankan listen() & node-cron lokal jika bukan di Vercel Serverless
if (!process.env.VERCEL) {
  bootstrap();
}

module.exports = app;
