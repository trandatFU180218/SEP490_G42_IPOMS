import {
  Boxes,
  BriefcaseBusiness,
  CircleDollarSign,
  Glasses,
  History,
  KeyRound,
  LayoutGrid,
  Layers3,
  ListChecks,
  Settings,
  Settings2,
  SlidersHorizontal,
  Users,
} from 'lucide-react'
import { ROUTES } from '@/constants/routes'
import { loadProductionConfigPage } from '@/domains/production/screens'
import { loadDefectCodeCatalogPage, loadQcInspectionListPage } from '@/domains/quality/screens'
import type { RoleModule } from '../types'

/** System Admin (Report 3 v15, UC-SA-01…16); menu order of the demo "IPOMS Control Center". */
export const adminModule: RoleModule = {
  role: 'ADMIN',
  home: ROUTES.ADMIN_HOME,
  screens: [
    {
      path: ROUTES.ADMIN_HOME,
      load: () => import('./pages/AdminHomePage').then(m => m.AdminHomePage),
      nav: { labelKey: 'administration', icon: LayoutGrid, group: 'admin', source: 'Demo Administration' },
    },
    {
      path: ROUTES.USERS,
      load: () => import('./pages/UserListPage').then(m => m.UserListPage),
      nav: { labelKey: 'users', icon: Users, group: 'admin', source: 'UC-SA-02…05' },
    },
    {
      path: '/roles',
      load: () => import('./pages/RoleManagementPage').then(m => m.RoleManagementPage),
      nav: { labelKey: 'roleManagement', icon: KeyRound, group: 'admin', source: 'UC-SA-01' },
    },
    {
      path: ROUTES.EMPLOYEES,
      load: () => import('./pages/EmployeeListPage').then(m => m.EmployeeListPage),
      nav: { labelKey: 'employees', icon: BriefcaseBusiness, group: 'admin', source: 'UC-SA-06' },
    },
    { path: ROUTES.EMPLOYEE_DETAIL, load: () => import('./pages/EmployeeDetailPage').then(m => m.EmployeeDetailPage) },
    {
      path: '/catalog/products',
      load: () => import('./pages/ProductCatalogPage').then(m => m.ProductCatalogPage),
      nav: { labelKey: 'products', icon: Glasses, group: 'catalog', source: 'UC-SA-11, 12' },
    },
    // UC-SA-14: blank list + conversion table are one import (FILE-05); /catalog/conversions opens the same screen.
    {
      path: '/catalog/blanks',
      load: () => import('./pages/BlankImportPage').then(m => m.BlankImportPage),
      nav: { labelKey: 'blanks', icon: Boxes, group: 'catalog', source: 'UC-SA-14' },
    },
    { path: '/catalog/conversions', load: () => import('./pages/BlankImportPage').then(m => m.BlankImportPage) },
    {
      path: ROUTES.PRICE_LISTS,
      load: () => import('./pages/PriceListPage').then(m => m.PriceListPage),
      nav: { labelKey: 'prices', icon: CircleDollarSign, group: 'catalog', source: 'UC-SA-07, 08' },
    },
    { path: ROUTES.PRICE_LIST_DETAIL, load: () => import('./pages/PriceListDetailPage').then(m => m.PriceListDetailPage) },
    {
      path: '/catalog/technical-limits',
      load: () => import('./pages/TechnicalLimitPage').then(m => m.TechnicalLimitPage),
      nav: { labelKey: 'limits', icon: SlidersHorizontal, group: 'catalog', source: 'UC-SA-09' },
    },
    {
      path: '/catalog/additional-services',
      load: () => import('./pages/AdditionalServicePage').then(m => m.AdditionalServicePage),
      nav: { labelKey: 'services', icon: Layers3, group: 'catalog', source: 'UC-SA-10' },
    },
    // Shared with the Lab Leader (UC-SA-15, UC-SA-16).
    {
      path: '/production/configuration',
      load: loadProductionConfigPage,
      nav: { labelKey: 'stages', icon: Settings, group: 'admin', source: 'UC-SA-15' },
    },
    {
      path: '/quality/defect-codes',
      load: loadDefectCodeCatalogPage,
      nav: { labelKey: 'defectCodes', icon: ListChecks, group: 'admin', source: 'UC-SA-16' },
    },
    {
      path: '/settings',
      load: () => import('./pages/SystemSettingsPage').then(m => m.SystemSettingsPage),
      nav: { labelKey: 'settings', icon: Settings2, group: 'admin', source: 'UC-SA-13' },
    },
    // PENDING: the demo has Audit Logs but Report 3 has no use case for it (only "recorded in the Audit Log"); planned page.
    { path: '/audit-logs', nav: { labelKey: 'auditLogs', icon: History, group: 'admin', source: 'PENDING (no UC)' } },
    // No menu item: URL access kept from the previous permission map (QC_VIEW). The order and dealer lists are
    // gone (user 28/11 audit): the BE answers 403 to the System Admin (no commercial data, GBR-CM-05).
    { path: ROUTES.QC, load: loadQcInspectionListPage },
  ],
}
