import type { PageParams } from './api'

/**
 * Order status codes the production screens (Lab Leader, Worker) work with. Values mirror
 * vn.ipoms.entity.enums.OrderStatusCode; "Ready for Production" is the display name of WAITING_FOR_PROCESS.
 * CANCELLED is not seeded on the backend yet (see docs/api-catalog.md, production section).
 */
export const LAB_ORDER_STATUS = {
  RECEIVED: 'RECEIVED',
  WAITING_BLANK: 'WAITING_BLANK',
  WAITING_FOR_PROCESS: 'WAITING_FOR_PROCESS',
  IN_PROCESS: 'IN_PROCESS',
  READY_TO_DELIVERY: 'READY_TO_DELIVERY',
  CANCELLED: 'CANCELLED',
} as const

export type LabOrderStatus = (typeof LAB_ORDER_STATUS)[keyof typeof LAB_ORDER_STATUS]

export type ChangeRequestState = 'PENDING' | 'ACCEPTED'

export interface CannotProduceResponse {
  reasonCategory: string | null
  reason: string
  reportedBy: string
  reportedAt: string
}

export interface CancellationResponse {
  previousStatus: LabOrderStatus
  reasonCategory: string | null
  reason: string
  cancelledBy: string
  cancelledAt: string
}

/** Lab view of an RX order. Deliberately carries no price, discount, debt or tax fields. */
export interface LabOrderSummaryResponse {
  id: number
  orderCode: string
  status: LabOrderStatus
  dealerName: string
  branchName: string | null
  customerName: string
  priority: string
  dueDate: string | null
  itemCount: number
  onHold: boolean
  expectedBlankDate: string | null
  waitingBlankNote: string | null
  cannotProduce: CannotProduceResponse | null
  changeRequestState: ChangeRequestState | null
  cancellation: CancellationResponse | null
}

export interface LabOrderFilter extends PageParams {
  keyword?: string
  statusCodes?: LabOrderStatus[]
  onHold?: boolean
}

export type EyeSide = 'R' | 'L'

export interface OrderEyeResponse {
  eye: EyeSide
  sph: number | null
  cyl: number | null
  axis: number | null
  add: number | null
  pd: number | null
  base: number | null
  quantity: number
}

export interface FrameSizeResponse {
  a: number
  b: number
  dbl: number
}

export interface ProductionSetupItemResponse {
  itemId: number
  lensId: number
  lensName: string
  lensType: string
  lensDesign: string
  refractiveIndex: string
  coatingName: string
  ultraThin: boolean
  frameSize: FrameSizeResponse | null
  requestedBase: number | null
  eyes: OrderEyeResponse[]
}

/** One item = one lens pair = one LensWare JOB. */
export interface ProductionSetupItemDraft {
  itemId: number
  jobNumber: string
  blankId: number | null
  base: number | null
  baseChangeReason: string
  dia: number | null
  diaSpecial: boolean
  diaReason: string
  stageIds: number[]
}

/** A field changed by an accepted order change request; itemId is null for order-level fields. */
export interface ChangedFieldResponse {
  itemId: number | null
  field: string
}

export interface ChangeRequestInfoResponse {
  state: ChangeRequestState
  changedFields: ChangedFieldResponse[]
}

export interface ProductionSetupResponse {
  orderId: number
  orderCode: string
  status: LabOrderStatus
  dealerName: string
  branchName: string | null
  customerName: string
  dueDate: string | null
  note: string | null
  expectedBlankDate: string | null
  waitingBlankNote: string | null
  cannotProduce: CannotProduceResponse | null
  changeRequest: ChangeRequestInfoResponse | null
  items: ProductionSetupItemResponse[]
  draft: { items: ProductionSetupItemDraft[]; savedAt: string; savedBy: string } | null
}

export interface SaveProductionSetupRequest {
  items: ProductionSetupItemDraft[]
}

export interface BlankSuggestionResponse {
  id: number
  blankCode: string
  name: string
  base: number | null
  dia: string | null
  refractiveIndex: number | null
  material: string | null
  brand: string | null
}

export interface ProductionStageResponse {
  id: number
  stageCode: string
  stageName: string
  seqNo: number
  qcPoint: boolean
}

export interface SystemParameterResponse {
  key: string
  value: string
}

export interface WaitingBlankRequest {
  expectedDate: string
  note: string
}

export interface LabReasonRequest {
  reasonCategory: string | null
  reason: string
}

/**
 * JOB (one lens pair on its production route) status codes. FE codes for now: the backend still has to seed
 * process_status and add matching constants (see docs/api-catalog.md, production section).
 */
export const JOB_STATUS = {
  NOT_STARTED: 'NOT_STARTED',
  IN_PROGRESS: 'IN_PROGRESS',
  WAITING_QC: 'WAITING_QC',
  STOPPED: 'STOPPED',
  FAIL: 'FAIL',
  FINISHED: 'FINISHED',
  REPLACED: 'REPLACED',
  REJECTED: 'REJECTED',
} as const

export type JobStatus = (typeof JOB_STATUS)[keyof typeof JOB_STATUS]

/** QC1 closes Surface; QC2 opens Printing & Packing. */
export type QcGate = 'QC1' | 'QC2'

export interface JobStageResponse {
  id: number
  stageCode: string
  stageName: string
  seqNo: number
}

export interface JobOwnerResponse {
  employeeId: number
  name: string
}

/** Production view of a JOB. Carries no price, dealer, debt or tax fields. */
export interface JobResponse {
  id: number
  /** LensWare JOB number printed on the ticket; scanned by the worker. */
  jobNumber: string
  orderId: number
  orderCode: string
  orderStatus: LabOrderStatus
  itemId: number
  lensName: string
  eyes: EyeSide[]
  lensCount: number
  stage: JobStageResponse
  status: JobStatus
  qcGate: QcGate | null
  /** Worker who started the current stage; only that worker may complete it. */
  owner: JobOwnerResponse | null
  startedAt: string | null
  finishedAt: string | null
  arCoated: boolean
  hasPendingChangeRequest: boolean
  hasOpenDefect: boolean
}

export interface JobFilter extends PageParams {
  /** Exact JOB number match, used by the scanner. */
  code?: string
  ids?: number[]
  statusCodes?: JobStatus[]
}

export interface CompleteJobRequest {
  okQty: number
  ngQty: number
  note: string | null
}

export interface BatchStartRequest {
  jobIds: number[]
}

export interface BatchCompleteRequest {
  items: { jobId: number; okQty: number; ngQty: number }[]
  note: string | null
}

/** Order row on the Ready to Delivery screen. */
export interface PackingOrderResponse {
  id: number
  orderCode: string
  status: LabOrderStatus
  priority: string
  dueDate: string | null
  jobCount: number
  finishedJobCount: number
  /** Server rule: order In process and every active JOB finished. */
  canMarkReady: boolean
}

export interface PackingOrderFilter extends PageParams {
  keyword?: string
}
