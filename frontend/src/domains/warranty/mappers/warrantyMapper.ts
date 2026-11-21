import { eyesOfWarrantyEye } from '@/constants/warrantyRules'
import type { WarrantyRequestDetail, WarrantyRequestDetailDto, WarrantyRequestRow, WarrantyRequestRowDto } from '@/types/warranty'

/**
 * WarrantyRequestResponse of the BE (develop 3abe8a3, WarrantyController): same names as the FE type, plus
 * skipArCoat (= not hasArCoat). Fields the BE does not send yet (BE THIẾU FIELD) become null / empty so the screens see
 * "not recorded" instead of undefined: physicalLensRequest, quoteBasis, quote, preferentialProposal, finalAmount,
 * release.productionMode. The mock already sends the FE shape and goes through unchanged.
 */
type BeExtras = { skipArCoat?: boolean }

export const toWarrantyRow = ({ eye, ...row }: WarrantyRequestRowDto): WarrantyRequestRow => ({ ...row, defectEyes: eyesOfWarrantyEye(eye) })

export function toWarrantyDetail(dto: WarrantyRequestDetailDto & BeExtras): WarrantyRequestDetail {
  const { eye, skipArCoat, ...row } = dto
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
    physicalLensRequest: row.physicalLensRequest ?? null,
    quoteBasis: row.quoteBasis ?? null,
    quote: row.quote ?? null,
    preferentialProposal: row.preferentialProposal ?? null,
    finalAmount: row.finalAmount ?? null,
    release: row.release ?? null,
    closure: row.closure ?? null,
  }
}
