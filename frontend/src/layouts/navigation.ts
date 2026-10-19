import { ChartColumn, ClipboardList, Factory, ShieldCheck, Store, Truck, Users, type LucideIcon } from 'lucide-react'
import type { Permission } from '@/constants/permissions'
import { ROUTES } from '@/constants/routes'

export interface NavItem {
  label: string
  path: string
  icon: LucideIcon
  permission: Permission
}

/** Sidebar menu; items are hidden when the user lacks the permission. */
export const NAV_ITEMS: NavItem[] = [
  { label: 'Đơn hàng', path: ROUTES.ORDERS, icon: ClipboardList, permission: 'ORDER_VIEW' },
  { label: 'Đại lý', path: ROUTES.DEALERS, icon: Store, permission: 'DEALER_VIEW' },
  { label: 'Sản xuất', path: ROUTES.PRODUCTION, icon: Factory, permission: 'PRODUCTION_VIEW' },
  { label: 'Kiểm định QC', path: ROUTES.QC, icon: ShieldCheck, permission: 'QC_VIEW' },
  { label: 'Giao hàng', path: ROUTES.SHIPPING, icon: Truck, permission: 'SHIPPING_VIEW' },
  { label: 'Báo cáo KPI', path: ROUTES.KPI_REPORTS, icon: ChartColumn, permission: 'REPORT_VIEW' },
  { label: 'Người dùng', path: ROUTES.USERS, icon: Users, permission: 'USER_MANAGE' },
]
