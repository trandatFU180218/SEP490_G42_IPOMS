import type { PageParams } from './api/common'
import type { PrismValues } from '@/utils/prism'
import type { RecallRequestStatus } from './order'
export type { RecallRequestStatus } from './order'

/**
 * Order status codes the production screens (Lab Leader, Worker) work with. Values mirror
 * vn.ipoms.entity.enums.OrderStatusCode; "Ready for Production" is the display name of READY_FOR_PRODUCTION.
 * CANCELLED is not seeded on the backend yet (see docs/api-catalog.md, production section).
 */
export const LAB_ORDER_STATUS = {
  RECEIVED: 'RECEIVED',
  WAITING_BLANK: 'WAITING_BLANK',
  READY_FOR_PRODUCTION: 'READY_FOR_PRODUCTION',
  IN_PROCESS: 'IN_PROCESS',
  READY_TO_DELIVERY: 'READY_TO_DELIVERY',
  /** Free warranty within 1 month, produced on the original order (file 00 §5). Not seeded on the backend yet. */
  WARRANTY_IN_PROGRESS: 'WARRANTY_IN_PROGRESS',
  CANCELLED: 'CANCELLED',
} as const

export type LabOrderStatus = (typeof LAB_ORDER_STATUS)[keyof typeof LAB_ORDER_STATUS]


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
  restorable?: boolean
}

/**
 * Lab view of an RX order. Carries no price, discount, debt, tax code or dealer name (file 00 §2,
 * data permissions). The order code already contains the dealer code.
 */
export interface LabOrderSummaryResponse {
  id: number
  orderCode: string
  status: LabOrderStatus
  customerName: string
  /** rx_order.is_urgent (DB V11): urgent order, flagged "due soon" on the Lab / Worker screens. */
  isUrgent: boolean
  dueDate: string | null
  itemCount: number
  onHold: boolean
  expectedBlankDate: string | null
  waitingBlankNote: string | null
  cannotProduce: CannotProduceResponse | null
  /** PENDING = recall waiting for CS (UC-DE-03): setup locked. */
  recallStatus: RecallRequestStatus | null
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
  /**
   * order_eye prism (DB V11 + V12): total prism and its four base components B.I / B.O / B.U / B.D (one eye may have several).
   * BE OrderEyeResponse sends them (17/11); optional for older responses.
   */
  prism?: number | null
  prismBaseIn?: number | null
  prismBaseOut?: number | null
  prismBaseUp?: number | null
  prismBaseDown?: number | null
  /** Values of the order form the BE setup DTO also sends (OrderEyeResponse); `pd` is its far-or-near shortcut. */
  pdFar?: number | null
  pdNear?: number | null
  decentration?: number | null
  dia?: number | null
  /** TODO(BE THIẾU FIELD): the BE setup service does not set it yet (always null). */
  fittingHeight?: number | null
}

/** Product photo of the order (attachment.rx_order_id, V12); the file is GET /rx-orders/{id}/photos/{photoId}. */
export interface OrderPhotoRef {
  id: number
  fileName: string
  mimeType?: string | null
  fileSize?: number | null
  uploadedAt?: string | null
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
  /**
   * LW code of the lens product of this line (decision 14/11, e.g. PV5UWW), shown next to R / L. Source: lens_product.lw_code via order_item.lens_product_id (DB V11 16/11).
   */
  lwCode?: string | null
  lensType: string
  lensDesign: string
  refractiveIndex: string
  coatingName: string
  /** coating.has_ar_coat (DB V11, read only): ticks stage 4 AR Coat of the order (GBR-LL-10); false for Coat One. */
  hasArCoat: boolean
  ultraThin: boolean
  frameSize: FrameSizeResponse | null
  requestedBase: number | null
  /**
   * Machine limit M_comp (D) for this lens type × index, from the technical limit table (GBR-CM-02).
   * null = no limit configured, no check. Compared with │SPH│ + │CYL│ of each eye (MSG-LL-01).
   */
  technicalLimit: number | null
  eyes: OrderEyeResponse[]
  /** order_item.mirror_color (V12): colour of the mirror coating when that service is ordered. TODO(BE THIẾU FIELD): not in the BE setup DTO. */
  mirrorColor?: string | null
  // ---- TODO(BE THIẾU FIELD): the rest of what Dealer / Sales entered on the line, same names as OrderItemDto
  // (GET /rx-orders/{id}). Not in the BE setup DTO yet: undefined = not sent, null = left empty on the order.
  corridorMm?: number | string | null
  tintType?: import('./order').TintType | null
  tintColor?: string | null
  tintDensity?: number | null
  frameType?: import('./order').FrameType | null
  frameShape?: string | null
  /** A, B and C (DBL) already come in `frameSize`. */
  frameD?: number | null
  bvd?: number | null
  pantoscopicTilt?: number | null
  zTilt?: number | null
  note?: string | null
  /** Additional services of the line, without prices (UC-LL-02: no price data). */
  services?: { additionalServiceId: number; serviceCode: string; serviceName: string }[]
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
}

/** Pending recall of the order (UC-DE-03): Save draft / Release are locked until CS decides (SETUP_LOCKED). */
export interface RecallInfoResponse {
  status: RecallRequestStatus
  reason: string
  requestedBy: string
  requestedAt: string
}

export interface ProductionSetupResponse {
  orderId: number
  orderCode: string
  status: LabOrderStatus
  customerName: string
  dueDate: string | null
  note: string | null
  expectedBlankDate: string | null
  waitingBlankNote: string | null
  cannotProduce: CannotProduceResponse | null
  recall: RecallInfoResponse | null
  /** rx_order.contact_address (V12); null = address of the branch / head office. TODO(BE THIẾU FIELD): not in the BE setup DTO. */
  contactAddress?: string | null
  /** Product photos of the order (attachment.rx_order_id, V12). TODO(BE THIẾU FIELD): not in the BE setup DTO. */
  photos?: OrderPhotoRef[]
  items: ProductionSetupItemResponse[]
  /** Saved draft: stage ids of the order (rx_order_stage) and one draft per lens pair. */
  draft: { stageIds: number[]; items: ProductionSetupItemDraft[]; savedAt: string; savedBy: string } | null
}

/**
 * stageIds: stages of the whole order (rx_order_stage, GBR-LL-10), ordered by stage_no; 1, 2, 3, 5 required, 4 optional.
 * They can be changed only while no JOB of the order has started stage 1 (decision 15/11); the setup is edited before release.
 */
export interface SaveProductionSetupRequest {
  stageIds: number[]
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
  // ---- Lookup (UC-DR-09, new 16/11): blank columns of DB V11 shown in the blank list; optional for the Lab suggestions.
  /** blank.add_power: null for single vision. */
  addPower?: number | null
  /** blank.blank_type. */
  blankType?: import('./catalog').BlankType
}

export interface ProductionStageResponse {
  id: number
  stageCode: string
  stageName: string
  seqNo: number
  qcPoint: boolean
  /** Standard time from the Lab Leader's table (production_stage.standard_minutes); null = not set. */
  standardMinutes: number | null
  /** UC-SA-15 (DB V11 production_stage): stages 3, 4 are batch stages (GBR-WK-01). Absent on older responses. */
  isBatch?: boolean
  isActive?: boolean
  steps?: ProductionStepResponse[]
}

/** production_step (DB V11, UC-SA-15): a step of a stage with its standard minutes (whole number 1–600, null = not set). */
export interface ProductionStepResponse {
  id: number
  stageId: number
  seq: number
  name: string
  stdMinutes: number | null
  isQcStep: boolean
  isActive: boolean
  version: number
}

export interface SaveProductionStepRequest { name: string; seq: number; stdMinutes: number | null; version?: number }

/** Master data row of a reason category (GBR-LL-20). group: CANNOT_PRODUCE or CANCEL. */
export interface ReasonCategoryResponse {
  code: string
  name: string
}

export type ReasonCategoryApiGroup = 'CANNOT_PRODUCE' | 'CANCEL'

export interface SystemParameterResponse {
  key: string
  value: string
  /** Admin fields (UC-SA-13, DB V11 system_parameter); absent for roles that only read values. */
  valueType?: 'INT' | 'DECIMAL' | 'STRING' | 'BOOLEAN'
  minValue?: string | null
  maxValue?: string | null
  unit?: string | null
  description?: string | null
  /** Username of the last editor (mapped from the BE updatedByUser; the BE updatedBy itself is the user id). */
  updatedBy?: string | null
  updatedAt?: string | null
  version?: number
}

/** UC-SA-13 step 3: value + mandatory reason. confirmAffected = the admin accepted the "dealers above the new limit" warning. */
export interface UpdateSystemParameterRequest { value: string; reason: string; version: number; confirmAffected?: boolean }

export interface WaitingBlankRequest {
  expectedDate: string
  note: string
}

export interface LabReasonRequest {
  reasonCategory: string | null
  reason: string
}

/** production_job.status (DB V11 CHECK, backend ProductionJobStatus). */
export type ProductionJobStatus = 'ACTIVE' | 'COMPLETED' | 'STOPPED'
/** stage_execution.status of the JOB's current stage (DB V11 CHECK, backend StageExecutionStatus). */
export type StageExecutionStatus = 'NOT_STARTED' | 'IN_PROCESS' | 'FINISHED' | 'STOPPED'
/** job_lens.lens_status (DB V11 CHECK, backend LensStatus). */
export type LensStatus = 'IN_PRODUCTION' | 'WAITING_QC1' | 'PASS_1' | 'FAIL_1' | 'WAITING_QC2' | 'PASS_2' | 'FAIL_2' | 'REWORK' | 'REMADE' | 'CANCELLED'
  | 'READY_TO_DELIVERY' | 'DELIVERED'

/**
 * Status shown on the Worker / QC / Lab screens. Not stored and not an API field: derived from the three backend enums
 * by jobDisplayStatus (constants/productionRules.ts). Also the value of the GET /jobs filter `displayStatuses`.
 */
export type JobDisplayStatus = 'NOT_STARTED' | 'IN_PROGRESS' | 'WAITING_QC' | 'STOPPED' | 'FAIL' | 'FINISHED' | 'REPLACED' | 'CANCELLED'

/** QC steps (production_step.is_qc_step): QC1 ends stage 2 Surface; QC2 sits in stage 4 AR Coat after AR coating. */
export type QcGate = 'QC1' | 'QC2'

export interface JobStageResponse {
  id: number
  stageCode: string
  stageName: string
  /** Position of the stage in the JOB's route: a route without AR Coat has Printing & Packing at 4. */
  seqNo: number
  /** Fixed production_stage.stage_no (1–5), the number screens show (BE 27/11; an older build sends none: use seqNo). */
  stageNo?: number | null
}

export interface JobOwnerResponse {
  employeeId: number
  name: string
}

/** job_lens (DB V11): one lens (eye) of the JOB with its lens_status; the QC gates G2–G5 read them. */
export interface JobLensResponse {
  eye: EyeSide
  lensStatus: LensStatus
}

/** Production view of a JOB. Carries no price, dealer, debt or tax fields. */
export interface JobResponse {
  id: number
  /** LensWare JOB number printed on the ticket; scanned by the worker. */
  jobNumber: string
  /** coating_batch.batch_code of the current batch at stage 3 / 4: HC-YYMMDD-NN or AR-YYMMDD-NN (DB V11 CHECK). PENDING BE DTO. */
  batchCode?: string | null
  orderId: number
  orderCode: string
  orderStatus: LabOrderStatus
  itemId: number
  lensName: string
  eyes: EyeSide[]
  lensCount: number
  stage: JobStageResponse
  /** Backend enums (DB V11): the station label comes from jobDisplayStatus(job). */
  jobStatus: ProductionJobStatus
  stageStatus: StageExecutionStatus
  lensStatus: LensStatus
  /**
   * Lenses of the JOB with their own status, R before L (BE JobResponse.lenses since develop fea4a17); per-eye QC
   * (UC-QC-01/02) and the gates read them. lensStatus above = the first lens, the one that stands for the JOB.
   * Optional because an older build or a JOB without job_lens rows sends none.
   */
  lenses?: JobLensResponse[]
  /** QC step the JOB waits for: QC1 after stage 2, QC2 after stage 4 (lens WAITING_QC1 / WAITING_QC2). */
  qcGate: QcGate | null
  /** Worker who started the current stage; only that worker may complete it. */
  owner: JobOwnerResponse | null
  startedAt: string | null
  finishedAt: string | null
  arCoated: boolean
  /** A recall is pending: the JOB cannot start (409 RECALL_PENDING). */
  hasPendingRecall: boolean
  hasOpenDefect: boolean
}

export interface JobFilter extends PageParams {
  /** Exact JOB number match, used by the scanner. */
  code?: string
  ids?: number[]
  /**
   * Station statuses (JobDisplayStatus). TODO(BE-MISSING): the server derives them from production_job.status +
   * stage_execution.status + job_lens.lens_status with the rule of jobDisplayStatus, or the FE sends the three enums.
   */
  displayStatuses?: JobDisplayStatus[]
  /** JOBs of one order (order detail, UC-LL-02). */
  orderId?: number
  /** Partial match on JOB number or order code (item lookup, UC-LL-07 / UC-QC-03). */
  keyword?: string
}

/** Prescription of one eye shown at the stations; prism with its four base directions (V12) for QC to compare. */
export interface JobPrescriptionEye extends PrismValues {
  eye: EyeSide
  sph: number | null
  cyl: number | null
  axis: number | null
  add: number | null
  quantity: number
}

/** GET /jobs/{id}: one JOB with what the item detail screens need. No price, dealer or customer fields. */
export interface JobDetailResponse extends JobResponse {
  coatingName: string
  /** coating.has_ar_coat (read only). */
  hasArCoat: boolean
  refractiveIndex: string
  prescription: JobPrescriptionEye[]
  blankCode: string | null
  /** Stages of the order this JOB belongs to (rx_order_stage), in stage order; remakes follow the same stages. */
  orderStageIds: number[]
  /** Earlier production attempt this JOB replaces (new blank), kept with its JOB number (GBR-LL-18). */
  replacesJob: { id: number; jobNumber: string } | null
  /** Later attempt that replaced this JOB, when it was remade. */
  replacedBy: { id: number; jobNumber: string } | null
  reworkCount: number
}

/**
 * One completed stage execution (table process). fastFlag: finished in less than half of the stage's standard
 * time (file 00 §3, DN A11); set by the server, shown to the Lab Leader.
 */
export interface ProcessLogResponse {
  id: number
  jobId: number
  jobNumber: string
  orderCode: string
  stage: JobStageResponse
  /** stage_execution.eye: R, L or BOTH (a one-eye Rework run is R or L). Absent from older servers. */
  eye?: 'R' | 'L' | 'BOTH'
  worker: JobOwnerResponse
  startedAt: string
  finishedAt: string
  durationMinutes: number
  standardMinutes: number | null
  machine: string | null
  okQty: number
  ngQty: number
  fastFlag: boolean
  /** stage_execution.is_rework (DB V11): a new execution after a Lab Leader Rework. TODO(BE THIẾU FIELD). */
  isRework?: boolean
  /**
   * stage_execution.status: FINISHED, or STOPPED when the worker reported a defect during it (ng_qty = reported eyes,
   * stop_reason "Defect reported"). KPI: output counts FINISHED only, NG every execution. TODO(BE THIẾU FIELD).
   */
  status?: 'FINISHED' | 'STOPPED'
  stopReason?: string | null
}

export interface ProcessLogFilter extends PageParams {
  /** Stage history of one JOB (item detail). */
  jobId?: number
  fastOnly?: boolean
  employeeId?: number
  /** yyyy-MM-dd, inclusive. */
  from?: string
  to?: string
}

/**
 * POST /jobs/{id}/complete has no body: the server counts NG from the worker's defect reports of that stage execution and
 * OK = lenses − NG (chốt 17/11). TODO(BE): BE CompleteJobRequest still takes okQty / ngQty / machine / note.
 */
export type CompleteJobRequest = Record<string, never>

export interface BatchStartRequest {
  jobIds: number[]
}

/** Completes a whole coating batch (stage 3 / 4); only the worker who started it, every JOB of the batch (GBR-WK-01). */
export interface BatchCompleteRequest {
  jobIds: number[]
}

/** Order row on the Ready to Delivery screen. */
export interface PackingOrderResponse {
  id: number
  orderCode: string
  status: LabOrderStatus
  /** rx_order.is_urgent (DB V11): urgent order, flagged "due soon" on the Lab / Worker screens. */
  isUrgent: boolean
  dueDate: string | null
  jobCount: number
  /** JOBs whose lenses all passed QC2. */
  finishedJobCount: number
  /** G5 (UC-WK-05): order In process and every lens of its active JOBs PASS_2. */
  canMarkReady: boolean
  /** Lenses that have not passed QC2 yet, shown while canMarkReady is false. TODO(BE-MISSING): not in BE PackingOrderResponse. */
  pendingLenses?: { jobNumber: string; eye: EyeSide; lensStatus: LensStatus }[]
}

export interface PackingOrderFilter extends PageParams {
  keyword?: string
}
