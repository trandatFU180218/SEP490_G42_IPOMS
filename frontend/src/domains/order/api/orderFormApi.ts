import { http } from '@/services/apiClient'
import type { AdditionalServiceResponse, DealerContextResponse, LensCatalogItem, PriorityResponse, TechnicalLimitResponse } from '@/types/order'

/** Read-only master data of the RX order form (UC-DE-01). FE + mock only until the backend adds the endpoints. */
export const orderFormApi = {
  getLenses: () => http.get<LensCatalogItem[]>('/catalog/lenses'),
  getAdditionalServices: () => http.get<AdditionalServiceResponse[]>('/catalog/additional-services'),
  getTechnicalLimits: () => http.get<TechnicalLimitResponse[]>('/catalog/technical-limits'),
  getPriorities: () => http.get<PriorityResponse[]>('/catalog/order-priorities'),
  /**
   * Order header (GBR-CM-11): dealer, tax code, Sales in charge, branches. A dealer account reads its own; a Sales passes
   * `dealerId` of an assigned, active dealer (UC-DE-01 flow 1.1).
   */
  getDealerContext: (dealerId?: number) => http.get<DealerContextResponse>('/dealers/me', { params: dealerId ? { dealerId } : undefined }),
}
