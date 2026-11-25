const PASSWORDS = 'ipoms.mock.accountPasswords'
const MUST_CHANGE = 'ipoms.mock.mustChangePassword'

const read = <T,>(key: string, fallback: T): T => { try { return (JSON.parse(localStorage.getItem(key) ?? 'null') as T) ?? fallback } catch { return fallback } }
const write = (key: string, value: unknown) => { try { localStorage.setItem(key, JSON.stringify(value)) } catch { /* storage unavailable */ } }

/** Current password of a mock account: the one set by Change Password / an admin reset, else the fixture password. */
export function mockPassword(account: { id: number; password: string }): string {
  return read<Record<string, string>>(PASSWORDS, {})[account.id] ?? account.password
}

/**
 * A temporary password set by the Admin (UC-SA-05) or at account creation: the account must change it at the next sign-in
 * (UC-AU-03 flow 1.1), as the BE marks `must_change_password`.
 */
export function setMockTemporaryPassword(accountId: number, password: string) {
  write(PASSWORDS, { ...read<Record<string, string>>(PASSWORDS, {}), [accountId]: password })
  write(MUST_CHANGE, { ...read<Record<string, boolean>>(MUST_CHANGE, {}), [accountId]: true })
}
export const mockMustChangePassword = (accountId: number) => !!read<Record<string, boolean>>(MUST_CHANGE, {})[accountId]
/** The user chose a new password (UC-AU-03): the mark goes. */
export function setMockPassword(accountId: number, password: string) {
  write(PASSWORDS, { ...read<Record<string, string>>(PASSWORDS, {}), [accountId]: password })
  const marks = read<Record<string, boolean>>(MUST_CHANGE, {}); delete marks[accountId]; write(MUST_CHANGE, marks)
}
