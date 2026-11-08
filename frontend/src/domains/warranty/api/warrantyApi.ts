import { http } from '@/services/apiClient'
import type { PageResponse } from '@/types/api'
import type { ReleaseWarrantyRequest, WarrantyDecisionRequest, WarrantyRequestFilter, WarrantyRequestResponse } from '@/types/warranty'

const REQUESTS = '/warranty-requests'

/** Warranty request endpoints used by the Lab Leader (FE only, see docs/api-catalog.md). Sample data: services/mock/mockProduction.ts. */
export const warrantyApi = {
  getRequests: ({ processingStatuses, ...filter }: WarrantyRequestFilter) =>
    http.get<PageResponse<WarrantyRequestResponse>>(REQUESTS, { params: { ...filter, processingStatuses: processingStatuses?.join(',') } }),
  /** UC-LL-12 Release for Production. The server picks the original order + JOB (≤ 1 month) or a new "-BH" order. */
  release: (requestId: number, body: ReleaseWarrantyRequest) =>
    http.post<WarrantyRequestResponse, ReleaseWarrantyRequest>(`${REQUESTS}/${requestId}/release`, body),
  /** Free / Chargeable / Reject, only when the Lab Leader is the decider (warrantyPolicy.ts). */
  decide: (requestId: number, body: WarrantyDecisionRequest) =>
    http.post<WarrantyRequestResponse, WarrantyDecisionRequest>(`${REQUESTS}/${requestId}/decision`, body),
}
