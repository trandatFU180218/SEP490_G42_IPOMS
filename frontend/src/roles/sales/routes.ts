import { CircleDollarSign, ClipboardList, Plus, Store, Wallet } from 'lucide-react'
import { ROUTES } from '@/constants/routes'
import { loadOrderListPage, loadOrderPrintPage } from '@/domains/order/screens'
import { loadWarrantyRequestViewPage } from '@/domains/warranty/screens'
import type { RoleModule } from '../types'

/** Một trang cho đơn mới, đơn nháp và đơn bị trả lại: form RX dùng chung, lên đơn cho đại lý được giao. */
const loadSalesOrderForm = () => import('./pages/SalesOrderFormPage').then(m => m.SalesOrderFormPage)

/**
 * Sales (Report 3 UC-SL-01…17, thanh toán theo CR-07). Phạm vi dữ liệu: các đại lý đang giao cho Sales (GBR-SL-01).
 * Yêu cầu hạn mức / chiết khấu theo dõi ở tab Yêu cầu của chi tiết đại lý, yêu cầu bảo hành theo dõi ở chi tiết đơn
 * (Report 3 không có UC danh sách cho chúng), nên không có mục menu.
 */
export const salesModule: RoleModule = {
  role: 'SALES',
  home: ROUTES.DEALERS,
  screens: [
    {
      path: ROUTES.DEALERS,
      load: () => import('./pages/SalesDealerListPage').then(m => m.SalesDealerListPage),
      nav: { labelKey: 'dealers', icon: Store, group: 'work', source: 'UC-SL-01' },
    },
    {
      path: ROUTES.ORDER_CREATE,
      load: loadSalesOrderForm,
      nav: { labelKey: 'createOrder', icon: Plus, group: 'work', source: 'UC-DE-01 flow 1.1' },
    },
    { path: ROUTES.ORDERS, load: loadOrderListPage, nav: { labelKey: 'orders', icon: ClipboardList, group: 'work', source: 'UC-DE-04' } },
    {
      path: ROUTES.DEBTS,
      load: () => import('./pages/DebtListPage').then(m => m.DebtListPage),
      nav: { labelKey: 'debts', icon: Wallet, group: 'finance', source: 'UC-SL-05' },
    },
    {
      path: ROUTES.PAYMENT_REQUESTS,
      load: () => import('./pages/PaymentRequestListPage').then(m => m.PaymentRequestListPage),
      nav: { labelKey: 'paymentRequests', icon: CircleDollarSign, group: 'finance', source: 'UC-SL-08' },
    },

    // Mở từ màn khác (không có mục menu).
    // UC-CS-13 (tác nhân CS và Sales): xem trước bản in các đơn đã tick, Sales thấy cả giá.
    { path: ROUTES.ORDER_PRINT, load: loadOrderPrintPage, titleKey: 'orderPrint' },
    {
      path: ROUTES.ORDER_DETAIL,
      load: () => import('./pages/SalesOrderDetailPage').then(m => m.SalesOrderDetailPage),
      titleKey: 'dealerOrderDetail',
    },
    { path: ROUTES.ORDER_EDIT_RETURNED, load: loadSalesOrderForm, titleKey: 'dealerReturnedOrder' },
    { path: ROUTES.ORDER_WARRANTY_REQUEST, load: loadWarrantyRequestViewPage, titleKey: 'warrantyRequestDetail' },
    {
      path: ROUTES.SALES_DEALER_CREATE,
      load: () => import('./pages/CreateDealerPage').then(m => m.CreateDealerPage),
      titleKey: 'salesDealerCreate',
    },
    {
      path: ROUTES.SALES_DEALER_DETAIL,
      load: () => import('./pages/SalesDealerDetailPage').then(m => m.SalesDealerDetailPage),
      titleKey: 'salesDealerDetail',
    },
    {
      path: ROUTES.SALES_CREDIT_LIMIT_REQUEST,
      load: () => import('./pages/CreditLimitRequestPage').then(m => m.CreditLimitRequestPage),
      titleKey: 'salesCreditLimitRequest',
    },
    {
      path: ROUTES.SALES_DISCOUNT_REQUEST,
      load: () => import('./pages/DiscountRequestPage').then(m => m.DiscountRequestPage),
      titleKey: 'salesDiscountRequest',
    },
    { path: ROUTES.DEBT_DETAIL, load: () => import('./pages/DebtDetailPage').then(m => m.DebtDetailPage), titleKey: 'salesDebtDetail' },
    {
      path: ROUTES.PAYMENT_REQUEST_CREATE,
      load: () => import('./pages/CreatePaymentRequestPage').then(m => m.CreatePaymentRequestPage),
      titleKey: 'salesPaymentCreate',
    },
    {
      path: ROUTES.PAYMENT_REQUEST_DETAIL,
      load: () => import('./pages/PaymentRequestDetailPage').then(m => m.PaymentRequestDetailPage),
      titleKey: 'salesPaymentDetail',
    },
    {
      path: ROUTES.CREDIT_REQUEST_DETAIL,
      load: () => import('./pages/SalesApprovalRequestDetailPage').then(m => m.SalesCreditRequestDetailPage),
      titleKey: 'salesCreditRequest',
    },
    {
      path: ROUTES.DISCOUNT_REQUEST_DETAIL,
      load: () => import('./pages/SalesApprovalRequestDetailPage').then(m => m.SalesDiscountRequestDetailPage),
      titleKey: 'salesDiscountRequestDetail',
    },
  ],
}
