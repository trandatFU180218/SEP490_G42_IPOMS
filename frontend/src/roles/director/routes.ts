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
    { path: ROUTES.DEALERS, load: loadDealerListPage, nav: { labelKey: 'dealers', icon: Store, group: 'work', source: 'View Dealer List; View Dealer Detail' } },
    { path: '/finance/credit-requests', nav: { labelKey: 'creditRequests', icon: BadgeDollarSign, group: 'finance', source: 'View Credit Request List / Detail; Review Credit Request' } },
    { path: ROUTES.APPROVAL_REQUESTS, load: () => import('./pages/ApprovalRequestListPage').then(m => m.ApprovalRequestListPage), nav: { labelKey: 'approvals', icon: ListChecks, group: 'finance', source: 'View Approval Request List' } },
    { path: ROUTES.APPROVAL_REQUEST_DETAIL, load: () => import('./pages/ApprovalRequestDetailPage').then(m => m.ApprovalRequestDetailPage), titleKey: 'approvalDetail' },
    { path: ROUTES.OVERVIEW, nav: { labelKey: 'overview', icon: LayoutDashboard, group: 'reports', source: 'View Overview Dashboard; Export Dashboard Data' } },
    { path: '/reports/products', nav: { labelKey: 'productAnalytics', icon: ChartColumn, group: 'reports', source: 'View Product Analytics' } },
    { path: '/reports/blanks', nav: { labelKey: 'blankAnalytics', icon: Boxes, group: 'reports', source: 'View Blank Usage Analytics' } },
    { path: '/reports/rx-technical', nav: { labelKey: 'technicalAnalytics', icon: ChartNoAxesCombined, group: 'reports', source: 'View RX Order Technical Statistics' } },
    { path: '/reports/production', nav: { labelKey: 'productionStatistics', icon: ChartColumn, group: 'reports', source: 'View / Export Production Statistics' } },
    { path: '/catalog/lookup', nav: { labelKey: 'lookup', icon: Search, group: 'catalog', source: 'Look Up Finished Lenses and Blanks' } },
    // No menu item: URL access kept from the previous permission map (ORDER_VIEW, QC_VIEW, SHIPPING_VIEW, REPORT_VIEW).
    { path: ROUTES.ORDERS, load: loadOrderListPage },
    { path: ROUTES.QC, load: loadQcInspectionListPage },
    { path: ROUTES.SHIPPING, load: loadShipmentListPage },
    { path: ROUTES.KPI_REPORTS, load: loadKpiReportPage },
  ],
}
