/**
 * RX order DTOs in the backend shape (develop 17/11: RxOrderController, dto/request/order, dto/response/order). The
 * screens keep their view types in types/order.ts; domains/order/mappers/orderMapper.ts converts both ways.
 * Fields marked "FE keeps" are not in the backend DTO yet (docs/be-missing-for-review.md): the mock fills them, the
 * backend leaves them out, and the screens show "-".
 */
import type { FrameType, OrderStatus, TintType } from '../order'

/** DiscountInput (vn.ipoms.entity.enums): PERCENT uses discountPct, AMOUNT uses totalAmount. */
export type DiscountInputDto = 'PERCENT' | 'AMOUNT'

/** OrderEyeRequest: one eye of a prescription line (R / L, DR-04). */
export interface OrderEyeRequestDto {
  side: 'R' | 'L'
  /** Lenses of this eye (≥ 0); the server pairs R with L. */
  quantity: number
  /** Step 0.25 D, required. */
  sph: number
  /** Step 0.25 D, required (0 = no astigmatism). */
  cyl: number
  /** 0–180, required when CYL ≠ 0, empty when CYL = 0 (MSG-CM-07). */
  axis?: number | null
  /** ≥ 0, step 0.25 D. */
  addPower?: number | null
  /** Step 0.5 mm. */
  pdFar?: number | null
  pdNear?: number | null
  decentration?: number | null
  fittingHeight?: number | null
  /** 0–20; set together with at least one base column (BE 5266d7f). */
  prism?: number | null
  /** Base components, 0–20 each; In with Out, or Up with Down, cannot be combined. */
  prismBaseIn?: number | null
  prismBaseOut?: number | null
  prismBaseUp?: number | null
  prismBaseDown?: number | null
  base?: number | null
  dia?: number | null
}

/** OrderItemRequest: one prescription line; the server splits it into PAIR / SINGLE order items. */
export interface OrderItemRequestDto {
  lensProductId: number
  /** 1–2 eyes, each side once. */
  eyes: OrderEyeRequestDto[]
  /** Services of this line; the over-limit service is added by the server. */
  serviceIds?: number[]
  /** 0–127. */
  corridorMm?: number | null
  tintType?: TintType | null
  /** ≤ 50. */
  tintColor?: string | null
  /** 0–100. */
  tintDensity?: number | null
  frameType?: FrameType | null
  /** ≤ 50. */
  frameShape?: string | null
  /** @Digits(3, 1) for every frame value. */
  frameA?: number | null
  frameB?: number | null
  frameC?: number | null
  frameD?: number | null
  bvd?: number | null
  pantoscopicTilt?: number | null
  zTilt?: number | null
  /** ≤ 50; required at submission when the line has a mirror coating service (422 MIRROR_COLOR_REQUIRED). */
  mirrorColor?: string | null
  /** ≤ 255. */
  note?: string | null
}

/** SaveRxOrderRequest: drafts (POST / PUT /rx-orders) and the content part of a submission. */
export interface SaveRxOrderRequestDto {
  /** Sales only. */
  dealerId?: number | null
  /** Sales and head office; a branch account uses its own branch. */
  branchId?: number | null
  /** Dealer / branch accounts: employee code of the Sales to attach (≤ 20); empty = no Sales. */
  salesEmployeeCode?: string | null
  /** ≤ 100. */
  storeStaffName?: string | null
  /** ≤ 100. */
  customerName?: string | null
  /** ^[0-9+ ]{8,15}$ */
  customerPhone?: string | null
  urgent?: boolean
  /** yyyy-MM-dd, not before today. */
  requestedDate?: string | null
  /** ≤ 500. */
  note?: string | null
  items?: OrderItemRequestDto[]
  /** Sales only; default PERCENT. */
  discountInput?: DiscountInputDto
  /** Sales + PERCENT: 0–100, 2 decimals. */
  discountPct?: number | null
  /** Sales + AMOUNT: whole VND, wholesale total. */
  totalAmount?: number | null
  /** ≤ 255 (BE 5266d7f). */
  contactAddress?: string | null
  /** ≤ 50; order-level fallback of the line's mirror colour. */
  mirrorColor?: string | null
  // ---- FE keeps (BE THIẾU FIELD): ignored by the backend, kept by the mock.
  taxCode?: string
  serviceCode?: string
  photoNames?: string[]
}

/** SubmitRxOrderRequest = content + the answers of the over-limit, discount and credit dialogs (422 until answered). */
export interface SubmitRxOrderRequestDto extends SaveRxOrderRequestDto {
  /** Services with price unit ORDER, charged once per order after the discount (develop 090af1ce). Any other unit → 400; an ORDER service in items[].serviceIds → 400 VALIDATION_FAILED. */
  orderServiceIds?: number[]
  overLimitConfirmed?: boolean
  /** ≤ 500; required above the dealer's default discount (MSG-CM-22). */
  discountApprovalReason?: string | null
  creditApprovalConfirmed?: boolean
}

/** SubmitRxOrderResponse: result of POST /rx-orders, PUT /rx-orders/{id}, POST /rx-orders/submit, POST /rx-orders/{id}/submit. */
export interface SubmitRxOrderResponseDto {
  id: number
  orderCode: string | null
  statusId: number | null
  statusName: string | null
  retailTotal: number | null
  discountPct: number | null
  discountAmount: number | null
  totalAmount: number | null
  submittedAt: string | null
  holdDiscount: boolean
  holdCredit: boolean
  discountRequestCode?: string | null
  creditRequestCode?: string | null
  /** e.g. MSG-CM-29, MSG-CM-33. */
  warningCodes?: string[] | null
}

/** RxOrderSummaryResponse: one row of GET /rx-orders (UC-DE-04). */
export interface RxOrderSummaryDto {
  id: number
  orderCode: string | null
  lwCode?: string | null
  submittedAt: string | null
  dealerId: number
  dealerCode: string
  dealerName: string
  branchId: number | null
  branchName: string | null
  customerName: string | null
  lensNames: string[]
  /** Null for CS (UC-CS-09). */
  retailTotal: number | null
  /** Wholesale total; null for dealer accounts and CS. */
  total: number | null
  statusId: number
  statusName: string
  status: OrderStatus
  salesId?: number | null
  salesName: string | null
  onHold?: boolean
  priority?: string | null
  dueDate?: string | null
  itemCount?: number | null
  expectedBlankDate?: string | null
  waitingBlankNote?: string | null
  /** CS list (develop 6e8de22): a recall waits for CS; the Lab Leader reported "cannot produce". */
  recallPending?: boolean
  cannotProduceReported?: boolean
  // ---- FE keeps (BE THIẾU FIELD): hold flags apart, delivered date, CS columns.
  holdDiscount?: boolean
  holdCredit?: boolean
  deliveredDate?: string | null
  [extra: string]: unknown
}

/** OrderAdditionalServiceResponse: service with its retail price frozen on the order. */
export interface OrderServiceDto {
  additionalServiceId: number
  serviceCode: string
  serviceName: string
  /** Null for CS. */
  unitPrice: number | null
  // ---- FE keeps (BE THIẾU FIELD, be-missing 72): number charged and its amount; until then the detail shows the unit price once
  quantity?: number
  lineTotal?: number
}

/** OrderEyeResponse. */
export interface OrderEyeDto {
  id?: number
  side: 'R' | 'L'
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
  quantity: number | null
  /** Fitting height (FH), mm (BE 3cd1131). */
  fittingHeight?: number | null
  /** The four base components (BE 5266d7f). */
  prismBaseIn?: number | null
  prismBaseOut?: number | null
  prismBaseUp?: number | null
  prismBaseDown?: number | null
}

/** OrderItemResponse: one order item (PAIR or SINGLE) with the lens attributes and its JOB. */
export interface OrderItemDto {
  id: number
  lensId: number
  lensName: string
  /** BE develop aaf3f69. */
  daisyCode?: string | null
  brandName?: string | null
  lensTypeName?: string | null
  lensDesignName?: string | null
  refractiveIndexName?: string | null
  materialName?: string | null
  colorName?: string | null
  colorFeatureName?: string | null
  coatingName?: string | null
  hasArCoat?: boolean | null
  /** Retail price of one unit (pair or piece); null for CS. */
  unitPrice: number | null
  /** Retail amount of the item; null for CS. */
  lineTotal: number | null
  pairType: 'PAIR' | 'SINGLE'
  quantity: number
  jobNo?: string | null
  jobId?: number | null
  jobStatus?: string | null
  /** Current stage of the JOB (CS view, develop 6e8de22). */
  stageName?: string | null
  stageStatus?: 'NOT_STARTED' | 'IN_PROCESS' | 'FINISHED' | 'STOPPED' | null
  eyes: OrderEyeDto[]
  services?: OrderServiceDto[]
  // ---- What was entered on the form for the line (BE 3cd1131, same names as OrderItemRequest).
  lwCode?: string | null
  /** Mirror colour of the line (BE 5266d7f). */
  mirrorColor?: string | null
  corridorMm?: number | null
  tintType?: TintType | null
  tintColor?: string | null
  tintDensity?: number | null
  frameType?: FrameType | null
  frameShape?: string | null
  frameA?: number | null
  frameB?: number | null
  frameC?: number | null
  frameD?: number | null
  bvd?: number | null
  pantoscopicTilt?: number | null
  zTilt?: number | null
  note?: string | null
}

/** OrderPhotoResponse: one product photo of an order (BE 5266d7f); the file is read through GET /rx-orders/{id}/photos/{photoId}. */
export interface OrderPhotoDto {
  id: number
  fileName: string
  mimeType: string | null
  fileSize: number | null
  uploadedAt: string | null
}

/** RxOrderResponse: GET /rx-orders/{id} (UC-DE-02). */
export interface RxOrderDetailDto {
  id: number
  orderCode: string | null
  lwCode?: string | null
  statusId: number
  statusName: string
  status: OrderStatus
  returnReason?: string | null
  closeReason?: string | null
  dealerId: number
  dealerCode: string
  dealerName: string
  dealerTaxCode: string | null
  branchId: number | null
  branchName: string | null
  salesId?: number | null
  salesName: string | null
  customerName: string | null
  storeStaffName: string | null
  /** Planned return date of production planning; PENDING on the backend (always null). requestedDate is what the form sent. */
  expectedDate: string | null
  note: string | null
  items: OrderItemDto[]
  /** Not set by the backend yet: the services are on items[].services. */
  additionalServices?: OrderServiceDto[] | null
  retailTotal: number | null
  /** Cách Sales nhập chiết khấu: PERCENT = discountPercent, AMOUNT = netAmount. Null với tài khoản đại lý / chi nhánh. */
  discountInput?: DiscountInputDto | null
  /** AMOUNT: chỉ để hiển thị (đã làm tròn 2 số), không dùng để tính lại tổng. */
  discountPercent: number | null
  /** Chỉ AMOUNT: đúng số tiền Sales đã nhập, chưa gồm phí theo đơn; gửi lại qua totalAmount. */
  netAmount?: number | null
  discountAmount: number | null
  total: number | null
  submittedAt: string | null
  holdDiscount: boolean
  holdCredit: boolean
  warningCodes?: string[] | null
  /** Product photos (BE 5266d7f). */
  photos?: OrderPhotoDto[]
  /** Header fields entered on the form (BE 3cd1131). */
  requestedDate?: string | null
  urgent?: boolean
  customerPhone?: string | null
  /** CS view (develop 6e8de22): deliveries of the order, Lab report, waiting blank, warranty ticket. */
  deliveries?: DeliveryDto[] | null
  cannotProduce?: CannotProduceReportDto | null
  warrantyTicketId?: number | null
  // ---- FE keeps: extensions of other flows (recall, return / resubmission, CS history…), passed through as they are.
  [extra: string]: unknown
}

/** DeliveryResponse of the BE (develop 6e8de22): one delivery with its pairs and proof photos. */
export interface DeliveryDto {
  id: number
  shipmentNo: string
  deliveryMethod: string
  shipperName: string | null
  waybillNo: string | null
  status: 'ON_DELIVERING' | 'SUCCESS' | 'FAILED'
  shippedAt: string | null
  deliveredAt: string | null
  failReason: string | null
  dispatchedByName?: string | null
  recordedByName?: string | null
  items?: { orderItemId: number; pairQty: number | null }[]
  proofPhotos?: { id: number; fileName: string }[]
}

/** CannotProduceReportResponse of the BE: the Lab Leader report (UC-LL-03). */
export interface CannotProduceReportDto {
  id: number
  reasonCategoryName: string | null
  explanation: string
  suggestion: string | null
  createdById: number | null
  /** Full name of the reporter (develop 892b7ce). */
  createdByName?: string | null
  createdAt: string
}

/** RecallRequestResponse (BE 3abe8a3): POST /rx-orders/{id}/recall-requests, POST /rx-orders/recall-requests/{id}/decide. */
export interface RecallRequestDto {
  id: number
  orderId: number | null
  status: 'PENDING' | 'APPROVED' | 'DECLINED'
  reason: string
  requestedById: number | null
  requestedAt: string
  decidedById: number | null
  decidedAt: string | null
  /** develop 20d264d: user names of the requester / decider, CS note (required when declining). */
  requestedByName?: string | null
  decidedByName?: string | null
  decisionNote?: string | null
}

/** GET /rx-orders/{id}/history row (OrderStatusHistoryResponse, develop 20d264d). changedByName is the user name. */
export interface OrderStatusHistoryDto {
  id: number
  orderId: number | null
  fromStatusCode: string | null
  toStatusCode: string | null
  reason: string | null
  changedById: number | null
  changedByName?: string | null
  changedAt: string
}
