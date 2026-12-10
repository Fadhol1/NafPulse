const tls = require('tls');

/**
 * Memeriksa masa berlaku sertifikat SSL/TLS untuk URL HTTPS.
 * Mengembalikan { ssl_expires_at: Date, ssl_days_remaining: number } atau null jika bukan HTTPS / gagal.
 */
function checkSslCertificate(urlString, timeoutMs = 5000) {
  return new Promise((resolve) => {
    if (!urlString || !/^https:\/\//i.test(urlString)) {
      return resolve(null);
    }

    let parsedUrl;
    try {
      parsedUrl = new URL(urlString);
    } catch {
      return resolve(null);
    }

    const hostname = parsedUrl.hostname;
    const port = Number(parsedUrl.port) || 443;
    let settled = false;

    const finish = (value) => {
      if (!settled) {
        settled = true;
        resolve(value);
      }
    };

    try {
      const socket = tls.connect(
        {
          host: hostname,
          port,
          servername: hostname,
          rejectUnauthorized: false,
          timeout: timeoutMs,
        },
        () => {
          try {
            const cert = socket.getPeerCertificate();
            if (cert && cert.valid_to) {
              const expiresAt = new Date(cert.valid_to);
              if (!Number.isNaN(expiresAt.getTime())) {
                const diffMs = expiresAt.getTime() - Date.now();
                const daysRemaining = Math.floor(diffMs / (1000 * 60 * 60 * 24));
                socket.end();
                return finish({
                  ssl_expires_at: expiresAt,
                  ssl_days_remaining: daysRemaining,
                });
              }
            }
          } catch {
            // Abaikan error parsing cert
          }
          socket.end();
          finish(null);
        }
      );

      socket.setTimeout(timeoutMs, () => {
        socket.destroy();
        finish(null);
      });

      socket.on('error', () => {
        socket.destroy();
        finish(null);
      });
    } catch {
      finish(null);
    }
  });
}

module.exports = {
  checkSslCertificate,
};
