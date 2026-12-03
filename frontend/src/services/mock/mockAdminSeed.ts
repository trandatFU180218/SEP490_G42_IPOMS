import type { SeedTechnicalLimit } from './mockShared'
import database from '@/data/mock-data.json'
import type { DataScope, EmployeeStatus, AccountStatus } from '@/types/account'
import type { LensProductStatus, PriceListStatus, PriceUnit, ServiceRule } from '@/types/catalog'
import type { TintType } from '@/types/order'
import type { AdditionalServiceResponse, LensCatalogItem } from '@/types/order'

/**
 * Seed of the System Admin mock (mockAdmin.ts), shaped after DB V11 (docs/db/Migrate_V11.sql): roles 1–10, permissions,
 * employees, lens products with their attribute ids, price lists, technical limits, additional services, blank import,
 * production steps / routes, defect groups / codes, system parameters. Built from data/mock-data.json so the order form,
 * Lab Leader and QC mocks keep reading the same rows (mockAdmin writes its changes back into those arrays).
 */

const catalog = database.catalog as unknown as {
  lenses: LensCatalogItem[]; additionalServices: (AdditionalServiceResponse & { status: string })[]; technicalLimits: SeedTechnicalLimit[]
}

// ---- Accounts, roles, permissions, employees --------------------------------------------------------------------

export interface MockPermission { code: string; name: string; group: string }
/**
 * PENDING(BE): DB V11 creates the permission table but seeds no rows. Sample catalogue by module, enough to show the
 * default roles and to build custom roles; the backend list replaces it.
 */
export const PERMISSIONS: MockPermission[] = [
  ['ORDER_VIEW', 'Xem đơn RX', 'ORDERS'], ['ORDER_CREATE', 'Tạo và gửi đơn RX', 'ORDERS'], ['ORDER_REVIEW', 'Duyệt / trả lại đơn', 'ORDERS'],
  ['DEALER_VIEW', 'Xem đại lý', 'DEALERS'], ['DEALER_MANAGE', 'Tạo / sửa đại lý', 'DEALERS'], ['BRANCH_MANAGE', 'Quản lý chi nhánh', 'DEALERS'],
  ['CREDIT_VIEW', 'Xem công nợ', 'FINANCE'], ['PAYMENT_REQUEST', 'Tạo yêu cầu thanh toán', 'FINANCE'], ['PAYMENT_CONFIRM', 'Xác nhận thanh toán', 'FINANCE'],
  ['CREDIT_REQUEST', 'Tạo yêu cầu tín dụng / chiết khấu', 'FINANCE'], ['CREDIT_DECIDE', 'Duyệt yêu cầu tín dụng', 'FINANCE'], ['APPROVAL_DECIDE', 'Duyệt yêu cầu phê duyệt', 'FINANCE'],
  ['PRODUCTION_SETUP', 'Thiết lập sản xuất', 'PRODUCTION'], ['PRODUCTION_STATION', 'Trạm sản xuất', 'PRODUCTION'], ['PACKING', 'Đóng gói, sẵn sàng giao', 'PRODUCTION'],
  ['QC_INSPECT', 'Kiểm tra QC', 'QUALITY'], ['DEFECT_DECIDE', 'Quyết định xử lý lỗi', 'QUALITY'],
  ['WARRANTY_REQUEST', 'Gửi yêu cầu bảo hành', 'WARRANTY'], ['WARRANTY_HANDLE', 'Tiếp nhận bảo hành', 'WARRANTY'], ['WARRANTY_VERIFY', 'Kiểm tra bảo hành', 'WARRANTY'], ['WARRANTY_RELEASE', 'Duyệt sản xuất bảo hành', 'WARRANTY'],
  ['SHIPPING_MANAGE', 'Giao hàng', 'DELIVERY'], ['REPORT_VIEW', 'Xem báo cáo', 'REPORTS'],
  ['ACCOUNT_MANAGE', 'Quản lý tài khoản', 'ADMINISTRATION'], ['ROLE_MANAGE', 'Quản lý vai trò', 'ADMINISTRATION'], ['EMPLOYEE_MANAGE', 'Quản lý nhân viên', 'ADMINISTRATION'],
  ['CATALOG_MANAGE', 'Quản lý danh mục', 'ADMINISTRATION'], ['PRICE_MANAGE', 'Quản lý bảng giá', 'ADMINISTRATION'], ['SYSTEM_CONFIG', 'Tham số hệ thống', 'ADMINISTRATION'],
  ['PRODUCTION_CONFIG', 'Công đoạn và tuyến', 'ADMINISTRATION'], ['DEFECT_CODE_MANAGE', 'Danh mục mã lỗi', 'ADMINISTRATION'],
].map(([code, name, group]) => ({ code, name, group }))

export interface MockRole {
  id: number; code: string; name: string; description: string | null
  /** TODO(BE-V11): role has no base_role_id / is_default / deleted_at; custom roles exist only on the mock. */
  baseRoleId: number | null; permissionCodes: string[]; deletedAt: string | null; version: number
}
const role = (id: number, code: string, name: string, description: string, permissionCodes: string[]): MockRole =>
  ({ id, code, name, description, baseRoleId: null, permissionCodes, deletedAt: null, version: 0 })
/** DB V11 seed (ids 1–10); permissions are the PENDING sample above. */
export const ROLE_SEED: MockRole[] = [
  role(1, 'DEALER', 'Dealer - Head Office', 'Dealer head-office account', ['ORDER_VIEW', 'ORDER_CREATE', 'DEALER_VIEW', 'BRANCH_MANAGE', 'CREDIT_VIEW', 'WARRANTY_REQUEST']),
  role(2, 'BRANCH', 'Dealer - Branch', 'Dealer branch account', ['ORDER_VIEW', 'ORDER_CREATE', 'WARRANTY_REQUEST']),
  role(3, 'SALES', 'Sales', 'Sales staff', ['ORDER_VIEW', 'ORDER_CREATE', 'DEALER_VIEW', 'DEALER_MANAGE', 'BRANCH_MANAGE', 'CREDIT_VIEW', 'PAYMENT_REQUEST', 'CREDIT_REQUEST', 'WARRANTY_REQUEST']),
  role(4, 'CS', 'CS/Lab', 'Customer service / lab office', ['ORDER_VIEW', 'ORDER_REVIEW', 'WARRANTY_HANDLE', 'SHIPPING_MANAGE']),
  role(5, 'LAB_LEADER', 'Lab Leader', 'Head of the production lab', ['ORDER_VIEW', 'PRODUCTION_SETUP', 'DEFECT_DECIDE', 'WARRANTY_RELEASE', 'REPORT_VIEW', 'PRODUCTION_CONFIG', 'DEFECT_CODE_MANAGE']),
  role(6, 'QC', 'QC', 'Quality control', ['QC_INSPECT', 'WARRANTY_VERIFY']),
  role(7, 'WORKER', 'Production Worker', 'Shop-floor worker (station PIN)', ['PRODUCTION_STATION', 'PACKING']),
  role(8, 'ACCOUNTANT', 'Accountant', 'Accounting', ['DEALER_VIEW', 'CREDIT_VIEW', 'PAYMENT_CONFIRM', 'CREDIT_DECIDE', 'REPORT_VIEW']),
  role(9, 'DIRECTOR', 'Director', 'Board of Directors', ['ORDER_VIEW', 'DEALER_VIEW', 'CREDIT_VIEW', 'CREDIT_DECIDE', 'APPROVAL_DECIDE', 'REPORT_VIEW']),
  role(10, 'ADMIN', 'System Admin', 'System administration and catalog', ['ORDER_VIEW', 'DEALER_VIEW', 'REPORT_VIEW', 'ACCOUNT_MANAGE', 'ROLE_MANAGE', 'EMPLOYEE_MANAGE',
    'CATALOG_MANAGE', 'PRICE_MANAGE', 'SYSTEM_CONFIG', 'PRODUCTION_CONFIG', 'DEFECT_CODE_MANAGE']),
  // Sample custom role (UC-SA-01 flow 6.1): inherits Sales, without dealer creation.
  { id: 11, code: 'SALES_SUPPORT', name: 'Sales hỗ trợ', description: 'Theo dõi đơn và công nợ, không tạo đại lý', baseRoleId: 3,
    permissionCodes: ['ORDER_VIEW', 'DEALER_VIEW', 'CREDIT_VIEW'], deletedAt: null, version: 0 },
]
export const DATA_SCOPE: Record<string, DataScope> = { DEALER: 'OWN_DEALER', BRANCH: 'OWN_BRANCH', SALES: 'ASSIGNED_DEALERS' }
/** Roles of dealer accounts; an internal account never holds them (account-type rule, UC-SA-03). */
export const DEALER_ROLE_CODES = ['DEALER', 'BRANCH']

export interface MockAccount {
  id: number; username: string; email: string; password: string; employeeCode: string | null; pin: string | null; fullName: string
  roles: string[]; employeeId: number | null; dealerId: number | null; branchId: number | null; status: AccountStatus
  phone: string | null; roleIds: number[]; mustChangePassword: boolean; version: number
}
const roleId = (code: string) => ROLE_SEED.find(row => row.code === code)?.id ?? 0
/** Internal accounts of mock-data.json (dealer accounts are managed by the Sales screens). */
export const ACCOUNT_SEED: MockAccount[] = database.accounts.filter(account => account.employeeId !== null).map(account => ({
  ...account, roles: [...account.roles], status: account.status as AccountStatus, phone: `09${String(10000000 + account.id * 7919).slice(0, 8)}`,
  roleIds: account.roles.map(roleId), mustChangePassword: false, version: 0,
}))

export interface MockEmployee {
  id: number; employeeCode: string; salesCode: string | null; fullName: string; phone: string | null; department: string
  position: string | null; status: EmployeeStatus; userId: number | null; version: number
}
const JOB: Record<string, [string, string]> = {
  ADMIN: ['IT', 'Administrator'], DIRECTOR: ['BOARD', 'Director'], ACCOUNTANT: ['FINANCE', 'Accountant'], SALES: ['SALES', 'Sales executive'],
  CS: ['CUSTOMER_SERVICE', 'CS officer'], LAB_LEADER: ['PRODUCTION', 'Lab Leader'], QC: ['QUALITY', 'QC technician'], WORKER: ['PRODUCTION', 'Operator'],
}
export const EMPLOYEE_SEED: MockEmployee[] = [
  ...ACCOUNT_SEED.map(account => {
    const [department, position] = JOB[account.roles[0]] ?? ['PRODUCTION', 'Operator']
    return { id: account.employeeId as number, employeeCode: account.employeeCode ?? `EMP${account.employeeId}`, salesCode: account.roles.includes('SALES') ? 'KD001' : null,
      fullName: account.fullName, phone: account.phone, department, position, status: 'ACTIVE' as const, userId: account.id, version: 0 }
  }),
  // Workers without a web account (DB V11 employee.user_id NULL): they sign in at stations once an account is created.
  // Second sample Sales (same person as SALES_B of mockFinanceSeed), no web account yet: lets the Accountant try Reassign Sales.
  { id: 99, employeeCode: 'EMP099', salesCode: 'KD002', fullName: 'Trần Quốc Bảo', phone: '0912345099', department: 'SALES', position: 'Sales executive', status: 'ACTIVE', userId: null, version: 0 },
  { id: 21, employeeCode: 'WK021', salesCode: null, fullName: 'Đỗ Văn An', phone: '0912345021', department: 'PRODUCTION', position: 'Coating operator', status: 'ACTIVE', userId: null, version: 0 },
  { id: 22, employeeCode: 'WK022', salesCode: null, fullName: 'Phạm Thị Lan', phone: null, department: 'PRODUCTION', position: 'Operator', status: 'INACTIVE', userId: null, version: 0 },
]

// ---- Lens attributes ---------------------------------------------------------------------------------------------

const distinct = (values: (string | null | undefined)[]) => [...new Set(values.filter((value): value is string => !!value && value.trim() !== ''))]
const named = (names: string[], start = 1) => names.map((name, index) => ({ id: start + index, name }))
const lenses = catalog.lenses

export const ATTRIBUTES = {
  brands: named(distinct([...lenses.map(lens => lens.brand), 'Sample Optical'])),
  /** DB V11 seeds SV / BF / PAL; the sample catalogue uses finer Vietnamese type names (and two English legacy names of the limits). */
  lensTypes: distinct([...lenses.map(lens => lens.lensTypeName), ...catalog.technicalLimits.map(limit => limit.lensTypeName)])
    .map((name, index) => ({ id: index + 1, name, code: name.startsWith('ĐƠN') || name === 'Single Vision' ? `SV${index + 1}` : name.startsWith('HAI') ? `BF${index + 1}` : `PAL${index + 1}` })),
  designs: named(distinct(lenses.map(lens => lens.designName))),
  visionZones: named(distinct(lenses.map(lens => lens.visualPriorityName))),
  materials: named(distinct([...lenses.map(lens => lens.materialName), 'Organic'])),
  colors: named(distinct(lenses.map(lens => lens.colorName))),
  colorFeatures: named(distinct(lenses.map(lens => lens.polarxName))),
  refractiveIndexes: [['1.50', 1.5], ['1.53 Trivex', 1.53], ['1.56', 1.56], ['1.60 MR-8', 1.6], ['1.67 MR-7', 1.67], ['1.70', 1.7], ['1.74 MR-10', 1.74]]
    .map(([name, value], index) => ({ id: index + 1, name: name as string, value: value as number })),
  serviceGroups: named(distinct([...catalog.additionalServices.map(service => service.groupName), 'Kỹ thuật'])),
}
/**
 * coating + has_ar_coat (DB V11 seed, read only on the FE): false = Coat One, stage 4 AR Coat not suggested (GBR-LL-10).
 * Names follow the sample lenses ("Hydro Crystal" = DB "HYD Crystal").
 */
export const COATING_SEED = [
  { id: 1, name: 'Coat One', hasArCoat: false }, { id: 2, name: 'Hydro Crystal', hasArCoat: true }, { id: 3, name: 'HYD Diamond', hasArCoat: true },
  { id: 4, name: 'Blue Relax', hasArCoat: true }, { id: 5, name: 'DriveXPRO', hasArCoat: true },
]
const idOf = (rows: { id: number; name: string }[], name: string | null | undefined) => rows.find(row => row.name === name)?.id ?? null
export const indexIdOf = (value: number) => ATTRIBUTES.refractiveIndexes.find(row => row.value === value)?.id ?? ATTRIBUTES.refractiveIndexes[0].id

export interface MockLens {
  id: number; daisyCode: string; nameDaisy: string; lwCode: string | null; brandId: number; lensTypeId: number; designId: number
  visionZoneId: number | null; refractiveIndexId: number; materialId: number; coatingId: number | null; colorId: number | null; colorFeatureId: number | null
  /** Current price (copied from the published price list in effect). */
  retailPricePair: number | null; retailPricePiece: number | null; priceListVersion: string | null
  status: LensProductStatus; sourceRow: number | null; refractiveIndexLabel: string | null; version: number
}
const CATALOG_LENS_SEED: MockLens[] = lenses.map(lens => ({
  id: lens.id, daisyCode: lens.daisyCode ?? String(lens.id), nameDaisy: lens.nameDaisy, lwCode: lens.nameLw || null,
  brandId: idOf(ATTRIBUTES.brands, lens.brand) ?? 1, lensTypeId: idOf(ATTRIBUTES.lensTypes, lens.lensTypeName) ?? 1, designId: idOf(ATTRIBUTES.designs, lens.designName) ?? 1,
  visionZoneId: idOf(ATTRIBUTES.visionZones, lens.visualPriorityName), refractiveIndexId: indexIdOf(lens.refractiveIndex), materialId: idOf(ATTRIBUTES.materials, lens.materialName) ?? 1,
  coatingId: idOf(COATING_SEED, lens.coatingName), colorId: idOf(ATTRIBUTES.colors, lens.colorName), colorFeatureId: idOf(ATTRIBUTES.colorFeatures, lens.polarxName),
  retailPricePair: lens.unitPricePair, retailPricePiece: lens.unitPriceSingle, priceListVersion: 'BG-2026-10',
  status: 'ACTIVE', sourceRow: lens.sourceRow ?? null, refractiveIndexLabel: lens.refractiveIndexLabel ?? null, version: 0,
}))
/**
 * Fake lenses for the lookup tags (UC-DR-09, GBR-DR-12): 9001 has a price but no blank in the conversion table ("Not for
 * sale"), 9002 has the price "x" ("No price"). Unavailable, so dealers and the order form never get them.
 */
const LOOKUP_DEMO_LENSES: MockLens[] = [
  { ...CATALOG_LENS_SEED[0], id: 9001, daisyCode: 'DEMO-NB-9001', nameDaisy: 'Demo 1.56 chưa có phôi', lwCode: 'DM5UNB', sourceRow: null },
  { ...CATALOG_LENS_SEED[0], id: 9002, daisyCode: 'DEMO-NP-9002', nameDaisy: 'Demo 1.56 chưa có giá', lwCode: 'DM5UNP', sourceRow: null, retailPricePair: null, retailPricePiece: null },
]
export const LENS_SEED: MockLens[] = [...CATALOG_LENS_SEED, ...LOOKUP_DEMO_LENSES]

// ---- Additional services, technical limits ----------------------------------------------------------------------

export interface MockService {
  id: number; serviceCode: string; serviceName: string; referenceName: string; serviceGroupId: number; retailPrice: number; priceUnit: PriceUnit
  note: string | null; status: 'ACTIVE' | 'INACTIVE'; isMandatoryOverLimit: boolean; rules: ServiceRule[]; chargeBasis: string; tinting: boolean
  tintType?: TintType | null
  /** TODO(BE-V11): additional_service has no deleted_at; soft delete exists only on the mock. */
  deletedAt: string | null; version: number
}
export const SERVICE_SEED: MockService[] = catalog.additionalServices.map(service => ({
  id: service.id, serviceCode: service.serviceCode, serviceName: service.serviceName, referenceName: service.referenceName ?? service.serviceName,
  serviceGroupId: idOf(ATTRIBUTES.serviceGroups, service.groupName) ?? 1, retailPrice: service.retailPrice, priceUnit: service.chargeBasis === 'eye' ? 'PIECE' : 'PAIR',
  note: null, status: service.status === 'INACTIVE' ? 'INACTIVE' : 'ACTIVE', isMandatoryOverLimit: service.serviceCode === 'OVER_LIMIT', rules: [],
  chargeBasis: service.chargeBasis ?? 'order', tinting: !!service.tinting, deletedAt: null, version: 0,
}))

export interface MockLimit {
  id: number; lensTypeId: number; refractiveIndexId: number; lensDesignId: number | null
  sphMin: number; sphMax: number; cylMin: number; cylMax: number; mcomp: number; mcompMode?: 'SIGNED_MIN'; isActive: boolean; version: number
}
export const LIMIT_SEED: MockLimit[] = catalog.technicalLimits.map((limit, index) => ({
  id: index + 1, lensTypeId: idOf(ATTRIBUTES.lensTypes, limit.lensTypeName) ?? 1, refractiveIndexId: indexIdOf(limit.refractiveIndex), lensDesignId: null,
  sphMin: limit.sphMin, sphMax: limit.sphMax, cylMin: limit.cylMin, cylMax: limit.cylMax, mcomp: limit.mcomp,
  ...(limit.mcompMode ? { mcompMode: limit.mcompMode } : {}), isActive: true, version: 0,
}))

// ---- Price lists ---------------------------------------------------------------------------------------------------

export interface MockPriceItem { lensProductId: number | null; additionalServiceId: number | null; retailPricePair: number | null; retailPricePiece: number | null }
export interface MockPriceList {
  id: number; versionCode: string; effectiveFrom: string | null; status: PriceListStatus; items: MockPriceItem[]
  createdBy: string; createdAt: string; publishedBy: string | null; publishedAt: string | null; version: number
}
const currentItems: MockPriceItem[] = [
  ...LENS_SEED.map(lens => ({ lensProductId: lens.id, additionalServiceId: null, retailPricePair: lens.retailPricePair, retailPricePiece: lens.retailPricePiece })),
  ...SERVICE_SEED.map(service => ({ lensProductId: null, additionalServiceId: service.id, retailPricePair: service.retailPrice, retailPricePiece: null })),
]
const round = (value: number) => Math.round(value / 10_000) * 10_000
export const PRICE_LIST_SEED: MockPriceList[] = [
  { id: 1, versionCode: 'BG-2026-10', effectiveFrom: '2026-10-01', status: 'PUBLISHED', items: currentItems, createdBy: 'System Admin',
    createdAt: '2026-09-25T09:00:00', publishedBy: 'System Admin', publishedAt: '2026-09-28T16:30:00', version: 1 },
  // Draft: +5% on the lenses, one product still without price (allowed in a draft, blocks publishing).
  { id: 2, versionCode: 'BG-2026-12', effectiveFrom: '2026-12-01', status: 'DRAFT', createdBy: 'System Admin', createdAt: '2026-11-10T10:00:00',
    publishedBy: null, publishedAt: null, version: 0,
    items: currentItems.map((item, index) => item.lensProductId && index === 0 ? { ...item, retailPricePair: null, retailPricePiece: null }
      : item.lensProductId ? { ...item, retailPricePair: round((item.retailPricePair ?? 0) * 1.05), retailPricePiece: round((item.retailPricePiece ?? 0) * 1.05) } : item) },
]

// ---- Blank import (FILE-05) ----------------------------------------------------------------------------------------

export interface MockBlankRow { blankCode: string; brandName: string; refractiveIndex: number; materialName: string; base: number | null; dia: number | null; addPower: number | null; blankType: 'SV' | 'FT' | 'RT' | 'PAL' }
export interface MockImport {
  id: number; importType: 'LENS' | 'BLANK'; versionNo: number; fileName: string; rowCount: number; rowsChanged: number; isCurrent: boolean
  importedBy: string; importedAt: string; blanks: MockBlankRow[]; conversions: { lensId: number; blankCode: string }[]
}
const productionBlanks = (database.production.blanks as { blankCode: string | null; refractiveIndex: number; material: string; brand: string; base: number; dia: string }[])
  .filter(blank => blank.blankCode)
const SEED_BLANKS: MockBlankRow[] = [
  ...productionBlanks.map(blank => ({ blankCode: blank.blankCode as string, brandName: blank.brand, refractiveIndex: blank.refractiveIndex, materialName: blank.material,
    base: blank.base, dia: Number(blank.dia), addPower: null, blankType: 'SV' as const })),
  ...[[1.5, 'BL-150-B4-70'], [1.53, 'BL-153-B4-70'], [1.74, 'BL-174-B2-70']].map(([index, code]) => ({ blankCode: code as string, brandName: 'Sample Optical',
    refractiveIndex: index as number, materialName: 'Organic', base: code === 'BL-174-B2-70' ? 2 : 4, dia: 70, addPower: null, blankType: 'SV' as const })),
  // Fake bifocal / progressive / 65 mm blanks for the lookup (UC-DR-09); not in the conversion table (SV lenses only).
  ...([['BL-156-B2-65', 1.56, 2, 65, null, 'SV'], ['BL-150-FT-B6-A200-70', 1.5, 6, 70, 2, 'FT'], ['BL-150-RT-B6-A150-70', 1.5, 6, 70, 1.5, 'RT'],
    ['BL-160-PAL-B4-A100-70', 1.6, 4, 70, 1, 'PAL'], ['BL-160-PAL-B4-A200-70', 1.6, 4, 70, 2, 'PAL'], ['BL-160-PAL-B4-A300-70', 1.6, 4, 70, 3, 'PAL'],
    ['BL-167-PAL-B3-A200-65', 1.67, 3, 65, 2, 'PAL'], ['BL-174-PAL-B2-A250-60', 1.74, 2, 60, 2.5, 'PAL']] as const)
    .map(([blankCode, refractiveIndex, base, dia, addPower, blankType]) => ({ blankCode, brandName: 'Sample Optical', refractiveIndex, materialName: 'Organic', base, dia, addPower, blankType })),
]
/** Every sample lens maps to the blanks of the same index (conversion table of FILE-05). */
const SEED_CONVERSIONS = lenses.flatMap(lens => SEED_BLANKS.filter(blank => blank.blankType === 'SV' && blank.dia === 70 && blank.refractiveIndex === lens.refractiveIndex).map(blank => ({ lensId: lens.id, blankCode: blank.blankCode })))
export const IMPORT_SEED: MockImport[] = [
  { id: 1, importType: 'LENS', versionNo: 1, fileName: 'Danh_muc_trong_2026-10.xlsx', rowCount: lenses.length, rowsChanged: lenses.length, isCurrent: true,
    importedBy: 'System Admin', importedAt: '2026-10-01T08:30:00', blanks: [], conversions: [] },
  { id: 2, importType: 'BLANK', versionNo: 1, fileName: 'Phoi_quy_doi_2026-10.xlsx', rowCount: SEED_BLANKS.length + SEED_CONVERSIONS.length,
    rowsChanged: SEED_BLANKS.length + SEED_CONVERSIONS.length, isCurrent: true, importedBy: 'System Admin', importedAt: '2026-10-01T09:00:00',
    blanks: SEED_BLANKS, conversions: SEED_CONVERSIONS },
]

// ---- Production steps and routes, defect groups and codes ----------------------------------------------------------

export interface MockStep { id: number; stageId: number; seq: number; name: string; stdMinutes: number | null; isQcStep: boolean; isActive: boolean; version: number }
/**
 * DB V11 production_step seed (17 steps of the 5 stages). QC1 and QC2 are QC steps (is_qc_step), not stages: QC1 ends
 * stage 2 Surface, QC2 ends stage 4 AR Coat (file 00 §3).
 */
export const STEP_SEED: MockStep[] = ([
  // Vietnamese names as docker/init-db/13-vietnamese-seed-names.sql (user 28/11); QC1 / QC2 keep their names.
  [1, 1, 'Chuẩn bị phôi', null, 0], [1, 2, 'Dán băng bảo vệ', null, 0], [1, 3, 'Gắn khối (blocking)', null, 0], [1, 4, 'Chờ sau gắn khối', 60, 0],
  [2, 1, 'Mài tạo bề mặt', null, 0], [2, 2, 'Đánh bóng', null, 0], [2, 3, 'Khắc laser', null, 0], [2, 4, 'Gỡ khối (deblocking)', null, 0], [2, 5, 'Làm sạch', null, 0],
  [2, 6, 'Nhuộm màu (tuỳ chọn)', null, 0], [2, 7, 'QC1', null, 1], [3, 1, 'Phủ cứng', null, 0], [3, 2, 'Sấy (curing)', 210, 0], [4, 1, 'Phủ AR (HMC)', null, 0],
  [5, 1, 'In tròng', 2, 0], [4, 2, 'QC2', null, 1], [5, 2, 'Đóng gói', null, 0],
] as const).map(([stageId, seq, name, stdMinutes, qc], index) => ({ id: index + 1, stageId, seq, name, stdMinutes, isQcStep: qc === 1, isActive: true, version: 0 }))

/** Stages 3 Hard Coat and 4 AR Coat are batch stages (production_stage.is_batch, GBR-WK-01). */
export const BATCH_STAGE_IDS = [3, 4]

export const DEFECT_GROUP_SEED = ['Thiết kế', 'Sai thiết kế', 'Sai nhập đơn', 'Sai phôi', 'Gia công bề mặt', 'Phủ cứng', 'Phủ chống phản quang', 'Khác']
  .map((name, index) => ({ id: index + 1, code: `G${index + 1}`, name, version: 0 }))
export interface MockDefectCode { id: number; code: string; name: string; defectGroupId: number; isActive: boolean; version: number }
/** Sample codes of mock-data.json (ids kept, reports point at them) + the DB V11 default code of each group. */
export const DEFECT_CODE_SEED: MockDefectCode[] = [
  ...database.quality.defectCodes.map(code => ({ id: code.id, code: code.code, name: code.name, defectGroupId: Number(code.defectGroupCode.slice(1)), isActive: code.isActive, version: 0 })),
  ...([['DC01', 1, 'Lỗi thiết kế'], ['DC02', 2, 'Sai thiết kế'], ['DC03', 3, 'Sai nhập đơn'], ['DC04', 4, 'Sai phôi'], ['DC05', 5, 'Lỗi gia công bề mặt'],
    ['DC06', 6, 'Lỗi phủ cứng'], ['DC07', 7, 'Lỗi phủ chống phản quang'], ['OTHER', 8, 'Lý do khác']] as const)
    .map(([code, group, name], index) => ({ id: 100 + index, code, name, defectGroupId: group, isActive: true, version: 0 })),
]

// ---- System parameters -------------------------------------------------------------------------------------------

export interface MockParameter {
  key: string; value: string; valueType: 'INT' | 'DECIMAL' | 'STRING' | 'BOOLEAN'; minValue: string | null; maxValue: string | null; unit: string | null
  description: string; updatedBy: string | null; updatedById?: number | null; updatedAt: string | null; reason: string | null; version: number
}
const bank = (database.settings as { factoryBankAccount: { bankName: string; accountNumber: string; accountHolder: string } | null }).factoryBankAccount
/** DB V11 system_parameter seed; the factory bank account starts from the sample settings so the Sales screens keep working. */
export const PARAMETER_SEED: MockParameter[] = ([
  ['MIN_CREDIT_LIMIT', '5000000', 'INT', '0', '999999999999', 'VND', 'Minimum credit limit; a new dealer starts here (GBR-AC-04)'],
  ['MAX_CREDIT_LIMIT', '500000000', 'INT', '0', '999999999999', 'VND', 'Maximum credit limit (GBR-AC-04)'],
  ['DEFAULT_PAYMENT_TERM_DAYS', '30', 'INT', '1', '365', 'day', 'Default RX payment term (GBR-AC-06)'],
  ['CREDIT_WARNING_PERCENT', '80', 'INT', '1', '100', '%', 'Credit status Near limit from this % of the limit (GBR-AC-07, GBR-CM-17)'],
  ['MAX_DISCOUNT_PERCENT', '65', 'DECIMAL', '0', '100', '%', 'Discount above this needs Director approval (GBR-CM-19)'],
  ['DUE_SOON_DAYS', '1', 'INT', '0', '30', 'day', 'Due-soon highlight of orders (GBR-CM-27)'],
  ['LOGIN_LOCK_THRESHOLD', '5', 'INT', '3', '10', 'time', 'Failed sign-ins before the account is locked'],
  ['LOGIN_LOCK_MINUTES', '15', 'INT', '1', '1440', 'minute', 'Lock period'],
  ['STATION_IDLE_MINUTES', '5', 'INT', '1', '60', 'minute', 'Automatic sign-out of a shared station (GBR-WK-02)'],
  ['DEFECT_RATE_TARGET_PERCENT', '5', 'DECIMAL', '0', '100', '%', 'Target defect rate (GBR-DR-04)'],
  ['DASHBOARD_ALERT_PERCENT', '10', 'DECIMAL', '0', '100', '%', 'Dashboard alert threshold (GBR-DR-04)'],
  ['DASHBOARD_ALERT_MIN_LENSES', '15', 'INT', '1', '10000', 'lens', 'Minimum lenses per quarter for an alert (GBR-DR-04)'],
  ['DASHBOARD_MIN_SAMPLE', '10', 'INT', '1', '10000', 'lens', 'Minimum sample size (GBR-DR-04)'],
  ['FACTORY_BANK_NAME', bank?.bankName ?? '', 'STRING', null, null, null, 'Factory bank (GBR-SL-14)'],
  ['FACTORY_BANK_ACCOUNT_NO', bank?.accountNumber ?? '', 'STRING', null, null, null, 'Factory bank account number (GBR-SL-14)'],
  ['FACTORY_BANK_ACCOUNT_NAME', bank?.accountHolder ?? '', 'STRING', null, null, null, 'Factory bank account name (GBR-SL-14)'],
] as const).map(([key, value, valueType, minValue, maxValue, unit, description]) => ({ key, value, valueType, minValue, maxValue, unit, description,
  updatedBy: null, updatedAt: null, reason: null, version: 0 }))
