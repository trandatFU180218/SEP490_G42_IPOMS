import { BadgeDollarSign, Boxes, ChartColumn, ChartNoAxesCombined, LayoutDashboard, ListChecks, Search, Store } from 'lucide-react'
import { ROUTES } from '@/constants/routes'
import { loadDealerListPage } from '@/domains/dealer/screens'
import { loadShipmentListPage } from '@/domains/delivery/screens'
import { loadOrderListPage } from '@/domains/order/screens'
import { loadQcInspectionListPage } from '@/domains/quality/screens'
import { loadKpiReportPage } from '@/domains/report/screens'
import type { RoleModule } from '../types'

export const directorModule: RoleModule = {
  role: 'DIRECTOR',
  home: ROUTES.OVERVIEW,
  screens: [
    { path: ROUTES.DEALERS, load: loadDealerListPage, nav: { labelKey: 'dealers', icon: Store, group: 'work', source: 'UC-SL-01…04; UC-AC-01…04' } },
    { path: '/finance/credit-requests', nav: { labelKey: 'creditRequests', icon: BadgeDollarSign, group: 'finance', source: 'UC-SL-12…13; UC-AC-06…08' } },
    { path: '/finance/approvals', nav: { labelKey: 'approvals', icon: ListChecks, group: 'finance', source: 'UC-DR-06…08' } },
    { path: ROUTES.OVERVIEW, nav: { labelKey: 'overview', icon: LayoutDashboard, group: 'reports', source: 'UC-DR-01/05' } },
    { path: '/reports/products', nav: { labelKey: 'productAnalytics', icon: ChartColumn, group: 'reports', source: 'UC-DR-02' } },
    { path: '/reports/blanks', nav: { labelKey: 'blankAnalytics', icon: Boxes, group: 'reports', source: 'UC-DR-03' } },
    { path: '/reports/rx-technical', nav: { labelKey: 'technicalAnalytics', icon: ChartNoAxesCombined, group: 'reports', source: 'UC-DR-04' } },
    { path: '/reports/production', nav: { labelKey: 'productionStatistics', icon: ChartColumn, group: 'reports', source: 'UC-AC-13…14; UC-LL-11' } },
    { path: '/catalog/lookup', nav: { labelKey: 'lookup', icon: Search, group: 'catalog', source: 'UC-DR-09' } },
    // No menu item: URL access kept from the previous permission map (ORDER_VIEW, QC_VIEW, SHIPPING_VIEW, REPORT_VIEW).
    { path: ROUTES.ORDERS, load: loadOrderListPage },
    { path: ROUTES.QC, load: loadQcInspectionListPage },
    { path: ROUTES.SHIPPING, load: loadShipmentListPage },
    { path: ROUTES.KPI_REPORTS, load: loadKpiReportPage },
  ],
}
