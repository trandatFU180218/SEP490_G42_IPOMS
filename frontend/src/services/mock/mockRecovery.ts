import database from '@/data/mock-data.json'
import { mockPassword, setMockPassword } from './mockPasswords'

/**
 * Forgotten password by e-mail link (nhóm khôi phục 26/11; BE-MISSING, Report 3 backlog "Reset Password (e-mail link)").
 * Only Dealer (head office) and Branch accounts: internal staff ask the System Admin (UC-SA-05). The "e-mail" is written to
 * localStorage `ipoms.mock.mailbox` (open DevTools → Local Storage to get the link).
 */
const RESETS = 'ipoms.mock.passwordResets'
const OUTBOX = 'ipoms.mock.mailbox'
/** Link lifetime (minutes). PENDING: the group fixes the value; 15 minutes until then. */
const LINK_MINUTES = 15
interface ResetRecord { token: string; accountId: number; expiresAt: number }
interface MockMail { to: string; resetUrl: string; expiresAt: number }
function read<T>(key: string, fallback: T): T {
  try { return (JSON.parse(localStorage.getItem(key) ?? 'null') as T) ?? fallback } catch { return fallback }
}
const write = (key: string, value: unknown) => { try { localStorage.setItem(key, JSON.stringify(value)) } catch { /* storage unavailable */ } }
export class MockRecoveryError extends Error {
  constructor(readonly code: string) { super(code) }
}
const eligible = (id: number) =>
  database.accounts.find(item => item.id === id && (item.roles.includes('DEALER') || item.roles.includes('BRANCH')) && item.status === 'ACTIVE')

export const mockRecovery = {
  request(email: string) {
    if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) throw new MockRecoveryError('RECOVERY_INVALID_EMAIL')
    const account = database.accounts.find(item => item.email.toLowerCase() === email.toLowerCase() && eligible(item.id))
    if (!account) return // Same answer for an unknown, staff or inactive e-mail: nobody can probe the accounts.
    const expiresAt = Date.now() + LINK_MINUTES * 60 * 1000
    const token = crypto.randomUUID()
    // A new link replaces the previous one of the account.
    write(RESETS, [...read<ResetRecord[]>(RESETS, []).filter(item => item.expiresAt > Date.now() && item.accountId !== account.id), { token, accountId: account.id, expiresAt }])
    const resetUrl = `${location.origin}/reset-password?token=${encodeURIComponent(token)}`
    write(OUTBOX, [...read<MockMail[]>(OUTBOX, []).filter(item => item.expiresAt > Date.now() && item.to !== account.email), { to: account.email, resetUrl, expiresAt }])
  },
  valid(token: string) {
    return read<ResetRecord[]>(RESETS, []).some(item => item.token === token && item.expiresAt > Date.now() && eligible(item.accountId))
  },
  reset(token: string, password: string) {
    const records = read<ResetRecord[]>(RESETS, [])
    const record = records.find(item => item.token === token && item.expiresAt > Date.now())
    const account = record && eligible(record.accountId)
    if (!record || !account) throw new MockRecoveryError('RESET_LINK_INVALID')
    if (password.length < 8 || password.length > 64 || !/[A-Za-z]/.test(password) || !/[0-9]/.test(password)) throw new MockRecoveryError('RESET_PASSWORD_INVALID')
    if (mockPassword(account) === password) throw new MockRecoveryError('RESET_PASSWORD_UNCHANGED')
    // The user chose the password: no forced change afterwards; the link is used up. Not signed in automatically.
    setMockPassword(account.id, password)
    write(RESETS, records.filter(item => item.accountId !== account.id))
  },
}
