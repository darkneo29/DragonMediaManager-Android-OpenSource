import { applicationDefault, initializeApp } from 'firebase-admin/app'
import { getMessaging } from 'firebase-admin/messaging'
import { mkdir, readFile, rename, rm, writeFile } from 'node:fs/promises'
import { randomUUID } from 'node:crypto'
import { join } from 'node:path'
import { relay } from './relay.mjs'

const directory = process.env.DRAGON_DEVICE_DIR || './registrations'
await mkdir(directory, { recursive: true, mode: 0o700 })
const devices = {
  async get(id) {
    try { return await readFile(join(directory, id), 'utf8') }
    catch (error) {
      if (error.code === 'ENOENT') return null
      throw error
    }
  },
  async put(id, token) {
    const temp = join(directory, randomUUID())
    try {
      await writeFile(temp, token, { mode: 0o600, flag: 'wx' })
      await rename(temp, join(directory, id))
    } finally {
      await rm(temp, { force: true })
    }
  },
  remove: id => rm(join(directory, id), { force: true })
}

initializeApp({ credential: applicationDefault() })
const server = relay({
  devices, pairingCode: process.env.DRAGON_PAIRING_CODE,
  send: message => getMessaging().send(message)
})
// Keep registration and webhook credentials behind a TLS reverse proxy.
server.listen(Number(process.env.PORT || 8787), '127.0.0.1')
