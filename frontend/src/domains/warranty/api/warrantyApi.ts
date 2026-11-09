import { http } from '@/services/apiClient'
import type { PageResponse } from '@/types/api'
import type {
  LabDecisionRequest,
  ReleaseWarrantyRequest,
  WarrantyRequestDetail,
  WarrantyRequestFilter,
  WarrantyRequestRow,
} from '@/types/warranty'

const REQUESTS = '/warranty-requests'

/** Warranty request endpoints used by the Lab Leader (FE only, see docs/api-catalog.md). Sample data: services/mock/mockProduction.ts. */
export const warrantyApi = {
  getRequests: ({ processingStatus, ...filter }: WarrantyRequestFilter) =>
    http.get<PageResponse<WarrantyRequestRow>>(REQUESTS, { params: { ...filter, processingStatus: processingStatus?.join(',') } }),
  getRequest: (requestId: number) => http.get<WarrantyRequestDetail>(`${REQUESTS}/${requestId}`),
  /** Final decision of the Lab Leader: Free of charge / Chargeable / Rejected. The server sets the processing status. */
  decide: (requestId: number, body: LabDecisionRequest) =>
    http.post<WarrantyRequestDetail, LabDecisionRequest>(`${REQUESTS}/${requestId}/lab-decision`, body),
  /** Release for Production: reuse the original order + JOB, or a new "<code>-BH" order with a new LensWare JOB. */
  release: (requestId: number, body: ReleaseWarrantyRequest) =>
    http.post<WarrantyRequestDetail, ReleaseWarrantyRequest>(`${REQUESTS}/${requestId}/release`, body),
}
