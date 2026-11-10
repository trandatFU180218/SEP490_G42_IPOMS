import { http } from '@/services/apiClient'
import type { AdditionalServiceResponse, DealerContextResponse, LensCatalogItem, PriorityResponse, TechnicalLimitResponse } from '@/types/order'

/** Read-only master data of the RX order form (UC-DE-01). FE + mock only until the backend adds the endpoints. */
export const orderFormApi = {
  getLenses: () => http.get<LensCatalogItem[]>('/catalog/lenses'),
  getAdditionalServices: () => http.get<AdditionalServiceResponse[]>('/catalog/additional-services'),
  getTechnicalLimits: () => http.get<TechnicalLimitResponse[]>('/catalog/technical-limits'),
  getPriorities: () => http.get<PriorityResponse[]>('/catalog/order-priorities'),
  /** Header of the logged-in dealer account: dealer, tax code, Sales in charge, branches (GBR-CM-11). */
  getDealerContext: () => http.get<DealerContextResponse>('/dealers/me'),
}
