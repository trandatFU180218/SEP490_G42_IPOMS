import { factoryDateTime } from '@/constants/dateRules'
import { fromBeOrderRequest, ORDER_DETAIL_PATH, ORDER_SUBMIT_PATH, ORDER_WRITE_PATH, toBeOrderDetail, toBeSubmitResponse } from './mockOrderContract'
import axios, { AxiosError, AxiosHeaders, type AxiosAdapter, type InternalAxiosRequestConfig } from 'axios'
import database from '@/data/mock-data.json'
import { mockMustChangePassword, mockPassword } from './mockPasswords'
import { mockProfileName, mockProfileAvatar } from './mockProfile'
import { mockDealerFinance, setApprovalHooks, setDebtOrderSource } from './mockDealerFinance'
import { decideWarrantyPrice, mockProduction, productionCreditOrderInfo, productionDebtOrders, productionRejectOrder, productionReleaseCreditHold, warrantyPriceOpen } from './mockProduction'
import { mockRxOrder, rxCreditOrderInfo, rxDebtOrders, rxOrderFlags, rxRejectOrder, rxReleaseCreditHold, rxReleaseDiscountHold, rxReturnOrder } from './mockRxOrder'
import { MockApiError } from './mockShared'
import { mockQuality } from './mockQuality'
import { mockAdmin } from './mockAdmin'
import { mockAnalytics } from './mockAnalytics'
import type { AuthResponse } from '@/types/auth'
import { tokenStorage } from '../tokenStorage'

type Account = (typeof database.accounts)[number]

// Debt per order (file 00 §6) reads every commercial order: the production seed and the orders created on the RX form.
setDebtOrderSource(() => [...productionDebtOrders(), ...rxDebtOrders()])
// Director decisions on approval requests change orders (form orders carry the discount holds) and warranty requests.
// PENDING(mock): seeded production orders have no discount hold, so an order discount request points to a form order.
setApprovalHooks({
  orderFlags: rxOrderFlags, releaseDiscountHold: rxReleaseDiscountHold, returnOrder: rxReturnOrder, warrantyPriceOpen, decideWarrantyPrice,
  // Credit decisions (Review Credit Request): the held order is a form order or a seeded production order.
  creditOrderInfo: orderId => rxCreditOrderInfo(orderId) ?? productionCreditOrderInfo(orderId),
  releaseCreditHold: orderId => rxReleaseCreditHold(orderId) || productionReleaseCreditHold(orderId),
  rejectOrder: (orderId, reason) => rxRejectOrder(orderId, reason) || productionRejectOrder(orderId),
})

// All mock requests stay inside the browser. There is deliberately no backend fallback.
function fail(config: InternalAxiosRequestConfig, status: number, code: string, message: string, errors?: { field: string; message: string }[]): never {
  throw new AxiosError(message, AxiosError.ERR_BAD_RESPONSE, config, undefined, {
    config, status, statusText: message, headers: new AxiosHeaders(),
    data: { success: false, status, code, message, path: config.url, timestamp: factoryDateTime(), errors },
  })
}

function signIn(account: Account, config: InternalAxiosRequestConfig): AuthResponse {
  if (account.status !== 'ACTIVE') {
    fail(config, 403, 'ACCOUNT_DISABLED', 'Account is inactive.')
  }
  const expiresIn = 8 * 60 * 60
  return {
    accessToken: `mock.${account.id}.${Date.now() + expiresIn * 1000}`,
    tokenType: 'Bearer', expiresIn, userId: account.id, userName: account.username,
    fullName: mockProfileName(account.id) ?? account.fullName, avatarUrl: mockProfileAvatar(account.id), roles: account.roles,
    employeeId: account.employeeId, dealerId: account.dealerId, branchId: account.branchId,
    // A temporary password from the Admin must be changed first (UC-AU-03 flow 1.1).
    mustChangePassword: mockMustChangePassword(account.id),
  }
}

function currentAccount(config: InternalAxiosRequestConfig): Account {
  const token = String(config.headers.get('Authorization') ?? '').replace(/^Bearer /, '')
  // Mixed mode (VITE_MOCK_DOMAINS without 'auth'): signed in on the real backend, mocked domains act as that user.
  if (token && !token.startsWith('mock.')) {
    const user = tokenStorage.getUser()
    if (!user) return fail(config, 401, 'INVALID_TOKEN', 'Please sign in again.')
    return { id: user.id, username: user.username, email: '', password: '', employeeCode: '', pin: '', fullName: user.fullName, roles: user.roles,
      employeeId: user.employeeId ?? null, dealerId: user.dealerId ?? null, branchId: user.branchId ?? null, status: 'ACTIVE' } as unknown as Account
  }
  const [prefix, id, expiry] = token.split('.')
  const account = database.accounts.find(item => item.id === Number(id))
  if (prefix !== 'mock' || !Number.isFinite(Number(expiry)) || Number(expiry) <= Date.now() || !account) {
    return fail(config, 401, 'INVALID_TOKEN', 'Please sign in again.')
  }
  if (account.status !== 'ACTIVE') {
    fail(config, 403, 'ACCOUNT_DISABLED', 'Account is inactive.')
  }
  return account
}

export const mockAdapter: AxiosAdapter = async config => {
  // Custom adapters receive Axios params before the request URL is serialized.
  const url = new URL(axios.getUri({ ...config, baseURL: undefined }), 'http://mock.local')
  const path = url.pathname.replace(/^\/api\/v1/, '')
  const method = config.method?.toUpperCase()
  let data: unknown

  if (path.startsWith('/auth/password-reset/')) {
    // Public (no session): forgotten password by e-mail link, BE-MISSING (mockRecovery).
    const { mockRecovery, MockRecoveryError } = await import('./mockRecovery')
    const body = (typeof config.data === 'string' ? JSON.parse(config.data) : config.data) ?? {}
    try {
      if (method === 'POST' && path === '/auth/password-reset/request') { mockRecovery.request(String(body.email ?? '').trim()); data = null }
      else if (method === 'GET' && path === '/auth/password-reset/validate') data = { valid: mockRecovery.valid(url.searchParams.get('token') ?? '') }
      else if (method === 'POST' && path === '/auth/password-reset/confirm') { mockRecovery.reset(String(body.token ?? ''), String(body.newPassword ?? '')); data = null }
      else return fail(config, 404, 'RESOURCE_NOT_FOUND', 'Not found.')
    } catch (error) {
      if (error instanceof MockRecoveryError) return fail(config, 400, error.code, error.code)
      throw error
    }
  } else if (method === 'POST' && ['/auth/login', '/auth/pin-login'].includes(path)) {
    const body = (typeof config.data === 'string' ? JSON.parse(config.data) : config.data) ?? {}
    let account: Account | undefined
    if (path === '/auth/login') {
      const login = String(body.login ?? '').trim()
      account = database.accounts.find(item => (item.username === login || item.email.toLowerCase() === login.toLowerCase()) && mockPassword(item) === body.password)
    } else {
      if (!/^[0-9]{4,6}$/.test(String(body.pin ?? ''))) fail(config, 400, 'VALIDATION_FAILED', 'PIN must contain 4–6 digits.')
      const employeeCode = String(body.employeeCode ?? '').trim()
      account = database.accounts.find(item => item.employeeId !== null && item.employeeCode === employeeCode && item.pin === body.pin)
    }
    if (!account) return fail(config, 401, 'INVALID_CREDENTIALS', 'Incorrect credentials.')
    data = signIn(account, config)
  } else {
    const account = currentAccount(config)
    try {
      let body = typeof config.data === 'string' ? JSON.parse(config.data) : config.data
      // Multipart requests carry the JSON in a "request" part ("order" for POST /rx-orders/submit); files are only counted / named.
      if (body instanceof FormData) {
        const part = body.get('order') ?? body.get('request')
        body = { ...(part instanceof Blob ? JSON.parse(await part.text()) : {}), photoCount: body.getAll('photos').length,
          photoFiles: body.getAll('photos').map(file => (file instanceof File ? { name: file.name, type: file.type, size: file.size } : { name: String(file), type: '', size: 0 })),
          fileNames: body.getAll('files').map(file => (file instanceof File ? file.name : String(file))) }
      }
      // A BRANCH account (DB V11) is a dealer account limited to its branch: the mock rules check 'DEALER' + branchId.
      const actor = { name: mockProfileName(account.id) ?? account.fullName, employeeId: account.employeeId, roles: account.roles.includes('BRANCH') ? [...account.roles, 'DEALER'] : account.roles, dealerId: account.dealerId, branchId: account.branchId }
      // RX order create / view: the browser sends and reads the backend shape (mockOrderContract).
      const orderWrite = (method === 'POST' || method === 'PUT') && ORDER_WRITE_PATH.test(path)
      // The photos of a multipart submission (photoFiles) survive the DTO conversion.
      if (orderWrite) body = { ...fromBeOrderRequest((body ?? {}) as never), photoFiles: (body as { photoFiles?: unknown } | null)?.photoFiles }
      data = mockAnalytics(method, path, url.searchParams, actor) ?? mockAdmin(method, path, url.searchParams, body, actor) ?? mockQuality(method, path, url.searchParams) ?? mockRxOrder(method, path, body, actor, url.searchParams)
        ?? mockDealerFinance(method, path, url.searchParams, body, actor, params => mockProduction('GET', '/rx-orders', params, undefined, actor) as never)
        ?? mockProduction(method, path, url.searchParams, body, actor)
      if (orderWrite && data && typeof data === 'object') data = ORDER_SUBMIT_PATH.test(path) ? toBeSubmitResponse(data as never) : toBeOrderDetail(data as never)
      if (method === 'GET' && ORDER_DETAIL_PATH.test(path) && data && typeof data === 'object' && 'items' in data) data = toBeOrderDetail(data as never)
    } catch (error) {
      if (error instanceof MockApiError) return fail(config, error.status, error.code, error.message, error.errors)
      throw error
    }
    if (data === undefined) return fail(config, 501, 'MOCK_NOT_IMPLEMENTED', 'This operation has no frontend mock handler yet.')
    // A file download (GET /rx-orders/export) is sent as is, like the real server, not in the JSON envelope.
    if (data instanceof Blob) {
      const stamp = new Date().toISOString().slice(0, 16).replace(/[-:]/g, '').replace('T', '_')
      return { config, status: 200, statusText: 'OK', headers: new AxiosHeaders({ 'content-disposition': 'attachment; filename="IPOMS_Orders_' + stamp + '.csv"' }), data }
    }
  }

  return { config, status: 200, statusText: 'OK', headers: new AxiosHeaders(),
    data: { success: true, data, timestamp: factoryDateTime() } }
}
