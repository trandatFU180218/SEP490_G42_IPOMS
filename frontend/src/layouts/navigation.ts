import { BadgeCheck, BadgeDollarSign, Boxes, BriefcaseBusiness, ChartColumn, ChartNoAxesCombined, CircleAlert, CircleDollarSign, ClipboardCheck, ClipboardList, Factory, FileSpreadsheet, Glasses, KeyRound, Layers3, LayoutDashboard, ListChecks, PackageCheck, Percent, Plus, RotateCcw, ScanLine, Search, Settings, Settings2, ShieldCheck, ShieldQuestion, SlidersHorizontal, Store, Truck, Users, Wallet, Workflow, Wrench, type LucideIcon } from 'lucide-react'
import type { Role } from '@/constants/permissions'

export type NavigationGroup = 'work' | 'quality' | 'finance' | 'reports' | 'admin' | 'catalog'
export interface NavItem { labelKey: string; path: string; icon: LucideIcon; group: NavigationGroup; roles: readonly Role[]; source: string }
/** Screen-level navigation mapped to Report 3. Roles are combined without duplicating destinations. */
export const NAV_ITEMS: readonly NavItem[] = [
  { labelKey: 'users', path: '/users', icon: Users, group: 'admin', roles: ["ADMIN"], source: 'UC-SA-02…05' },
  { labelKey: 'roles', path: '/roles', icon: KeyRound, group: 'admin', roles: ["ADMIN"], source: 'UC-SA-01' },
  { labelKey: 'employees', path: '/employees', icon: BriefcaseBusiness, group: 'admin', roles: ["ADMIN"], source: 'UC-SA-06' },
  { labelKey: 'products', path: '/catalog/products', icon: Glasses, group: 'catalog', roles: ["ADMIN"], source: 'UC-SA-11…12' },
  { labelKey: 'blanks', path: '/catalog/blanks', icon: Boxes, group: 'catalog', roles: ["ADMIN"], source: 'System Admin actor / Master Data' },
  { labelKey: 'conversions', path: '/catalog/conversions', icon: Workflow, group: 'catalog', roles: ["ADMIN"], source: 'System Admin actor / Master Data' },
  { labelKey: 'prices', path: '/pricing', icon: CircleDollarSign, group: 'catalog', roles: ["ADMIN"], source: 'UC-SA-07…08' },
  { labelKey: 'limits', path: '/catalog/technical-limits', icon: SlidersHorizontal, group: 'catalog', roles: ["ADMIN"], source: 'UC-SA-09' },
  { labelKey: 'services', path: '/catalog/additional-services', icon: Layers3, group: 'catalog', roles: ["ADMIN"], source: 'UC-SA-10' },
  { labelKey: 'stages', path: '/production/configuration', icon: Settings, group: 'admin', roles: ["ADMIN"], source: 'System Admin actor / Master Data' },
  { labelKey: 'defectCodes', path: '/quality/defect-codes', icon: ListChecks, group: 'admin', roles: ["ADMIN"], source: 'System Admin actor / Master Data' },
  { labelKey: 'settings', path: '/settings', icon: Settings2, group: 'admin', roles: ["ADMIN"], source: 'System Admin actor / Master Data' },
  { labelKey: 'dealers', path: '/dealers', icon: Store, group: 'work', roles: ["SALES", "ACCOUNTANT", "DIRECTOR"], source: 'UC-SL-01…04; UC-AC-01…04' },
  { labelKey: 'createOrder', path: '/orders/new', icon: Plus, group: 'work', roles: ["SALES"], source: 'UC-DE-01' },
  { labelKey: 'orders', path: '/orders', icon: ClipboardList, group: 'work', roles: ["SALES", "CS", "LAB_LEAD"], source: 'UC-DE-02…04/13; UC-CS-01/02/09/10/12/13; UC-LL-01…03/10' },
  { labelKey: 'recalls', path: '/orders/recall-requests', icon: RotateCcw, group: 'work', roles: ["CS"], source: 'UC-CS-02' },
  { labelKey: 'shipping', path: '/shipping', icon: Truck, group: 'work', roles: ["CS", "SALES"], source: 'UC-CS-03/08; Sales actor' },
  { labelKey: 'production', path: '/production', icon: Factory, group: 'work', roles: ["LAB_LEAD"], source: 'UC-LL-07/10' },
  { labelKey: 'workerStation', path: '/station/production', icon: ScanLine, group: 'work', roles: ["WORKER"], source: 'UC-WK-01…04' },
  { labelKey: 'packing', path: '/production/packing', icon: PackageCheck, group: 'work', roles: ["WORKER"], source: 'UC-WK-05' },
  { labelKey: 'qcStation', path: '/station/qc', icon: ShieldCheck, group: 'quality', roles: ["QC"], source: 'UC-QC-01…02' },
  { labelKey: 'orderItems', path: '/production/items', icon: Layers3, group: 'work', roles: ["LAB_LEAD", "QC"], source: 'UC-LL-07; UC-QC-03' },
  { labelKey: 'qc', path: '/qc', icon: ClipboardCheck, group: 'quality', roles: ["QC"], source: 'UC-QC-04' },
  { labelKey: 'defects', path: '/quality/disposition', icon: CircleAlert, group: 'quality', roles: ["LAB_LEAD"], source: 'UC-LL-08' },
  { labelKey: 'remakes', path: '/quality/remakes', icon: RotateCcw, group: 'quality', roles: ["LAB_LEAD"], source: 'UC-LL-04…05' },
  { labelKey: 'rework', path: '/quality/rework', icon: Wrench, group: 'quality', roles: ["LAB_LEAD"], source: 'UC-LL-06' },
  { labelKey: 'warrantyRequests', path: '/warranties/requests', icon: ShieldQuestion, group: 'quality', roles: ["SALES", "CS"], source: 'UC-SL-11/16; UC-CS-11' },
  { labelKey: 'warrantyTickets', path: '/warranties', icon: ShieldCheck, group: 'quality', roles: ["CS", "LAB_LEAD"], source: 'UC-CS-04…07; UC-LL-12' },
  { labelKey: 'warrantyVerification', path: '/warranties/verification', icon: BadgeCheck, group: 'quality', roles: ["QC"], source: 'UC-QC-05' },
  { labelKey: 'verifyDealer', path: '/dealers/verification', icon: BadgeCheck, group: 'finance', roles: ["ACCOUNTANT"], source: 'UC-AC-16' },
  { labelKey: 'debts', path: '/finance/debts', icon: Wallet, group: 'finance', roles: ["SALES", "ACCOUNTANT"], source: 'UC-SL-05…07; UC-AC-02/05' },
  { labelKey: 'debtImport', path: '/finance/debt-import', icon: FileSpreadsheet, group: 'finance', roles: ["ACCOUNTANT"], source: 'UC-AC-05' },
  { labelKey: 'payments', path: '/finance/payments', icon: CircleDollarSign, group: 'finance', roles: ["SALES", "ACCOUNTANT"], source: 'UC-SL-08…10; UC-AC-09…12' },
  { labelKey: 'creditRequests', path: '/finance/credit-requests', icon: BadgeDollarSign, group: 'finance', roles: ["SALES", "ACCOUNTANT", "DIRECTOR"], source: 'UC-SL-12…13; UC-AC-06…08' },
  { labelKey: 'discountRequests', path: '/finance/discount-requests', icon: Percent, group: 'finance', roles: ["SALES"], source: 'UC-SL-14…15' },
  { labelKey: 'approvals', path: '/finance/approvals', icon: ListChecks, group: 'finance', roles: ["DIRECTOR"], source: 'UC-DR-06…08' },
  { labelKey: 'overview', path: '/reports/overview', icon: LayoutDashboard, group: 'reports', roles: ["DIRECTOR"], source: 'UC-DR-01/05' },
  { labelKey: 'productAnalytics', path: '/reports/products', icon: ChartColumn, group: 'reports', roles: ["DIRECTOR"], source: 'UC-DR-02' },
  { labelKey: 'blankAnalytics', path: '/reports/blanks', icon: Boxes, group: 'reports', roles: ["DIRECTOR", "LAB_LEAD"], source: 'UC-DR-03' },
  { labelKey: 'technicalAnalytics', path: '/reports/rx-technical', icon: ChartNoAxesCombined, group: 'reports', roles: ["DIRECTOR", "LAB_LEAD"], source: 'UC-DR-04' },
  { labelKey: 'productionStatistics', path: '/reports/production', icon: ChartColumn, group: 'reports', roles: ["ACCOUNTANT", "DIRECTOR", "LAB_LEAD"], source: 'UC-AC-13…14; UC-LL-11' },
  { labelKey: 'lookup', path: '/catalog/lookup', icon: Search, group: 'catalog', roles: ["DIRECTOR", "ACCOUNTANT", "CS", "LAB_LEAD"], source: 'UC-DR-09' },
 ]
export const NAVIGATION_GROUPS: readonly NavigationGroup[] = ['work', 'quality', 'finance', 'reports', 'admin', 'catalog']
const INTERNAL_ROLES: readonly Role[] = ['ADMIN', 'SALES', 'CS', 'LAB_LEAD', 'QC', 'WORKER', 'ACCOUNTANT', 'DIRECTOR']
export function hasInternalSidebar(roles: readonly Role[] = []): boolean {
  return !roles.includes('DEALER') && roles.some(role => INTERNAL_ROLES.includes(role))
}
export function getNavigationItems(roles: readonly Role[] = []): NavItem[] {
  return hasInternalSidebar(roles) ? NAV_ITEMS.filter(item => roles.some(role => item.roles.includes(role))) : []
}
