import { Building2, ClipboardList, Plus, ReceiptText, ScanEye, Wallet } from 'lucide-react'
import { ROUTES } from '@/constants/routes'
import { loadOrderListPage, loadRxOrderFormPage } from '@/domains/order/screens'
import { loadWarrantyRequestViewPage } from '@/domains/warranty/screens'
import type { RoleModule } from '../types'

/**
 * Dealer Head Office and Branch share the DEALER role (branchId tells them apart). They have a header, no sidebar.
 * Branches, credit and payments are Head Office only (GBR-DE-04). UC-DE-11 (submit payment evidence) is in the Backlog
 * (file 00 §1.8, §6): no screen and no menu entry.
 */
export const dealerModule: RoleModule = {
  role: 'DEALER',
  alsoFor: ['BRANCH'],
  home: ROUTES.ORDERS,
  screens: [
    {
      path: ROUTES.ORDER_CREATE,
      load: loadRxOrderFormPage,
      nav: { labelKey: 'createOrder', icon: Plus, group: 'work', source: 'UC-DE-01' },
    },
    { path: ROUTES.ORDERS, load: loadOrderListPage, nav: { labelKey: 'orders', icon: ClipboardList, group: 'work', source: 'UC-DE-04' } },
    {
      path: ROUTES.DEALER_CATALOG,
      load: () => import('./pages/LensCatalogPage').then(m => m.LensCatalogPage),
      nav: { labelKey: 'products', icon: ScanEye, group: 'catalog', source: 'UC-DE-01; SRS III.3.3' },
    },
    {
      path: ROUTES.DEALER_BRANCHES,
      headOfficeOnly: true,
      load: () => import('./pages/BranchListPage').then(m => m.BranchListPage),
      nav: { labelKey: 'dealerBranches', icon: Building2, group: 'work', source: 'UC-DE-06' },
    },
    {
      path: ROUTES.DEALER_CREDIT,
      headOfficeOnly: true,
      load: () => import('./pages/CreditStatusPage').then(m => m.CreditStatusPage),
      nav: { labelKey: 'dealerCredit', icon: Wallet, group: 'finance', source: 'UC-DE-05' },
    },
    {
      path: ROUTES.DEALER_PAYMENTS,
      headOfficeOnly: true,
      load: () => import('./pages/PaymentListPage').then(m => m.PaymentListPage),
      nav: { labelKey: 'payments', icon: ReceiptText, group: 'finance', source: 'UC-DE-09' },
    },
    {
      path: ROUTES.ORDER_DETAIL,
      load: () => import('./pages/DealerOrderDetailPage').then(m => m.DealerOrderDetailPage),
      titleKey: 'dealerOrderDetail',
    },
    { path: ROUTES.ORDER_WARRANTY_REQUEST, load: loadWarrantyRequestViewPage, titleKey: 'warrantyRequestDetail' },
    { path: ROUTES.ORDER_EDIT_RETURNED, load: loadRxOrderFormPage, titleKey: 'dealerReturnedOrder' },
    {
      path: ROUTES.DEALER_BRANCH_DETAIL,
      headOfficeOnly: true,
      load: () => import('./pages/BranchDetailPage').then(m => m.BranchDetailPage),
      titleKey: 'dealerBranchDetail',
    },
    {
      path: ROUTES.DEALER_PAYMENT_DETAIL,
      headOfficeOnly: true,
      load: () => import('./pages/PaymentDetailPage').then(m => m.PaymentDetailPage),
      titleKey: 'dealerPaymentDetail',
    },
  ],
}
