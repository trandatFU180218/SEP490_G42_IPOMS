import { AxiosError, AxiosHeaders, type AxiosAdapter, type InternalAxiosRequestConfig } from 'axios'
import database from '@/data/mock-data.json'
import type { AuthResponse } from '@/types/auth'

type Account = (typeof database.accounts)[number]

// All mock requests stay inside the browser. There is deliberately no backend fallback.
function fail(config: InternalAxiosRequestConfig, status: number, code: string, message: string): never {
  throw new AxiosError(message, AxiosError.ERR_BAD_RESPONSE, config, undefined, {
    config, status, statusText: message, headers: new AxiosHeaders(),
    data: { success: false, status, code, message, path: config.url, timestamp: new Date().toISOString() },
  })
}

function signIn(account: Account, config: InternalAxiosRequestConfig): AuthResponse {
  const employee = database.employees.find(item => item.id === account.employeeId)
  if (account.status !== 'ACTIVE' || (employee && employee.status !== 'ACTIVE')) {
    fail(config, 403, 'ACCOUNT_DISABLED', 'Account is inactive.')
  }
  const expiresIn = 8 * 60 * 60
  return {
    accessToken: `mock.${account.id}.${Date.now() + expiresIn * 1000}`,
    tokenType: 'Bearer', expiresIn, userId: account.id, userName: account.username,
    fullName: account.fullName, roles: account.roles,
    employeeId: account.employeeId, dealerId: account.dealerId, branchId: account.branchId,
  }
}

function currentAccount(config: InternalAxiosRequestConfig): Account {
  const token = String(config.headers.get('Authorization') ?? '').replace(/^Bearer /, '')
  const [prefix, id, expiry] = token.split('.')
  const account = database.accounts.find(item => item.id === Number(id))
  if (prefix !== 'mock' || !Number.isFinite(Number(expiry)) || Number(expiry) <= Date.now() || !account) {
    return fail(config, 401, 'INVALID_TOKEN', 'Please sign in again.')
  }
  const employee = database.employees.find(item => item.id === account.employeeId)
  if (account.status !== 'ACTIVE' || (employee && employee.status !== 'ACTIVE')) {
    fail(config, 403, 'ACCOUNT_DISABLED', 'Account is inactive.')
  }
  return account
}

export const mockAdapter: AxiosAdapter = async config => {
  const url = new URL(config.url ?? '', 'http://mock.local')
  const path = url.pathname.replace(/^\/api\/v1/, '')
  const method = config.method?.toUpperCase()
  let data: unknown

  if (method === 'POST' && ['/auth/login', '/auth/pin-login'].includes(path)) {
    const body = (typeof config.data === 'string' ? JSON.parse(config.data) : config.data) ?? {}
    let account: Account | undefined
    if (path === '/auth/login') {
      const login = String(body.login ?? '').trim()
      account = database.accounts.find(item => (item.username === login || item.email === login) && item.password === body.password)
    } else {
      if (!/^[0-9]{4,6}$/.test(String(body.pin ?? ''))) fail(config, 400, 'VALIDATION_FAILED', 'PIN must contain 4–6 digits.')
      const employee = database.employees.find(item => item.employeeCode === String(body.employeeCode ?? '').trim())
      account = employee && database.accounts.find(item => item.employeeId === employee.id && item.pin === body.pin)
    }
    if (!account) return fail(config, 401, 'INVALID_CREDENTIALS', 'Incorrect credentials.')
    data = signIn(account, config)
  } else {
    currentAccount(config)
    return fail(config, 501, 'MOCK_NOT_IMPLEMENTED', 'This operation has no frontend mock handler yet.')
  }

  return { config, status: 200, statusText: 'OK', headers: new AxiosHeaders(),
    data: { success: true, data, timestamp: new Date().toISOString() } }
}
