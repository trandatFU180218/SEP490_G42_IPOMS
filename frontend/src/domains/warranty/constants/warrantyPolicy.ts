import { WARRANTY_PROCESSING, type WarrantyRequestResponse } from '@/types/warranty'

/**
 * Who decides Free / Chargeable / Reject is CHƯA BIẾT (file 00 §5): warranty file §9 and E7b say the Lab Leader,
 * Ms My's chat of 06/11 says QC. Default follows the running prototype: QC decides, the Lab Leader only releases
 * production. With 'LAB_LEAD' the Lab screen also shows the decision tab and buttons.
 */
// PENDING: chờ DN chốt ai quyết Miễn phí / Tính phí / Từ chối.
export const WARRANTY_DECIDER: 'QC' | 'LAB_LEAD' = 'QC'

/** Warranty rejection needs a technical explanation of at least 20 characters (GBR-LL-21, GBR-LL-31). */
export { TECHNICAL_REASON_MIN_LENGTH as WARRANTY_REJECT_MIN_LENGTH } from '@/constants/productionRules'
export const WARRANTY_REASON_MAX_LENGTH = 255

/** i18n key ("warranty") of why production cannot be released yet, or null. The server checks the same rules. */
export function releaseBlock(request: WarrantyRequestResponse): string | null {
  if (request.release) return 'release.blocked.released'
  const free = request.processingStatus === WARRANTY_PROCESSING.APPROVED_FREE
  if (!free && request.processingStatus !== WARRANTY_PROCESSING.CHARGEABLE) return 'release.blocked.notApproved'
  // Chargeable: the dealer has to accept the fee first (file 00 §5).
  if (!free && !request.dealerAccepted) return 'release.blocked.feeNotAccepted'
  // Repeat claim: the old lens must be back at the Lab before a free warranty goes on (§13).
  if (free && request.repeatClaim && request.oldLensStatus !== 'RECEIVED_AT_LAB') return 'release.blocked.oldLensMissing'
  return null
}
