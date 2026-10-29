import { ChartColumn, ClipboardList, Factory, ShieldCheck, Store, Truck, Users, type LucideIcon } from 'lucide-react'
import type { Permission } from '@/constants/permissions'
import { ROUTES } from '@/constants/routes'

export interface NavItem {
  labelKey: string
  path: string
  icon: LucideIcon
  permission: Permission
}

/** Sidebar menu; items are hidden when the user lacks the permission. */
export const NAV_ITEMS: NavItem[] = [
  { labelKey: 'orders', path: ROUTES.ORDERS, icon: ClipboardList, permission: 'ORDER_VIEW' },
  { labelKey: 'dealers', path: ROUTES.DEALERS, icon: Store, permission: 'DEALER_VIEW' },
  { labelKey: 'production', path: ROUTES.PRODUCTION, icon: Factory, permission: 'PRODUCTION_VIEW' },
  { labelKey: 'qc', path: ROUTES.QC, icon: ShieldCheck, permission: 'QC_VIEW' },
  { labelKey: 'shipping', path: ROUTES.SHIPPING, icon: Truck, permission: 'SHIPPING_VIEW' },
  { labelKey: 'reports', path: ROUTES.KPI_REPORTS, icon: ChartColumn, permission: 'REPORT_VIEW' },
  { labelKey: 'users', path: ROUTES.USERS, icon: Users, permission: 'USER_MANAGE' },
]
