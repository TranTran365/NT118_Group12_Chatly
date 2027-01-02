'use strict';

const { test } = require('node:test');
const assert = require('node:assert/strict');
const crypto = require('node:crypto');
const jwt = require('jsonwebtoken');
const { createBroker, createZegoToken, seal, open, verifyFirebaseIdToken,
  REQUEST_AAD, RESPONSE_AAD } = require('./server.cjs');

const demoSecret = '0123456789abcdef0123456789abcdef';
const project = 'demo-chatly';

test('Token04 carries the requested user and expiry in the documented encrypted envelope', () => {
  const now = 1700000000;
  const result = createZegoToken(12345, 'alice_1', demoSecret, 3600, now);
  assert.equal(result.token.slice(0, 2), '04');
  const bytes = Buffer.from(result.token.slice(2), 'base64');
  assert.equal(Number(bytes.readBigInt64BE(0)), now + 3600);
  const ivSize = bytes.readUInt16BE(8);
  const iv = bytes.subarray(10, 10 + ivSize);
  const dataSize = bytes.readUInt16BE(10 + ivSize);
  const data = bytes.subarray(12 + ivSize);
  assert.equal(dataSize, data.length);
  const decipher = crypto.createDecipheriv('aes-256-cbc', Buffer.from(demoSecret), iv);
  const decoded = JSON.parse(Buffer.concat([decipher.update(data), decipher.final()]).toString());
  assert.equal(decoded.app_id, 12345);
  assert.equal(decoded.user_id, 'alice_1');
  assert.equal(decoded.expire, now + 3600);
  assert.equal(decoded.payload, '');
  assert.throws(() => createZegoToken(0, 'alice', demoSecret));
  assert.throws(() => createZegoToken(12345, 'bad/id', demoSecret));
  assert.throws(() => createZegoToken(12345, 'alice', 'too-short'));
});

test('encrypted requests reject changes, wrong pairing keys and the wrong direction', () => {
  const fixture = 'AAECAwQFBgcICQoL8+leN3OO7p6nWmjHnmu/eDgVhf7a8ODbpqWQbv9af02RzAPdw2w9QIRG111fIjDMuA==';
  assert.equal(open(Buffer.alloc(32), fixture, REQUEST_AAD).message, 'chatly-demo-interop');
  const key = crypto.randomBytes(32);
  const box = seal(key, { idToken: 'private', requestId: 'test' }, REQUEST_AAD);
  assert.equal(open(key, box, REQUEST_AAD).idToken, 'private');
  const modified = Buffer.from(box, 'base64');
  modified[15] ^= 1;
  assert.throws(() => open(key, modified.toString('base64'), REQUEST_AAD));
  assert.throws(() => open(crypto.randomBytes(32), box, REQUEST_AAD));
  assert.throws(() => open(key, box, RESPONSE_AAD));
});

test('Firebase identity verification requires the correct signature, project and fresh claims', async () => {
  const { publicKey, privateKey } = crypto.generateKeyPairSync('rsa', { modulusLength: 2048 });
  const cert = publicKey.export({ type: 'spki', format: 'pem' });
  const issuer = `https://securetoken.google.com/${project}`;
  const now = Math.floor(Date.now() / 1000);
  const sign = (body, options = {}) => jwt.sign({ sub: 'alice', auth_time: now - 2, ...body }, privateKey,
    { algorithm: 'RS256', keyid: 'key1', audience: project, issuer, expiresIn: 3600, ...options });
  const findCert = async (kid) => kid === 'key1' ? cert : undefined;
  assert.equal(await verifyFirebaseIdToken(sign({}), project, findCert, now), 'alice');
  await assert.rejects(verifyFirebaseIdToken(sign({}, { audience: 'another-project' }), project, findCert, now));
  await assert.rejects(verifyFirebaseIdToken(sign({}, { issuer: 'https://wrong.example' }), project, findCert, now));
  await assert.rejects(verifyFirebaseIdToken(sign({ auth_time: now + 60 }), project, findCert, now));
  await assert.rejects(verifyFirebaseIdToken(sign({ sub: 'bad/id' }), project, findCert, now));
  await assert.rejects(verifyFirebaseIdToken(sign({}, { keyid: 'unknown' }), project, findCert, now));
  await assert.rejects(verifyFirebaseIdToken(sign({ iat: now - 7200 }, { expiresIn: 3600 }), project, findCert, now));
  const { privateKey: attackerKey } = crypto.generateKeyPairSync('rsa', { modulusLength: 2048 });
  const forged = jwt.sign({ sub: 'alice', auth_time: now - 2 }, attackerKey,
    { algorithm: 'RS256', keyid: 'key1', audience: project, issuer, expiresIn: 3600 });
  await assert.rejects(verifyFirebaseIdToken(forged, project, findCert, now));
});

test('broker issues encrypted, user-bound tokens only for allowed authenticated users', async (t) => {
  const pairKey = crypto.randomBytes(32);
  const server = createBroker({ appId: 12345, secret: demoSecret, projectId: project,
    pairKey, allowedUids: ['alice', 'bob'], verifyIdentity: async (idToken) => {
      if (idToken === 'alice-firebase') return 'alice';
      if (idToken === 'outsider-firebase') return 'outsider';
      throw new Error('invalid');
    } });
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  t.after(() => new Promise((resolve) => server.close(resolve)));
  const url = `http://127.0.0.1:${server.address().port}/v1/token`;
  const makeRequest = (idToken, key = pairKey) => ({ box: seal(key, {
    idToken, requestId: crypto.randomBytes(16).toString('hex'), timestamp: Math.floor(Date.now() / 1000),
  }, REQUEST_AAD) });
  const post = (body, headers = {}) => fetch(url, { method: 'POST',
    headers: { 'content-type': 'application/json', ...headers }, body: JSON.stringify(body) });

  const request = makeRequest('alice-firebase');
  const response = await post(request);
  assert.equal(response.status, 200);
  assert.equal(response.headers.get('cache-control'), 'no-store');
  const wire = await response.json();
  assert.equal(JSON.stringify(wire).includes('alice'), false);
  const payload = open(pairKey, wire.box, RESPONSE_AAD);
  assert.equal(payload.userId, 'alice');
  assert.equal(payload.appId, 12345);
  assert.equal(payload.requestId, open(pairKey, request.box, REQUEST_AAD).requestId);
  assert.ok(payload.token.startsWith('04'));
  assert.equal((await post(request)).status, 409);
  assert.equal((await post(makeRequest('outsider-firebase'))).status, 403);
  assert.equal((await post(makeRequest('bad'))).status, 401);
  assert.equal((await post(makeRequest('alice-firebase', crypto.randomBytes(32)))).status, 400);
  assert.equal((await post(makeRequest('alice-firebase'), { origin: 'https://example.com' })).status, 404);
});

test('an empty allowlist accepts any verified Firebase identity on a paired device', async (t) => {
  const key = crypto.randomBytes(32);
  const server = createBroker({ appId: 12345, secret: demoSecret, projectId: project, pairKey: key,
    allowedUids: [], verifyIdentity: async () => 'alice' });
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  t.after(() => new Promise((resolve) => server.close(resolve)));
  const request = { box: seal(key, { idToken: 'valid', requestId: crypto.randomBytes(16).toString('hex'),
    timestamp: Math.floor(Date.now() / 1000) }, REQUEST_AAD) };
  const result = await fetch(`http://127.0.0.1:${server.address().port}/v1/token`, {
    method: 'POST', headers: { 'content-type': 'application/json' }, body: JSON.stringify(request),
  });
  assert.equal(result.status, 200);
  assert.equal(open(key, (await result.json()).box, RESPONSE_AAD).userId, 'alice');
});
