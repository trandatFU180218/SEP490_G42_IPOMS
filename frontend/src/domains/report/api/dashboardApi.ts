import { apiClient, http } from '@/services/apiClient'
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
  // GET /api/v1/dashboard/{screen}/export | KHỚP BE | UC-DR-05
  async exportSelection(screen: DashboardSourceFilter['screen'], filter: DashboardFilter, metric: string) {
    const response = await apiClient.get<Blob>(`/dashboard/${screen}/export`, {
      params: { ...filter, metric }, responseType: 'blob',
    })
    const disposition = String(response.headers['content-disposition'] ?? '')
    const fileName = /filename="?([^";]+)"?/i.exec(disposition)?.[1] ?? `IPOMS_Dashboard_${screen}.xlsx`
    return { blob: response.data, fileName }
  },
  // GET /api/v1/dashboard/overview | KHỚP BE (BE lỗi 500 only_full_group_by, đã báo) | UC-DR-01, GBR-DR-02, GBR-DR-03, GBR-DR-04
  getOverview: (filter: DashboardFilter) => http.get<DashboardOverviewResponse>('/dashboard/overview', { params: filter }),
  // GET /api/v1/dashboard/products | KHỚP BE | UC-DR-02, GBR-DR-04, GBR-DR-05
  getProducts: (filter: DashboardFilter & { attribute: ProductAttribute; heatX: ProductAttribute; heatY: ProductAttribute }) =>
    http.get<DashboardProductsResponse>('/dashboard/products', { params: filter }),
  // GET /api/v1/dashboard/blanks | KHỚP BE | UC-DR-03, GBR-DR-06
  getBlanks: (filter: DashboardFilter) => http.get<DashboardBlanksResponse>('/dashboard/blanks', { params: filter }),
  // GET /api/v1/dashboard/rx-technical | KHỚP BE | UC-DR-04, GBR-DR-07
  getRxTechnical: (filter: DashboardFilter) => http.get<DashboardRxTechnicalResponse>('/dashboard/rx-technical', { params: filter }),
  // GET /api/v1/dashboard/sources | KHỚP BE | UC-DR-01 6.1, UC-DR-02 8.1, UC-DR-03 5.1, UC-DR-04 5.1
  /** Source orders / JOBs of a clicked figure, same period and filters (drill-down). */
  getSources: (filter: DashboardSourceFilter) => http.get<PageResponse<DashboardSourceRow>>('/dashboard/sources', { params: filter }),
}
