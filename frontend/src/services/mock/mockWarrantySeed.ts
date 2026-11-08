import type { DefectEye } from '@/types/quality'
import type { OldLensStatus, WarrantyProcessingStatus, WarrantyRequestStatus } from '@/types/warranty'

/** Warranty requests for `npm run dev:mock` (UC-LL-12). The 1-month rule is computed from jobRecordedAt at read time. */
export interface MockWarrantyRequest {
  id: number; requestCode: string; requestStatus: WarrantyRequestStatus; processingStatus: WarrantyProcessingStatus
  /** Original JOB of the claimed lens pair. */
  jobId: number; eye: DefectEye; jobRecordedAt: string; repeatClaim: boolean; oldLensStatus: OldLensStatus; dealerAccepted: boolean
  claimDescription: string
  qcConclusion: { defectCode: string; note: string; verifiedBy: string; verifiedAt: string } | null
  decision: { processingStatus: WarrantyProcessingStatus; reason: string | null; decidedBy: string; decidedAt: string } | null
  release: { orderCode: string; jobNumber: string; releasedBy: string; releasedAt: string } | null
}

const qc = (defectCode: string, note: string) => ({ defectCode, note, verifiedBy: 'QC', verifiedAt: '2026-11-08T14:00:00+07:00' })

export const WARRANTY_SEED: MockWarrantyRequest[] = [
  {
    id: 1, requestCode: 'WR-2611-001', requestStatus: 'ACCEPTED', processingStatus: 'APPROVED_FREE', jobId: 12, eye: 'R',
    jobRecordedAt: '2026-11-01T09:00:00+07:00', repeatClaim: false, oldLensStatus: 'NOT_REQUIRED', dealerAccepted: false,
    claimDescription: 'Khách báo mắt phải nhìn mờ sau 3 ngày đeo.', qcConclusion: qc('PWR', 'Lỗi sản xuất: độ cầu lệch 0.50D.'),
    decision: { processingStatus: 'APPROVED_FREE', reason: null, decidedBy: 'QC', decidedAt: '2026-11-08T14:05:00+07:00' }, release: null,
  },
  {
    id: 2, requestCode: 'WR-2611-002', requestStatus: 'ACCEPTED', processingStatus: 'CHARGEABLE', jobId: 9, eye: 'L',
    jobRecordedAt: '2026-08-15T09:00:00+07:00', repeatClaim: false, oldLensStatus: 'NOT_REQUIRED', dealerAccepted: false,
    claimDescription: 'Tròng trái trầy do va đập.', qcConclusion: qc('SCR', 'Lỗi do sử dụng, không phải lỗi sản xuất.'),
    decision: { processingStatus: 'CHARGEABLE', reason: 'Trầy do va đập khi sử dụng.', decidedBy: 'QC', decidedAt: '2026-11-08T14:10:00+07:00' }, release: null,
  },
  {
    id: 3, requestCode: 'WR-2611-003', requestStatus: 'ACCEPTED', processingStatus: 'APPROVED_FREE', jobId: 9, eye: 'R',
    jobRecordedAt: '2026-08-15T09:00:00+07:00', repeatClaim: true, oldLensStatus: 'RECEIVED_AT_LAB', dealerAccepted: false,
    claimDescription: 'Lần 2: lớp AR mắt phải bong.', qcConclusion: qc('ARP', 'Bong AR, lỗi sản xuất.'),
    decision: { processingStatus: 'APPROVED_FREE', reason: null, decidedBy: 'QC', decidedAt: '2026-11-08T14:20:00+07:00' }, release: null,
  },
  {
    id: 4, requestCode: 'WR-2611-004', requestStatus: 'ACCEPTED', processingStatus: 'AWAITING_LAB_DECISION', jobId: 12, eye: 'L',
    jobRecordedAt: '2026-11-01T09:00:00+07:00', repeatClaim: false, oldLensStatus: 'WAITING_RETURN', dealerAccepted: false,
    claimDescription: 'Mắt trái có đốm trên bề mặt.', qcConclusion: qc('ARP', 'Đốm lớp phủ, cần Trưởng lab xem.'), decision: null, release: null,
  },
]
