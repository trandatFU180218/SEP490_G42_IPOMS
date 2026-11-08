import { ROUTES } from '@/constants/routes'
import { loadOrderListPage } from '@/domains/order/screens'
import type { RoleModule } from '../types'

/** Dealer Head Office and Branch share the DEALER role (branchId tells them apart). They have a header, no sidebar. */
export const dealerModule: RoleModule = {
  role: 'DEALER',
  home: ROUTES.ORDERS,
  screens: [
    { path: ROUTES.ORDERS, load: loadOrderListPage },
  ],
}
