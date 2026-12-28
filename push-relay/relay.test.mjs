import test from 'node:test'
import assert from 'node:assert/strict'
import { createHash, randomBytes } from 'node:crypto'
import { once } from 'node:events'
import { relay } from './relay.mjs'

const hash = text => createHash('sha256').update(text).digest('hex')
const random = () => randomBytes(32).toString('hex')

async function fixture(t) {
  const pairingCode = random()
  const secret = random()
  const password = hash(secret)
  const token = random()
  const registrations = new Map()
  const sent = []
  const server = relay({
    devices: {
      get: id => registrations.get(id),
      put: (id, token) => registrations.set(id, token),
      remove: id => registrations.delete(id)
    },
    pairingCode,
    send: async msg => {
      sent.push(msg)
      if (msg.token === 'x'.repeat(128)) throw Object.assign(new Error(), { code: 'messaging/registration-token-not-registered' })
    }
  })
  server.listen(0, '127.0.0.1')
  await once(server, 'listening')
  t.after(() => server.close())
  const request = async (url, method, headers, body) => (await fetch(
    'http://127.0.0.1:' + server.address().port + url, { method, headers, body }
  )).status
  const put = (token, pair, key = secret) => request('/device', 'PUT', {
    Authorization: 'Bearer ' + key, 'X-Dragon-Pair': pair ?? ''
  }, token)
  const remove = (key = secret) => request('/device', 'DELETE', { Authorization: 'Bearer ' + key })
  const post = (event, pass = password) => request('/webhook', 'POST', {
    Authorization: 'Basic ' + Buffer.from('dragon:' + pass).toString('base64')
  }, JSON.stringify(event))
  return { sent, token, put, remove, post, pairingCode, password, registrations }
}

test('registration, refresh, delivery and revocation use separate credentials', async t => {
  const f = await fixture(t)
  assert.equal(await f.put(f.token), 401)
  assert.equal(await f.put(f.token, f.pairingCode), 204)
  assert.equal(await f.put(random(), '', f.password), 401)
  assert.equal(await f.post({ eventType: 'Test' }, random()), 401)
  const token = random()
  assert.equal(await f.put(token), 204)
  assert.equal(await f.post({ eventType: 'Download', movie: { title: 'private' }, path: 'private' }), 204)
  assert.deepEqual(f.sent[0].data, { event: 'Download', service: 'Radarr', registration: hash(f.password) })
  assert.equal(f.sent[0].token, token)
  assert.equal(await f.remove(), 204)
  assert.equal(f.registrations.size, 0)
  assert.equal(await f.post({ eventType: 'Test' }), 401)
})

test('only known webhook events are forwarded without media details', async t => {
  const f = await fixture(t)
  await f.put(f.token, f.pairingCode)
  for (const eventType of ['Test', 'Grab', 'Download', 'Import', 'Health', 'HealthRestored',
    'ManualInteractionRequired', 'DownloadFailed', 'Unsupported']) {
    assert.equal(await f.post({ eventType, series: { title: 'private' } }), 204)
  }
  assert.equal(f.sent.length, 8)
  assert.ok(f.sent.every(message => message.data.service === 'Sonarr'))
  assert.ok(!JSON.stringify(f.sent).includes('private'))
  assert.equal(await f.post({}), 400)
  assert.equal(await f.post({ eventType: 'Test', data: 'x'.repeat(1048576) }), 413)
})

test('invalid FCM registrations are removed', async t => {
  const f = await fixture(t)
  assert.equal(await f.put('x'.repeat(128), f.pairingCode), 204)
  assert.equal(await f.post({ eventType: 'Test' }), 410)
  assert.equal(f.registrations.size, 0)
})
