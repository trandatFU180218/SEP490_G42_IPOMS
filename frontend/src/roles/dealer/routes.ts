import { Building2, ClipboardList, History, Plus, ReceiptText, ScanEye, Wallet } from 'lucide-react'
import { ROUTES } from '@/constants/routes'
import { loadOrderListPage, loadRxOrderFormPage } from '@/domains/order/screens'
import type { RoleModule } from '../types'

/** Dealer Head Office and Branch share the DEALER role (branchId tells them apart). They have a header, no sidebar. */
export const dealerModule: RoleModule = {
  role: 'DEALER',
  home: ROUTES.ORDERS,
  screens: [
    { path: ROUTES.ORDER_CREATE, load: loadRxOrderFormPage, nav: { labelKey: 'createOrder', icon: Plus, group: 'work', source: 'UC-DE-01' } },
    { path: ROUTES.ORDERS, load: loadOrderListPage, nav: { labelKey: 'orders', icon: ClipboardList, group: 'work', source: 'UC-DE-04' } },
    { path: ROUTES.DEALER_CATALOG, nav: { labelKey: 'products', icon: ScanEye, group: 'catalog', source: 'UC-DE-01; SRS III.3.3' } },
    { path: ROUTES.DEALER_BRANCHES, headOfficeOnly: true, nav: { labelKey: 'dealerBranches', icon: Building2, group: 'work', source: 'UC-DE-06…07' } },
    { path: ROUTES.DEALER_CREDIT, headOfficeOnly: true, nav: { labelKey: 'dealerCredit', icon: Wallet, group: 'finance', source: 'UC-DE-05' } },
    { path: ROUTES.DEALER_PAYMENTS, headOfficeOnly: true, load: () => import('./pages/DealerPaymentsFrame').then(m => m.DealerPaymentsFrame), nav: { labelKey: 'payments', icon: ReceiptText, group: 'finance', source: 'UC-DE-09…11' } },
    { path: ROUTES.DEALER_PAYMENT_HISTORY, headOfficeOnly: true, nav: { labelKey: 'dealerPaymentHistory', icon: History, group: 'finance', source: 'UC-DE-12' } },
    { path: ROUTES.ORDER_DETAIL, titleKey: 'dealerOrderDetail' },
    { path: ROUTES.ORDER_EDIT_RETURNED, titleKey: 'dealerReturnedOrder' },
    { path: ROUTES.DEALER_BRANCH_DETAIL, headOfficeOnly: true, titleKey: 'dealerBranchDetail' },
    { path: ROUTES.DEALER_PAYMENT_EVIDENCE, headOfficeOnly: true, titleKey: 'dealerPaymentEvidence' },
    { path: ROUTES.DEALER_PAYMENT_DETAIL, headOfficeOnly: true, titleKey: 'dealerPaymentDetail' },
  ],
}
