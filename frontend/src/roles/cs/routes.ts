import { ClipboardList, Search, ShieldCheck, ShieldQuestion, Truck } from 'lucide-react'
import { ROUTES } from '@/constants/routes'
import { loadLensBlankLookupPage } from '@/domains/catalog/screens'
import { loadOrderListPage, loadOrderPrintPage } from '@/domains/order/screens'
import type { RoleModule } from '../types'

export const csModule: RoleModule = {
  role: 'CS',
  home: ROUTES.ORDERS,
  screens: [
    // UC-CS-09 work queue (no price, held orders hidden); recall requests (UC-CS-02) are a filter of this list and are decided on the order detail.
    {
      path: ROUTES.ORDERS,
      load: loadOrderListPage,
      nav: { labelKey: 'orders', icon: ClipboardList, group: 'work', source: 'UC-CS-09, 13' },
    },
    // UC-CS-13 print preview (static path, ranked before /orders/:orderId).
    { path: ROUTES.ORDER_PRINT, load: loadOrderPrintPage, titleKey: 'orderPrint' },
    // UC-CS-10 with the CS actions: UC-CS-01, UC-CS-02 recall, UC-CS-12, UC-CS-08 / 03, UC-CS-04 / 05.
    {
      path: ROUTES.ORDER_DETAIL,
      load: () => import('./pages/CsOrderDetailPage').then(m => m.CsOrderDetailPage),
      titleKey: 'dealerOrderDetail',
    },
    {
      path: ROUTES.SHIPPING,
      load: () => import('./pages/DeliveryManagementPage').then(m => m.DeliveryManagementPage),
      nav: { labelKey: 'shipping', icon: Truck, group: 'work', source: 'UC-CS-08, 03' },
    },
    {
      path: ROUTES.WARRANTY_REQUESTS,
      load: () => import('./pages/WarrantyRequestQueuePage').then(m => m.WarrantyRequestQueuePage),
      nav: { labelKey: 'warrantyRequests', icon: ShieldQuestion, group: 'quality', source: 'UC-SL-11/16; UC-CS-11' },
    },
    {
      path: ROUTES.WARRANTY_TICKETS,
      load: () => import('./pages/WarrantyTicketListPage').then(m => m.WarrantyTicketListPage),
      nav: { labelKey: 'warrantyTickets', icon: ShieldCheck, group: 'quality', source: 'UC-CS-04…07' },
    },
    { path: ROUTES.WARRANTY_TICKET_DETAIL, load: () => import('./pages/WarrantyTicketDetailPage').then(m => m.WarrantyTicketDetailPage) },
    {
      path: ROUTES.CATALOG_LOOKUP,
      load: loadLensBlankLookupPage,
      nav: { labelKey: 'lookup', icon: Search, group: 'catalog', source: 'UC-DR-09' },
    },
  ],
}
