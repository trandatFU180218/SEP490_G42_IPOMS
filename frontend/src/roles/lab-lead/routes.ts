import { Boxes, ChartColumn, ChartNoAxesCombined, CircleAlert, ClipboardList, Factory, Layers3, RotateCcw, Search, ShieldCheck, Wrench } from 'lucide-react'
import { ROUTES } from '@/constants/routes'
import { loadOrderListPage } from '@/domains/order/screens'
import { loadQcInspectionListPage } from '@/domains/quality/screens'
import { loadWarrantyListPage } from '@/domains/warranty/screens'
import type { RoleModule } from '../types'

export const labLeadModule: RoleModule = {
  role: 'LAB_LEAD',
  home: ROUTES.PRODUCTION,
  screens: [
    { path: ROUTES.ORDERS, load: loadOrderListPage, nav: { labelKey: 'orders', icon: ClipboardList, group: 'work', source: 'UC-DE-02…04/13; UC-CS-01/02/09/10/12/13; UC-LL-01…03/10' } },
    // Lab Review Queue, Released Orders, Cancelled Orders Log (A1, B2)
    { path: ROUTES.PRODUCTION, load: () => import('./pages/LabWorkspacePage').then(m => m.LabWorkspacePage), nav: { labelKey: 'production', icon: Factory, group: 'work', source: 'UC-LL-07/10' } },
    // Order Setup (UC-LL-01), opened from the review queue
    { path: ROUTES.PRODUCTION_ORDER_SETUP, load: () => import('./pages/OrderSetupPage').then(m => m.OrderSetupPage) },
    { path: '/production/items', nav: { labelKey: 'orderItems', icon: Layers3, group: 'work', source: 'UC-LL-07; UC-QC-03' } },
    { path: '/quality/disposition', nav: { labelKey: 'defects', icon: CircleAlert, group: 'quality', source: 'UC-LL-08' } },
    { path: '/quality/remakes', nav: { labelKey: 'remakes', icon: RotateCcw, group: 'quality', source: 'UC-LL-04…05' } },
    { path: '/quality/rework', nav: { labelKey: 'rework', icon: Wrench, group: 'quality', source: 'UC-LL-06' } },
    { path: '/warranties', load: loadWarrantyListPage, nav: { labelKey: 'warrantyTickets', icon: ShieldCheck, group: 'quality', source: 'UC-CS-04…07; UC-LL-12' } },
    { path: '/reports/blanks', nav: { labelKey: 'blankAnalytics', icon: Boxes, group: 'reports', source: 'UC-DR-03' } },
    { path: '/reports/rx-technical', nav: { labelKey: 'technicalAnalytics', icon: ChartNoAxesCombined, group: 'reports', source: 'UC-DR-04' } },
    { path: '/reports/production', nav: { labelKey: 'productionStatistics', icon: ChartColumn, group: 'reports', source: 'UC-AC-13…14; UC-LL-11' } },
    { path: '/catalog/lookup', nav: { labelKey: 'lookup', icon: Search, group: 'catalog', source: 'UC-DR-09' } },
    // No menu item: URL access kept from the previous permission map (QC_VIEW).
    { path: ROUTES.QC, load: loadQcInspectionListPage },
  ],
}
