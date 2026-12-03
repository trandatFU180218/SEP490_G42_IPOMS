import type { SeedTechnicalLimit } from './mockShared'
import database from '@/data/mock-data.json'
import { factoryDateTime, factoryToday } from '@/constants/dateRules'
import { setSystemParams } from '@/constants/systemParams'
import type {
  AccountStatus, AssignRolesRequest, CreateUserAccountRequest, CreatedUserAccountResponse, EmployeeResponse, PermissionResponse, ResetPinResponse, RoleResponse,
  SaveEmployeeRequest, SaveRoleRequest, UpdateUserAccountRequest, UserAccountResponse,
} from '@/types/account'
import type {
  AdditionalServiceAdminResponse, BlankImportDetail, CatalogAttributes, CatalogImportResult, CatalogImportVersion, ImportRowResult, LensProductResponse,
  PriceListApplicability, PriceListDetail, PriceListResponse, SaveAdditionalServiceRequest, SaveLensProductRequest, SavePriceListRequest,
  SaveTechnicalLimitRequest, TechnicalLimitAdminResponse, UnavailableReason,
} from '@/types/catalog'
import type { AdditionalServiceResponse, LensCatalogItem } from '@/types/order'
import type { AdditionalServiceResponse as ServiceDto, LensProductResponse as LensProductDto, TechnicalLimitResponse as TechnicalLimitDto } from '@/types/api'
import type {
  BlankSuggestionResponse, ProductionStageResponse, ProductionStepResponse, SaveProductionStepRequest, SystemParameterResponse,
  UpdateSystemParameterRequest,
} from '@/types/production'
import type { DefectCodeResponse, DefectGroupResponse, SaveDefectCodeRequest } from '@/types/quality'
import {
  ACCOUNT_SEED, ATTRIBUTES, BATCH_STAGE_IDS, COATING_SEED, DATA_SCOPE, DEALER_ROLE_CODES, DEFECT_CODE_SEED, DEFECT_GROUP_SEED, EMPLOYEE_SEED, IMPORT_SEED,
  LENS_SEED, LIMIT_SEED, PARAMETER_SEED, PERMISSIONS, PRICE_LIST_SEED, ROLE_SEED, SERVICE_SEED, STEP_SEED,
  type MockAccount, type MockBlankRow, type MockDefectCode, type MockEmployee, type MockImport, type MockLens, type MockLimit, type MockParameter,
  type MockPriceItem, type MockPriceList, type MockRole, type MockService, type MockStep,
} from './mockAdminSeed'
import { mockDealerCreditLimits } from './mockDealerFinance'
import { STANDARD_MINUTES } from './mockDefectSeed'
import { mockDefectCodeUsage } from './mockProduction'
import { MockApiError, page, requireRole, type MockActor } from './mockShared'
import { setMockTemporaryPassword } from './mockPasswords'

/**
 * System Admin endpoints on `npm run dev:mock` (UC-SA-01…16; docs/api-catalog.md § account, catalog, production, quality,
 * system). State lives in localStorage and is written back into the arrays of data/mock-data.json that the other mocks
 * read, so a change made here shows on the other roles' screens: a deactivated account cannot sign in, a new PIN works at
 * the stations, an unavailable lens leaves the order form, a deactivated defect code leaves the QC form, a new parameter
 * value applies to the rules (constants/systemParams).
 * PENDING(mock): the import endpoints do not read the Excel file; they simulate a file (a name containing "error" or "loi"
 * simulates row errors). The temporary password of a created / reset account is "Temp1234" (sent by e-mail on the real system).
 */
interface State {
  accounts: MockAccount[]; employees: MockEmployee[]; roles: MockRole[]; lenses: MockLens[]; priceLists: MockPriceList[]; limits: MockLimit[]
  services: MockService[]; imports: MockImport[]; steps: MockStep[]; coatings: typeof COATING_SEED
  defectGroups: DefectGroupResponse[]; defectCodes: MockDefectCode[]; parameters: MockParameter[]
}
const STORE = 'ipoms.mock.admin'
/** Bump when the seed or the state shape changes: the stored state is then rebuilt. */
const SEED_VERSION = '6'

function seed(): State {
  return structuredClone({ accounts: ACCOUNT_SEED, employees: EMPLOYEE_SEED, roles: ROLE_SEED, lenses: LENS_SEED, priceLists: PRICE_LIST_SEED, limits: LIMIT_SEED,
    services: SERVICE_SEED, imports: IMPORT_SEED, steps: STEP_SEED, coatings: COATING_SEED, defectGroups: DEFECT_GROUP_SEED,
    defectCodes: DEFECT_CODE_SEED, parameters: PARAMETER_SEED })
}
function load(): State {
  try {
    const saved = JSON.parse(localStorage.getItem(STORE) ?? 'null') as { version: string; state: State } | null
    if (saved?.version === SEED_VERSION) return saved.state
  } catch { /* storage unavailable: start from the seed */ }
  return seed()
}
const state = load()
function save() {
  try { localStorage.setItem(STORE, JSON.stringify({ version: SEED_VERSION, state })) } catch { /* ignore */ }
  publish()
}

const now = () => factoryDateTime()
const NOT_FOUND = () => new MockApiError(404, 'RESOURCE_NOT_FOUND', 'The record does not exist or you do not have access to it.')
const invalid = (field: string, message: string, code = 'VALIDATION_FAILED') => new MockApiError(400, code, message, [{ field, message }])
const conflict = (code: string, message: string, field?: string) => new MockApiError(409, code, message, field ? [{ field, message }] : [])
const stale = () => conflict('OPTIMISTIC_LOCK', 'The record was changed by someone else. Reload and try again.')
const checkVersion = (row: { version: number }, version: number | undefined) => { if (version !== undefined && version !== row.version) throw stale() }
const text = (value: unknown) => String(value ?? '').trim()
const required = (field: string, value: unknown, max: number) => {
  const result = text(value)
  if (!result) throw invalid(field, 'This field is required.', 'REQUIRED')
  if (result.length > max) throw invalid(field, `At most ${max} characters.`, 'INVALID_FORMAT')
  return result
}
const optional = (field: string, value: unknown, max: number) => {
  const result = text(value)
  if (result.length > max) throw invalid(field, `At most ${max} characters.`, 'INVALID_FORMAT')
  return result || null
}
const nextId = (rows: { id: number }[]) => rows.reduce((max, row) => Math.max(max, row.id), 0) + 1
const keywordOf = (params: URLSearchParams) => text(params.get('keyword')).toLowerCase()
const matches = (keyword: string, ...values: (string | null | undefined)[]) => !keyword || values.some(value => value?.toLowerCase().includes(keyword))
const numberParam = (params: URLSearchParams, name: string) => (params.get(name) ? Number(params.get(name)) : undefined)

// ---- Write-back into the shared mock data ------------------------------------------------------------------------

const db = database as unknown as {
  accounts: Record<string, unknown>[]
  catalog: { lenses: LensCatalogItem[]; additionalServices: (AdditionalServiceResponse & { status: string })[]; technicalLimits: SeedTechnicalLimit[] }
  quality: { defectCodes: DefectCodeResponse[] }
  production: { blanks: { blankCode: string | null; lensIds: number[]; id: number; name: string; base: number; dia: string; refractiveIndex: number; material: string; brand: string
    addPower?: number | null; blankType?: MockBlankRow['blankType'] }[] }
}
const replace = <T>(target: T[], rows: T[]) => { target.splice(0, target.length, ...rows) }
const nameOf = (rows: { id: number; name: string }[], id: number | null) => rows.find(row => row.id === id)?.name ?? null
const indexOf = (id: number) => ATTRIBUTES.refractiveIndexes.find(row => row.id === id) ?? ATTRIBUTES.refractiveIndexes[0]
const currentBlankImport = () => state.imports.find(row => row.importType === 'BLANK' && row.isCurrent)
const blankCount = (lensId: number) => currentBlankImport()?.conversions.filter(row => row.lensId === lensId).length ?? 0

function reasons(lens: MockLens): UnavailableReason[] {
  const result: UnavailableReason[] = []
  if (lens.status !== 'ACTIVE') result.push('NOT_ACTIVE')
  if (!lens.retailPricePair || !lens.retailPricePiece) result.push('NO_PRICE')
  if (!blankCount(lens.id)) result.push('NO_BLANK')
  return result
}

function publish() {
  applyPrices()
  // Internal accounts: status, roles (custom roles sign in as their base role), PIN, password, e-mail, name.
  const roleCodes = (account: MockAccount) => [...new Set(account.roleIds.map(id => state.roles.find(row => row.id === id)).filter(row => !!row)
    .map(row => (row.baseRoleId ? state.roles.find(base => base.id === row.baseRoleId)?.code : row.code)).filter((code): code is string => !!code))]
  for (const account of state.accounts) {
    const employee = state.employees.find(row => row.id === account.employeeId)
    const row = { ...account, roles: roleCodes(account), fullName: employee?.fullName ?? account.fullName, employeeCode: employee?.employeeCode ?? account.employeeCode }
    const target = db.accounts.find(item => item.id === account.id)
    if (target) Object.assign(target, row); else db.accounts.push(row)
  }
  // Available lenses only (UC-SA-11): dealers never see the others, the order form refuses them.
  replace(db.catalog.lenses, state.lenses.filter(lens => !reasons(lens).length).map(toCatalogItem))
  replace(db.catalog.additionalServices, state.services.filter(row => !row.deletedAt).map(row => ({
    id: row.id, serviceCode: row.serviceCode, referenceName: row.referenceName, serviceName: row.serviceName, retailPrice: row.retailPrice,
    chargeBasis: row.chargeBasis, tinting: row.tinting, groupName: nameOf(ATTRIBUTES.serviceGroups, row.serviceGroupId) ?? '', status: row.status,
  })))
  replace(db.catalog.technicalLimits, state.limits.filter(row => row.isActive).map(row => ({
    lensTypeName: nameOf(ATTRIBUTES.lensTypes, row.lensTypeId) ?? '', refractiveIndex: indexOf(row.refractiveIndexId).value,
    sphMin: row.sphMin, sphMax: row.sphMax, cylMin: row.cylMin, cylMax: row.cylMax, mcomp: row.mcomp, ...(row.mcompMode ? { mcompMode: row.mcompMode } : {}),
  })))
  replace(db.quality.defectCodes, state.defectCodes.map(row => ({ id: row.id, code: row.code, name: row.name,
    defectGroupCode: state.defectGroups.find(group => group.id === row.defectGroupId)?.code ?? 'G8', isActive: row.isActive })))
  // Blank suggestions of the Lab Leader (GBR-SA-01): the current conversion table; lens ids of older sample orders are kept.
  const current = currentBlankImport()
  if (current) {
    const adminLensIds = new Set(state.lenses.map(lens => lens.id))
    const existing = db.production.blanks
    for (const blank of current.blanks) {
      const lensIds = current.conversions.filter(row => row.blankCode === blank.blankCode).map(row => row.lensId)
      const target = existing.find(row => row.blankCode === blank.blankCode)
      if (target) Object.assign(target, { lensIds: [...target.lensIds.filter(id => !adminLensIds.has(id)), ...lensIds], addPower: blank.addPower, blankType: blank.blankType })
      else existing.push({ id: nextId(existing), blankCode: blank.blankCode, name: `${blank.refractiveIndex.toFixed(2)} ${blank.materialName}`, base: blank.base ?? 0,
        dia: String(blank.dia ?? ''), refractiveIndex: blank.refractiveIndex, material: blank.materialName, brand: blank.brandName, lensIds,
        addPower: blank.addPower, blankType: blank.blankType })
    }
    for (const blank of existing) {
      if (blank.blankCode && !current.blanks.some(row => row.blankCode === blank.blankCode)) blank.lensIds = blank.lensIds.filter(id => !adminLensIds.has(id))
    }
  }
  setSystemParams(state.parameters.map(row => ({ key: row.key, value: row.value })))
}

function toCatalogItem(lens: MockLens): LensCatalogItem {
  const index = indexOf(lens.refractiveIndexId)
  return {
    id: lens.id, daisyCode: lens.daisyCode, ...(lens.sourceRow ? { sourceRow: lens.sourceRow } : {}), nameDaisy: lens.nameDaisy, nameLw: lens.lwCode ?? '',
    brand: nameOf(ATTRIBUTES.brands, lens.brandId) ?? '', materialName: nameOf(ATTRIBUTES.materials, lens.materialId) ?? '', refractiveIndex: index.value,
    refractiveIndexLabel: lens.refractiveIndexLabel ?? index.value.toFixed(2), lensTypeName: nameOf(ATTRIBUTES.lensTypes, lens.lensTypeId) ?? '',
    designName: nameOf(ATTRIBUTES.designs, lens.designId) ?? '', visualPriorityName: nameOf(ATTRIBUTES.visionZones, lens.visionZoneId),
    coatingName: nameOf(state.coatings, lens.coatingId) ?? '', colorName: nameOf(ATTRIBUTES.colors, lens.colorId), polarxName: nameOf(ATTRIBUTES.colorFeatures, lens.colorFeatureId),
    unitPricePair: lens.retailPricePair ?? 0, unitPriceSingle: lens.retailPricePiece ?? 0,
  }
}

// ---- Price lists (UC-SA-07, 08) ------------------------------------------------------------------------------------

/** The published version in effect today: the latest effective date not after today. */
const currentPriceList = () => state.priceLists.filter(row => row.status !== 'DRAFT' && row.effectiveFrom && row.effectiveFrom <= factoryToday())
  .sort((a, b) => (b.effectiveFrom ?? '').localeCompare(a.effectiveFrom ?? '') || b.id - a.id)[0]

/** Copies the prices of the version in effect to the products / services; earlier published versions become Archived (UC-SA-08 step 8). */
function applyPrices() {
  const current = currentPriceList()
  if (!current) return
  for (const row of state.priceLists) {
    if (row.status === 'PUBLISHED' && row.id !== current.id && (row.effectiveFrom ?? '') <= (current.effectiveFrom ?? '')) row.status = 'ARCHIVED'
  }
  for (const lens of state.lenses) {
    const item = current.items.find(entry => entry.lensProductId === lens.id)
    Object.assign(lens, { retailPricePair: item?.retailPricePair ?? null, retailPricePiece: item?.retailPricePiece ?? null, priceListVersion: item ? current.versionCode : null })
  }
  for (const service of state.services) {
    const item = current.items.find(entry => entry.additionalServiceId === service.id)
    if (item?.retailPricePair) service.retailPrice = item.retailPricePair
  }
}

function applicability(row: MockPriceList): PriceListApplicability | null {
  if (row.status === 'DRAFT') return null
  if (row.status === 'ARCHIVED') return 'PAST'
  return currentPriceList()?.id === row.id ? 'CURRENT' : (row.effectiveFrom ?? '') > factoryToday() ? 'FUTURE' : 'PAST'
}
const missing = (item: MockPriceItem) => item.lensProductId ? !item.retailPricePair || !item.retailPricePiece : !item.retailPricePair
function priceListResponse(row: MockPriceList): PriceListResponse {
  return { id: row.id, versionCode: row.versionCode, effectiveFrom: row.effectiveFrom, status: row.status, applicability: applicability(row), itemCount: row.items.length,
    missingPriceCount: row.items.filter(missing).length, createdBy: row.createdBy, createdAt: row.createdAt, publishedBy: row.publishedBy, publishedAt: row.publishedAt, version: row.version }
}
function priceListDetail(row: MockPriceList): PriceListDetail {
  return { ...priceListResponse(row), items: row.items.map(item => {
    const lens = item.lensProductId ? state.lenses.find(entry => entry.id === item.lensProductId) : undefined
    const service = item.additionalServiceId ? state.services.find(entry => entry.id === item.additionalServiceId) : undefined
    return { ...item, code: lens?.daisyCode ?? service?.serviceCode ?? '-', name: lens?.nameDaisy ?? service?.serviceName ?? '-' }
  }) }
}
function priceItems(items: SavePriceListRequest['items'] | undefined): MockPriceItem[] {
  const seen = new Set<string>()
  return (items ?? []).map((item, index) => {
    const key = item.lensProductId ? `L${item.lensProductId}` : `S${item.additionalServiceId}`
    if (seen.has(key)) throw invalid(`items[${index}]`, 'The product is listed twice.', 'DUPLICATE')
    seen.add(key)
    if (item.lensProductId ? !state.lenses.some(lens => lens.id === item.lensProductId) : !state.services.some(service => service.id === item.additionalServiceId)) {
      throw invalid(`items[${index}]`, 'The product does not exist.', 'INVALID_REFERENCE')
    }
    for (const value of [item.retailPricePair, item.retailPricePiece]) {
      if (value !== null && value !== undefined && (!Number.isInteger(value) || value <= 0 || value > 999_999_999_999)) throw invalid(`items[${index}]`, 'Prices are whole VND amounts above 0.', 'INVALID_FORMAT')
    }
    return { lensProductId: item.lensProductId ?? null, additionalServiceId: item.additionalServiceId ?? null, retailPricePair: item.retailPricePair ?? null,
      retailPricePiece: item.lensProductId ? item.retailPricePiece ?? null : null }
  })
}
function checkVersionCode(value: unknown, exceptId?: number) {
  const code = required('versionCode', value, 20)
  if (!/^[A-Za-z0-9._-]+$/.test(code)) throw invalid('versionCode', 'Letters, digits, ".", "_" and "-" only.', 'INVALID_FORMAT')
  if (state.priceLists.some(row => row.id !== exceptId && row.versionCode.toLowerCase() === code.toLowerCase())) throw conflict('DUPLICATE_RESOURCE', 'The version code already exists.', 'versionCode')
  return code
}
function checkEffective(value: unknown, mandatory: boolean) {
  const date = text(value)
  if (!date) { if (mandatory) throw invalid('effectiveFrom', 'This field is required.', 'REQUIRED'); return null }
  if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) throw invalid('effectiveFrom', 'Invalid date.', 'INVALID_FORMAT')
  if (date < factoryToday()) throw invalid('effectiveFrom', 'The effective date cannot be in the past.', 'RULE_VIOLATION')
  return date
}

function priceLists(method: string, path: string, params: URLSearchParams, body: unknown, actor: MockActor): unknown {
  if (method === 'GET' && path === '/price-lists') {
    const keyword = keywordOf(params); const status = params.get('status')
    const rows = state.priceLists.filter(row => matches(keyword, row.versionCode) && (!status || row.status === status))
      .sort((a, b) => (b.effectiveFrom ?? '9999').localeCompare(a.effectiveFrom ?? '9999') || b.id - a.id)
    return page(rows.map(priceListResponse), params)
  }
  if (method === 'POST' && path === '/price-lists') {
    const request = body as SavePriceListRequest
    const source = request.copyFromId ? state.priceLists.find(row => row.id === request.copyFromId) : undefined
    if (request.copyFromId && !source) throw invalid('copyFromId', 'The source version does not exist.', 'INVALID_REFERENCE')
    const row: MockPriceList = { id: nextId(state.priceLists), versionCode: checkVersionCode(request.versionCode), effectiveFrom: checkEffective(request.effectiveFrom, false),
      status: 'DRAFT', items: source ? structuredClone(source.items) : priceItems(request.items), createdBy: actor.name, createdAt: now(), publishedBy: null, publishedAt: null, version: 0 }
    state.priceLists.push(row); save()
    return priceListDetail(row)
  }
  const match = /^\/price-lists\/(\d+)(\/publish)?$/.exec(path)
  if (!match) return undefined
  const row = state.priceLists.find(item => item.id === Number(match[1]))
  if (!row) throw NOT_FOUND()
  if (method === 'GET' && !match[2]) return priceListDetail(row)
  const request = (body ?? {}) as SavePriceListRequest & { version?: number }
  if (row.status !== 'DRAFT') throw conflict('PRICE_LIST_NOT_DRAFT', 'Only a draft version can be changed or published.')
  checkVersion(row, request.version)
  if (method === 'PUT' && !match[2]) {
    Object.assign(row, { versionCode: checkVersionCode(request.versionCode, row.id), effectiveFrom: checkEffective(request.effectiveFrom, false), items: priceItems(request.items), version: row.version + 1 })
    save()
    return priceListDetail(row)
  }
  if (method === 'POST' && match[2]) {
    checkEffective(row.effectiveFrom, true)
    if (!row.items.length) throw conflict('PRICE_LIST_INCOMPLETE', 'The version has no price.')
    const gaps = row.items.filter(missing).length
    if (gaps) throw conflict('PRICE_LIST_INCOMPLETE', `${gaps} item(s) have no price.`)
    if (state.priceLists.some(other => other.id !== row.id && other.status === 'PUBLISHED' && other.effectiveFrom === row.effectiveFrom)) {
      throw conflict('PRICE_LIST_DATE_CONFLICT', 'Another published version takes effect on the same date.', 'effectiveFrom')
    }
    Object.assign(row, { status: 'PUBLISHED', publishedBy: actor.name, publishedAt: now(), version: row.version + 1 })
    save()
    return priceListDetail(row)
  }
  return undefined
}

// ---- Accounts, roles, employees (UC-SA-01…06) ---------------------------------------------------------------------

const roleRef = (row: MockRole) => ({ id: row.id, code: row.code, name: row.name })
const baseOf = (row: MockRole) => (row.baseRoleId ? state.roles.find(item => item.id === row.baseRoleId) ?? row : row)
const assigned = (roleId: number) => state.accounts.filter(account => account.roleIds.includes(roleId)).length
function roleResponse(row: MockRole): RoleResponse {
  const base = baseOf(row)
  return { id: row.id, code: row.code, name: row.name, description: row.description, type: row.baseRoleId ? 'CUSTOM' : 'DEFAULT', baseRole: roleRef(base),
    dataScope: DATA_SCOPE[base.code] ?? 'ALL', assignedUsers: assigned(row.id), permissionCodes: row.permissionCodes, version: row.version }
}
const liveRoles = () => state.roles.filter(row => !row.deletedAt)

function accountResponse(account: MockAccount): UserAccountResponse {
  const employee = state.employees.find(row => row.id === account.employeeId)
  return { id: account.id, username: account.username, fullName: employee?.fullName ?? account.fullName, email: account.email, phone: account.phone, status: account.status,
    employee: employee ? { id: employee.id, employeeCode: employee.employeeCode, fullName: employee.fullName, department: employee.department } : null,
    roles: account.roleIds.map(id => state.roles.find(row => row.id === id)).filter((row): row is MockRole => !!row).map(roleRef),
    mustChangePassword: account.mustChangePassword, version: account.version }
}

function accountDto(account: MockAccount) {
  const { employee, fullName: _name, ...fields } = accountResponse(account)
  const roles = state.roles.filter(role => account.roleIds.includes(role.id)).map(role => ({
    ...roleRef(role), description: role.description, baseRoleId: role.baseRoleId,
    baseRoleName: role.baseRoleId == null ? null : baseOf(role).name, defaultRole: role.baseRoleId == null,
    active: !role.deletedAt, deletedAt: role.deletedAt, version: role.version,
    permissions: PERMISSIONS.flatMap((permission, index) => role.permissionCodes.includes(permission.code)
      ? [{ id: index + 1, code: permission.code, name: permission.name, permissionGroup: permission.group }] : []),
  }))
  return {
    ...fields, roles,
    employeeId: employee?.id ?? null, employeeCode: employee?.employeeCode ?? null,
    employeeName: employee?.fullName ?? null, employeeDepartment: employee?.department ?? null,
  }
}
/** Role of an employee: the roles of its account; an employee without account counts by department (mock only, SALES). */
function hasRole(row: MockEmployee, role: string): boolean {
  const account = state.accounts.find(item => item.id === row.userId)
  if (!account) return role === 'SALES' && row.department === 'SALES'
  return account.status === 'ACTIVE' && account.roleIds.some(id => { const base = state.roles.find(item => item.id === id); return !!base && baseOf(base).code === role })
}
/** Active Sales for the dealer mock (Reassign Sales in Charge): id, name as shown on the dealer ("Name (KD001)"). */
export function mockActiveSales(): { id: number; name: string }[] {
  return state.employees.filter(row => row.status === 'ACTIVE' && hasRole(row, 'SALES')).map(row => ({ id: row.id, name: row.salesCode ? `${row.fullName} (${row.salesCode})` : row.fullName }))
}

function employeeResponse(row: MockEmployee, includeLinkedUser = true): EmployeeResponse {
  const account = includeLinkedUser ? state.accounts.find(item => item.id === row.userId) : null
  return { id: row.id, employeeCode: row.employeeCode, salesCode: row.salesCode, fullName: row.fullName, phone: row.phone, department: row.department, position: row.position,
    status: row.status, linkedUser: account ? { id: account.id, username: account.username, status: account.status } : null, version: row.version }
}
const isAdmin = (roleIds: number[]) => roleIds.some(id => { const row = state.roles.find(item => item.id === id); return !!row && baseOf(row).code === 'ADMIN' })
const activeAdmins = (except?: number) => state.accounts.filter(account => account.id !== except && account.status === 'ACTIVE' && isAdmin(account.roleIds)).length

/** UC-SA-03 step 6: existing, not deleted, internal roles (an internal account never holds a dealer role), at least one. */
function checkRoles(roleIds: unknown): number[] {
  const ids = [...new Set(Array.isArray(roleIds) ? roleIds.map(Number) : [])]
  if (!ids.length) throw invalid('roleIds', 'Select at least one role.', 'REQUIRED')
  for (const id of ids) {
    const row = liveRoles().find(item => item.id === id)
    if (!row) throw invalid('roleIds', 'The role does not exist.', 'INVALID_REFERENCE')
    if (DEALER_ROLE_CODES.includes(baseOf(row).code)) throw invalid('roleIds', 'Dealer roles cannot be assigned to an internal account.', 'ROLE_INCOMPATIBLE')
  }
  return ids
}
/** Station PIN of an employee: 4 digits (nhóm chốt 25/11); the station login still accepts the 4–6 digit PINs issued before. */
const randomPin = () => String(Math.floor(Math.random() * 10000)).padStart(4, '0')
/** Temporary password (letters + digits, 10 characters) shown once to the Admin; the account must change it at sign-in. */
const randomTempPassword = () => `Tmp${Math.random().toString(36).slice(2, 6)}${Math.floor(100 + Math.random() * 900)}`
const rememberPassword = setMockTemporaryPassword
const checkEmail = (value: unknown, exceptId?: number) => {
  const email = required('email', value, 100)
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) throw invalid('email', 'Invalid e-mail.', 'INVALID_FORMAT')
  if (state.accounts.some(row => row.id !== exceptId && row.email.toLowerCase() === email.toLowerCase())
    || db.accounts.some(row => row.id !== exceptId && String(row.email).toLowerCase() === email.toLowerCase())) throw conflict('DUPLICATE_RESOURCE', 'The e-mail is already used.', 'email')
  return email
}
const checkPhone = (value: unknown, mandatory: boolean) => {
  const phone = text(value)
  if (!phone) { if (mandatory) throw invalid('phone', 'This field is required.', 'REQUIRED'); return null }
  if (!/^0[0-9]{9}$/.test(phone)) throw invalid('phone', 'Phone: 10 digits starting with 0.', 'INVALID_FORMAT')
  return phone
}

function accounts(method: string, path: string, params: URLSearchParams, body: unknown): unknown {
  if (method === 'GET' && path === '/users') {
    const keyword = keywordOf(params); const roleId = numberParam(params, 'roleId'); const status = params.get('status')
    const rows = state.accounts.filter(account => {
      const employee = state.employees.find(row => row.id === account.employeeId)
      return matches(keyword, account.username, account.email, account.phone, employee?.employeeCode, employee?.fullName)
        && (!roleId || account.roleIds.includes(roleId)) && (!status || account.status === status)
    }).sort((a, b) => a.username.localeCompare(b.username))
    return page(rows.map(accountDto), params)
  }
  if (method === 'POST' && path === '/users') {
    const request = body as CreateUserAccountRequest
    const username = required('username', request.username, 50)
    if (!/^[A-Za-z0-9._-]{3,50}$/.test(username)) throw invalid('username', '3–50 letters, digits, ".", "_" or "-".', 'INVALID_FORMAT')
    if (db.accounts.some(row => String(row.username).toLowerCase() === username.toLowerCase())) throw conflict('DUPLICATE_RESOURCE', 'The username already exists.', 'username')
    const email = checkEmail(request.email); const phone = checkPhone(request.phone, true)
    const employee = state.employees.find(row => row.id === Number(request.employeeId))
    if (!employee) throw invalid('employeeId', 'Select an employee.', 'REQUIRED')
    if (employee.status !== 'ACTIVE' || employee.userId) throw invalid('employeeId', 'The employee is inactive or already has an account.', 'EMPLOYEE_NOT_ELIGIBLE')
    const roleIds = checkRoles(request.roleIds)
    const id = Math.max(nextId(state.accounts), ...db.accounts.map(row => Number(row.id) + 1))
    const pin = randomPin(); const temporaryPassword = randomTempPassword()
    const account: MockAccount = { id, username, email, password: temporaryPassword, employeeCode: employee.employeeCode, pin, fullName: employee.fullName, roles: [],
      employeeId: employee.id, dealerId: null, branchId: null, status: 'ACTIVE', phone, roleIds, mustChangePassword: true, version: 0 }
    state.accounts.push(account); employee.userId = id; employee.version += 1
    save()
    rememberPassword(id, temporaryPassword)
    return { ...accountResponse(account), pin, temporaryPassword } satisfies CreatedUserAccountResponse
  }
  const match = /^\/users\/(\d+)(?:\/(roles|activate|deactivate|reset-password|reset-pin))?$/.exec(path)
  if (!match) return undefined
  const account = state.accounts.find(row => row.id === Number(match[1]))
  if (!account) throw NOT_FOUND()
  const action = match[2]
  if (method === 'GET' && !action) return accountDto(account)
  const request = (body ?? {}) as { version?: number }
  checkVersion(account, request.version)
  if (method === 'PUT' && !action) {
    const update = body as UpdateUserAccountRequest
    Object.assign(account, { email: checkEmail(update.email, account.id), phone: checkPhone(update.phone, true), version: account.version + 1 })
  } else if (method === 'PUT' && action === 'roles') {
    const roleIds = checkRoles((body as AssignRolesRequest).roleIds)
    if (isAdmin(account.roleIds) && !isAdmin(roleIds) && account.status === 'ACTIVE' && !activeAdmins(account.id)) {
      throw conflict('LAST_ADMIN', 'The last active System Admin must keep the System Admin role.', 'roleIds')
    }
    Object.assign(account, { roleIds, version: account.version + 1 })
  } else if (method === 'POST' && (action === 'activate' || action === 'deactivate')) {
    const target: AccountStatus = action === 'activate' ? 'ACTIVE' : 'INACTIVE'
    if (account.status === target) return accountResponse(account)
    if (target === 'INACTIVE' && isAdmin(account.roleIds) && !activeAdmins(account.id)) throw conflict('LAST_ADMIN', 'The last active System Admin cannot be deactivated.')
    Object.assign(account, { status: target, version: account.version + 1 })
  } else if (method === 'POST' && action === 'reset-password') {
    // UC-SA-05 (nhóm chốt 25/11: no e-mail): a new temporary password shown once to the Admin, must change at next sign-in;
    // sessions end. Status and roles unchanged.
    const temporaryPassword = randomTempPassword()
    rememberPassword(account.id, temporaryPassword)
    Object.assign(account, { password: temporaryPassword, mustChangePassword: true, version: account.version + 1 })
    save()
    return { temporaryPassword }
  } else if (method === 'POST' && action === 'reset-pin') {
    const employee = state.employees.find(row => row.id === account.employeeId)
    if (!employee) throw conflict('PIN_NOT_SUPPORTED', 'The account is not linked to an employee.')
    const pin = randomPin()
    Object.assign(account, { pin, version: account.version + 1 })
    save()
    return { employeeCode: employee.employeeCode, pin } satisfies ResetPinResponse
  } else return undefined
  save()
  return accountResponse(account)
}

function checkPermissions(codes: unknown, base: MockRole): string[] {
  const list = [...new Set(Array.isArray(codes) ? codes.map(String) : [])]
  if (!list.length) throw invalid('permissionCodes', 'Select at least one permission.', 'REQUIRED')
  // A custom role never exceeds its base role (UC-SA-01, no privilege escalation).
  if (list.some(code => !base.permissionCodes.includes(code))) throw invalid('permissionCodes', 'A custom role cannot exceed its base role.', 'RULE_VIOLATION')
  return list
}
function roles(method: string, path: string, params: URLSearchParams, body: unknown): unknown {
  if (method === 'GET' && path === '/permissions') return PERMISSIONS satisfies PermissionResponse[]
  if (method === 'GET' && path === '/roles') {
    const keyword = keywordOf(params); const type = params.get('type'); const baseRoleId = numberParam(params, 'baseRoleId')
    const rows = liveRoles().map(roleResponse).filter(row => matches(keyword, row.code, row.name) && (!type || row.type === type) && (!baseRoleId || row.baseRole.id === baseRoleId))
    return page(rows, params)
  }
  if (method === 'POST' && path === '/roles') {
    const request = body as SaveRoleRequest
    const code = required('code', request.code, 30).toUpperCase()
    if (!/^[A-Z][A-Z0-9_]{2,29}$/.test(code)) throw invalid('code', 'Starts with a capital letter; 3-30 capitals, digits or "_".', 'INVALID_FORMAT')
    const name = required('name', request.name, 100)
    if (state.roles.some(row => row.code === code)) throw conflict('DUPLICATE_RESOURCE', 'The role code already exists.', 'code')
    if (state.roles.some(row => row.name.toLowerCase() === name.toLowerCase())) throw conflict('DUPLICATE_RESOURCE', 'The role name already exists.', 'name')
    const base = state.roles.find(row => row.id === Number(request.baseRoleId) && !row.baseRoleId)
    if (!base) throw invalid('baseRoleId', 'Select a default base role.', 'REQUIRED')
    const row: MockRole = { id: nextId(state.roles), code, name, description: optional('description', request.description, 255), baseRoleId: base.id,
      permissionCodes: checkPermissions(request.permissionCodes, base), deletedAt: null, version: 0 }
    state.roles.push(row); save()
    return roleResponse(row)
  }
  const match = /^\/roles\/(\d+)$/.exec(path)
  if (!match) return undefined
  const row = liveRoles().find(item => item.id === Number(match[1]))
  if (!row) throw NOT_FOUND()
  if (method === 'GET') return roleResponse(row)
  if (!row.baseRoleId) throw conflict('ROLE_PROTECTED', 'Default roles are read-only.')
  if (method === 'PUT') {
    const request = body as SaveRoleRequest
    checkVersion(row, request.version)
    const name = required('name', request.name, 100)
    if (state.roles.some(item => item.id !== row.id && item.name.toLowerCase() === name.toLowerCase())) throw conflict('DUPLICATE_RESOURCE', 'The role name already exists.', 'name')
    Object.assign(row, { name, description: optional('description', request.description, 255), permissionCodes: checkPermissions(request.permissionCodes, baseOf(row)), version: row.version + 1 })
    save()
    return roleResponse(row)
  }
  if (method === 'DELETE') {
    if (assigned(row.id)) throw conflict('ROLE_IN_USE', 'The role is assigned to accounts (inactive ones included).')
    row.deletedAt = now(); save()
    return null
  }
  return undefined
}

const DEPARTMENTS = ['IT', 'BOARD', 'FINANCE', 'SALES', 'CUSTOMER_SERVICE', 'PRODUCTION', 'QUALITY']
function employees(method: string, path: string, params: URLSearchParams, body: unknown, actor: MockActor): unknown {
  if (method === 'GET' && path === '/employees/lookup' && !params.get('department')) {
    requireRole(actor, 'CS')
    return state.employees.filter(row => row.status === 'ACTIVE' && hasRole(row, 'SALES'))
      .map(({ id, employeeCode, fullName }) => ({ id, employeeCode, fullName, role: 'SALES' }))
  }
  if (method === 'GET' && path === '/employees/lookup') {
    return undefined
  }
  if (method === 'GET' && path === '/employees') {
    const role = params.get('role')
    // The Accountant reads the active Sales only (Reassign Sales in Charge, GBR-AC-05).
    if (role === 'SALES' && actor.roles.includes('ACCOUNTANT')) requireRole(actor, 'ACCOUNTANT')
    else requireRole(actor, 'ADMIN', 'WORKER', 'QC', 'LAB_LEADER', 'CS')
    const keyword = keywordOf(params); const department = params.get('department'); const position = params.get('position'); const status = params.get('status')
    const rows = state.employees.filter(row => matches(keyword, row.employeeCode, row.fullName, row.phone) && (!department || row.department === department)
      && (!position || row.position === position) && (!status || row.status === status) && (!role || hasRole(row, role))).sort((a, b) => a.employeeCode.localeCompare(b.employeeCode))
    return page(rows.map(row => employeeResponse(row, actor.roles.includes('ADMIN'))), params)
  }
  requireRole(actor, 'ADMIN')
  const match = /^\/employees(?:\/(\d+))?$/.exec(path)
  if (!match) return undefined
  const existing = match[1] ? state.employees.find(row => row.id === Number(match[1])) : undefined
  if (method === 'GET' && match[1]) {
    if (!existing) throw NOT_FOUND()
    return employeeResponse(existing)
  }
  if (method !== 'POST' && method !== 'PUT') return undefined
  const request = body as SaveEmployeeRequest
  if (match[1] && !existing) throw NOT_FOUND()
  if (existing) checkVersion(existing, request.version)
  const department = required('department', request.department, 30)
  if (!DEPARTMENTS.includes(department)) throw invalid('department', 'Unknown department.', 'INVALID_REFERENCE')
  const salesCode = optional('salesCode', request.salesCode, 20)
  if (salesCode && department !== 'SALES') throw invalid('salesCode', 'Only Sales employees have a Sales code.', 'RULE_VIOLATION')
  if (salesCode && state.employees.some(row => row.id !== existing?.id && row.salesCode?.toLowerCase() === salesCode.toLowerCase())) throw conflict('DUPLICATE_RESOURCE', 'The Sales code already exists.', 'salesCode')
  const values = { fullName: required('fullName', request.fullName, 100), phone: checkPhone(request.phone, false), department, position: optional('position', request.position, 50),
    salesCode, status: request.status === 'INACTIVE' ? 'INACTIVE' as const : 'ACTIVE' as const }
  if (existing) {
    Object.assign(existing, values, { version: existing.version + 1 }); save()
    return employeeResponse(existing)
  }
  const code = required('employeeCode', request.employeeCode, 20)
  if (!/^[A-Za-z0-9_-]+$/.test(code)) throw invalid('employeeCode', 'Letters, digits, "_" and "-" only.', 'INVALID_FORMAT')
  if (state.employees.some(row => row.employeeCode.toLowerCase() === code.toLowerCase())) throw conflict('DUPLICATE_RESOURCE', 'The employee code already exists.', 'employeeCode')
  const row: MockEmployee = { id: Math.max(nextId(state.employees), 100), employeeCode: code, ...values, userId: null, version: 0 }
  state.employees.push(row); save()
  return employeeResponse(row)
}

// ---- Lens products, imports, technical limits, services (UC-SA-09…12, 14) ----------------------------------------

function lensResponse(lens: MockLens): LensProductResponse {
  const index = indexOf(lens.refractiveIndexId); const reasonList = reasons(lens)
  return { id: lens.id, daisyCode: lens.daisyCode, nameDaisy: lens.nameDaisy, lwCode: lens.lwCode,
    brandId: lens.brandId, brandName: nameOf(ATTRIBUTES.brands, lens.brandId) ?? '-', lensTypeId: lens.lensTypeId, lensTypeName: nameOf(ATTRIBUTES.lensTypes, lens.lensTypeId) ?? '-',
    designId: lens.designId, designName: nameOf(ATTRIBUTES.designs, lens.designId) ?? '-', visionZoneId: lens.visionZoneId, visionZoneName: nameOf(ATTRIBUTES.visionZones, lens.visionZoneId),
    refractiveIndexId: lens.refractiveIndexId, refractiveIndex: index.value, refractiveIndexName: index.name, materialId: lens.materialId, materialName: nameOf(ATTRIBUTES.materials, lens.materialId) ?? '-',
    coatingId: lens.coatingId, coatingName: nameOf(state.coatings, lens.coatingId), colorId: lens.colorId, colorName: nameOf(ATTRIBUTES.colors, lens.colorId),
    colorFeatureId: lens.colorFeatureId, colorFeatureName: nameOf(ATTRIBUTES.colorFeatures, lens.colorFeatureId),
    retailPricePair: lens.retailPricePair, retailPricePiece: lens.retailPricePiece, status: lens.status, availability: reasonList.length ? 'UNAVAILABLE' : 'AVAILABLE',
    unavailableReasons: reasonList, priceListVersion: lens.priceListVersion, blankCount: blankCount(lens.id), version: lens.version }
}
const refIn = (field: string, rows: { id: number }[], value: unknown, mandatory: boolean) => {
  if (value === null || value === undefined || value === '') { if (mandatory) throw invalid(field, 'This field is required.', 'REQUIRED'); return null }
  if (!rows.some(row => row.id === Number(value))) throw invalid(field, 'Unknown value.', 'INVALID_REFERENCE')
  return Number(value)
}
function lensValues(request: SaveLensProductRequest, exceptId?: number) {
  const daisyCode = required('daisyCode', request.daisyCode, 30)
  if (state.lenses.some(row => row.id !== exceptId && row.daisyCode.toLowerCase() === daisyCode.toLowerCase())) throw conflict('DUPLICATE_RESOURCE', 'The Daisy code already exists.', 'daisyCode')
  return { daisyCode, nameDaisy: required('nameDaisy', request.nameDaisy, 150), lwCode: optional('lwCode', request.lwCode, 20),
    brandId: refIn('brandId', ATTRIBUTES.brands, request.brandId, true) as number, lensTypeId: refIn('lensTypeId', ATTRIBUTES.lensTypes, request.lensTypeId, true) as number,
    designId: refIn('designId', ATTRIBUTES.designs, request.designId, true) as number, visionZoneId: refIn('visionZoneId', ATTRIBUTES.visionZones, request.visionZoneId, false),
    refractiveIndexId: refIn('refractiveIndexId', ATTRIBUTES.refractiveIndexes, request.refractiveIndexId, true) as number,
    materialId: refIn('materialId', ATTRIBUTES.materials, request.materialId, true) as number, coatingId: refIn('coatingId', state.coatings, request.coatingId, false),
    colorId: refIn('colorId', ATTRIBUTES.colors, request.colorId, false), colorFeatureId: refIn('colorFeatureId', ATTRIBUTES.colorFeatures, request.colorFeatureId, false),
    status: (['ACTIVE', 'HIDDEN', 'INACTIVE'] as const).find(value => value === request.status) ?? 'ACTIVE' }
}
/** BE: only the services with no rule, or a rule matching the lens type and its minimum index (service_rule). */
const serviceFits = (row: MockService, lens: MockLens) => !row.rules.length
  || row.rules.some(rule => (rule.lensTypeId == null || rule.lensTypeId === lens.lensTypeId) && (rule.minIndexValue == null || indexOf(lens.refractiveIndexId).value >= rule.minIndexValue))
/**
 * Order form lists in the backend shape of develop 5a81511 (paths of the BE): GET /lens-products (LensProductController),
 * GET /additional-services[?lensProductId=] (AdditionalServiceController) + the fields the FE keeps; GET
 * /catalog/technical-limits without admin=true (BE removed it, FE keeps it, BE-MISSING). The Admin variants stay on
 * /catalog/lens-products and /catalog/additional-services (ADMIN, below).
 */
function catalogFormList(method: string, path: string, params: URLSearchParams): unknown {
  if (method !== 'GET') return undefined
  if (path === '/lens-products') {
    return state.lenses.filter(lens => !reasons(lens).length).map((lens): LensProductDto => {
      const index = indexOf(lens.refractiveIndexId)
      return { id: lens.id, daisyCode: lens.daisyCode, nameDaisy: lens.nameDaisy, brandId: lens.brandId, brandName: nameOf(ATTRIBUTES.brands, lens.brandId) ?? '',
        lensTypeId: lens.lensTypeId, lensTypeName: nameOf(ATTRIBUTES.lensTypes, lens.lensTypeId) ?? '', lensDesignId: lens.designId, lensDesignName: nameOf(ATTRIBUTES.designs, lens.designId),
        visionZoneId: lens.visionZoneId, visionZoneName: nameOf(ATTRIBUTES.visionZones, lens.visionZoneId),
        refractiveIndexId: lens.refractiveIndexId, refractiveIndexName: lens.refractiveIndexLabel ?? index.value.toFixed(2),
        lensMaterialId: lens.materialId, lensMaterialName: nameOf(ATTRIBUTES.materials, lens.materialId),
        coatingId: lens.coatingId, coatingName: nameOf(state.coatings, lens.coatingId), lensColorId: lens.colorId, lensColorName: nameOf(ATTRIBUTES.colors, lens.colorId),
        colorFeatureId: lens.colorFeatureId, colorFeatureName: nameOf(ATTRIBUTES.colorFeatures, lens.colorFeatureId),
        retailPricePair: lens.retailPricePair ?? 0, retailPricePiece: lens.retailPricePiece ?? 0,
        lwCode: lens.lwCode, ...(lens.sourceRow ? { sourceRow: lens.sourceRow } : {}) }
    })
  }
  if (path === '/catalog/technical-limits' && params.get('admin') !== 'true') {
    return state.limits.filter(row => row.isActive).map((row): TechnicalLimitDto => ({ lensTypeId: row.lensTypeId, refractiveIndexId: row.refractiveIndexId,
      lensDesignId: row.lensDesignId, sphMin: row.sphMin, sphMax: row.sphMax, cylMin: row.cylMin, cylMax: row.cylMax, mcomp: row.mcomp, ...(row.mcompMode ? { mcompMode: row.mcompMode } : {}) }))
  }
  if (path === '/additional-services') {
    const lensProductId = numberParam(params, 'lensProductId')
    const lens = lensProductId ? state.lenses.find(row => row.id === lensProductId && row.status === 'ACTIVE') : undefined
    if (lensProductId && !lens) throw NOT_FOUND()
    return state.services.filter(row => !row.deletedAt && row.status === 'ACTIVE' && (!lens || (!row.isMandatoryOverLimit && serviceFits(row, lens))))
      .map((row): ServiceDto => ({ id: row.id, name: row.serviceName, serviceGroupId: row.serviceGroupId, serviceGroupName: nameOf(ATTRIBUTES.serviceGroups, row.serviceGroupId) ?? '',
        retailPrice: row.retailPrice, priceUnit: row.priceUnit, serviceCode: row.serviceCode, referenceName: row.referenceName, chargeBasis: row.chargeBasis, tinting: row.tinting,
        mirrorCoating: row.serviceCode === 'MIRROR' }))
  }
  return undefined
}
/** Internal roles of the lookup (UC-DR-09); dealers, branches and Sales get 403 (GBR-DR-12). */
const LOOKUP_ROLES = ['ADMIN', 'DIRECTOR', 'ACCOUNTANT', 'CS', 'LAB_LEADER']
/**
 * Lookup of finished lenses and blanks (UC-DR-09, GBR-DR-12): GET /catalog/attributes, GET /catalog/lens-products without
 * includeUnavailable (ACTIVE lenses, including "No price" / "Not for sale"; prices omitted for the Lab Leader, file 00 §2),
 * GET /blanks with a page (coded blanks of the current import version). GET /blanks?lensId= stays with mockProduction.
 */
function lensBlankLookup(method: string, path: string, params: URLSearchParams, actor: MockActor): unknown {
  if (method !== 'GET') return undefined
  const lookupLenses = path === '/catalog/lens-products' && params.get('includeUnavailable') !== 'true'
  const lookupBlanks = path === '/blanks' && params.has('page')
  if (path !== '/catalog/attributes' && !lookupLenses && !lookupBlanks) return undefined
  requireRole(actor, ...LOOKUP_ROLES)
  if (path === '/catalog/attributes') return catalogAttributes()
  const index = numberParam(params, 'refractiveIndexId'); const material = numberParam(params, 'materialId'); const keyword = keywordOf(params)
  if (lookupLenses) {
    const [type, design, coating, color, feature] = ['lensTypeId', 'designId', 'coatingId', 'colorId', 'colorFeatureId'].map(name => numberParam(params, name))
    const hidePrice = actor.roles.includes('LAB_LEADER') && !actor.roles.includes('DIRECTOR')
    const rows = state.lenses.filter(lens => lens.status === 'ACTIVE' && matches(keyword, lens.daisyCode, lens.lwCode, lens.nameDaisy)
      && (!type || lens.lensTypeId === type) && (!design || lens.designId === design) && (!coating || lens.coatingId === coating)
      && (!index || lens.refractiveIndexId === index) && (!material || lens.materialId === material) && (!color || lens.colorId === color)
      && (!feature || lens.colorFeatureId === feature))
      .map(lensResponse).map(row => (hidePrice ? { ...row, retailPricePair: null, retailPricePiece: null, priceListVersion: null } : row))
    return page(rows, params)
  }
  const [dia, base, add, brand] = ['dia', 'base', 'addPower', 'brandId'].map(name => numberParam(params, name)); const blankType = params.get('blankType')
  const indexValue = index ? indexOf(index).value : undefined; const materialName = material ? nameOf(ATTRIBUTES.materials, material) : undefined
  const brandName = brand ? nameOf(ATTRIBUTES.brands, brand) : undefined
  const ids = new Map(db.production.blanks.map(row => [row.blankCode, row.id]))
  const rows = (currentBlankImport()?.blanks ?? []).filter(row => row.blankCode && matches(keyword, row.blankCode)
    && (indexValue === undefined || row.refractiveIndex === indexValue) && (materialName === undefined || row.materialName === materialName)
    && (brandName === undefined || row.brandName === brandName) && (dia === undefined || row.dia === dia) && (base === undefined || row.base === base)
    && (add === undefined || row.addPower === add) && (!blankType || row.blankType === blankType))
    .map((row, position): BlankSuggestionResponse => ({ id: ids.get(row.blankCode) ?? 5000 + position, blankCode: row.blankCode, name: `${row.refractiveIndex.toFixed(2)} ${row.materialName}`,
      base: row.base, dia: row.dia == null ? null : String(row.dia), refractiveIndex: row.refractiveIndex, material: row.materialName, brand: row.brandName,
      addPower: row.addPower, blankType: row.blankType }))
  return page(rows, params)
}
function lensProducts(method: string, path: string, params: URLSearchParams, body: unknown): unknown {
  if (method === 'GET' && path === '/catalog/lens-products') {
    const keyword = keywordOf(params); const availability = params.get('availability')
    const [type, index, coating] = [numberParam(params, 'lensTypeId'), numberParam(params, 'refractiveIndexId'), numberParam(params, 'coatingId')]
    const rows = state.lenses.map(lensResponse).filter(row => matches(keyword, row.daisyCode, row.lwCode, row.nameDaisy) && (!type || row.lensTypeId === type)
      && (!index || row.refractiveIndexId === index) && (!coating || row.coatingId === coating) && (!availability || row.availability === availability))
    return page(rows, params)
  }
  if (method === 'POST' && path === '/catalog/lens-products') {
    const lens: MockLens = { id: Math.max(nextId(state.lenses), 1000), ...lensValues(body as SaveLensProductRequest), retailPricePair: null, retailPricePiece: null,
      priceListVersion: null, sourceRow: null, refractiveIndexLabel: null, version: 0 }
    state.lenses.push(lens); save()
    return lensResponse(lens)
  }
  const match = /^\/catalog\/lens-products\/(\d+)$/.exec(path)
  if (!match) return undefined
  const lens = state.lenses.find(row => row.id === Number(match[1]))
  if (!lens) throw NOT_FOUND()
  if (method === 'GET') return lensResponse(lens)
  if (method === 'PUT') {
    const request = body as SaveLensProductRequest
    checkVersion(lens, request.version)
    Object.assign(lens, lensValues(request, lens.id), { version: lens.version + 1 }); save()
    return lensResponse(lens)
  }
  return undefined
}

const ERROR_FILE = /error|loi|lỗi/i
function checkFile(fileName: string) {
  if (!fileName) throw invalid('file', 'Select a file.', 'REQUIRED')
  if (!/\.xlsx$/i.test(fileName)) throw invalid('file', 'Only .xlsx files are supported.', 'FILE_UNSUPPORTED')
}
function importVersion(row: MockImport): CatalogImportVersion {
  return { id: row.id, importType: row.importType, versionNo: row.versionNo, fileName: row.fileName, rowCount: row.rowCount, rowsChanged: row.rowsChanged, isCurrent: row.isCurrent,
    importedBy: row.importedBy, importedAt: row.importedAt, ...(row.importType === 'BLANK' ? { blankCount: row.blanks.length, conversionCount: row.conversions.length } : {}) }
}
function newImport(type: 'LENS' | 'BLANK', fileName: string, rowCount: number, rowsChanged: number, actor: MockActor, blanks: MockBlankRow[] = [], conversions: MockImport['conversions'] = []) {
  for (const row of state.imports) if (row.importType === type) row.isCurrent = false
  const row: MockImport = { id: nextId(state.imports), importType: type, versionNo: state.imports.filter(item => item.importType === type).length + 1, fileName, rowCount, rowsChanged,
    isCurrent: true, importedBy: actor.name, importedAt: now(), blanks, conversions }
  state.imports.push(row)
  return row
}

/** UC-SA-12 (FILE-01). Simulated file: two new products (no price yet → Unavailable) and one renamed product. Valid rows are imported. */
function lensImport(body: { dryRun?: boolean; fileNames?: string[] }, actor: MockActor): CatalogImportResult {
  const fileName = text(body.fileNames?.[0]); checkFile(fileName)
  const sample = state.lenses[0]
  const incoming = [
    { daisyCode: '019001', nameDaisy: 'Tròng kính ZENOPTIC SV P-VIEW 1.56 UVCARE COAT ONE', refractiveIndexId: 3 },
    { daisyCode: '019002', nameDaisy: 'Tròng kính ZENOPTIC SV P-VIEW 1.67 UVCARE HYD CRYSTAL', refractiveIndexId: 5 },
  ]
  const rows: ImportRowResult[] = incoming.map((item, index) => {
    const existing = state.lenses.find(lens => lens.daisyCode === item.daisyCode)
    return { sheet: 'Products', row: index + 2, code: item.daisyCode, name: item.nameDaisy, action: existing ? 'UNCHANGED' : 'ADD', errors: [],
      availability: existing ? lensResponse(existing).availability : 'UNAVAILABLE', unavailableReasons: existing ? reasons(existing) : ['NO_PRICE', 'NO_BLANK'] }
  })
  const renamed = `${sample.nameDaisy.replace(/ \(cập nhật\)$/, '')} (cập nhật)`
  rows.push({ sheet: 'Products', row: 4, code: sample.daisyCode, name: renamed, action: sample.nameDaisy === renamed ? 'UNCHANGED' : 'CHANGE', errors: [],
    availability: lensResponse(sample).availability, unavailableReasons: reasons(sample) })
  if (ERROR_FILE.test(fileName)) {
    rows.push({ sheet: 'Products', row: 5, code: sample.daisyCode, name: sample.nameDaisy, action: 'CHANGE', errors: ['Mã Daisy bị trùng trong file.'] },
      { sheet: 'Products', row: 6, code: '', name: 'Tròng kính ZENOPTIC SV 1.60', action: 'ADD', errors: ['Thiếu mã Daisy.', 'Chiết suất "1.61" không có trong danh mục.'] })
  }
  const valid = rows.filter(row => !row.errors.length && row.action !== 'UNCHANGED')
  const result: CatalogImportResult = { dryRun: !!body.dryRun, fileName, rows, added: valid.filter(row => row.action === 'ADD').length,
    changed: valid.filter(row => row.action === 'CHANGE').length, removed: 0, rejected: rows.filter(row => row.errors.length).length, version: null, lensesWithoutBlank: [] }
  if (body.dryRun) return result
  if (!valid.length) throw conflict('IMPORT_NOTHING_TO_SAVE', 'The file has no valid change to import.')
  for (const row of valid) {
    if (row.action === 'CHANGE') { sample.nameDaisy = row.name; sample.version += 1; continue }
    const item = incoming.find(entry => entry.daisyCode === row.code)
    if (item) state.lenses.push({ ...sample, ...item, id: Math.max(nextId(state.lenses), 1000), lwCode: null, coatingId: COATING_SEED[0].id, retailPricePair: null,
      retailPricePiece: null, priceListVersion: null, sourceRow: null, refractiveIndexLabel: null, status: 'ACTIVE', version: 0 })
  }
  result.version = importVersion(newImport('LENS', fileName, rows.length, valid.length, actor))
  save()
  return result
}

/**
 * UC-SA-14 (FILE-05), all-or-nothing. Simulated file: the current blanks plus a 1.70 blank and Base 5 for BL-156-B4-70; the
 * conversion rows of the current version without the first lens (it shows in the "priced lenses without blank" list).
 */
function blankImport(body: { dryRun?: boolean; fileNames?: string[] }, actor: MockActor): CatalogImportResult {
  const fileName = text(body.fileNames?.[0]); checkFile(fileName)
  const current = currentBlankImport()
  const blanks: MockBlankRow[] = (current?.blanks ?? []).map(blank => blank.blankCode === 'BL-156-B4-70' ? { ...blank, base: 5 } : blank)
  if (!blanks.some(blank => blank.blankCode === 'BL-170-B4-70')) blanks.push({ blankCode: 'BL-170-B4-70', brandName: 'Sample Optical', refractiveIndex: 1.7, materialName: 'Organic', base: 4, dia: 70, addPower: null, blankType: 'SV' })
  const dropped = state.lenses[0]?.id
  const conversions = (current?.conversions ?? []).filter(row => row.lensId !== dropped)
  const rows: ImportRowResult[] = []
  blanks.forEach((blank, index) => {
    const before = current?.blanks.find(row => row.blankCode === blank.blankCode)
    const action = !before ? 'ADD' : JSON.stringify(before) === JSON.stringify(blank) ? 'UNCHANGED' : 'CHANGE'
    if (action !== 'UNCHANGED') rows.push({ sheet: 'Blanks', row: index + 2, code: blank.blankCode, name: `${blank.refractiveIndex.toFixed(2)} · Base ${blank.base ?? '-'} · Dia ${blank.dia ?? '-'}`, action, errors: [] })
  })
  for (const row of current?.conversions ?? []) {
    if (!conversions.includes(row)) {
      const lens = state.lenses.find(item => item.id === row.lensId)
      rows.push({ sheet: 'Conversion', row: 0, code: `${lens?.daisyCode ?? row.lensId} → ${row.blankCode}`, name: lens?.nameDaisy ?? '-', action: 'REMOVE', errors: [] })
    }
  }
  if (ERROR_FILE.test(fileName)) {
    rows.push({ sheet: 'Blanks', row: 7, code: 'BL-160-B2-70', name: 'BL-160-B2-70', action: 'CHANGE', errors: ['Mã phôi bị trùng.'] },
      { sheet: 'Conversion', row: 12, code: '099999 → BL-150-B4-70', name: '-', action: 'ADD', errors: ['Mã Daisy không có trong danh mục tròng.'] },
      { sheet: 'Blanks', row: 9, code: 'BL-174-X', name: '-', action: 'ADD', errors: ['Base phải là số.'] })
  }
  const rejected = rows.filter(row => row.errors.length).length
  const withoutBlank = state.lenses.filter(lens => lens.retailPricePair && lens.retailPricePiece && !conversions.some(row => row.lensId === lens.id))
    .map(lens => ({ id: lens.id, daisyCode: lens.daisyCode, nameDaisy: lens.nameDaisy }))
  const result: CatalogImportResult = { dryRun: !!body.dryRun, fileName, rows, added: rows.filter(row => row.action === 'ADD' && !row.errors.length).length,
    changed: rows.filter(row => row.action === 'CHANGE' && !row.errors.length).length, removed: rows.filter(row => row.action === 'REMOVE').length, rejected, version: null,
    lensesWithoutBlank: withoutBlank }
  if (body.dryRun) return result
  if (rejected) throw invalid('file', 'The file has errors; nothing was imported.', 'IMPORT_HAS_ERRORS')
  result.version = importVersion(newImport('BLANK', fileName, blanks.length + conversions.length, rows.length, actor, blanks, conversions))
  save()
  return result
}

function imports(method: string, path: string, params: URLSearchParams, body: unknown, actor: MockActor): unknown {
  if (method === 'POST' && path === '/catalog/lens-imports') return lensImport({ ...(body as object), dryRun: params.get('dryRun') === 'true' }, actor)
  if (method === 'POST' && path === '/catalog/blank-imports') return blankImport({ ...(body as object), dryRun: params.get('dryRun') === 'true' }, actor)
  if (method === 'GET' && (path === '/catalog/blank-imports' || path === '/catalog/lens-imports')) {
    const type = path.includes('blank') ? 'BLANK' : 'LENS'
    return state.imports.filter(row => row.importType === type).sort((a, b) => b.versionNo - a.versionNo).map(importVersion)
  }
  const match = /^\/catalog\/blank-imports\/(\d+)$/.exec(path)
  if (method === 'GET' && match) {
    const row = state.imports.find(item => item.id === Number(match[1]) && item.importType === 'BLANK')
    if (!row) throw NOT_FOUND()
    return { ...importVersion(row), blanks: row.blanks.map((blank, index) => ({ id: index + 1, ...blank })),
      conversions: row.conversions.map(item => { const lens = state.lenses.find(entry => entry.id === item.lensId); return { daisyCode: lens?.daisyCode ?? String(item.lensId), nameDaisy: lens?.nameDaisy ?? '-', blankCode: item.blankCode } }) } satisfies BlankImportDetail
  }
  return undefined
}

function limitResponse(row: MockLimit): TechnicalLimitAdminResponse {
  const index = indexOf(row.refractiveIndexId)
  return { id: row.id, lensTypeId: row.lensTypeId, lensTypeName: nameOf(ATTRIBUTES.lensTypes, row.lensTypeId) ?? '-', refractiveIndexId: row.refractiveIndexId, refractiveIndex: index.value,
    refractiveIndexName: index.name, lensDesignId: row.lensDesignId, lensDesignName: nameOf(ATTRIBUTES.designs, row.lensDesignId), sphMin: row.sphMin, sphMax: row.sphMax,
    cylMin: row.cylMin, cylMax: row.cylMax, mcomp: row.mcomp, isActive: row.isActive, version: row.version }
}
function limitValues(request: SaveTechnicalLimitRequest, exceptId?: number) {
  const value = (field: keyof SaveTechnicalLimitRequest) => {
    const raw = request[field]
    if (raw === null || raw === undefined || String(raw) === '') throw invalid(field, 'This field is required.', 'REQUIRED')
    const number = Number(raw)
    if (!Number.isFinite(number) || Math.abs(number) > 999.99 || Math.round(number * 100) !== number * 100) throw invalid(field, 'A number with at most 2 decimals.', 'INVALID_FORMAT')
    return number
  }
  const values = { lensTypeId: refIn('lensTypeId', ATTRIBUTES.lensTypes, request.lensTypeId, true) as number,
    refractiveIndexId: refIn('refractiveIndexId', ATTRIBUTES.refractiveIndexes, request.refractiveIndexId, true) as number,
    lensDesignId: refIn('lensDesignId', ATTRIBUTES.designs, request.lensDesignId, false), sphMin: value('sphMin'), sphMax: value('sphMax'), cylMin: value('cylMin'), cylMax: value('cylMax'), mcomp: value('mcomp') }
  if (values.sphMin > values.sphMax) throw invalid('sphMax', 'The maximum must not be below the minimum.', 'RULE_VIOLATION')
  if (values.cylMin > values.cylMax) throw invalid('cylMax', 'The maximum must not be below the minimum.', 'RULE_VIOLATION')
  if (values.mcomp <= 0) throw invalid('mcomp', 'Mcomp must be above 0.', 'RULE_VIOLATION')
  if (state.limits.some(row => row.id !== exceptId && row.isActive && row.lensTypeId === values.lensTypeId && row.refractiveIndexId === values.refractiveIndexId && row.lensDesignId === values.lensDesignId)) {
    throw conflict('DUPLICATE_RESOURCE', 'A limit already exists for this lens type, index and design.', 'lensTypeId')
  }
  return values
}
function limits(method: string, path: string, params: URLSearchParams, body: unknown): unknown {
  if (method === 'GET' && path === '/catalog/technical-limits') {
    const [type, index] = [numberParam(params, 'lensTypeId'), numberParam(params, 'refractiveIndexId')]
    return page(state.limits.filter(row => row.isActive && (!type || row.lensTypeId === type) && (!index || row.refractiveIndexId === index)).map(limitResponse), params)
  }
  if (method === 'POST' && path === '/catalog/technical-limits') {
    const row: MockLimit = { id: nextId(state.limits), ...limitValues(body as SaveTechnicalLimitRequest), isActive: true, version: 0 }
    state.limits.push(row); save()
    return limitResponse(row)
  }
  const match = /^\/catalog\/technical-limits\/(\d+)$/.exec(path)
  if (!match) return undefined
  const row = state.limits.find(item => item.id === Number(match[1]) && item.isActive)
  if (!row) throw NOT_FOUND()
  if (method === 'PUT') {
    const request = body as SaveTechnicalLimitRequest
    checkVersion(row, request.version)
    Object.assign(row, limitValues(request, row.id), { version: row.version + 1 }); save()
    return limitResponse(row)
  }
  if (method === 'DELETE') { Object.assign(row, { isActive: false, version: row.version + 1 }); save(); return null }
  return undefined
}

function serviceResponse(row: MockService): AdditionalServiceAdminResponse {
  return { id: row.id, serviceCode: row.serviceCode, serviceName: row.serviceName, serviceGroupId: row.serviceGroupId, groupName: nameOf(ATTRIBUTES.serviceGroups, row.serviceGroupId) ?? '-',
    retailPrice: row.retailPrice, priceUnit: row.priceUnit, note: row.note, status: row.status, isMandatoryOverLimit: row.isMandatoryOverLimit, rules: row.rules, tintType: row.tintType ?? null, version: row.version }
}
function services(method: string, path: string, params: URLSearchParams, body: unknown): unknown {
  if (method === 'GET' && path === '/catalog/additional-services') {
    const keyword = keywordOf(params); const group = numberParam(params, 'serviceGroupId'); const status = params.get('status')
    return page(state.services.filter(row => !row.deletedAt && matches(keyword, row.serviceCode, row.serviceName) && (!group || row.serviceGroupId === group)
      && (!status || row.status === status)).map(serviceResponse), params)
  }
  const match = /^\/catalog\/additional-services(?:\/(\d+))?$/.exec(path)
  if (!match) return undefined
  const existing = match[1] ? state.services.find(row => row.id === Number(match[1]) && !row.deletedAt) : undefined
  if (match[1] && !existing) throw NOT_FOUND()
  if (method === 'DELETE' && existing) {
    if (existing.isMandatoryOverLimit) throw conflict('SERVICE_PROTECTED', 'The over-limit processing service is required by the order rules (GBR-CM-02).')
    existing.deletedAt = now(); save()
    return null
  }
  if (method !== 'POST' && method !== 'PUT') return undefined
  const request = body as SaveAdditionalServiceRequest
  if (existing) checkVersion(existing, request.version)
  const serviceName = required('serviceName', request.serviceName, 150)
  if (state.services.some(row => row.id !== existing?.id && !row.deletedAt && row.serviceName.toLowerCase() === serviceName.toLowerCase())) throw conflict('DUPLICATE_RESOURCE', 'The service name already exists.', 'serviceName')
  const price = Number(request.retailPrice)
  if (!Number.isInteger(price) || price <= 0 || price > 999_999_999_999) throw invalid('retailPrice', 'A whole VND amount above 0.', 'INVALID_FORMAT')
  const status = request.status === 'INACTIVE' ? 'INACTIVE' as const : 'ACTIVE' as const
  if (existing?.isMandatoryOverLimit && status === 'INACTIVE') throw conflict('SERVICE_PROTECTED', 'The over-limit processing service is required by the order rules (GBR-CM-02).', 'status')
  const rules = (Array.isArray(request.rules) ? request.rules : []).map(rule => ({ lensTypeId: refIn('rules', ATTRIBUTES.lensTypes, rule.lensTypeId, false),
    minIndexValue: rule.minIndexValue === null || rule.minIndexValue === undefined ? null : Number(rule.minIndexValue),
    photochromicAllowed: rule.photochromicAllowed ?? true, photochromicRequired: rule.photochromicRequired ?? false }))
  const priceUnit = request.priceUnit === 'PIECE' || request.priceUnit === 'ORDER' ? request.priceUnit : 'PAIR' as const
  const values = { serviceName, serviceGroupId: refIn('serviceGroupId', ATTRIBUTES.serviceGroups, request.serviceGroupId, true) as number, retailPrice: price, priceUnit,
    note: optional('note', request.note, 255), status, rules, tintType: request.tintType ?? null, chargeBasis: priceUnit === 'PIECE' ? 'eye' : 'order' }
  if (existing) { Object.assign(existing, values, { version: existing.version + 1 }); save(); return serviceResponse(existing) }
  const code = required('serviceCode', request.serviceCode, 6)
  if (!/^[0-9]{6}$/.test(code)) throw invalid('serviceCode', 'The service code has 6 digits.', 'INVALID_FORMAT')
  if (state.services.some(row => row.serviceCode === code)) throw conflict('DUPLICATE_RESOURCE', 'The service code already exists.', 'serviceCode')
  const row: MockService = { id: nextId(state.services), serviceCode: code, referenceName: serviceName, ...values, isMandatoryOverLimit: false, tinting: false, deletedAt: null, version: 0 }
  state.services.push(row); save()
  return serviceResponse(row)
}

// ---- Production stages and steps (UC-SA-15) -----------------------------------------------------------------------

const stageRows = () => database.production.stages as Omit<ProductionStageResponse, 'standardMinutes'>[]
function stages(): ProductionStageResponse[] {
  return stageRows().map(stage => {
    const steps = state.steps.filter(step => step.stageId === stage.id).sort((a, b) => a.seq - b.seq)
    // TODO(BE-V11, gap C13): the fast-finish flag still uses the per-stage table STANDARD_MINUTES, not the step minutes.
    return { ...stage, standardMinutes: STANDARD_MINUTES[stage.stageCode] ?? null, isBatch: BATCH_STAGE_IDS.includes(stage.id), isActive: true, steps: steps satisfies ProductionStepResponse[] }
  })
}
function stepValues(stageId: number, request: SaveProductionStepRequest, exceptId?: number) {
  const name = required('name', request.name, 60)
  if (state.steps.some(step => step.id !== exceptId && step.stageId === stageId && step.name.toLowerCase() === name.toLowerCase())) throw conflict('DUPLICATE_RESOURCE', 'The step name already exists in this stage.', 'name')
  const seq = Number(request.seq)
  if (!Number.isInteger(seq) || seq < 1 || seq > 99) throw invalid('seq', 'A whole number from 1 to 99.', 'INVALID_FORMAT')
  if (state.steps.some(step => step.id !== exceptId && step.stageId === stageId && step.seq === seq)) throw conflict('DUPLICATE_RESOURCE', 'Another step has this order.', 'seq')
  const minutes = request.stdMinutes === null || request.stdMinutes === undefined || String(request.stdMinutes) === '' ? null : Number(request.stdMinutes)
  if (minutes !== null && (!Number.isInteger(minutes) || minutes < 1 || minutes > 600)) throw invalid('stdMinutes', 'Standard minutes: a whole number from 1 to 600.', 'RULE_VIOLATION')
  return { name, seq, stdMinutes: minutes }
}
function production(method: string, path: string, body: unknown, actor: MockActor): unknown {
  if (method === 'GET' && path === '/catalog/production-stages') return stages()
  if (!/^\/(production-stages|production-steps)/.test(path)) return undefined
  requireRole(actor, 'ADMIN', 'LAB_LEADER')
  const addStep = /^\/production-stages\/(\d+)\/steps$/.exec(path)
  if (method === 'POST' && addStep) {
    const stage = stageRows().find(row => row.id === Number(addStep[1]))
    if (!stage) throw NOT_FOUND()
    const step: MockStep = { id: nextId(state.steps), stageId: stage.id, ...stepValues(stage.id, body as SaveProductionStepRequest), isQcStep: false, isActive: true, version: 0 }
    state.steps.push(step); save()
    return step
  }
  const stepPath = /^\/production-steps\/(\d+)(?:\/(activate|deactivate))?$/.exec(path)
  if (stepPath) {
    const step = state.steps.find(row => row.id === Number(stepPath[1]))
    if (!step) throw NOT_FOUND()
    const request = (body ?? {}) as SaveProductionStepRequest
    checkVersion(step, request.version)
    if (method === 'PUT' && !stepPath[2]) Object.assign(step, stepValues(step.stageId, request, step.id))
    else if (method === 'POST' && stepPath[2]) {
      // QC gates stay mandatory (QC1, QC2): they cannot be switched off.
      if (step.isQcStep && stepPath[2] === 'deactivate') throw conflict('QC_STEP_REQUIRED', 'QC steps cannot be deactivated.')
      step.isActive = stepPath[2] === 'activate'
    } else return undefined
    step.version += 1; save()
    return step
  }
  return undefined
}

// ---- Defect groups and codes (UC-SA-16) ---------------------------------------------------------------------------

function defectCodeResponse(row: MockDefectCode, usage: Record<number, number>): DefectCodeResponse {
  return { id: row.id, code: row.code, name: row.name, defectGroupCode: state.defectGroups.find(group => group.id === row.defectGroupId)?.code ?? 'G8',
    isActive: row.isActive, defectGroupId: row.defectGroupId, usageCount: usage[row.id] ?? 0, version: row.version }
}
function defects(method: string, path: string, params: URLSearchParams, body: unknown, actor: MockActor): unknown {
  if (method === 'GET' && path === '/catalog/defect-codes') {
    const usage = params.get('includeInactive') === 'true' ? mockDefectCodeUsage() : {}
    return state.defectCodes.filter(row => row.isActive || params.get('includeInactive') === 'true').map(row => defectCodeResponse(row, usage))
  }
  if (method === 'GET' && path === '/catalog/defect-groups') return state.defectGroups
  if (!/^\/catalog\/defect-(codes|groups)/.test(path) || method === 'GET') return undefined
  requireRole(actor, 'ADMIN', 'LAB_LEADER')
  const group = /^\/catalog\/defect-groups\/(\d+)$/.exec(path)
  if (method === 'PUT' && group) {
    const row = state.defectGroups.find(item => item.id === Number(group[1]))
    if (!row) throw NOT_FOUND()
    const request = body as { name: string; version?: number }
    checkVersion(row, request.version)
    Object.assign(row, { name: required('name', request.name, 100), version: row.version + 1 }); save()
    return row
  }
  const match = /^\/catalog\/defect-codes(?:\/(\d+))?(?:\/(activate|deactivate))?$/.exec(path)
  if (!match) return undefined
  const existing = match[1] ? state.defectCodes.find(row => row.id === Number(match[1])) : undefined
  if (match[1] && !existing) throw NOT_FOUND()
  const usage = mockDefectCodeUsage()
  const request = (body ?? {}) as SaveDefectCodeRequest
  if (existing) checkVersion(existing, request.version)
  if (method === 'POST' && match[2] && existing) {
    Object.assign(existing, { isActive: match[2] === 'activate', version: existing.version + 1 }); save()
    return defectCodeResponse(existing, usage)
  }
  if (method !== 'POST' && method !== 'PUT') return undefined
  const code = required('code', request.code, 10)
  if (!/^[A-Za-z0-9-]{1,10}$/.test(code)) throw invalid('code', 'At most 10 letters, digits or "-".', 'INVALID_FORMAT')
  if (state.defectCodes.some(row => row.id !== existing?.id && row.code.toLowerCase() === code.toLowerCase())) throw conflict('DUPLICATE_RESOURCE', 'The defect code already exists.', 'code')
  const defectGroupId = refIn('defectGroupId', state.defectGroups, request.defectGroupId, true) as number
  const values = { code, name: required('name', request.name, 150), defectGroupId }
  if (existing && (usage[existing.id] ?? 0) > 0 && (existing.code !== code || existing.defectGroupId !== defectGroupId)) {
    throw conflict('DEFECT_CODE_USED', 'The code has been used: deactivate it and add a new code instead.', existing.code !== code ? 'code' : 'defectGroupId')
  }
  if (existing) { Object.assign(existing, values, { version: existing.version + 1 }); save(); return defectCodeResponse(existing, usage) }
  const row: MockDefectCode = { id: nextId(state.defectCodes), ...values, isActive: true, version: 0 }
  state.defectCodes.push(row); save()
  return defectCodeResponse(row, usage)
}

// ---- System parameters (UC-SA-13) ----------------------------------------------------------------------------------

/** BE shape: updatedBy = user id, updatedByUser = { id, username } of the last editor (null when never changed). */
type SystemParameterDto = Omit<SystemParameterResponse, 'updatedBy'> & { updatedBy?: number | null; updatedByUser?: { id: number; username: string } | null }
function parameterResponse(row: MockParameter, admin: boolean): SystemParameterDto {
  if (!admin) return { key: row.key, value: row.value }
  const { reason: _reason, updatedBy, updatedById, ...rest } = row
  const id = updatedById ?? 0
  return { ...rest, updatedBy: updatedBy ? id : null, updatedByUser: updatedBy ? { id, username: updatedBy } : null }
}
function parameters(method: string, path: string, body: unknown, actor: MockActor): unknown {
  const admin = actor.roles.includes('ADMIN')
  if (method === 'GET' && path === '/system-parameters') return state.parameters.map(row => parameterResponse(row, admin))
  if (method === 'GET' && path === '/settings/factory-bank-account') {
    const value = (key: string) => state.parameters.find(row => row.key === key)?.value ?? ''
    const account = { bankName: value('FACTORY_BANK_NAME'), accountNumber: value('FACTORY_BANK_ACCOUNT_NO'), accountHolder: value('FACTORY_BANK_ACCOUNT_NAME') }
    return Object.values(account).every(Boolean) ? account : null
  }
  const match = /^\/system-parameters\/([\w-]+)$/.exec(path)
  const row = match ? state.parameters.find(item => item.key === match[1]) : undefined
  if (!row) return undefined
  if (method === 'GET') return parameterResponse(row, admin)
  if (method !== 'PUT') return undefined
  requireRole(actor, 'ADMIN')
  const request = body as UpdateSystemParameterRequest
  checkVersion(row, request.version)
  const reason = required('reason', request.reason, 255)
  let value = text(request.value)
  if (row.valueType === 'STRING') { if (value.length > 255) throw invalid('value', 'At most 255 characters.', 'INVALID_FORMAT') }
  else {
    if (!value) throw invalid('value', 'This field is required.', 'REQUIRED')
    const number = Number(value)
    if (!Number.isFinite(number) || (row.valueType === 'INT' && !Number.isInteger(number))) throw invalid('value', 'Not a valid number.', 'INVALID_FORMAT')
    if ((row.minValue !== null && number < Number(row.minValue)) || (row.maxValue !== null && number > Number(row.maxValue))) {
      throw invalid('value', `Allowed range: ${row.minValue}–${row.maxValue}.`, 'OUT_OF_RANGE')
    }
    value = String(number)
    const other = (key: string) => Number(state.parameters.find(item => item.key === key)?.value)
    if ((row.key === 'MIN_CREDIT_LIMIT' && number > other('MAX_CREDIT_LIMIT')) || (row.key === 'MAX_CREDIT_LIMIT' && number < other('MIN_CREDIT_LIMIT'))) {
      throw invalid('value', 'The maximum credit limit cannot be lower than the minimum.', 'RULE_VIOLATION')
    }
    // Step 4.1: dealers whose current limit falls outside the new range keep it; the admin confirms the warning first.
    const affected = row.key === 'MIN_CREDIT_LIMIT' ? mockDealerCreditLimits().filter(limit => limit < number).length
      : row.key === 'MAX_CREDIT_LIMIT' ? mockDealerCreditLimits().filter(limit => limit > number).length : 0
    if (affected && !request.confirmAffected) throw new MockApiError(409, 'PARAMETER_AFFECTS_DEALERS', `${affected} dealer(s) are outside the new limit.`, [{ field: 'affectedDealers', message: String(affected) }])
  }
  Object.assign(row, { value, reason, updatedBy: actor.name, updatedById: actor.employeeId, updatedAt: now(), version: row.version + 1 }); save()
  return parameterResponse(row, true)
}

function catalogAttributes(): CatalogAttributes {
  return { ...ATTRIBUTES, coatings: state.coatings }
}

/** Returns the response data, or undefined when the request is not handled here (the other mocks then answer). */
export function mockAdmin(method: string | undefined, path: string, params: URLSearchParams, body: unknown, actor: MockActor): unknown {
  if (!method) return undefined
  // Order form lists (any signed-in user): the backend shape of develop CatalogController; the admin flag gives the Admin page.
  const formList = catalogFormList(method, path, params)
  if (formList !== undefined) return formList
  const lookup = lensBlankLookup(method, path, params, actor)
  if (lookup !== undefined) return lookup
  const shared = defects(method, path, params, body, actor) ?? production(method, path, body, actor) ?? parameters(method, path, body, actor)
  if (shared !== undefined) return shared
  if (method === 'GET' && path === '/employees') return employees(method, path, params, body, actor)
  if (!/^\/(users|roles|permissions|employees|price-lists|catalog\/(attributes|lens-products|lens-imports|blank-imports|technical-limits|additional-services))(\/|$)/.test(path)) return undefined
  requireRole(actor, 'ADMIN')
  if (method === 'GET' && path === '/catalog/attributes') return catalogAttributes()
  return accounts(method, path, params, body) ?? roles(method, path, params, body) ?? employees(method, path, params, body, actor)
    ?? lensProducts(method, path, params, body) ?? imports(method, path, params, body, actor) ?? limits(method, path, params, body)
    ?? services(method, path, params, body) ?? priceLists(method, path, params, body, actor)
}

// Apply the stored state to the shared mock data before any request (sign-in included).
publish()
