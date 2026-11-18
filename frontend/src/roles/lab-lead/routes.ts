import { ChartColumn, ClipboardList, ClipboardCheck, LayoutDashboard, Layers3, ListChecks, Search, Settings, ShieldAlert, ShieldCheck, Timer } from 'lucide-react'
import { ROUTES } from '@/constants/routes'
import { loadProductionConfigPage } from '@/domains/production/screens'
import { loadDefectCodeCatalogPage, loadQcInspectionListPage } from '@/domains/quality/screens'
import { loadLegacyReportRedirect } from '@/domains/report/screens'
import type { RoleModule } from '../types'

const loadDisposition = () => import('./pages/DefectDispositionPage').then(m => m.DefectDispositionPage)

export const labLeadModule: RoleModule = {
  role: 'LAB_LEADER',
  home: ROUTES.PRODUCTION,
  screens: [
    // UC-LL-10: Lab view of the order list, without price or dealer name (file 00 §2). Not the shared OrderListPage.
    { path: ROUTES.ORDERS, load: () => import('./pages/LabOrderListPage').then(m => m.LabOrderListPage), nav: { labelKey: 'orders', icon: ClipboardList, group: 'work', source: 'UC-LL-10' } },
    // Lab Review Queue, Released Orders, Cancelled Orders Log (A1, B2)
    { path: ROUTES.PRODUCTION, load: () => import('./pages/LabWorkspacePage').then(m => m.LabWorkspacePage), nav: { labelKey: 'labReview', icon: ClipboardCheck, group: 'work', source: 'UC-LL-01' } },
    // Order Setup (UC-LL-01), opened from the review queue
    { path: ROUTES.PRODUCTION_ORDER_SETUP, load: () => import('./pages/OrderSetupPage').then(m => m.OrderSetupPage) },
    // UC-WK-02 / DN A11: stage log with the fast-finish flag (< ½ standard time).
    { path: '/production/stage-log', load: () => import('./pages/StageLogPage').then(m => m.StageLogPage), nav: { labelKey: 'stageLog', icon: Timer, group: 'work', source: 'DN A11' } },
    // UC-LL-04/05/06/08: one screen; /quality/remakes and /quality/rework open its log filtered on that decision.
    { path: '/quality/disposition', load: loadDisposition, nav: { labelKey: 'defects', icon: ShieldAlert, group: 'quality', source: 'UC-LL-04/05/06/08' } },
    { path: '/quality/remakes', load: loadDisposition },
    { path: '/quality/rework', load: loadDisposition },
    // UC-LL-02: order detail with feasibility and stage progress, opened from the order list.
    { path: ROUTES.PRODUCTION_ORDER_DETAIL, load: () => import('./pages/LabOrderDetailPage').then(m => m.LabOrderDetailPage) },
    // UC-LL-07: item / JOB detail; FAIL items can be decided here.
    { path: ROUTES.PRODUCTION_ITEMS, load: () => import('./pages/LabItemDetailPage').then(m => m.LabItemDetailPage), nav: { labelKey: 'orderItems', icon: Layers3, group: 'work', source: 'UC-LL-07' } },
    // Planned screens retain URL access but stay off the Lab menu until implemented.
    // UC-LL-12: release approved warranty requests for production (and decide them when warrantyPolicy says so).
    { path: '/warranties', load: () => import('./pages/WarrantyReleasePage').then(m => m.WarrantyReleasePage), nav: { labelKey: 'warrantyRequests', icon: ShieldCheck, group: 'quality', source: 'UC-LL-12' } },
    // UC-DR-03 / UC-DR-04 (decision 16/11): the dashboard with the Blanks and RX Technical tabs only; old URLs redirect.
    { path: ROUTES.DASHBOARD, load: () => import('./pages/LabDashboardPage').then(m => m.LabDashboardPage), nav: { labelKey: 'dashboard', icon: LayoutDashboard, group: 'reports', source: 'UC-DR-03, UC-DR-04' } },
    { path: '/reports/blanks', load: loadLegacyReportRedirect },
    { path: '/reports/rx-technical', load: loadLegacyReportRedirect },
    // UC-LL-11: worker statistics (output, NG, attributed defects, cycle time, fast flags).
    { path: ROUTES.PRODUCTION_STATISTICS, load: () => import('./pages/WorkerStatisticsPage').then(m => m.WorkerStatisticsPage), nav: { labelKey: 'productionStatistics', icon: ChartColumn, group: 'reports', source: 'UC-LL-11' } },
    // UC-DR-09: same lookup screen without prices (file 00 §2).
    { path: ROUTES.CATALOG_LOOKUP, load: () => import('./pages/LabLensBlankLookupPage').then(m => m.LabLensBlankLookupPage), nav: { labelKey: 'lookup', icon: Search, group: 'catalog', source: 'UC-DR-09' } },
    // UC-SA-15 / UC-SA-16: actors System Admin and Lab Leader; same screens as the System Admin.
    { path: '/production/configuration', load: loadProductionConfigPage, nav: { labelKey: 'stages', icon: Settings, group: 'quality', source: 'UC-SA-15' } },
    { path: '/quality/defect-codes', load: loadDefectCodeCatalogPage, nav: { labelKey: 'defectCodes', icon: ListChecks, group: 'quality', source: 'UC-SA-16' } },
    // No menu item: URL access kept from the previous permission map (QC_VIEW).
    { path: ROUTES.QC, load: loadQcInspectionListPage },
  ],
}
