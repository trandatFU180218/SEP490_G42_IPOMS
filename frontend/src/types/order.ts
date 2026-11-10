import type { PageParams } from './api'

/**
 * Order statuses from file 00 §2 (Table 2.7). Codes mirror vn.ipoms.entity.enums.OrderStatusCode;
 * display names live in locales/<lang>/orders.json (status.*). On Hold is a flag on Pending orders,
 * not a status. There is no Storage, Packing or Done status.
 * WARRANTY_IN_PROGRESS and CANCELLED are not seeded on the backend yet (BE adds seed row + constant).
 */
export const ORDER_STATUS = {
  DRAFT: 'DRAFT',
  PENDING: 'PENDING',
  /** Returned for Clarification. */
  RETURN: 'RETURN',
  RECEIVED: 'RECEIVED',
  WAITING_BLANK: 'WAITING_BLANK',
  /** Ready for Production. */
  WAITING_FOR_PROCESS: 'WAITING_FOR_PROCESS',
  IN_PROCESS: 'IN_PROCESS',
  READY_TO_DELIVERY: 'READY_TO_DELIVERY',
  ON_DELIVERING: 'ON_DELIVERING',
  SUCCESS_DELIVERY: 'SUCCESS_DELIVERY',
  FAIL_DELIVERY: 'FAIL_DELIVERY',
  /** Rejected (only CS rejects). */
  REJECT: 'REJECT',
  WARRANTY_IN_PROGRESS: 'WARRANTY_IN_PROGRESS',
  CANCELLED: 'CANCELLED',
} as const

export type OrderStatus = (typeof ORDER_STATUS)[keyof typeof ORDER_STATUS]

/**
 * Row of the order list (UC-DE-04). Mirrors vn.ipoms.dto.response.order.RxOrderSummaryResponse, with the status as its
 * code (FE convention) instead of statusId/statusName. orderCode is null for a draft (GBR-CM-18).
 * total and discount are never sent to dealer accounts (GBR-CM-08 / GBR-CM-25): they see retailTotal only.
 */
export interface RxOrderSummaryResponse {
  id: number
  orderCode: string | null
  status: OrderStatus
  createdAt: string
  submittedAt: string | null
  dealerId: number
  dealerCode: string
  dealerName: string
  branchId: number | null
  branchName: string | null
  customerName: string | null
  lensNames: string[]
  retailTotal: number
  total: number | null
  salesName: string | null
  holdDiscount: boolean
  holdCredit: boolean
}

/** List filter. Mirrors RxOrderFilter (keyword ≤ 100, fromDate ≤ toDate, GBR-CM-24) + paging. */
export interface OrderFilter extends PageParams {
  keyword?: string
  /** Status codes, comma separated (BE: statusIds). */
  statusCodes?: string
  dealerId?: number
  branchId?: number
  /** yyyy-MM-dd */
  fromDate?: string
  toDate?: string
}

/** Prism base direction (UC-DE-01: B.I, B.O, B.U, B.D). BE keeps one column per direction (prismBaseIn…Down). */
export type PrismBase = 'IN' | 'OUT' | 'UP' | 'DOWN'
export type EyeSide = 'R' | 'L'

/** One eye of an item. Mirrors OrderEyeRequest / OrderEyeResponse (prism direction folded into prismBase on the FE). */
export interface OrderEye {
  side: EyeSide
  sph: number | null
  cyl: number | null
  axis: number | null
  addPower: number | null
  pdFar: number | null
  pdNear: number | null
  decentration: number | null
  base: number | null
  dia: number | null
  prism: number | null
  prismBase: PrismBase | null
  quantity: number
}

export type FrameType = 'FULL_RIM' | 'HALF_RIM' | 'RIMLESS'

/**
 * Frame and fitting data (UC-DE-01 step 5). PENDING: not in the BE entities yet (OrderItem / OrderEye have no columns);
 * FE + mock only until the backend adds them.
 */
export interface OrderFrame {
  frameType: FrameType | null
  a: number | null
  b: number | null
  c: number | null
  d: number | null
  fhR: number | null
  fhL: number | null
  bvd: number | null
  pantoscopicTilt: number | null
  zTilt: number | null
}

/** Tint (UC-DE-01 step 6). PENDING: not in the BE entities yet; FE + mock only. Hidden for photochromic / Polar X lenses. */
export interface OrderTint {
  color: string
  /** Density in %. */
  density: number | null
}

export interface OrderItemRequest {
  lensId: number
  eyes: OrderEye[]
  /** PENDING (BE): see OrderFrame / OrderTint. */
  frame: OrderFrame | null
  tint: OrderTint | null
}

/** Body of POST /rx-orders and PUT /rx-orders/{id}. Mirrors SaveRxOrderRequest; discount fields are for Sales only. */
export interface SaveRxOrderRequest {
  /** Sales only; a dealer account's dealer comes from the login (GBR-CM-11). */
  dealerId?: number
  /** Head Office picks one branch; a Branch account is fixed to its own (ignored by the server). */
  branchId: number | null
  customerName: string
  storeStaffName: string
  priorityId: number | null
  /** yyyy-MM-dd, not before today. */
  expectedDate: string | null
  note: string
  items: OrderItemRequest[]
  additionalServiceIds: number[]
  /** PENDING (BE): product photo file names; the mock only keeps the names. */
  photoNames: string[]
}

/** Body of POST /rx-orders/{id}/submit. Mirrors SubmitRxOrderRequest. */
export interface SubmitRxOrderRequest {
  discountApprovalReason?: string
  /** True once the user confirmed MSG-CM-34 (order will be held for credit approval). */
  creditApprovalConfirmed: boolean
}

export interface OrderItemResponse extends OrderItemRequest {
  id: number
  lensName: string
  unitPrice: number
}

export interface OrderAdditionalServiceResponse {
  additionalServiceId: number
  serviceCode: string
  serviceName: string
  unitPrice: number
}

/** Mirrors RxOrderResponse (status as code). Dealer accounts get discountPercent / discountAmount / total as null. */
export interface RxOrderResponse {
  id: number
  orderCode: string | null
  status: OrderStatus
  dealerId: number
  dealerCode: string
  dealerName: string
  dealerTaxCode: string | null
  branchId: number | null
  branchName: string | null
  salesName: string | null
  customerName: string
  storeStaffName: string
  priorityId: number | null
  expectedDate: string | null
  note: string
  items: OrderItemResponse[]
  additionalServices: OrderAdditionalServiceResponse[]
  photoNames: string[]
  retailTotal: number
  discountPercent: number | null
  discountAmount: number | null
  total: number | null
  createdAt: string
  submittedAt: string | null
  holdDiscount: boolean
  holdCredit: boolean
  /** e.g. OVER_PRODUCTION_LIMIT, NO_TECHNICAL_LIMIT, CREDIT_WARNING. */
  warningCodes: string[]
}

// ---- Order form master data (GET /catalog/*, GET /dealers/me) --------------------------------------

/** A lens product with the names of its attributes (entity/catalog/Lens.java). Prices are retail, VAT included. */
export interface LensCatalogItem {
  id: number
  nameDaisy: string
  nameLw: string
  brand: string
  materialName: string
  refractiveIndex: number
  lensTypeName: string
  designName: string
  /** Vision zone / corridor of progressive lenses; null otherwise. */
  visualPriorityName: string | null
  coatingName: string
  colorName: string | null
  /** Photochromic / Polar X feature; null for a plain lens. */
  polarxName: string | null
  unitPricePair: number
  unitPriceSingle: number
}

/** entity/catalog/AdditionalService.java; dealers see retailPrice only. */
export interface AdditionalServiceResponse {
  id: number
  serviceCode: string
  serviceName: string
  retailPrice: number
  groupName: string
}

/** entity/catalog/TechnicalLimit.java (lens type × refractive index), GBR-CM-02. */
export interface TechnicalLimitResponse {
  lensTypeName: string
  refractiveIndex: number
  sphMin: number
  sphMax: number
  cylMin: number
  cylMax: number
  mcomp: number
}

export interface PriorityResponse {
  id: number
  priorityName: string
}

export interface BranchOption {
  id: number
  branchCode: string
  nameBranch: string
  address: string
}

/**
 * Order header of the logged-in dealer account (GBR-CM-11): dealer, tax code, Sales in charge; Head Office gets every
 * active branch, a Branch account only its own (branchId set).
 */
export interface DealerContextResponse {
  dealerId: number
  dealerCode: string
  dealerName: string
  taxCode: string | null
  salesName: string | null
  branchId: number | null
  branches: BranchOption[]
}
