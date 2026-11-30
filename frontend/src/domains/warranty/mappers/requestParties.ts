import type { WarrantyRequestDetail } from '@/types/warranty'

type Parties = Pick<WarrantyRequestDetail, 'dealerName' | 'branchName' | 'submittedBy'>

/**
 * Who a warranty request comes from. QC and the Lab Leader see only the lens (file 00 §2, user 30/11): the server still
 * sends the dealer name to them, and the submitter's account name identifies the dealer too, so both are hidden here.
 */
export function requestParties(request: Parties, hideParties: boolean): { dealer: string | null; submitter: string | null } {
  if (hideParties) return { dealer: null, submitter: null }
  const dealer = request.dealerName ? [request.dealerName, request.branchName].filter(Boolean).join(' · ') : null
  return { dealer, submitter: request.submittedBy }
}
