import { BadgeDollarSign, ChartColumn, LayoutDashboard, ListChecks, Search, Store } from 'lucide-react'
import { ROUTES } from '@/constants/routes'
import { loadLensBlankLookupPage } from '@/domains/catalog/screens'
import { loadDealerDetailPage, loadDealerListPage } from '@/domains/dealer/screens'
import { loadShipmentListPage } from '@/domains/delivery/screens'
import { loadCreditRequestDetailPage, loadCreditRequestListPage } from '@/domains/finance/screens'
import { loadOrderDetailPage, loadOrderListPage } from '@/domains/order/screens'
import { loadQcInspectionListPage } from '@/domains/quality/screens'
import { loadDashboardPage, loadKpiReportPage, loadLegacyReportRedirect, loadProductionStatisticsPage } from '@/domains/report/screens'
import type { RoleModule } from '../types'

export const directorModule: RoleModule = {
  role: 'DIRECTOR',
  home: ROUTES.DASHBOARD,
  screens: [
    { path: ROUTES.DEALERS, load: loadDealerListPage, nav: { labelKey: 'dealers', icon: Store, group: 'work', source: 'View Dealer List; View Dealer Detail' } },
    // View Dealer Detail (AC-02), read-only for the Director.
    { path: ROUTES.DEALER_DETAIL, load: loadDealerDetailPage, titleKey: 'dealerDetail' },
    { path: ROUTES.CREDIT_REQUESTS, load: loadCreditRequestListPage, nav: { labelKey: 'creditRequests', icon: BadgeDollarSign, group: 'finance', source: 'View Credit Request List / Detail; Review Credit Request' } },
    { path: ROUTES.CREDIT_REQUEST_DETAIL, load: loadCreditRequestDetailPage, titleKey: 'creditRequestDetail' },
    // Held order of a credit request (Credit Request Detail, step 2.2), read-only.
    { path: ROUTES.ORDER_DETAIL, load: loadOrderDetailPage, titleKey: 'dealerOrderDetail' },
    { path: ROUTES.APPROVAL_REQUESTS, load: () => import('./pages/ApprovalRequestListPage').then(m => m.ApprovalRequestListPage), nav: { labelKey: 'approvals', icon: ListChecks, group: 'finance', source: 'View Approval Request List' } },
    { path: ROUTES.APPROVAL_REQUEST_DETAIL, load: () => import('./pages/ApprovalRequestDetailPage').then(m => m.ApprovalRequestDetailPage), titleKey: 'approvalDetail' },
    // UC-DR-01…04 in one route (tabs Overview / Products / Blanks / RX Technical); UC-DR-05 export = Đợt 2 (disabled button).
    { path: ROUTES.DASHBOARD, load: loadDashboardPage, nav: { labelKey: 'dashboard', icon: LayoutDashboard, group: 'reports', source: 'UC-DR-01…04' } },
    // Old report URLs open the matching tab.
    { path: ROUTES.OVERVIEW, load: loadLegacyReportRedirect },
    { path: '/reports/products', load: loadLegacyReportRedirect },
    { path: '/reports/blanks', load: loadLegacyReportRedirect },
    { path: '/reports/rx-technical', load: loadLegacyReportRedirect },
    // View Production Statistics (AC-13 bản 15, shared with the Accountant); export (AC-12) = Đợt 2.
    { path: ROUTES.PRODUCTION_STATISTICS, load: loadProductionStatisticsPage, nav: { labelKey: 'productionStatistics', icon: ChartColumn, group: 'reports', source: 'AC-12…13 bản 15' } },
    { path: ROUTES.CATALOG_LOOKUP, load: loadLensBlankLookupPage, nav: { labelKey: 'lookup', icon: Search, group: 'catalog', source: 'Look Up Finished Lenses and Blanks' } },
    // No menu item: URL access kept from the previous permission map (ORDER_VIEW, QC_VIEW, SHIPPING_VIEW, REPORT_VIEW).
    { path: ROUTES.ORDERS, load: loadOrderListPage },
    { path: ROUTES.QC, load: loadQcInspectionListPage },
    { path: ROUTES.SHIPPING, load: loadShipmentListPage },
    { path: ROUTES.KPI_REPORTS, load: loadKpiReportPage },
  ],
}
