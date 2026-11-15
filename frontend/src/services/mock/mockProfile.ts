import database from '@/data/mock-data.json'
import { tokenStorage } from '@/services/tokenStorage'
import { mockPassword } from './mockRecovery'
import type { PersonalProfile, ProfileChanges } from '@/types/profile'

const KEY = 'ipoms.mock.profiles'
function fail(code: string): never { throw Object.assign(new Error(code), { code }) }
function read(): Record<string, ProfileChanges> {
  try { return JSON.parse(localStorage.getItem(KEY) ?? '{}') } catch { return {} }
}
function account() {
  const token = tokenStorage.getToken(); const [prefix, id, expires] = (token ?? '').split('.')
  const value = database.accounts.find(a => a.id === Number(id) && a.status === 'ACTIVE')
  if (prefix !== 'mock' || !value || !Number.isFinite(Number(expires)) || Number(expires) <= Date.now()) return fail('PROFILE_SESSION')
  return value
}
export function mockProfileName(id: number) { return read()[id]?.fullName }
export function mockProfileAvatar(id: number) { return read()[id]?.avatarUrl }
export const mockProfile = {
  get(): PersonalProfile {
    const a = account(); const saved = read()[a.id]
    return { id: a.id, fullName: saved?.fullName ?? a.fullName, username: a.username, email: a.email,
      phone: saved?.phone ?? '', avatarUrl: saved?.avatarUrl ?? '', employeeCode: a.employeeCode ?? '',
      dealerId: a.dealerId, branchId: a.branchId, roles: a.roles, version: saved?.version ?? 0 }
  },
  save(value: ProfileChanges): PersonalProfile {
    const a = account(); const profiles = read()
    if ((profiles[a.id]?.version ?? 0) !== value.version) fail('PROFILE_CONFLICT')
    if (!value.fullName.trim() || value.fullName.trim().length > 100) fail('PROFILE_NAME')
    if (value.phone && !/^0[0-9]{9}$/.test(value.phone)) fail('PROFILE_PHONE')
    if (value.avatarUrl && (!/^data:image\/(png|jpeg);base64,/.test(value.avatarUrl) || value.avatarUrl.length > 2800000)) fail('PROFILE_AVATAR')
    try { localStorage.setItem(KEY, JSON.stringify({ ...profiles, [a.id]: { fullName: value.fullName.trim(), phone: value.phone, avatarUrl: value.avatarUrl, version: value.version + 1 } })) }
    catch { fail('PROFILE_STORAGE') }
    return this.get()
  },
  changePassword(current: string, next: string) {
    const a = account()
    if (mockPassword(a) !== current) fail('PROFILE_PASSWORD_CURRENT')
    if (next.length < 8 || next.length > 64 || !/[A-Za-z]/.test(next) || !/[0-9]/.test(next) || next === current) fail('PROFILE_PASSWORD_RULE')
    let passwords: Record<string, string> = {}
    try { passwords = JSON.parse(localStorage.getItem('ipoms.mock.accountPasswords') ?? '{}') } catch { /* Start from fixture. */ }
    try { localStorage.setItem('ipoms.mock.accountPasswords', JSON.stringify({ ...passwords, [a.id]: next })) }
    catch { fail('PROFILE_STORAGE') }
  },
}
