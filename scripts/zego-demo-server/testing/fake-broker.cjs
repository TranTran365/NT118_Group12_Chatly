'use strict';

// Test fixture only: it rejects real signed Firebase tokens and uses a fake ZEGOCLOUD secret.
// Never use this in the demo service or a deployed backend.
if (process.env.CHATLY_TEST_FAKE_AUTH !== 'demo-only') throw new Error('Test fixture is disabled');
const http = require('node:http');
const { open, seal, createZegoToken, REQUEST_AAD, RESPONSE_AAD } = require('../server.cjs');
const key = Buffer.alloc(32);
let count = 0;

http.createServer(async (req, res) => {
  try {
    if (req.method !== 'POST' || req.url !== '/v1/token') { res.writeHead(404).end(); return; }
    const chunks = [];
    for await (const chunk of req) chunks.push(chunk);
    const request = open(key, JSON.parse(Buffer.concat(chunks)).box, REQUEST_AAD);
    const pieces = request.idToken.split('.');
    const header = JSON.parse(Buffer.from(pieces[0], 'base64url'));
    const claims = JSON.parse(Buffer.from(pieces[1], 'base64url'));
    if (pieces.length !== 3 || pieces[2] !== '' || header.alg !== 'none' ||
        typeof claims.sub !== 'string' || !/^[A-Za-z0-9_]{1,64}$/.test(claims.sub)) {
      res.writeHead(401).end(); return;
    }
    count++;
    const issued = createZegoToken(12345, claims.sub, '0123456789abcdef0123456789abcdef', 65);
    const box = seal(key, { ...issued, appId: 12345, userId: claims.sub, requestId: request.requestId }, RESPONSE_AAD);
    res.writeHead(200, { 'content-type': 'application/json' }).end(JSON.stringify({ box }));
  } catch { res.writeHead(400).end(); }
}).listen(8765, '127.0.0.1', () => console.log('Fake-token test fixture ready.'));

http.createServer((req, res) => {
  if (req.method !== 'GET' || req.url !== '/stats') { res.writeHead(404).end(); return; }
  res.writeHead(200, { 'content-type': 'application/json' }).end(JSON.stringify({ testOnly: true, count }));
}).listen(8766, '127.0.0.1');
