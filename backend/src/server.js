require('dotenv').config();

const express = require('express');
const cors = require('cors');
const { verifyDatabaseConnection, ensureSchemaUpgrades } = require('./config/db');
const { initFirebase } = require('./config/firebase');
const apiRoutes = require('./routes/apiRoutes');
const { startCronWorker } = require('./workers/cronWorker');

const app = express();
const PORT = Number(process.env.PORT) || 3000;

// Middleware
app.use(cors());
app.use(express.json({ limit: '1mb' }));

// Health check endpoint (bisa juga dipantau sendiri)
app.get('/health', (req, res) => {
  res.json({
    service: 'NafPulse Backend Worker',
    status: 'ok',
    timestamp: new Date().toISOString(),
  });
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
  initFirebase();

  try {
    await verifyDatabaseConnection();
    await ensureSchemaUpgrades();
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

bootstrap();
