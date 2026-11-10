import type { EyeSide } from '@/types/production'
import type {
  DealerResponse,
  FaultAttribution,
  LabDecisionResult,
  OldLensStatus,
  WarrantyClosure,
  WarrantyCsReview,
  WarrantyDecision,
  WarrantyHistoryEntry,
  WarrantyMedia,
  WarrantyProcessingStatus,
  WarrantyPreferentialProposal,
  WarrantyQcVerification,
  WarrantyQuote,
  WarrantyRelease,
  WarrantyRequestStatus,
  WarrantySupplement,
} from '@/types/warranty'

/**
 * Warranty tickets and requests for `npm run dev:mock` (UC-CS-04…07/11/14, UC-QC-05, UC-LL-12).
 * Dates are relative to the day the mock starts. Rules: services/mock/mockWarranty.ts.
 */
export interface MockWarrantyRequest {
  id: number; ticketId: number; requestCode: string
  requestStatus: WarrantyRequestStatus; processingStatus: WarrantyProcessingStatus | null
  /** Original JOB of the claimed lens pair (order and item come from it). */
  jobId: number; defectEyes: EyeSide[]; eyesToRework: EyeSide[] | null; defectGroup: string; description: string
  oldLensStatus: OldLensStatus; repeatClaim: boolean; jobRecordedAt: string
  submittedBy: string; submittedAt: string
  csReview: WarrantyCsReview | null
  qc: WarrantyQcVerification | null
  physicalLensRequest: { reason: string; requestedBy: string; requestedAt: string } | null
  supplements: WarrantySupplement[]
  quote: WarrantyQuote | null
  /** Preferential price proposed by Sales (no Sales screen yet: sample data only). */
  preferential: WarrantyPreferentialProposal | null
  dealerResponse: DealerResponse | null
  decision: WarrantyDecision | null
  release: WarrantyRelease | null
  closure: WarrantyClosure | null
  media: WarrantyMedia[]
  history: WarrantyHistoryEntry[]
}

export interface MockWarrantyTicket {
  id: number; ticketCode: string; orderId: number; deliveredAt: string; createdBy: string; createdAt: string
  deleted: { reason: string; by: string; at: string } | null
  history: WarrantyHistoryEntry[]
}

/** Delivered orders added to the production seed so CS can create tickets (copies of an existing order's items). */
export interface MockDeliveredOrder { id: number; orderCode: string; copyOf: number; deliveredAt: string; autoTicket: boolean }

const daysAgo = (days: number, hour = 9) => {
  const date = new Date()
  date.setDate(date.getDate() - days)
  date.setHours(hour, 0, 0, 0)
  return date.toISOString()
}

/** Small inline placeholder picture, so the viewer works without files. */
const photo = (id: number, label: string): WarrantyMedia => ({
  id, type: 'IMAGE',
  url: `data:image/svg+xml;utf8,${encodeURIComponent(`<svg xmlns="http://www.w3.org/2000/svg" width="640" height="420"><rect width="100%" height="100%" fill="#e2e8f0"/><circle cx="320" cy="210" r="150" fill="#cbd5e1" stroke="#64748b" stroke-width="6"/><text x="50%" y="52%" font-family="sans-serif" font-size="28" text-anchor="middle" fill="#334155">${label}</text></svg>`)}`,
})

const accepted = (days: number): WarrantyCsReview => ({ result: 'ACCEPTED', reason: null, reviewedBy: 'CS / Lab', reviewedAt: daysAgo(days, 10) })
const remoteQc = (faultAttribution: FaultAttribution, recommendedResult: LabDecisionResult, conclusion: string, symptomGroup: WarrantyQcVerification['symptomGroup'] = 'COATING_PEELING'): WarrantyQcVerification =>
  ({ inspectionMode: 'REMOTE', symptomGroup, faultAttribution, recommendedResult, measurements: [], conclusion, verifiedBy: 'QC', verifiedAt: daysAgo(1, 14) })
const decided = (result: LabDecisionResult, reason: string | null = null): WarrantyDecision =>
  ({ result, reason, note: null, decidedBy: 'Lab Leader', decidedAt: daysAgo(1, 16) })
const open = { supplements: [], physicalLensRequest: null, quote: null, preferential: null, dealerResponse: null, decision: null, release: null, closure: null, history: [] }

export const WARRANTY_TICKET_SEED: MockWarrantyTicket[] = [
  { id: 1, ticketCode: 'TK-0115', orderId: 115, deliveredAt: daysAgo(8), createdBy: 'System', createdAt: daysAgo(8, 17), deleted: null, history: [] },
  { id: 2, ticketCode: 'TK-0116', orderId: 116, deliveredAt: daysAgo(18), createdBy: 'System', createdAt: daysAgo(18, 17), deleted: null, history: [] },
  { id: 3, ticketCode: 'TK-0117', orderId: 117, deliveredAt: daysAgo(10), createdBy: 'CS / Lab', createdAt: daysAgo(9, 8), deleted: null, history: [] },
  // Delivered 13 months ago: the warranty has expired (MSG-CS-02).
  { id: 4, ticketCode: 'TK-0118', orderId: 118, deliveredAt: daysAgo(395), createdBy: 'CS / Lab', createdAt: daysAgo(390), deleted: null, history: [] },
  { id: 5, ticketCode: 'TK-0119', orderId: 119, deliveredAt: daysAgo(85), createdBy: 'System', createdAt: daysAgo(85, 17), deleted: null, history: [] },
]

/** 120 gets an automatic ticket without requests (try Delete); 121 and 122 have none yet (try Create, 122 expired). */
export const DELIVERED_ORDER_SEED: MockDeliveredOrder[] = [
  { id: 120, orderCode: '41001-179-KD001-2610-090', copyOf: 101, deliveredAt: daysAgo(3), autoTicket: true },
  { id: 121, orderCode: '41003-2610-091', copyOf: 105, deliveredAt: daysAgo(5), autoTicket: false },
  { id: 122, orderCode: '41003-2509-040', copyOf: 106, deliveredAt: daysAgo(420), autoTicket: false },
]

export const WARRANTY_SEED: MockWarrantyRequest[] = [
  // ---- Submitted, waiting for CS (UC-CS-11)
  {
    id: 10, ticketId: 5, requestCode: 'WR-2611-010', requestStatus: 'SUBMITTED', processingStatus: null, jobId: 15, defectEyes: ['L'], eyesToRework: null,
    defectGroup: 'Optical', description: 'Lần 2: mắt trái lại lệch trục sau khi làm lại.', oldLensStatus: 'NOT_REQUIRED', repeatClaim: true, jobRecordedAt: daysAgo(90),
    submittedBy: 'Sales', submittedAt: daysAgo(0, 8), csReview: null, qc: null, ...open, media: [photo(10, 'L – axis')],
  },
  {
    id: 11, ticketId: 4, requestCode: 'WR-2611-011', requestStatus: 'SUBMITTED', processingStatus: null, jobId: 13, defectEyes: ['L'], eyesToRework: null,
    defectGroup: 'Coating', description: 'Lớp phủ tròng trái bị loang sau hơn 1 năm.', oldLensStatus: 'NOT_REQUIRED', repeatClaim: false, jobRecordedAt: daysAgo(400),
    submittedBy: 'Dealer HN – Branch Cầu Giấy', submittedAt: daysAgo(1, 15), csReview: null, qc: null, ...open, media: [photo(11, 'L – coating')],
  },
  // ---- Accepted, waiting for QC (UC-QC-05)
  {
    id: 12, ticketId: 1, requestCode: 'WR-2611-012', requestStatus: 'ACCEPTED', processingStatus: 'AWAITING_QC', jobId: 10, defectEyes: ['R'], eyesToRework: null,
    defectGroup: 'Optical', description: 'Khách báo mắt phải nhìn gần bị mờ.', oldLensStatus: 'NOT_REQUIRED', repeatClaim: false, jobRecordedAt: daysAgo(10),
    submittedBy: 'Sales', submittedAt: daysAgo(2, 9), csReview: accepted(1), qc: null, ...open, media: [photo(12, 'R – near blur')],
  },
  {
    id: 13, ticketId: 4, requestCode: 'WR-2611-013', requestStatus: 'ACCEPTED', processingStatus: 'AWAITING_QC', jobId: 14, defectEyes: ['R'], eyesToRework: null,
    defectGroup: 'Colour', description: 'Tròng phải đổi màu khác tròng trái.', oldLensStatus: 'WAITING_RETURN', repeatClaim: false, jobRecordedAt: daysAgo(400),
    submittedBy: 'Sales', submittedAt: daysAgo(3, 9), csReview: accepted(2), qc: null, ...open,
    physicalLensRequest: { reason: 'Ảnh chụp dưới đèn vàng, không so được màu hai tròng.', requestedBy: 'QC', requestedAt: daysAgo(1, 11) },
    media: [photo(13, 'R – colour')],
  },
  // ---- Waiting for the Lab Leader (UC-LL-12)
  {
    id: 1, ticketId: 3, requestCode: 'WR-2611-001', requestStatus: 'ACCEPTED', processingStatus: 'AWAITING_LAB_DECISION', jobId: 12, defectEyes: ['R'], eyesToRework: null,
    defectGroup: 'Optical', description: 'Khách báo mắt phải nhìn mờ sau 3 ngày đeo.', oldLensStatus: 'NOT_REQUIRED', repeatClaim: false, jobRecordedAt: daysAgo(12),
    submittedBy: 'Sales', submittedAt: daysAgo(3, 9), csReview: accepted(2),
    qc: { inspectionMode: 'PHYSICAL', symptomGroup: 'DECENTRATION_WRONG_POWER', faultAttribution: 'FACTORY', recommendedResult: 'FREE',
      measurements: [{ eye: 'R', sph: -4.5, cyl: -0.75, axis: 90, add: null }], conclusion: 'Lỗi sản xuất: độ cầu mắt phải lệch 0.50 D so với đơn.', verifiedBy: 'QC', verifiedAt: daysAgo(1, 14) },
    ...open, media: [photo(1, 'R – blur')],
  },
  {
    id: 2, ticketId: 3, requestCode: 'WR-2611-002', requestStatus: 'ACCEPTED', processingStatus: 'AWAITING_LAB_DECISION', jobId: 12, defectEyes: ['R', 'L'], eyesToRework: null,
    defectGroup: 'Coating', description: 'Cả hai tròng bị trầy và bong lớp phủ ở mép.', oldLensStatus: 'WAITING_RETURN', repeatClaim: false, jobRecordedAt: daysAgo(12),
    submittedBy: 'Dealer HCM – Branch Q1', submittedAt: daysAgo(3, 11), csReview: accepted(2),
    qc: remoteQc('CUSTOMER_USE', 'CHARGEABLE', 'Trầy do va đập khi sử dụng, không phải lỗi sản xuất.'), ...open,
    media: [photo(2, 'R – scratch'), photo(3, 'L – scratch')],
  },
  {
    id: 3, ticketId: 3, requestCode: 'WR-2611-003', requestStatus: 'ACCEPTED', processingStatus: 'AWAITING_LAB_DECISION', jobId: 12, defectEyes: ['L'], eyesToRework: null,
    defectGroup: 'Coating', description: 'Lần 2: lớp AR mắt trái lại bị đốm.', oldLensStatus: 'WAITING_RETURN', repeatClaim: true, jobRecordedAt: daysAgo(12),
    submittedBy: 'Sales', submittedAt: daysAgo(3, 14), csReview: accepted(2), qc: remoteQc('FACTORY', 'FREE', 'Đốm AR, nghi lỗi mạ ở mẻ cũ.'), ...open,
    media: [photo(4, 'L – AR spots')],
  },
  // ---- Decided, release for production
  {
    id: 4, ticketId: 1, requestCode: 'WR-2611-004', requestStatus: 'ACCEPTED', processingStatus: 'APPROVED_FREE', jobId: 9, defectEyes: ['R'], eyesToRework: ['R'],
    defectGroup: 'Surface', description: 'Vết xước giữa tròng phải.', oldLensStatus: 'NOT_REQUIRED', repeatClaim: false, jobRecordedAt: daysAgo(10),
    submittedBy: 'Sales', submittedAt: daysAgo(4), csReview: accepted(3), qc: remoteQc('FACTORY', 'FREE', 'Xước do khâu đánh bóng tại xưởng.', 'BLANK_DEFECT'),
    ...open, decision: decided('FREE'), media: [],
  },
  {
    id: 5, ticketId: 5, requestCode: 'WR-2611-005', requestStatus: 'ACCEPTED', processingStatus: 'APPROVED_FREE', jobId: 15, defectEyes: ['L'], eyesToRework: ['L'],
    defectGroup: 'Optical', description: 'Trục loạn mắt trái lệch.', oldLensStatus: 'RECEIVED_AT_LAB', repeatClaim: false, jobRecordedAt: daysAgo(90),
    submittedBy: 'Sales', submittedAt: daysAgo(6), csReview: accepted(5),
    qc: { inspectionMode: 'PHYSICAL', symptomGroup: 'DECENTRATION_WRONG_POWER', faultAttribution: 'FACTORY', recommendedResult: 'FREE',
      measurements: [{ eye: 'L', sph: -2.25, cyl: -1, axis: 172, add: null }], conclusion: 'Lệch trục 8° so với đơn, lỗi sản xuất.', verifiedBy: 'QC', verifiedAt: daysAgo(3, 14) },
    ...open, decision: { ...decided('FREE'), decidedAt: daysAgo(3, 16) }, media: [],
  },
  {
    id: 6, ticketId: 4, requestCode: 'WR-2611-006', requestStatus: 'ACCEPTED', processingStatus: 'CHARGEABLE', jobId: 13, defectEyes: ['R'], eyesToRework: ['R'],
    defectGroup: 'Handling', description: 'Mẻ cạnh tròng phải khi lắp gọng.', oldLensStatus: 'NOT_REQUIRED', repeatClaim: false, jobRecordedAt: daysAgo(400),
    submittedBy: 'Sales', submittedAt: daysAgo(5), csReview: accepted(4), qc: remoteQc('CUSTOMER_USE', 'CHARGEABLE', 'Mẻ do lắp gọng tại cửa hàng.', 'BLANK_DEFECT'),
    ...open, decision: decided('CHARGEABLE'), dealerResponse: 'AGREED',
    quote: { eyes: [{ eye: 'R', standardPrice: 970_000 }], standardTotal: 970_000, quotedBy: 'CS / Lab', quotedAt: daysAgo(1, 17) },
    media: [],
  },
  {
    id: 7, ticketId: 4, requestCode: 'WR-2611-007', requestStatus: 'ACCEPTED', processingStatus: 'CHARGEABLE', jobId: 14, defectEyes: ['L'], eyesToRework: ['L'],
    defectGroup: 'Surface', description: 'Tròng trái trầy nhiều.', oldLensStatus: 'NOT_REQUIRED', repeatClaim: false, jobRecordedAt: daysAgo(400),
    submittedBy: 'Sales', submittedAt: daysAgo(5), csReview: accepted(4), qc: remoteQc('CUSTOMER_USE', 'CHARGEABLE', 'Trầy do sử dụng, đã hết hạn bảo hành.'),
    ...open, decision: decided('CHARGEABLE'), dealerResponse: 'PENDING',
    quote: { eyes: [{ eye: 'L', standardPrice: 1_090_000 }], standardTotal: 1_090_000, quotedBy: 'CS / Lab', quotedAt: daysAgo(1, 17) },
    preferential: { discountPercent: 30, proposedAmount: 763_000, proposedBy: 'Sales KD001', proposedAt: daysAgo(1, 18), approval: 'PENDING', approvedBy: null, approvedAt: null },
    media: [],
  },
  {
    id: 14, ticketId: 1, requestCode: 'WR-2611-014', requestStatus: 'ACCEPTED', processingStatus: 'CHARGEABLE', jobId: 9, defectEyes: ['L'], eyesToRework: ['L'],
    defectGroup: 'Surface', description: 'Tròng trái bị trầy khi lau bằng khăn thô.', oldLensStatus: 'NOT_REQUIRED', repeatClaim: false, jobRecordedAt: daysAgo(10),
    submittedBy: 'Sales', submittedAt: daysAgo(4), csReview: accepted(3), qc: remoteQc('CUSTOMER_USE', 'CHARGEABLE', 'Trầy do sử dụng sai cách, không phải lỗi phủ.'),
    ...open, decision: decided('CHARGEABLE'), dealerResponse: 'PENDING',
    quote: { eyes: [{ eye: 'L', standardPrice: 1_210_000 }], standardTotal: 1_210_000, quotedBy: 'CS / Lab', quotedAt: daysAgo(1, 17) },
    preferential: { discountPercent: null, proposedAmount: 900_000, proposedBy: 'Sales KD001', proposedAt: daysAgo(1, 18), approval: 'APPROVED', approvedBy: 'Director', approvedAt: daysAgo(0, 8) },
    media: [],
  },
  {
    id: 15, ticketId: 1, requestCode: 'WR-2611-015', requestStatus: 'ACCEPTED', processingStatus: 'CHARGEABLE', jobId: 10, defectEyes: ['L'], eyesToRework: ['L'],
    defectGroup: 'Handling', description: 'Tròng trái vỡ góc do rơi.', oldLensStatus: 'NOT_REQUIRED', repeatClaim: false, jobRecordedAt: daysAgo(10),
    submittedBy: 'Dealer HCM – Branch Q1', submittedAt: daysAgo(3), csReview: accepted(2), qc: remoteQc('CUSTOMER_USE', 'CHARGEABLE', 'Vỡ góc do va đập, khách sử dụng.', 'BLANK_DEFECT'),
    ...open, decision: decided('CHARGEABLE'), media: [photo(15, 'L – chipped')],
  },
  // ---- Closed / history
  {
    id: 8, ticketId: 3, requestCode: 'WR-2610-008', requestStatus: 'ACCEPTED', processingStatus: 'REJECTED', jobId: 12, defectEyes: ['L'], eyesToRework: null,
    defectGroup: 'Coating', description: 'Lần 1: mắt trái có đốm.', oldLensStatus: 'NOT_REQUIRED', repeatClaim: false, jobRecordedAt: daysAgo(12),
    submittedBy: 'Sales', submittedAt: daysAgo(9), csReview: accepted(9), qc: { ...remoteQc('CUSTOMER_USE', 'REJECTED', 'Đốm nhỏ ngoài vùng quang học, không ảnh hưởng thị lực.'), verifiedAt: daysAgo(8, 9) },
    ...open, decision: { ...decided('REJECTED', 'Đốm nằm ngoài vùng quang học, không ảnh hưởng thị lực; theo tiêu chuẩn không bảo hành.'), decidedAt: daysAgo(8, 10) },
    closure: null, media: [],
  },
  {
    id: 9, ticketId: 2, requestCode: 'WR-2611-009', requestStatus: 'ACCEPTED', processingStatus: 'APPROVED_FREE', jobId: 11, defectEyes: ['R', 'L'], eyesToRework: ['L'],
    defectGroup: 'Optical', description: 'Mắt trái mờ; mắt phải bình thường sau khi đo lại.', oldLensStatus: 'RECEIVED_AT_LAB', repeatClaim: false, jobRecordedAt: daysAgo(20),
    submittedBy: 'Sales', submittedAt: daysAgo(4), csReview: accepted(3), qc: remoteQc('FACTORY', 'FREE', 'Chỉ mắt trái sai độ, mắt phải đúng đơn.', 'DECENTRATION_WRONG_POWER'),
    ...open, decision: decided('FREE'),
    release: { productionMode: 'REUSE_ORIGINAL', orderCode: '41001-2611-016', jobNumber: 'LW-260450', releasedBy: 'Lab Leader', releasedAt: daysAgo(1, 17) },
    media: [],
  },
]
