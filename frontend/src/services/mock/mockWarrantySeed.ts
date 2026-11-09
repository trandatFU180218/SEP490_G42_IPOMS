import type { EyeSide } from '@/types/production'
import type {
  DealerResponse,
  FaultAttribution,
  LabDecisionResult,
  OldLensStatus,
  PreferentialApproval,
  PricingType,
  WarrantyDecision,
  WarrantyMedia,
  WarrantyProcessingStatus,
  WarrantyRelease,
} from '@/types/warranty'

/** Warranty requests for `npm run dev:mock` (UC-LL-12, Lab Leader decides). Dates are relative to the day the mock starts. */
export interface MockWarrantyRequest {
  id: number; ticketCode: string; requestCode: string; processingStatus: WarrantyProcessingStatus
  /** Original JOB of the claimed lens pair (order and item come from it). */
  jobId: number; defectEyes: EyeSide[]; eyesToRework: EyeSide[] | null; defectGroup: string; description: string
  oldLensStatus: OldLensStatus; repeatClaim: boolean; jobRecordedAt: string
  qc: { faultAttribution: FaultAttribution; recommendedResult: LabDecisionResult; measurements: string | null; note: string | null; verifiedBy: string; verifiedAt: string } | null
  pricing: { type: PricingType; preferentialApproval: PreferentialApproval | null } | null
  dealerResponse: DealerResponse | null
  decision: WarrantyDecision | null
  release: WarrantyRelease | null
  media: WarrantyMedia[]
}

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

const qc = (faultAttribution: FaultAttribution, recommendedResult: LabDecisionResult, note: string, measurements: string | null = null) =>
  ({ faultAttribution, recommendedResult, measurements, note, verifiedBy: 'QC', verifiedAt: daysAgo(1, 14) })
const decided = (result: LabDecisionResult, reason: string | null = null): WarrantyDecision =>
  ({ result, reason, note: null, decidedBy: 'Lab Leader', decidedAt: daysAgo(1, 16) })

export const WARRANTY_SEED: MockWarrantyRequest[] = [
  // ---- Waiting decision
  {
    id: 1, ticketCode: 'TK-0117', requestCode: 'WR-2611-001', processingStatus: 'AWAITING_LAB_DECISION', jobId: 12, defectEyes: ['R'], eyesToRework: null,
    defectGroup: 'Optical', description: 'Khách báo mắt phải nhìn mờ sau 3 ngày đeo.', oldLensStatus: 'NOT_REQUIRED', repeatClaim: false, jobRecordedAt: daysAgo(12),
    qc: qc('FACTORY', 'FREE', 'Lỗi sản xuất: độ cầu mắt phải lệch.', 'R: SPH -4.50 (đơn -5.00)'), pricing: null, dealerResponse: null, decision: null, release: null,
    media: [photo(1, 'R – blur')],
  },
  {
    id: 2, ticketCode: 'TK-0117', requestCode: 'WR-2611-002', processingStatus: 'AWAITING_LAB_DECISION', jobId: 12, defectEyes: ['R', 'L'], eyesToRework: null,
    defectGroup: 'Coating', description: 'Cả hai tròng bị trầy và bong lớp phủ ở mép.', oldLensStatus: 'WAITING_RETURN', repeatClaim: false, jobRecordedAt: daysAgo(12),
    qc: qc('CUSTOMER_USE', 'CHARGEABLE', 'Trầy do va đập khi sử dụng, không phải lỗi sản xuất.'), pricing: null, dealerResponse: null, decision: null, release: null,
    media: [photo(2, 'R – scratch'), photo(3, 'L – scratch')],
  },
  {
    id: 3, ticketCode: 'TK-0117', requestCode: 'WR-2611-003', processingStatus: 'AWAITING_LAB_DECISION', jobId: 12, defectEyes: ['L'], eyesToRework: null,
    defectGroup: 'Coating', description: 'Lần 2: lớp AR mắt trái lại bị đốm.', oldLensStatus: 'WAITING_RETURN', repeatClaim: true, jobRecordedAt: daysAgo(12),
    qc: qc('FACTORY', 'FREE', 'Đốm AR, nghi lỗi mạ.'), pricing: null, dealerResponse: null, decision: null, release: null,
    media: [photo(4, 'L – AR spots')],
  },
  // ---- Release for production
  {
    id: 4, ticketCode: 'TK-0115', requestCode: 'WR-2611-004', processingStatus: 'APPROVED_FREE', jobId: 9, defectEyes: ['R'], eyesToRework: ['R'],
    defectGroup: 'Surface', description: 'Vết xước giữa tròng phải.', oldLensStatus: 'NOT_REQUIRED', repeatClaim: false, jobRecordedAt: daysAgo(10),
    qc: qc('FACTORY', 'FREE', 'Xước do khâu đánh bóng.'), pricing: null, dealerResponse: null, decision: decided('FREE'), release: null, media: [],
  },
  {
    id: 5, ticketCode: 'TK-0119', requestCode: 'WR-2611-005', processingStatus: 'APPROVED_FREE', jobId: 15, defectEyes: ['L'], eyesToRework: ['L'],
    defectGroup: 'Optical', description: 'Trục loạn mắt trái lệch.', oldLensStatus: 'RECEIVED_AT_LAB', repeatClaim: false, jobRecordedAt: daysAgo(90),
    qc: qc('FACTORY', 'FREE', 'Lệch trục 8°.', 'L: AXIS 172 (đơn 180)'), pricing: null, dealerResponse: null, decision: decided('FREE'), release: null, media: [],
  },
  {
    id: 6, ticketCode: 'TK-0118', requestCode: 'WR-2611-006', processingStatus: 'CHARGEABLE', jobId: 13, defectEyes: ['R'], eyesToRework: ['R'],
    defectGroup: 'Handling', description: 'Mẻ cạnh tròng phải khi lắp gọng.', oldLensStatus: 'NOT_REQUIRED', repeatClaim: false, jobRecordedAt: daysAgo(40),
    qc: qc('CUSTOMER_USE', 'CHARGEABLE', 'Mẻ do lắp gọng tại cửa hàng.'), pricing: { type: 'STANDARD', preferentialApproval: null }, dealerResponse: 'AGREED',
    decision: decided('CHARGEABLE'), release: null, media: [],
  },
  {
    id: 7, ticketCode: 'TK-0118', requestCode: 'WR-2611-007', processingStatus: 'CHARGEABLE', jobId: 14, defectEyes: ['L'], eyesToRework: ['L'],
    defectGroup: 'Surface', description: 'Tròng trái trầy nhiều.', oldLensStatus: 'NOT_REQUIRED', repeatClaim: false, jobRecordedAt: daysAgo(45),
    qc: qc('CUSTOMER_USE', 'CHARGEABLE', 'Trầy do sử dụng.'), pricing: { type: 'PREFERENTIAL', preferentialApproval: 'PENDING' }, dealerResponse: 'PENDING',
    decision: decided('CHARGEABLE'), release: null, media: [],
  },
  // ---- Closed / history
  {
    id: 8, ticketCode: 'TK-0117', requestCode: 'WR-2610-008', processingStatus: 'REJECTED', jobId: 12, defectEyes: ['L'], eyesToRework: null,
    defectGroup: 'Coating', description: 'Lần 1: mắt trái có đốm.', oldLensStatus: 'NOT_REQUIRED', repeatClaim: false, jobRecordedAt: daysAgo(12),
    qc: qc('UNDETERMINED', 'FREE', 'Đốm nhỏ, chưa ảnh hưởng thị lực.'), pricing: null, dealerResponse: null,
    decision: { ...decided('REJECTED', 'Đốm nằm ngoài vùng quang học, không ảnh hưởng thị lực; theo tiêu chuẩn không bảo hành.'), decidedAt: daysAgo(8, 10) },
    release: null, media: [],
  },
  {
    id: 9, ticketCode: 'TK-0116', requestCode: 'WR-2611-009', processingStatus: 'APPROVED_FREE', jobId: 11, defectEyes: ['R', 'L'], eyesToRework: ['L'],
    defectGroup: 'Optical', description: 'Mắt trái mờ; mắt phải bình thường sau khi đo lại.', oldLensStatus: 'RECEIVED_AT_LAB', repeatClaim: false, jobRecordedAt: daysAgo(20),
    qc: qc('FACTORY', 'FREE', 'Chỉ mắt trái sai độ.'), pricing: null, dealerResponse: null, decision: decided('FREE'),
    release: { productionMode: 'REUSE_ORIGINAL', orderCode: 'RX-2611-0116', jobNumber: 'LW-260450', releasedBy: 'Lab Leader', releasedAt: daysAgo(1, 17) },
    media: [],
  },
]
