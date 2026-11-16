import { ClipboardList, RotateCcw, Search, ShieldCheck, ShieldQuestion, Truck } from 'lucide-react'
import { ROUTES } from '@/constants/routes'
import { loadLensBlankLookupPage } from '@/domains/catalog/screens'
import { loadShipmentListPage } from '@/domains/delivery/screens'
import { loadOrderDetailPage, loadOrderListPage } from '@/domains/order/screens'
import type { RoleModule } from '../types'

export const csModule: RoleModule = {
  role: 'CS',
  home: ROUTES.ORDERS,
  screens: [
    { path: ROUTES.ORDERS, load: loadOrderListPage, nav: { labelKey: 'orders', icon: ClipboardList, group: 'work', source: 'UC-DE-02…04/13; UC-CS-01/02/09/10/12/13; UC-LL-01…03/10' } },
    // Read-only order detail (UC-DE-13, nhóm chốt 13/11): the fields edited after a return. PENDING(CS): Received / Return actions (UC-CS-01).
    { path: ROUTES.ORDER_DETAIL, load: loadOrderDetailPage, titleKey: 'dealerOrderDetail' },
    { path: '/orders/recall-requests', nav: { labelKey: 'recalls', icon: RotateCcw, group: 'work', source: 'UC-CS-02' } },
    { path: ROUTES.SHIPPING, load: loadShipmentListPage, nav: { labelKey: 'shipping', icon: Truck, group: 'work', source: 'UC-CS-03/08; Sales actor' } },
    { path: ROUTES.WARRANTY_REQUESTS, load: () => import('./pages/WarrantyRequestQueuePage').then(m => m.WarrantyRequestQueuePage), nav: { labelKey: 'warrantyRequests', icon: ShieldQuestion, group: 'quality', source: 'UC-SL-11/16; UC-CS-11' } },
    { path: ROUTES.WARRANTY_TICKETS, load: () => import('./pages/WarrantyTicketListPage').then(m => m.WarrantyTicketListPage), nav: { labelKey: 'warrantyTickets', icon: ShieldCheck, group: 'quality', source: 'UC-CS-04…07' } },
    { path: ROUTES.WARRANTY_TICKET_DETAIL, load: () => import('./pages/WarrantyTicketDetailPage').then(m => m.WarrantyTicketDetailPage) },
    { path: ROUTES.CATALOG_LOOKUP, load: loadLensBlankLookupPage, nav: { labelKey: 'lookup', icon: Search, group: 'catalog', source: 'UC-DR-09' } },
  ],
}
