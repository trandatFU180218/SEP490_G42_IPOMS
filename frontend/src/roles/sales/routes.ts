import { BadgeDollarSign, CircleDollarSign, ClipboardList, Percent, Plus, ShieldQuestion, Store, Truck, Wallet } from 'lucide-react'
import { ROUTES } from '@/constants/routes'
import { loadDealerListPage } from '@/domains/dealer/screens'
import { loadShipmentListPage } from '@/domains/delivery/screens'
import { loadOrderListPage } from '@/domains/order/screens'
import type { RoleModule } from '../types'

export const salesModule: RoleModule = {
  role: 'SALES',
  home: ROUTES.ORDERS,
  screens: [
    { path: ROUTES.DEALERS, load: loadDealerListPage, nav: { labelKey: 'dealers', icon: Store, group: 'work', source: 'UC-SL-01…04; UC-AC-01…04' } },
    { path: '/orders/new', nav: { labelKey: 'createOrder', icon: Plus, group: 'work', source: 'UC-DE-01' } },
    { path: ROUTES.ORDERS, load: loadOrderListPage, nav: { labelKey: 'orders', icon: ClipboardList, group: 'work', source: 'UC-DE-02…04/13; UC-CS-01/02/09/10/12/13; UC-LL-01…03/10' } },
    { path: ROUTES.SHIPPING, load: loadShipmentListPage, nav: { labelKey: 'shipping', icon: Truck, group: 'work', source: 'UC-CS-03/08; Sales actor' } },
    { path: '/warranties/requests', nav: { labelKey: 'warrantyRequests', icon: ShieldQuestion, group: 'quality', source: 'UC-SL-11/16; UC-CS-11' } },
    { path: '/finance/debts', nav: { labelKey: 'debts', icon: Wallet, group: 'finance', source: 'UC-SL-05…07; UC-AC-02/05' } },
    { path: '/finance/payments', nav: { labelKey: 'payments', icon: CircleDollarSign, group: 'finance', source: 'UC-SL-08…10; UC-AC-09…12' } },
    { path: '/finance/credit-requests', nav: { labelKey: 'creditRequests', icon: BadgeDollarSign, group: 'finance', source: 'UC-SL-12…13; UC-AC-06…08' } },
    { path: '/finance/discount-requests', nav: { labelKey: 'discountRequests', icon: Percent, group: 'finance', source: 'UC-SL-14…15' } },
  ],
}
