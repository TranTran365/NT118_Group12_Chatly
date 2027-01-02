'use strict';

// Local debug-only broker. The ServerSecret never leaves this computer.
const http = require('node:http');
const crypto = require('node:crypto');
const fs = require('node:fs');
const jwt = require('jsonwebtoken');

const PORT = 8765;
const TOKEN_SECONDS = 3600;
const REQUEST_AAD = Buffer.from('chatly-demo-request-v1');
const RESPONSE_AAD = Buffer.from('chatly-demo-response-v1');
const CERT_URL = 'https://www.googleapis.com/robot/v1/metadata/x509/securetoken@system.gserviceaccount.com';

function seal(key, payload, aad) {
  const nonce = crypto.randomBytes(12);
  const cipher = crypto.createCipheriv('aes-256-gcm', key, nonce);
  cipher.setAAD(aad);
  const encrypted = Buffer.concat([cipher.update(Buffer.from(JSON.stringify(payload))), cipher.final()]);
  return Buffer.concat([nonce, encrypted, cipher.getAuthTag()]).toString('base64');
}

function open(key, box, aad) {
  if (typeof box !== 'string' || box.length > 30000 || !/^[A-Za-z0-9+/]+={0,2}$/.test(box)) {
    throw new Error('Invalid encrypted request');
  }
  const data = Buffer.from(box, 'base64');
  if (data.length < 29 || data.toString('base64') !== box) throw new Error('Invalid encrypted request');
  const decipher = crypto.createDecipheriv('aes-256-gcm', key, data.subarray(0, 12));
  decipher.setAAD(aad);
  decipher.setAuthTag(data.subarray(data.length - 16));
  const plaintext = Buffer.concat([decipher.update(data.subarray(12, -16)), decipher.final()]);
  return JSON.parse(plaintext.toString('utf8'));
}

// Token04 wire format follows the ZEGOCLOUD server-assistant Node.js protocol.
function createZegoToken(appId, userId, secret, seconds = TOKEN_SECONDS, now = Math.floor(Date.now() / 1000)) {
  if (!Number.isSafeInteger(appId) || appId <= 0 || appId > 0xffffffff ||
      typeof userId !== 'string' || !/^[A-Za-z0-9_]{1,64}$/.test(userId) ||
      typeof secret !== 'string' || Buffer.byteLength(secret, 'utf8') !== 32 ||
      !Number.isSafeInteger(seconds) || seconds < 60 || seconds > 86400) {
    throw new Error('Invalid token configuration');
  }
  const expiresAt = now + seconds;
  const claims = { app_id: appId, user_id: userId, nonce: crypto.randomBytes(4).readInt32BE(),
    ctime: now, expire: expiresAt, payload: '' };
  const iv = Buffer.from(crypto.randomBytes(8).toString('hex'), 'ascii');
  const cipher = crypto.createCipheriv('aes-256-cbc', Buffer.from(secret, 'utf8'), iv);
  const encrypted = Buffer.concat([cipher.update(JSON.stringify(claims), 'utf8'), cipher.final()]);
  const time = Buffer.alloc(8);
  time.writeBigInt64BE(BigInt(expiresAt));
  const ivLength = Buffer.alloc(2);
  ivLength.writeUInt16BE(iv.length);
  const dataLength = Buffer.alloc(2);
  dataLength.writeUInt16BE(encrypted.length);
  return { token: '04' + Buffer.concat([time, ivLength, iv, dataLength, encrypted]).toString('base64'), expiresAt };
}

function createCertificateProvider(fetchImpl = fetch) {
  let keys = {};
  let validUntil = 0;
  let refreshing;
  return async (kid) => {
    if (Date.now() >= validUntil || !keys[kid]) {
      if (!refreshing) refreshing = (async () => {
        const response = await fetchImpl(CERT_URL, { signal: AbortSignal.timeout(8000), redirect: 'error' });
        if (!response.ok) throw new Error('Firebase signing certificates unavailable');
        const result = await response.json();
        if (!result || typeof result !== 'object' || Array.isArray(result)) throw new Error('Invalid certificates');
        const match = (response.headers.get('cache-control') || '').match(/max-age=(\d+)/i);
        keys = result;
        validUntil = Date.now() + Math.min(match ? Number(match[1]) : 300, 86400) * 1000;
      })().finally(() => { refreshing = null; });
      await refreshing;
    }
    return keys[kid];
  };
}

async function verifyFirebaseIdToken(idToken, projectId, certificateFor, now = Math.floor(Date.now() / 1000)) {
  if (typeof idToken !== 'string' || idToken.length > 16000) throw new Error('Invalid identity');
  const decoded = jwt.decode(idToken, { complete: true });
  if (!decoded || decoded.header.alg !== 'RS256' || typeof decoded.header.kid !== 'string' ||
      !/^[A-Za-z0-9_-]{1,128}$/.test(decoded.header.kid)) throw new Error('Invalid identity');
  const certificate = await certificateFor(decoded.header.kid);
  if (typeof certificate !== 'string') throw new Error('Unknown signing key');
  const claims = jwt.verify(idToken, certificate, {
    algorithms: ['RS256'], audience: projectId, issuer: `https://securetoken.google.com/${projectId}`,
    clockTimestamp: now, clockTolerance: 10,
  });
  if (!claims || typeof claims.sub !== 'string' || !/^[A-Za-z0-9_]{1,64}$/.test(claims.sub) ||
      !Number.isFinite(claims.exp) || claims.exp <= now || !Number.isFinite(claims.iat) ||
      claims.iat > now + 10 || !Number.isFinite(claims.auth_time) || claims.auth_time > now + 10) {
    throw new Error('Invalid identity');
  }
  return claims.sub;
}

function json(res, status, body) {
  res.writeHead(status, { 'Content-Type': 'application/json', 'Cache-Control': 'no-store',
    'X-Content-Type-Options': 'nosniff' });
  res.end(JSON.stringify(body));
}

function createBroker({ appId, secret, projectId, allowedUids, pairKey, verifyIdentity }) {
  if (!Number.isSafeInteger(appId) || appId <= 0 || appId > 0xffffffff ||
      typeof secret !== 'string' || Buffer.byteLength(secret, 'utf8') !== 32 ||
      typeof projectId !== 'string' || !/^[a-z0-9][a-z0-9-]{1,61}$/.test(projectId) ||
      !Array.isArray(allowedUids) ||
      allowedUids.some((uid) => !/^[A-Za-z0-9_]{1,64}$/.test(uid)) ||
      !Buffer.isBuffer(pairKey) || pairKey.length !== 32) throw new Error('Invalid demo configuration');
  const allowed = new Set(allowedUids);
  const usedRequests = new Map();
  const certificateFor = createCertificateProvider();
  const verify = verifyIdentity || ((idToken) => verifyFirebaseIdToken(idToken, projectId, certificateFor));

  return http.createServer({ maxHeaderSize: 8192 }, async (req, res) => {
    if (req.method !== 'POST' || req.url !== '/v1/token' || req.headers.origin) {
      req.resume();
      return json(res, 404, { error: 'not_found' });
    }
    const chunks = [];
    let length = 0;
    try {
      for await (const chunk of req) {
        length += chunk.length;
        if (length > 30000) return json(res, 413, { error: 'request_too_large' });
        chunks.push(chunk);
      }
      const input = JSON.parse(Buffer.concat(chunks).toString('utf8'));
      const payload = open(pairKey, input.box, REQUEST_AAD);
      const now = Math.floor(Date.now() / 1000);
      if (!payload || typeof payload.requestId !== 'string' || !/^[a-f0-9]{32}$/.test(payload.requestId) ||
          !Number.isSafeInteger(payload.timestamp) || Math.abs(now - payload.timestamp) > 300) {
        return json(res, 400, { error: 'invalid_request' });
      }
      for (const [id, expires] of usedRequests) if (expires <= now) usedRequests.delete(id);
      if (usedRequests.has(payload.requestId) || usedRequests.size >= 2048) {
        return json(res, 409, { error: 'request_reused' });
      }
      usedRequests.set(payload.requestId, now + 600);
      let uid;
      try { uid = await verify(payload.idToken); } catch { return json(res, 401, { error: 'invalid_identity' }); }
      if (allowed.size > 0 && !allowed.has(uid)) return json(res, 403, { error: 'user_not_allowed' });
      const generated = createZegoToken(appId, uid, secret);
      const response = { requestId: payload.requestId, userId: uid, appId, ...generated };
      return json(res, 200, { box: seal(pairKey, response, RESPONSE_AAD) });
    } catch {
      return json(res, 400, { error: 'invalid_request' });
    }
  });
}

if (require.main === module) {
  try {
    // Windows PowerShell 5.1 writes a UTF-8 BOM with Set-Content -Encoding UTF8.
    const config = JSON.parse(fs.readFileSync(process.env.CHATLY_DEMO_CALL_CONFIG, 'utf8').replace(/^\uFEFF/, ''));
    const secret = process.env.CHATLY_ZEGO_SERVER_SECRET;
    const pairHex = process.env.CHATLY_DEMO_PAIR_KEY || '';
    if (!/^[a-f0-9]{64}$/.test(pairHex)) throw new Error('Invalid pairing key');
    const server = createBroker({ ...config, secret, pairKey: Buffer.from(pairHex, 'hex') });
    server.on('error', () => { console.error('Cannot start local demo call service. Check whether port 8765 is in use.'); process.exitCode = 1; });
    server.listen(PORT, '127.0.0.1', () => console.log('Chatly demo call service ready on 127.0.0.1:8765. Press Ctrl+C to stop.'));
  } catch {
    console.error('Demo call configuration is missing or invalid. Run the setup script again.');
    process.exitCode = 1;
  }
}

module.exports = { createBroker, createZegoToken, seal, open, verifyFirebaseIdToken, REQUEST_AAD, RESPONSE_AAD };
