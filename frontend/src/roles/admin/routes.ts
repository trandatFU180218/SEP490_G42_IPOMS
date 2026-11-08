import { Boxes, BriefcaseBusiness, CircleDollarSign, Glasses, KeyRound, Layers3, ListChecks, Settings, Settings2, SlidersHorizontal, Users, Workflow } from 'lucide-react'
import { ROUTES } from '@/constants/routes'
import { loadDealerListPage } from '@/domains/dealer/screens'
import { loadShipmentListPage } from '@/domains/delivery/screens'
import { loadOrderListPage } from '@/domains/order/screens'
import { loadQcInspectionListPage } from '@/domains/quality/screens'
import { loadKpiReportPage } from '@/domains/report/screens'
import type { RoleModule } from '../types'

export const adminModule: RoleModule = {
  role: 'ADMIN',
  home: ROUTES.USERS,
  screens: [
    { path: ROUTES.USERS, load: () => import('./pages/UserListPage').then(m => m.UserListPage), nav: { labelKey: 'users', icon: Users, group: 'admin', source: 'UC-SA-02…05' } },
    { path: '/roles', load: () => import('./pages/RoleManagementPage').then(m => m.RoleManagementPage), nav: { labelKey: 'roleManagement', icon: KeyRound, group: 'admin', source: 'UC-SA-01' } },
    { path: '/employees', load: () => import('./pages/EmployeeListPage').then(m => m.EmployeeListPage), nav: { labelKey: 'employees', icon: BriefcaseBusiness, group: 'admin', source: 'UC-SA-06' } },
    { path: '/catalog/products', load: () => import('./pages/ProductCatalogPage').then(m => m.ProductCatalogPage), nav: { labelKey: 'products', icon: Glasses, group: 'catalog', source: 'UC-SA-11…12' } },
    { path: '/catalog/blanks', nav: { labelKey: 'blanks', icon: Boxes, group: 'catalog', source: 'System Admin actor / Master Data' } },
    { path: '/catalog/conversions', nav: { labelKey: 'conversions', icon: Workflow, group: 'catalog', source: 'System Admin actor / Master Data' } },
    { path: '/pricing', load: () => import('./pages/PriceListPage').then(m => m.PriceListPage), nav: { labelKey: 'prices', icon: CircleDollarSign, group: 'catalog', source: 'UC-SA-07…08' } },
    { path: '/catalog/technical-limits', nav: { labelKey: 'limits', icon: SlidersHorizontal, group: 'catalog', source: 'UC-SA-09' } },
    { path: '/catalog/additional-services', nav: { labelKey: 'services', icon: Layers3, group: 'catalog', source: 'UC-SA-10' } },
    { path: '/production/configuration', nav: { labelKey: 'stages', icon: Settings, group: 'admin', source: 'System Admin actor / Master Data' } },
    { path: '/quality/defect-codes', nav: { labelKey: 'defectCodes', icon: ListChecks, group: 'admin', source: 'System Admin actor / Master Data' } },
    { path: '/settings', load: () => import('./pages/SystemSettingsPage').then(m => m.SystemSettingsPage), nav: { labelKey: 'settings', icon: Settings2, group: 'admin', source: 'System Admin actor / Master Data' } },
    // No menu item: URL access kept from the previous permission map (ORDER_VIEW, DEALER_VIEW, QC_VIEW, SHIPPING_VIEW, REPORT_VIEW).
    { path: ROUTES.ORDERS, load: loadOrderListPage },
    { path: ROUTES.DEALERS, load: loadDealerListPage },
    { path: ROUTES.QC, load: loadQcInspectionListPage },
    { path: ROUTES.SHIPPING, load: loadShipmentListPage },
    { path: ROUTES.KPI_REPORTS, load: loadKpiReportPage },
  ],
}
