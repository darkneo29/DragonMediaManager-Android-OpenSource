import { createHash, timingSafeEqual } from 'node:crypto'
import { createServer } from 'node:http'

const events = new Set(['Test', 'Grab', 'Download', 'Import', 'Health', 'HealthRestored',
  'ManualInteractionRequired', 'DownloadFailed'])
const hash = text => createHash('sha256').update(text).digest('hex')
const pairMatches = (value, expected) =>
  timingSafeEqual(Buffer.from(hash(value ?? '')), Buffer.from(hash(expected)))

async function body(req, limit) {
  const chunks = []
  let length = 0
  for await (const chunk of req) {
    length += chunk.length
    if (length > limit) throw new RangeError()
    chunks.push(chunk)
  }
  return Buffer.concat(chunks).toString('utf8')
}

// Only the device knows the registration secret. The webhook password is a one-way derivative.
export function relay({ devices, pairingCode, send }) {
  if (!pairingCode || pairingCode.length < 24) throw new Error('Set a random pairing code of at least 24 characters')
  async function handle(req) {
    const authorization = req.headers.authorization ?? ''
    if (req.url === '/device') {
      const secret = /^Bearer ([a-f0-9]{64})$/.exec(authorization)?.[1]
      if (!secret) return 401
      const id = hash(hash(secret))
      if (req.method === 'DELETE') {
        await devices.remove(id)
        return 204
      }
      if (req.method !== 'PUT') return 405
      if (!await devices.get(id) && !pairMatches(req.headers['x-dragon-pair'], pairingCode)) return 401
      const token = await body(req, 4096)
      if (!/^[a-zA-Z0-9_:.-]{32,4096}$/.test(token)) return 400
      await devices.put(id, token)
      return 204
    }
    if (req.url !== '/webhook') return 404
    if (req.method !== 'POST') return 405
    if (!authorization.startsWith('Basic ')) return 401
    const decoded = Buffer.from(authorization.slice(6), 'base64').toString('utf8')
    const password = /^dragon:([a-f0-9]{64})$/.exec(decoded)?.[1]
    if (!password) return 401
    const id = hash(password)
    const token = await devices.get(id)
    if (!token) return 401
    let event
    try { event = JSON.parse(await body(req, 1048576)) }
    catch (e) { return e instanceof RangeError ? 413 : 400 }
    if (typeof event?.eventType !== 'string') return 400
    if (!events.has(event.eventType)) return 204
    const service = event.series ? 'Sonarr' : event.movie ? 'Radarr' : 'Dragon'
    try {
      await send({
        token,
        data: { event: event.eventType, service, registration: id },
        android: { priority: 'high', ttl: 3600000 }
      })
      return 204
    } catch (e) {
      if (e.code === 'messaging/registration-token-not-registered') {
        if (await devices.get(id) === token) await devices.remove(id)
        return 410
      }
      return 502
    }
  }
  return createServer({ requestTimeout: 15000 }, async (req, res) => {
    try { res.statusCode = await handle(req) }
    catch (e) { res.statusCode = e instanceof RangeError ? 413 : 503 }
    res.setHeader('Cache-Control', 'no-store')
    res.end()
  })
}
