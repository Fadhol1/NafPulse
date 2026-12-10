const express = require('express');
const monitorController = require('../controllers/monitorController');
const deviceController = require('../controllers/deviceController');

const router = express.Router();

// Opsional: API Key Middleware jika API_SECRET_KEY disetel di .env
router.use((req, res, next) => {
  const configuredKey = process.env.API_SECRET_KEY;
  if (!configuredKey || configuredKey.trim() === '') {
    return next();
  }
  const clientKey = req.headers['x-api-key'];
  if (clientKey !== configuredKey) {
    return res.status(401).json({
      success: false,
      message: 'Unauthorized: Invalid or missing X-API-Key header',
    });
  }
  next();
});

// Dashboard Summary & Grouped Monitors
router.get('/dashboard', monitorController.getDashboard);

// Monitors CRUD & Manual Ping
router.get('/monitors/:id', monitorController.getMonitorById);
router.post('/monitors', monitorController.createMonitor);
router.put('/monitors/:id', monitorController.updateMonitor);
router.delete('/monitors/:id', monitorController.deleteMonitor);
router.post('/monitors/:id/ping-now', monitorController.pingMonitorNow);
router.get('/monitors/:id/logs', monitorController.getMonitorLogs);
router.delete('/monitors/:id/logs', monitorController.clearMonitorLogs);

// Global Logs Cleanup & Incidents Timeline
router.delete('/logs', monitorController.clearAllLogs);
router.get('/incidents', monitorController.getGlobalIncidents);

// Android FCM Token Registration
router.post('/devices/register', deviceController.registerDevice);

module.exports = router;
