import database from '@/data/mock-data.json'

const PASSWORDS = 'ipoms.mock.accountPasswords'
const RESETS = 'ipoms.mock.passwordResets'
const OUTBOX = 'ipoms.mock.mailbox'
interface ResetRecord { token: string; accountId: number; expiresAt: number }
interface MockMail { to: string; resetUrl: string; expiresAt: number }
function read<T>(key: string, fallback: T): T {
  const value = localStorage.getItem(key)
  if (!value) return fallback
  try { return JSON.parse(value) as T } catch { return fallback }
}
function error(code: string): never { throw Object.assign(new Error(code), { code }) }
export function mockPassword(account: { id: number; password: string }): string {
  return read<Record<string, string>>(PASSWORDS, {})[account.id] ?? account.password
}
function eligible(id: number) {
  return database.accounts.find(item => item.id === id && item.roles.includes('DEALER') && item.status === 'ACTIVE')
}
export const mockRecovery = {
  request(email: string) {
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) error('RECOVERY_INVALID_EMAIL')
    const account = database.accounts.find(item => item.email.toLowerCase() === email.toLowerCase() && eligible(item.id))
    if (!account) return // Generic acknowledgement, including unknown, employee or inactive email.
    const expiresAt = Date.now() + 15 * 60 * 1000
    const token = crypto.randomUUID()
    const records = read<ResetRecord[]>(RESETS, []).filter(item => item.expiresAt > Date.now() && item.accountId !== account.id)
    localStorage.setItem(RESETS, JSON.stringify([...records, { token, accountId: account.id, expiresAt }]))
    const mailbox = read<MockMail[]>(OUTBOX, []).filter(item => item.expiresAt > Date.now() && item.to !== account.email)
    const resetUrl = `${location.origin}/reset-password?token=${encodeURIComponent(token)}`
    localStorage.setItem(OUTBOX, JSON.stringify([...mailbox, { to: account.email, resetUrl, expiresAt }]))
  },
  valid(token: string) {
    return read<ResetRecord[]>(RESETS, []).some(item => item.token === token && item.expiresAt > Date.now() && eligible(item.accountId))
  },
  reset(token: string, password: string) {
    const records = read<ResetRecord[]>(RESETS, [])
    const record = records.find(item => item.token === token && item.expiresAt > Date.now())
    const account = record && eligible(record.accountId)
    if (!record || !account) error('RESET_LINK_INVALID')
    if (password.length < 8 || password.length > 64 || !/[A-Za-z]/.test(password) || !/[0-9]/.test(password)) error('RESET_PASSWORD_INVALID')
    if (mockPassword(account) === password) error('RESET_PASSWORD_UNCHANGED')
    const passwords = read<Record<string, string>>(PASSWORDS, {})
    localStorage.setItem(PASSWORDS, JSON.stringify({ ...passwords, [account.id]: password }))
    localStorage.setItem(RESETS, JSON.stringify(records.filter(item => item.accountId !== account.id)))
    // Resetting does not sign the user in automatically.
  },
}
