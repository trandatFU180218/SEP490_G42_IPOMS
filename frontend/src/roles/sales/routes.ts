import { CircleDollarSign, ClipboardList, Plus, Store, Truck, Wallet } from 'lucide-react'
import { ROUTES } from '@/constants/routes'
import { loadShipmentListPage } from '@/domains/delivery/screens'
import { loadOrderListPage, loadOrderPrintPage } from '@/domains/order/screens'
import { loadWarrantyRequestViewPage } from '@/domains/warranty/screens'
import type { RoleModule } from '../types'

/** One page for new orders, drafts, returned orders and change requests: the shared RX form for an assigned dealer. */
const loadSalesOrderForm = () => import('./pages/SalesOrderFormPage').then(m => m.SalesOrderFormPage)

/**
 * Sales (Report 3 UC-SL-01…17, payments per CR-07). Data scope: the dealers currently assigned to the Sales (GBR-SL-01).
 * Credit / discount requests are followed from the Requests tab of the dealer detail and warranty requests from the order
 * detail (Report 3 has no list use case for them), so they have no menu entry.
 */
export const salesModule: RoleModule = {
  role: 'SALES',
  home: ROUTES.DEALERS,
  screens: [
    { path: ROUTES.DEALERS, load: () => import('./pages/DealerListPage').then(m => m.DealerListPage), nav: { labelKey: 'dealers', icon: Store, group: 'work', source: 'UC-SL-01' } },
    { path: ROUTES.ORDER_CREATE, load: loadSalesOrderForm, nav: { labelKey: 'createOrder', icon: Plus, group: 'work', source: 'UC-DE-01 flow 1.1' } },
    { path: ROUTES.ORDERS, load: loadOrderListPage, nav: { labelKey: 'orders', icon: ClipboardList, group: 'work', source: 'UC-DE-04' } },
    { path: ROUTES.SHIPPING, load: loadShipmentListPage, nav: { labelKey: 'shipping', icon: Truck, group: 'work', source: 'UC-CS-03/08; Sales actor' } },
    { path: ROUTES.DEBTS, load: () => import('./pages/DebtListPage').then(m => m.DebtListPage), nav: { labelKey: 'debts', icon: Wallet, group: 'finance', source: 'UC-SL-05' } },
    { path: ROUTES.PAYMENT_REQUESTS, load: () => import('./pages/PaymentRequestListPage').then(m => m.PaymentRequestListPage), nav: { labelKey: 'paymentRequests', icon: CircleDollarSign, group: 'finance', source: 'UC-SL-08' } },

    // Opened from other screens (no menu entry).
    // UC-CS-13 (actors CS and Sales): print preview of the ticked orders, with prices for the Sales.
    { path: ROUTES.ORDER_PRINT, load: loadOrderPrintPage, titleKey: 'orderPrint' },
    { path: ROUTES.ORDER_DETAIL, load: () => import('./pages/OrderDetailPage').then(m => m.OrderDetailPage), titleKey: 'dealerOrderDetail' },
    { path: ROUTES.ORDER_EDIT_RETURNED, load: loadSalesOrderForm, titleKey: 'dealerReturnedOrder' },
    { path: ROUTES.ORDER_CHANGE, load: loadSalesOrderForm, titleKey: 'dealerOrderChange' },
    { path: ROUTES.ORDER_WARRANTY_REQUEST, load: loadWarrantyRequestViewPage, titleKey: 'warrantyRequestDetail' },
    { path: ROUTES.SALES_DEALER_CREATE, load: () => import('./pages/CreateDealerPage').then(m => m.CreateDealerPage), titleKey: 'salesDealerCreate' },
    { path: ROUTES.SALES_DEALER_DETAIL, load: () => import('./pages/DealerDetailPage').then(m => m.DealerDetailPage), titleKey: 'salesDealerDetail' },
    { path: ROUTES.SALES_TIER_REQUEST, load: () => import('./pages/TierRequestPage').then(m => m.TierRequestPage), titleKey: 'salesTierRequest' },
    { path: ROUTES.SALES_DISCOUNT_REQUEST, load: () => import('./pages/DiscountRequestPage').then(m => m.DiscountRequestPage), titleKey: 'salesDiscountRequest' },
    { path: ROUTES.DEBT_DETAIL, load: () => import('./pages/DebtDetailPage').then(m => m.DebtDetailPage), titleKey: 'salesDebtDetail' },
    { path: ROUTES.PAYMENT_REQUEST_CREATE, load: () => import('./pages/CreatePaymentRequestPage').then(m => m.CreatePaymentRequestPage), titleKey: 'salesPaymentCreate' },
    { path: ROUTES.PAYMENT_REQUEST_DETAIL, load: () => import('./pages/PaymentRequestDetailPage').then(m => m.PaymentRequestDetailPage), titleKey: 'salesPaymentDetail' },
    { path: ROUTES.CREDIT_REQUEST_DETAIL, load: () => import('./pages/ApprovalRequestDetailPage').then(m => m.CreditRequestDetailPage), titleKey: 'salesCreditRequest' },
    { path: ROUTES.DISCOUNT_REQUEST_DETAIL, load: () => import('./pages/ApprovalRequestDetailPage').then(m => m.DiscountRequestDetailPage), titleKey: 'salesDiscountRequestDetail' },
  ],
}
