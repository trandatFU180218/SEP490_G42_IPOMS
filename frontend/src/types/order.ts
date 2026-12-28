import type { PageParams } from './api/common'
import type { PriceUnit } from './catalog'
import type { CancellationResponse, CannotProduceResponse } from './production'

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
  RETURNED: 'RETURNED',
  RECEIVED: 'RECEIVED',
  WAITING_BLANK: 'WAITING_BLANK',
  /** Ready for Production. */
  READY_FOR_PRODUCTION: 'READY_FOR_PRODUCTION',
  IN_PROCESS: 'IN_PROCESS',
  READY_TO_DELIVERY: 'READY_TO_DELIVERY',
  ON_DELIVERING: 'ON_DELIVERING',
  SUCCESS_DELIVERY: 'SUCCESS_DELIVERY',
  FAIL_DELIVERY: 'FAIL_DELIVERY',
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
  /** Order date (BE 2175770): an order exists only once submitted, so this is when it was placed. */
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
  /** First time the order was recorded On Delivering (debt starts, file 00 §6); null = not delivered yet. */
  /** rx_order.delivered_date (yyyy-MM-dd, DB V11); null = not delivered yet. */
  deliveredDate: string | null

  // ---- Production view (factory roles: Lab Leader UC-LL-01/09, Worker packing UC-WK-05). One endpoint, one DTO (api-wiring-guide):
  // the server fills these for factory roles and leaves out price / dealer data for them (GBR-CM-08); BE-MISSING, mock only.
  // Screens read them through domains/production/mappers/orderMapper.ts.
  /** rx_order.is_urgent (DB V11): urgent order, flagged "due soon" on the Lab / Worker screens. */
  isUrgent?: boolean
  /** rx_order.expected_date (yyyy-MM-dd). */
  dueDate?: string | null
  itemCount?: number
  /** Held for discount or credit (hold_discount OR hold_credit, GBR-CM-20). */
  onHold?: boolean
  /** Waiting blank (UC-LL-02). */
  expectedBlankDate?: string | null
  waitingBlankNote?: string | null
  /** Cannot produce report (UC-LL-03, GBR-LL-20). */
  cannotProduce?: CannotProduceResponse | null
  /** Recall request of the order (UC-DE-03, recall_request): PENDING locks the setup and the start of production. */
  recallStatus?: RecallRequestStatus | null
  /** Cancelled by the Lab Leader (UC-LL-07). */
  cancellation?: CancellationResponse | null
  /** Packing (UC-WK-05): JOBs of the order, finished JOBs, and whether every JOB is finished. */
  jobCount?: number
  finishedJobCount?: number
  canMarkReady?: boolean
  /** Delivery view (UC-CS-08, 15/11): items (pairs) not sent yet and the latest delivery. */
  unsentItemCount?: number
  lastDelivery?: OrderDeliveryResponse | null
}

/** List filter. Mirrors RxOrderFilter (keyword ≤ 100, fromDate ≤ toDate, GBR-CM-24) + paging. */
export interface OrderFilter extends PageParams {
  keyword?: string
  /**
   * Status codes, comma separated. TODO(BE-V11): the old RxOrderFilter takes statusIds; send codes, or ids through
   * ORDER_STATUS_ID / orderStatusIds (constants/orderRules.ts) if the backend keeps ids.
   */
  statusCodes?: string
  /** Production view: held orders only (true) or without them (false). */
  onHold?: boolean
  dealerId?: number
  branchId?: number
  /** yyyy-MM-dd */
  fromDate?: string
  toDate?: string
  /** CS (UC-CS-02): only orders with a recall request waiting for CS. */
  recallPending?: boolean
}

/**
 * order_eye.prism_base (DB V11): BI / BO / BU / BD, set together with prism (both or neither).
 * TODO(BE-V11): the RX form keeps four base components (prismBaseIn…Down, Zenoptic form) but DB V11 stores one prism + one
 * base per eye; how several bases map is not decided (docs/fe-db-v11-gap.md B11).
 */
export type PrismBase = 'BI' | 'BO' | 'BU' | 'BD'
export type EyeSide = 'R' | 'L'

/** One eye of an item. Keeps the four prism-base components and optional reference Prism text. */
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
  /** Reference Prism is free text; PENDING BE. */
  prismText?: string
  prismBase: PrismBase | null
  /** Independent prism bases from the reference RX form. */
  prismBaseIn?: number | null
  prismBaseOut?: number | null
  prismBaseUp?: number | null
  prismBaseDown?: number | null
  /**
   * 1 = this eye is ordered, 0 = not (decision 15/11: one lens per eye, order_item.quantity removed). Both eyes → pair_type
   * PAIR, one eye → SINGLE (pairTypeOf). TODO(BE): DTO may send pairType only; map in the order mapper.
   */
  quantity: number
}

/** order_item.pair_type (DB V11): a line is one pair or one eye. */
export type PairType = 'PAIR' | 'SINGLE'

/** order_item.frame_type (DB V11): Khung nguyên, Xẻ cước, Gọng khoan (bắt ốc), Thể thao (cô My). */
export type FrameType = 'FULL_RIM' | 'NYLON' | 'DRILLED' | 'SPORT'

/**
 * Frame and fitting data (UC-DE-01 step 5). PENDING: not in the BE entities yet (OrderItem / OrderEye have no columns);
 * FE + mock only until the backend adds them.
 */
export interface OrderFrame {
  frameType: FrameType | null
  lensShape?: string | null
  a: number | null
  b: number | null
  c: number | null
  d: number | null
  /** TODO(BE-V11): DB V11 keeps the fitting height per eye (order_eye.fitting_height): fhR → eye R, fhL → eye L (gap A32). */
  fhR: number | null
  fhL: number | null
  bvd: number | null
  pantoscopicTilt: number | null
  zTilt: number | null
}

/** Tint (UC-DE-01 step 6). PENDING: not in the BE entities yet; FE + mock only. Disabled for photochromic lenses; Polar X follows the reference catalogue rules. */
/** order_item.tint_type (DB V11). */
export type TintType = 'SOLID' | 'GRADIENT' | 'SAMPLE' | 'PHOTO'
export interface OrderTint {
  type?: TintType
  color: string
  /** Density in %. */
  density: number | null
}

export interface OrderItemRequest {
  /** TODO(BE-V11): DB V11 order_item.corridor_mm is a number (mm); the form still takes free text (gap A31). */
  corridor?: string
  lensId: number
  /** order_item.pair_type: PAIR when both eyes are ordered, SINGLE for one eye (decision 15/11). */
  pairType?: PairType
  eyes: OrderEye[]
  /** PENDING (BE): see OrderFrame / OrderTint. */
  frame: OrderFrame | null
  tint: OrderTint | null
}

/** Body of POST /rx-orders and PUT /rx-orders/{id}. Mirrors SaveRxOrderRequest; discount fields are for Sales only. */
export interface SaveRxOrderRequest {
  /** Optimistic lock (DB V11 `version`): send it back when changing the record; a stale one gets 409. */
  version?: number
  /** Sales only; a dealer account's dealer comes from the login (GBR-CM-11). */
  dealerId?: number
  /**
   * Sales only (GBR-CM-15): how the business price is given. A dealer's own order uses the dealer's default discount.
   * PERCENT → `discountPercent` (0–100); AMOUNT → `netAmount` = order total after discount; GIFT → total 0.
   * Above the permitted maximum the submit needs `discountApprovalReason` and the order is held (GBR-CM-19).
   */
  businessPriceMode?: BusinessPriceMode
  discountPercent?: number
  netAmount?: number
  /** Dealer / Branch accounts: employee code of the Sales in charge (from /dealers/me); empty = no Sales. */
  salesEmployeeCode?: string
  /** Head Office picks one branch; a Branch account is fixed to its own (ignored by the server). */
  branchId: number | null
  customerName: string
  storeStaffName: string
  /** rx_order.is_urgent (DB V11): urgent order, flagged "due soon" on the Lab / Worker screens. */
  isUrgent?: boolean
  /** yyyy-MM-dd, not before today. */
  expectedDate: string | null
  note: string
  items: OrderItemRequest[]
  /** Services priced per pair / piece (PAIR, PIECE): sent on the lens line (items[].serviceIds). */
  additionalServiceIds: number[]
  /** Services priced once per order (ORDER, e.g. urgent fee): sent in orderServiceIds (BE develop 090af1ce; on a line → 400). */
  orderServiceIds?: number[]
  /** PENDING (BE): product photo file names; the mock only keeps the names. */
  photoNames: string[]
  /** Product photos (BE 5266d7f); photoNames keeps their file names for the form. */
  photos?: OrderPhoto[]
  /** Reference order contact / service supplements; FE + mock until BE supports them. */
  taxCode?: string
  contactAddress?: string
  contactPhone?: string
  serviceCode?: string
  mirrorColor?: string
}

/**
 * How an order became "Returned for Clarification" (UC-DE-13):
 * - CS_RETURN: CS returned it on review (UC-CS-01 Return);
 * - RECALL_ACCEPTED: CS accepted a recall (GBR-DE-03; nhóm chốt 25/11 giữ Recall);
 * - DISCOUNT_REJECTED: the Director rejected its order discount (Review Approval Request).
 */
// TODO(BE-V11): DB V11 has no column for the return source, the returned content or changedFields (only
// order_status_history.reason); ask where they are stored (gap B2).
export type OrderReturnSource = 'CS_RETURN' | 'RECALL_ACCEPTED' | 'DISCOUNT_REJECTED'
export interface OrderReturnInfo { reason: string; by: string; at: string; source: OrderReturnSource }

/**
 * One field edited between the return and the resubmission. `field` is a key the screens translate:
 * branch, customerName, storeStaffName, isUrgent, expectedDate, note, services, discount (Sales only), and per item
 * `items.{n}.lens`, `items.{n}.{R|L}.{sph|cyl|axis|addPower|pdFar|pdNear|prism|base|dia|quantity...}` (n from 1). Values are display text.
 */
export interface OrderChangedField { field: string; oldValue: string | null; newValue: string | null }
export interface OrderResubmission { at: string; by: string; changedFields: OrderChangedField[] }

/** Business price of a Sales order (GBR-CM-15; GIFT = Zenoptic "hàng tặng"). Rules: constants/orderRules.ts. */
/**
 * rx_order.discount_input (DB V11): PERCENT | AMOUNT. TODO(CHECK): GIFT (hàng tặng, total 0) has no DB value; ask whether it is
 * sent as PERCENT 100 (gap B4).
 */
export type BusinessPriceMode = 'PERCENT' | 'AMOUNT' | 'GIFT'

/** Body of POST /rx-orders/{id}/submit. Mirrors SubmitRxOrderRequest. */
export interface SubmitRxOrderRequest {
  /** True once the user confirmed MSG-CM-06 (eyes over the technical limit; the server adds the over-limit service). */
  overLimitConfirmed?: boolean
  discountApprovalReason?: string
  /** True once the user confirmed MSG-CM-34 (order will be held for credit approval). */
  creditApprovalConfirmed: boolean
}

/** Product photo of an order (UC-DE-01 step 7): the file is read with orderApi.getPhoto. */
export interface OrderPhoto {
  id: number
  fileName: string
  mimeType: string | null
  fileSize: number | null
  uploadedAt: string | null
}

/** Photos to send with a save / submission: new files to upload, saved photos to remove (drafts only, BE). */
export interface OrderPhotoChanges {
  add: File[]
  remove: number[]
}

/**
 * Result of saving or submitting an order (BE SubmitRxOrderResponse, mapped by orderMapper.toSubmitResult): the code, the
 * frozen amounts and what the order still waits for. MSG-CM-11 when nothing is held, MSG-CM-37 otherwise.
 */
export interface SubmitOrderResult {
  id: number
  orderCode: string | null
  statusId: number | null
  retailTotal: number | null
  total: number | null
  holdDiscount: boolean
  holdCredit: boolean
  warningCodes: string[]
}

export interface OrderItemResponse extends OrderItemRequest {
  id: number
  lensName: string
  unitPrice: number
  /**
   * LW code of the lens product of this line (decision 14/11, e.g. PV5UWW), shown next to R / L on the CS and Lab order
   * detail. Factory / CS accounts only; dealers do not get it. Source: lens_product.lw_code via order_item.lens_product_id (DB V11 16/11).
   */
  lwCode?: string | null
  /** Daisy code of the lens (BE develop aaf3f69, OrderItemResponse.daisyCode). */
  daisyCode?: string | null
}

export interface OrderAdditionalServiceResponse {
  additionalServiceId: number
  serviceCode: string
  serviceName: string
  unitPrice: number
  quantity?: number
  lineTotal?: number
}

/** Mirrors RxOrderResponse (status as code). Dealer accounts get discountPercent / discountAmount / total as null. */
export interface RxOrderResponse {
  /** Optimistic lock (DB V11 `version`): send it back when changing the record; a stale one gets 409. */
  version?: number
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
  /** rx_order.is_urgent (DB V11): urgent order, flagged "due soon" on the Lab / Worker screens. */
  isUrgent: boolean
  expectedDate: string | null
  note: string
  items: OrderItemResponse[]
  additionalServices: OrderAdditionalServiceResponse[]
  photoNames: string[]
  /** Product photos (BE 5266d7f); photoNames keeps their file names for the form. */
  photos?: OrderPhoto[]
  /** Reference order contact / service supplements; FE + mock until BE supports them. */
  taxCode?: string
  contactAddress?: string
  contactPhone?: string
  serviceCode?: string
  mirrorColor?: string
  retailTotal: number
  discountPercent: number | null
  discountAmount: number | null
  /** Sales code of the order code when a Sales placed the order (GBR-CM-16); null for a dealer's own order. */
  sourceCode?: string | null
  /** Cách nhập giá kinh doanh (discountInput của BE): PERCENT hoặc AMOUNT; null khi tài khoản đại lý / chi nhánh xem. */
  businessPriceMode?: BusinessPriceMode | null
  /** Chỉ AMOUNT: đúng số tiền Sales đã nhập, chưa gồm phí theo đơn (khác total, total đã cộng phí). */
  netAmount?: number | null
  /** Frozen at submission (retail total incl. VAT − discount on the retail total); a later dealer discount change does not move it. */
  /** TODO(BE-V11): DB V11 column total_amount (also discount_pct); ask whether the DTO keeps the name total (gap A30, Q3). */
  total: number | null
  /** Order date (BE 2175770). */
  submittedAt: string | null
  holdDiscount: boolean
  holdCredit: boolean
  /** rx_order.delivered_date (yyyy-MM-dd, DB V11): first On Delivering day, debt starts; null = not delivered yet. */
  deliveredDate: string | null
  /** e.g. OVER_PRODUCTION_LIMIT, NO_TECHNICAL_LIMIT, CREDIT_WARNING. */
  warningCodes: string[]
  /** Extension (UC-DE-02, FE + mock until BE): delivery records; empty = "Not delivered yet". */
  deliveries?: OrderDeliveryResponse[]
  /**
   * Extension (UC-DE-13, GBR-DE-12): reason given when the order was returned. Kept after the resubmission (also in
   * returnInfo.reason); null for an order never returned.
   */
  returnReason?: string | null
  /** rx_order.close_reason (DB V11): cancel / reject reason (e.g. credit request rejected, GBR-AC-08). */
  closeReason?: string | null
  /** Extension (UC-DE-13, nhóm chốt 13/11): the last return of the order (who, when, why, from which flow). */
  returnInfo?: OrderReturnInfo | null
  /** Extension (UC-DE-13): content of the order when it was returned, to mark the fields edited since (status RETURN only). */
  returnedContent?: SaveRxOrderRequest | null
  /** Extension (UC-DE-13): the last resubmission and the fields changed since the return (shown to CS / Lab). */
  lastResubmission?: OrderResubmission | null
  /** Recall requests of the order, newest first (UC-DE-03, recall_request). */
  recallRequests?: RecallRequestResponse[]
  /** CS view (UC-CS-10, 15/11): Lab Leader's Cannot produce record (UC-LL-03); the order keeps its status. */
  cannotProduce?: CannotProduceResponse | null
  /** Waiting blank (UC-LL-13): expected date and Lab note. */
  expectedBlankDate?: string | null
  waitingBlankNote?: string | null
  /** UC-CS-12: CS rejected the order (Lab reason or the dealer does not wait for blanks) with an optional note to the entrant. */
  rejection?: { reason: string; note: string | null; by: string; at: string } | null
  /** UC-CS-10: status changes with the employee, time and note. PENDING: the audit log (Envers) feeds it on the real system. */
  history?: OrderHistoryEntry[]
  /** UC-CS-10: JOB numbers / stage of each item (factory progress) and whether the pair is sent / delivered (UC-CS-08). */
  itemProgress?: OrderItemProgress[]
  /** Warranty ticket of the order (UC-CS-04/05); null = none. */
  warrantyTicketId?: number | null
  /**
   * The order's stages (rx_order_stage, set at release) with the progress of its active JOBs; empty before release.
   * Lab Leader (UC-LL-02) and QC receive every field. Dealer / Branch (FE-03) receive only stageId, stageNo, stageName and,
   * per row, itemId and status: every other field of these types is null for them. Other roles do not receive it.
   */
  stages?: OrderStageProgress[] | null
}

/** OrderStageResponse.progress: every JOB finished the stage, at least one started it, or none did. */
export type OrderStageProgressStatus = 'NOT_STARTED' | 'IN_PROGRESS' | 'DONE'
/** stage_execution.status of one JOB at one stage; NOT_STARTED when the JOB has not reached it. */
export type OrderStageJobStatus = 'NOT_STARTED' | 'IN_PROCESS' | 'FINISHED' | 'STOPPED'

/** One active JOB at one stage: its latest execution (a Rework runs the stage again). No price, no dealer (GBR-05). */
export interface OrderStageJob {
  jobId: number
  jobNumber: string
  /** Lens pair (order_item) of the JOB. Missing on older mock data. */
  itemId?: number | null
  eyes: EyeSide[]
  status: OrderStageJobStatus
  rework: boolean
  workerName: string | null
  startedAt: string | null
  completedAt: string | null
}

/** BE OrderStageResponse with its progress (GET /rx-orders/{id}, Lab Leader). */
export interface OrderStageProgress {
  stageId: number
  stageNo: number
  stageName: string
  batch: boolean
  progress?: OrderStageProgressStatus | null
  jobs?: OrderStageJob[] | null
}

export interface OrderHistoryEntry { status: OrderStatus; by: string; at: string; note: string | null }
/** NOT_SENT: not in any delivery yet; SENT: in a delivery without result; DELIVERED / FAILED: result of its delivery. */
export type ItemDeliveryState = 'NOT_SENT' | 'SENT' | 'DELIVERED' | 'FAILED'
export interface OrderItemProgress {
  itemId: number
  jobs: { jobNumber: string; stageName: string | null; status: string }[]
  deliveryState: ItemDeliveryState
  /** Ready to be sent: every active JOB of the item finished (DR-13: complete pairs only). */
  readyToSend: boolean
  /** Pairs of the line not sent yet: quantity minus pairs in deliveries on the way or delivered (failed ones are sent again). Missing = 1. */
  remainingPairs?: number
}

/** UC-CS-12 Reject Order: Cannot produce → note only (the reason is the Lab Leader's); Waiting blank → reason required. */
/** POST /rx-orders/{id}/reject (BE 3abe8a3 RejectOrderRequest): the close reason, required; the order goes back to its entrant (Returned). */
export interface RejectOrderRequest { closeReason: string }
/** UC-CS-02 CS decision on a recall request: decline needs the reason (≤ 255), saved as recall_request.decision_note. */
export interface RecallDecisionRequest { note?: string }
/** UC-CS-08 Record On Delivering: whole pairs (items); shipper + waybill, or the Sales who delivers in person. */
export interface CreateDeliveryRequest {
  /** Lines of the order in this delivery and how many of their pairs (1..remaining, DR-13: whole pairs). */
  items: { orderItemId: number; pairQty: number }[]
  method: 'SHIPPER' | 'SALES'
  carrier: string | null
  trackingCode: string | null
  salesEmployeeId: number | null
}
/** UC-CS-03 success: delivered date (≤ now) + proof photos (multipart files, ≥ 1). */
export interface DeliverySuccessRequest { deliveredAt: string }
export interface DeliveryFailRequest { reason: string }

/** One delivery of the order (file 00 §2: each delivery carries whole pairs). Shown on the order detail (UC-DE-02). */
export interface OrderDeliveryResponse {
  /** delivery.id; absent on derived sample deliveries that have no record. */
  id?: number
  deliveryCode: string
  /** SHIPPER = carrier with a tracking code; SALES = delivered by the Sales in charge. */
  method: 'SHIPPER' | 'SALES'
  carrier: string | null
  trackingCode: string | null
  /** delivery.status (DB V11); FAILED needs failReason. */
  status: 'ON_DELIVERING' | 'SUCCESS' | 'FAILED'
  deliveredAt: string | null
  failReason: string | null
  proofImageName: string | null
  /** UC-CS-08 / 03 (15/11): items (pairs) of the delivery, the delivering Sales, who sent it and when, every proof photo. */
  itemIds?: number[]
  salesName?: string | null
  dispatchedAt?: string | null
  dispatchedBy?: string | null
  proofImageNames?: string[]
  /** Proof photos with their id, to open them (BE DeliveryResponse.proofPhotos). */
  proofPhotos?: { id: number; fileName: string }[]
  recordedBy?: string | null
}

/** recall_request.status (DB V11 CHECK, backend RecallRequestStatus). */
export type RecallRequestStatus = 'PENDING' | 'APPROVED' | 'DECLINED'

/**
 * Recall request (UC-DE-03, decided 03/11; DB recall_request). The dealer / branch / Sales asks CS to return a submitted order
 * for correction; the order does not change (GBR-DE-03). One PENDING per order (409 RECALL_PENDING, MSG-DE-03); only before
 * production starts (GBR-DE-01, else 409 ORDER_STATE_CHANGED, MSG-DE-02). CS decides (UC-CS-02): APPROVED returns the order.
 */
export interface RecallRequestResponse {
  id: number
  status: RecallRequestStatus
  reason: string
  requestedBy: string
  requestedAt: string
  decidedBy: string | null
  decidedAt: string | null
  /** recall_request.decision_note (e.g. why CS declined). */
  decisionNote: string | null
}

/** POST /rx-orders/{id}/recall-requests: reason required, ≤ 255 (GBR-DE-02). */
export interface CreateRecallRequest {
  reason: string
}

// ---- Order form master data (GET /catalog/*, GET /dealers/me) --------------------------------------

/** A lens product with the names of its attributes (entity/catalog/Lens.java). Prices are retail, VAT included. */
/**
 * Lens of the RX form cascade (view model). Filled from the API DTO (types/api/catalog LensProductResponse) by
 * domains/order/mappers/catalogMapper.ts; the ids look up the technical limit, the names drive the dropdowns.
 */
export interface LensCatalogItem {
  id: number
  lensTypeId?: number
  refractiveIndexId?: number
  lensDesignId?: number | null
  daisyCode?: string
  sourceRow?: number
  nameDaisy: string
  nameLw: string
  brand: string
  materialName: string
  refractiveIndex: number
  refractiveIndexLabel?: string
  lensTypeName: string
  designName: string
  /** Vision zone / corridor of progressive lenses; null otherwise. */
  visualPriorityName: string | null
  coatingName: string
  colorName: string | null
  /** Photochromic / Polar X feature; null for a plain lens. */
  polarxName: string | null
  /** Giá cặp; null khi danh mục chưa có giá này (đơn cần giá này thì không gửi được, MSG-CM-21). */
  unitPricePair: number | null
  /** Giá chiếc; null khi danh mục chưa có giá này. */
  unitPriceSingle: number | null
  /** GBR-SA-01: no blank in the current conversion table (server reason NO_BLANK); shown, but cannot be submitted. */
  notAvailable?: boolean
}

/**
 * Additional service of the RX form (view model). Filled from the API DTO (types/api/catalog AdditionalServiceResponse) by
 * domains/order/mappers/catalogMapper.ts; dealers see retailPrice only.
 */
export interface AdditionalServiceResponse {
  id: number
  serviceCode: string
  serviceName: string
  retailPrice: number
  groupName: string
  referenceName?: string
  chargeBasis?: string
  /** additional_service.price_unit: ORDER services go in orderServiceIds of the submission, the others on the line. */
  priceUnit?: PriceUnit
  /** Tint service (BE tintType set): not allowed with a photochromic lens. */
  tinting?: boolean
  /** Mirror coating service (BE additional_service.is_mirror_coating): asks for the mirror colour. */
  mirrorCoating?: boolean
  /** Mandatory over-limit service (BE additional_service.is_mandatory_over_limit); never sent by the form (GBR-CM-02). */
  mandatoryOverLimit?: boolean
  /** Admin note (UC-SA-10): the hint under the service. */
  note?: string | null
}

/** Technical limit of the order form: the backend DTO (GET /catalog/technical-limits), looked up by id (findTechnicalLimit). */
export type { TechnicalLimitResponse } from './api/catalog'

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
  /** Employee code of the Sales in charge (BE /dealers/me), sent with a dealer's own order. */
  salesEmployeeCode?: string | null
  branchId: number | null
  branches: BranchOption[]
  address?: string
  phone?: string
  /** Sales order only (GET /dealers/{id}): the dealer's default discount %, prefilled in the business price (user 26/11). */
  defaultDiscountPercent?: number | null
}
