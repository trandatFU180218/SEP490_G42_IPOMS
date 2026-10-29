import seed from './auth.seed.json'
import { LOCAL_TOKEN_PREFIX } from '@/constants/authFlow'
import type { Role } from '@/constants/permissions'
import { ApiError, AUTH_EXPIRED_EVENT } from '@/services/apiClient'
import { tokenStorage } from '@/services/tokenStorage'
import type { AuthUser, LoginRequest, LoginResponse } from '@/types/auth'

interface Credential { salt: string; hash: string }
interface LocalUser extends AuthUser { email: string; active: boolean; accountType: 'EMPLOYEE' | 'DEALER'; employeeCode: string | null; password: Credential | null; pin: Credential | null }
interface ResetRequest { token: string; userId: number; expiresAt: number; used: boolean }
interface OutboxEntry { email: string; createdAt: number; resetUrl?: string }
interface Session { token: string; userId: number; expiresAt: number }
interface Database { schemaVersion: number; dataRevision?: number; users: LocalUser[]; resetRequests: ResetRequest[]; outbox: OutboxEntry[]; sessions: Session[] }
export interface ResetDelivery { resetUrl?: string; retryAt: number }
const KEY = 'ipoms.authDatabase.v1'
const fail = (code: string, status = 400) => new ApiError(code, status, code)
function read(): Database {
  try {
    const raw = localStorage.getItem(KEY)
    if (!raw) return { ...structuredClone(seed), users: seed.users.map(u => ({ ...u, roles: u.roles as Role[], accountType: u.accountType as LocalUser['accountType'] })) }
    const db = JSON.parse(raw) as Database
    if (db.schemaVersion !== 1 || !Array.isArray(db.users) || !Array.isArray(db.resetRequests) || !Array.isArray(db.outbox) || !Array.isArray(db.sessions)) throw new Error('Invalid local data')
    // Migrate fixture accounts to separate dealer passwords and employee PINs.
    const migrated = new Set<number>()
    const revisionChanged = db.dataRevision !== seed.dataRevision
    for (const fixture of seed.users) {
      let user = db.users.find(u => u.username === fixture.username)
      if (!user) {
        const id = db.users.some(u => u.id === fixture.id) ? Math.max(...db.users.map(u => u.id)) + 1 : fixture.id
        user = { ...fixture, id, roles: fixture.roles as Role[], accountType: fixture.accountType as LocalUser['accountType'] }
        db.users.push(user); migrated.add(user.id)
      } else if (revisionChanged) {
        user.accountType = fixture.accountType as LocalUser['accountType']
        user.employeeCode = fixture.employeeCode; user.pin = fixture.pin
        user.roles = fixture.roles as Role[]
        user.password = fixture.accountType === 'EMPLOYEE' ? null : user.password ?? fixture.password
        migrated.add(user.id)
      }
      if (fixture.password && user.password?.salt === fixture.password.salt && user.password.hash !== fixture.password.hash) {
        user.password = { ...fixture.password }; migrated.add(user.id)
      }
    }
    if (revisionChanged) db.dataRevision = seed.dataRevision
    if (migrated.size || revisionChanged) {
      db.sessions = db.sessions.filter(session => !migrated.has(session.userId))
      db.resetRequests = db.resetRequests.filter(request => !migrated.has(request.userId))
      db.outbox = db.outbox.filter(entry => !db.users.some(u => migrated.has(u.id) && u.email.toLowerCase() === entry.email.toLowerCase()))
      save(db)
    }
    return db
  } catch { throw fail('LOCAL_STORAGE_ERROR') }
}
function save(db: Database) {
  try { localStorage.setItem(KEY, JSON.stringify(db)) } catch { throw fail('LOCAL_STORAGE_ERROR') }
}
async function hash(value: string, salt: string) {
  const key = await crypto.subtle.importKey('raw', new TextEncoder().encode(value), 'PBKDF2', false, ['deriveBits'])
  const bits = await crypto.subtle.deriveBits({ name: 'PBKDF2', salt: new TextEncoder().encode(salt), iterations: 100000, hash: 'SHA-256' }, key, 256)
  return Array.from(new Uint8Array(bits), b => b.toString(16).padStart(2, '0')).join('')
}
function publicUser(u: LocalUser): AuthUser {
  return { id: u.id, username: u.username, fullName: u.fullName, roles: u.roles, ...(u.dealerId ? { dealerId: u.dealerId } : {}) }
}
function issueSession(userId: number): LoginResponse {
  const db = read(); const user = db.users.find(u => u.id === userId && u.active)
  if (!user) throw fail('AUTH_INVALID', 401)
  const token = LOCAL_TOKEN_PREFIX + crypto.randomUUID()
  db.sessions = db.sessions.filter(s => s.expiresAt > Date.now()).slice(-49)
  db.sessions.push({ token, userId, expiresAt: Date.now() + 8 * 3600000 }); save(db)
  return { accessToken: token, tokenType: 'Local', expiresIn: 8 * 3600, user: publicUser(user) }
}
function eligibleReset(db: Database, token: string) {
  const request = db.resetRequests.find(r => r.token === token && !r.used && r.expiresAt > Date.now())
  return request && db.users.some(u => u.id === request.userId && u.active && u.accountType === 'DEALER') ? request : undefined
}
export const localAuthRepository = {
  async login(body: LoginRequest) {
    const name = body.username.trim().toLowerCase()
    const user = read().users.find(u => u.username.toLowerCase() === name || u.email.toLowerCase() === name)
    if (user?.active && user.accountType !== 'DEALER') throw fail('DEALER_ONLY', 403)
    if (!user?.active || user.accountType !== 'DEALER' || !user.password || await hash(body.password, user.password.salt) !== user.password.hash) throw fail('AUTH_INVALID', 401)
    if (read().users.find(u => u.id === user.id)?.password?.hash !== user.password.hash) throw fail('AUTH_INVALID', 401)
    return issueSession(user.id)
  },
  async employeeLogin({ code, pin }: { code: string; pin: string }) {
    const user = read().users.find(u => u.employeeCode?.toLowerCase() === code.trim().toLowerCase())
    if (!user?.active || user.accountType !== 'EMPLOYEE' || !user.pin || !/^[0-9]{3}$/.test(pin) || await hash(pin, user.pin.salt) !== user.pin.hash) throw fail('AUTH_INVALID', 401)
    return issueSession(user.id)
  },
  async me(): Promise<AuthUser> {
    const db = read(); const session = db.sessions.find(s => s.token === tokenStorage.getToken() && s.expiresAt > Date.now())
    const user = session && db.users.find(u => u.id === session.userId && u.active)
    if (!user) throw fail('AUTH_INVALID', 401)
    return publicUser(user)
  },
  logout() {
    const db = read(); db.sessions = db.sessions.filter(s => s.token !== tokenStorage.getToken()); save(db)
  },
  async requestReset(address: string): Promise<ResetDelivery> {
    const db = read(); const email = address.trim().toLowerCase(); const now = Date.now()
    const previous = [...db.outbox].reverse().find(entry => entry.email === email)
    if (previous && previous.createdAt + 30000 > now) return { resetUrl: previous.resetUrl, retryAt: previous.createdAt + 30000 }
    const user = db.users.find(u => u.email.toLowerCase() === email && u.active && u.accountType === 'DEALER')
    const token = crypto.randomUUID(); const resetUrl = user ? `/reset-password?token=${token}` : undefined
    db.resetRequests = db.resetRequests.filter(r => r.expiresAt > now && !r.used && r.userId !== user?.id).slice(-49)
    if (user) db.resetRequests.push({ token, userId: user.id, expiresAt: now + 15 * 60000, used: false })
    db.outbox = db.outbox.slice(-49); db.outbox.push({ email, createdAt: now, resetUrl }); save(db)
    return { resetUrl, retryAt: now + 30000 }
  },
  canReset(token: string) { return !!eligibleReset(read(), token) },
  async resetPassword({ token, password }: { token: string; password: string }) {
    if (password.length < 8 || password.length > 64 || !/[A-Za-z]/.test(password) || !/[0-9]/.test(password)) throw fail('PASSWORD_INVALID')
    const salt = crypto.randomUUID(); const credential = { salt, hash: await hash(password, salt) }
    const db = read(); const request = eligibleReset(db, token)
    if (!request) throw fail('RESET_INVALID')
    const user = db.users.find(u => u.id === request.userId)!
    user.password = credential; request.used = true
    db.sessions = db.sessions.filter(s => s.userId !== user.id)
    db.outbox = db.outbox.map(entry => entry.resetUrl?.includes(token) ? { ...entry, resetUrl: undefined } : entry)
    save(db)
    if (tokenStorage.getUser()?.id === user.id) window.dispatchEvent(new Event(AUTH_EXPIRED_EVENT))
  },
}
