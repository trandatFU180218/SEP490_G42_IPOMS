import { eyesOfWarrantyEye } from '@/constants/warrantyRules'
import type {
  DefectGroupCode, OldLensStatus, WarrantyEye, WarrantyProcessingStatus, WarrantyRequestDetail, WarrantyRequestDetailDto, WarrantyRequestRow, WarrantyRequestRowDto,
  WarrantyRequestStatus, WarrantyResult, WarrantyTicketDetail, WarrantyTicketItem, WarrantyTicketRow,
} from '@/types/warranty'

/**
 * WarrantyRequestResponse of the BE (develop 3abe8a3, WarrantyController): same names as the FE type, plus
 * skipArCoat (= not hasArCoat) and the flat physicalLensReason / physicalLensRequestedAt. Fields the BE does not send yet
 * (BE THIẾU FIELD) become null / empty so the screens see "not recorded" instead of undefined: who asked for the physical
 * lens, release.productionMode (quoteBasis is null when it does not apply).
 */
type BeExtras = { skipArCoat?: boolean; physicalLensReason?: string | null; physicalLensRequestedAt?: string | null }

export const toWarrantyRow = ({ eye, ...row }: WarrantyRequestRowDto): WarrantyRequestRow => ({ ...row, defectEyes: eyesOfWarrantyEye(eye) })

export function toWarrantyDetail(dto: WarrantyRequestDetailDto & BeExtras): WarrantyRequestDetail {
  const { eye, skipArCoat, physicalLensReason, physicalLensRequestedAt, ...row } = dto
  return {
    ...row,
    defectEyes: eyesOfWarrantyEye(eye),
    hasArCoat: row.hasArCoat ?? (skipArCoat === undefined ? true : !skipArCoat),
    prescription: row.prescription ?? [],
    supplements: row.supplements ?? [],
    media: row.media ?? [],
    previousRequests: row.previousRequests ?? [],
    history: row.history ?? [],
    csReview: row.csReview ?? null,
    qc: row.qc ?? null,
    physicalLensRequest: row.physicalLensRequest
      ?? (physicalLensRequestedAt ? { reason: physicalLensReason ?? '', requestedBy: null, requestedAt: physicalLensRequestedAt } : null),
    quoteBasis: row.quoteBasis ?? null,
    release: row.release ?? null,
    closure: row.closure ?? null,
  }
}

/** One request of a ticket in GET /warranty-tickets/{id} (WarrantyTicketRequestRowResponse, develop 20d264d). */
export interface WarrantyTicketRequestDto {
  id: number
  requestCode: string
  submittedAt: string
  submittedBy: string
  orderItemId: number
  itemLabel: string
  eye: WarrantyEye
  defectGroup: DefectGroupCode
  requestStatus: WarrantyRequestStatus
  processingStatus: WarrantyProcessingStatus | null
  oldLensStatus: OldLensStatus
  warrantyResult: WarrantyResult | null
  closeReason: string | null
}
/** GET /warranty-tickets/{id}: the ticket fields, its items and short request rows (no history: BE THIẾU FIELD). */
export type WarrantyTicketDetailBeDto = WarrantyTicketRow & { items: WarrantyTicketItem[]; requests: WarrantyTicketRequestDto[] }

/**
 * Ticket detail of the BE → the screen: each short request row is completed from its ticket (order, dealer, validity); the
 * QC / pricing / release facts are not in the row (null): the request detail screen reads them. BE THIẾU FIELD: history.
 */
export function toWarrantyTicketDetail(dto: WarrantyTicketDetailBeDto): WarrantyTicketDetail {
  return {
    ...dto,
    history: [],
    requests: dto.requests.map(row => ({
      id: row.id, ticketId: dto.id, ticketCode: dto.ticketCode, requestCode: row.requestCode, requestStatus: row.requestStatus,
      processingStatus: row.processingStatus, submittedBy: row.submittedBy, submittedAt: row.submittedAt, dealerName: dto.dealerName, branchName: dto.branchName,
      orderId: dto.orderId, orderCode: dto.orderCode, itemId: row.orderItemId, itemLabel: row.itemLabel, defectEyes: eyesOfWarrantyEye(row.eye), eyesToRework: null,
      defectGroup: row.defectGroup, qcResult: row.warrantyResult, faultAttribution: null, oldLensStatus: row.oldLensStatus, repeatClaim: false, qcVerifiedAt: null,
      originalJobNumber: dto.items.find(item => item.itemId === row.orderItemId)?.jobNumber ?? '', jobRecordedAt: '', warrantyValidUntil: dto.validUntil,
      pricing: null, dealerResponse: null, release: null, closure: null,
    })),
  }
}
