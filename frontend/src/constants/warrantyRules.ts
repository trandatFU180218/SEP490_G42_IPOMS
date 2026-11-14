/**
 * Warranty rule values shared by domains/warranty/constants/warrantyPolicy.ts and the dev mock (services/mock),
 * so a value changes in one place. Screens import them from warrantyPolicy.ts.
 */
import type { EyeSide } from '@/types/production'
import { WARRANTY_RESULT, type DefectGroupCode, type FaultAttribution, type InspectionMode, type SymptomGroup, type WarrantyEye, type WarrantyResult } from '@/types/warranty'
import { factoryDate } from './dateRules'

/** GBR-QC-12: the four warranty symptom groups. */
export const SYMPTOM_GROUPS: readonly SymptomGroup[] = ['COATING_PEELING', 'DECENTRATION_WRONG_POWER', 'BLANK_DEFECT', 'COLOUR_CHANGE']
/** UC-QC-05 step 6: Factory defect / Customer-induced only. */
export const FAULT_ATTRIBUTIONS: readonly FaultAttribution[] = ['FACTORY', 'CUSTOMER_USE']
export const INSPECTION_MODES: readonly InspectionMode[] = ['PHYSICAL', 'REMOTE']
/** Final results QC chooses at UC-QC-05 (nhóm chốt 10/11). */
export const WARRANTY_RESULTS: readonly WarrantyResult[] = [WARRANTY_RESULT.FREE, WARRANTY_RESULT.CHARGEABLE, WARRANTY_RESULT.REJECTED]

/** GBR-CS-02: a repeat claim gets a free Rework only once the old lens is back at the lab. */
export function repeatClaimBlocksFree(request: { repeatClaim: boolean; oldLensStatus: string }): boolean {
  return request.repeatClaim && request.oldLensStatus !== 'RECEIVED_AT_LAB'
}

/** GBR-CS-01: a warranty is valid for 12 months from the original delivery; a warranty Rework does not extend it. */
export const WARRANTY_MONTHS = 12

/** defect_group codes of DB V11 (fixed, renamed only). */
export const DEFECT_GROUP_CODES: readonly DefectGroupCode[] = ['G1', 'G2', 'G3', 'G4', 'G5', 'G6', 'G7', 'G8']
/**
 * warranty_request.eye (R / L / BOTH, NOT NULL) from the eyes chosen on screen. No eye is a caller bug (the forms require
 * one): it throws instead of silently claiming the right eye.
 */
export function warrantyEyeOf(eyes: readonly EyeSide[]): WarrantyEye {
  const right = eyes.includes('R'), left = eyes.includes('L')
  if (!right && !left) throw new RangeError('A warranty request needs at least one eye.')
  return right && left ? 'BOTH' : right ? 'R' : 'L'
}
/** Eyes of a warranty_request.eye value; an unknown value (old backend, bad data) gives no eye rather than a fake one. */
export const eyesOfWarrantyEye = (eye: WarrantyEye | null | undefined): EyeSide[] =>
  eye === 'BOTH' ? ['R', 'L'] : eye === 'R' || eye === 'L' ? [eye] : []
/** A DB V11 defect_group code. Requests filed before V11 may still carry the old free text (until the backend migrates it). */
export const isDefectGroupCode = (value: string | null | undefined): value is DefectGroupCode => DEFECT_GROUP_CODES.includes(value as DefectGroupCode)
/** Reasons, descriptions and notes (MSG-CM-08). */
export const WARRANTY_TEXT_MAX = 255
/** GBR-CM-13: SPH / CYL / ADD in 0.25 D steps; AXIS is an integer from 0 to 180. */
export const DIOPTER_STEP = 0.25
export const AXIS_MAX = 180

// PENDING: chờ nhóm chốt – đóng request (IN_PRODUCTION → CLOSED, closure REWORK_DELIVERED) khi hàng làm lại đã giao.
export const CLOSE_ON_REWORK_DELIVERED = true
/** Processing statuses after which nothing more happens: REJECTED (set by QC, final) and CLOSED. */
export const FINISHED_PROCESSING: readonly string[] = ['REJECTED', 'CLOSED']

// ---- Decisions not settled yet (mục A). Code reads these flags instead of deciding in place. ----
// PENDING: ĐX 09/11 – server tự tạo ticket khi đơn chuyển Success Delivery (cùng lần lưu); bỏ qua đơn "-BH" và đơn đã có ticket.
export const AUTO_CREATE_TICKET_ON_SUCCESS_DELIVERY = true
// PENDING: ĐX – đơn làm lại có phí (mã thường) được tạo khi Lab Leader Release, sau khi đại lý đồng ý giá.
export const CHARGEABLE_ORDER_CREATED_AT = 'RELEASE' as 'RELEASE' | 'DEALER_AGREED'
// PENDING: ĐX – giá ưu đãi bảo hành do Sales đề xuất, Giám đốc duyệt (approval type "Warranty Rework price"). CS không đặt giá ưu đãi.
export const PREFERENTIAL_APPROVER = 'DIRECTOR' as const
// PENDING: ĐX, mâu thuẫn GBR-CM-05 – CS thấy tên đại lý / chi nhánh để liên hệ (role nhà máy khác không bao giờ thấy).
export const CS_CAN_SEE_DEALER_CONTACT = true

/**
 * Price the dealer is asked about (UC-CS-14): the standard total once CS recorded it, or the preferential price proposed by
 * Sales once approved. null while nothing is recorded or the proposal waits for approval.
 */
export function warrantyFinalPrice(standardTotal: number | null, proposal: { approval: 'PENDING' | 'APPROVED' | 'REJECTED'; proposedAmount: number } | null): number | null {
  if (standardTotal === null) return null
  if (!proposal) return standardTotal
  if (proposal.approval === 'APPROVED') return proposal.proposedAmount
  // PENDING: đề xuất ưu đãi bị từ chối → áp giá tiêu chuẩn (chưa chốt; Sales có thể đề xuất lại).
  if (proposal.approval === 'REJECTED') return standardTotal
  return null
}

/** Factory-time date (yyyy-MM-dd) of an ISO timestamp. */
export function factoryDay(value: string | Date): string {
  return factoryDate(value)
}

/** Warranty end date (yyyy-MM-dd): delivered date + 12 months. */
export function warrantyEndDate(deliveredAt: string): string {
  const date = new Date(`${factoryDay(deliveredAt)}T00:00:00Z`)
  date.setUTCMonth(date.getUTCMonth() + WARRANTY_MONTHS)
  return date.toISOString().slice(0, 10)
}

export function onDiopterStep(value: number): boolean {
  return Math.abs(value / DIOPTER_STEP - Math.round(value / DIOPTER_STEP)) < 1e-9
}
