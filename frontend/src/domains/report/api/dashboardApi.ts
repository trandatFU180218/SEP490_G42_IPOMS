import { http } from '@/services/apiClient'
import type { PageResponse } from '@/types/api'
import type { ProductAttribute } from '@/constants/dashboardRules'
import type {
  DashboardBlanksResponse, DashboardFilter, DashboardOverviewResponse, DashboardProductsResponse, DashboardRxTechnicalResponse,
  DashboardSourceFilter, DashboardSourceRow,
} from '@/types/dashboard'

/**
 * Director dashboard (UC-DR-01…04, file 00 §7). Read-only aggregates; the server enforces the role per screen (DIRECTOR all;
 * LAB_LEADER blanks + rx-technical, decision 16/11 — per-account grant of GBR-DR-01 PENDING). Mock: services/mock/mockAnalytics.ts
 * (separate fake demo data set). Export (UC-DR-05) is Đợt 2.
 */
export const dashboardApi = {
  // GET /api/v1/dashboard/overview | BE-MISSING | UC-DR-01, GBR-DR-02, GBR-DR-03, GBR-DR-04
  getOverview: (filter: DashboardFilter) => http.get<DashboardOverviewResponse>('/dashboard/overview', { params: filter }),
  // GET /api/v1/dashboard/products | BE-MISSING | UC-DR-02, GBR-DR-04, GBR-DR-05
  getProducts: (filter: DashboardFilter & { attribute: ProductAttribute; heatX: ProductAttribute; heatY: ProductAttribute }) =>
    http.get<DashboardProductsResponse>('/dashboard/products', { params: filter }),
  // GET /api/v1/dashboard/blanks | BE-MISSING | UC-DR-03, GBR-DR-06
  getBlanks: (filter: DashboardFilter) => http.get<DashboardBlanksResponse>('/dashboard/blanks', { params: filter }),
  // GET /api/v1/dashboard/rx-technical | BE-MISSING | UC-DR-04, GBR-DR-07
  getRxTechnical: (filter: DashboardFilter) => http.get<DashboardRxTechnicalResponse>('/dashboard/rx-technical', { params: filter }),
  // GET /api/v1/dashboard/sources | BE-MISSING | UC-DR-01 6.1, UC-DR-02 8.1, UC-DR-03 5.1, UC-DR-04 5.1
  /** Source orders / JOBs of a clicked figure, same period and filters (drill-down). */
  getSources: (filter: DashboardSourceFilter) => http.get<PageResponse<DashboardSourceRow>>('/dashboard/sources', { params: filter }),
}
