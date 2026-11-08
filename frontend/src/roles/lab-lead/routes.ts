import { ClipboardList, ClipboardCheck } from 'lucide-react'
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
    { path: ROUTES.PRODUCTION, load: () => import('./pages/LabWorkspacePage').then(m => m.LabWorkspacePage), nav: { labelKey: 'labReview', icon: ClipboardCheck, group: 'work', source: 'UC-LL-01' } },
    // Order Setup (UC-LL-01), opened from the review queue
    { path: ROUTES.PRODUCTION_ORDER_SETUP, load: () => import('./pages/OrderSetupPage').then(m => m.OrderSetupPage) },
    // Planned screens retain URL access but stay off the Lab menu until implemented.
    { path: '/production/items' },
    { path: '/quality/disposition' },
    { path: '/quality/remakes' },
    { path: '/quality/rework' },
    { path: '/warranties', load: loadWarrantyListPage },
    { path: '/reports/blanks' },
    { path: '/reports/rx-technical' },
    { path: '/reports/production' },
    { path: '/catalog/lookup' },
    // No menu item: URL access kept from the previous permission map (QC_VIEW).
    { path: ROUTES.QC, load: loadQcInspectionListPage },
  ],
}
