import { BadgeCheck, BadgeDollarSign, ChartColumn, CircleDollarSign, Search, Store } from 'lucide-react'
import { ROUTES } from '@/constants/routes'
import { loadLensBlankLookupPage } from '@/domains/catalog/screens'
import { loadDealerListPage } from '@/domains/dealer/screens'
import { loadCreditRequestDetailPage, loadCreditRequestListPage } from '@/domains/finance/screens'
import { loadOrderDetailPage } from '@/domains/order/screens'
import { loadProductionStatisticsPage } from '@/domains/report/screens'
import type { RoleModule } from '../types'

const loadDebtRedirect = () => import('./pages/DebtRedirect').then(m => m.DebtRedirect)

export const accountantModule: RoleModule = {
  role: 'ACCOUNTANT',
  home: ROUTES.DEALERS,
  screens: [
    { path: ROUTES.DEALERS, load: loadDealerListPage, nav: { labelKey: 'dealers', icon: Store, group: 'work', source: 'UC-SL-01…04; UC-AC-01…04' } },
    // View Dealer Detail (AC-02). PENDING: Update Credit Terms / Reassign Sales / Verify Code actions (AC-03, AC-04, AC-14).
    { path: ROUTES.DEALER_DETAIL, load: () => import('./pages/AccountantDealerDetailPage').then(m => m.AccountantDealerDetailPage), titleKey: 'dealerDetail' },
    { path: ROUTES.DEALER_VERIFICATION, load: () => import('./pages/DealerCodeVerificationPage').then(m => m.DealerCodeVerificationPage), nav: { labelKey: 'verifyDealer', icon: BadgeCheck, group: 'finance', source: 'AC-14 bản 15' } },
    // No debt menu (decision 16/11): debt is in Đại lý (AC-01 columns, AC-02 debt tab); old links redirect there.
    // Import Dealer Debt Balance was dropped (cô Thu 10/11, debt per order from delivery; no table in DB V11).
    { path: ROUTES.DEBTS, load: loadDebtRedirect },
    { path: ROUTES.DEBT_DETAIL, load: loadDebtRedirect },
    // View Payment Request List / Detail, Reconcile (AC-08…10 bản 15); export (AC-11) = Đợt 2.
    { path: ROUTES.PAYMENT_REQUESTS, load: () => import('./pages/PaymentReviewListPage').then(m => m.PaymentReviewListPage), nav: { labelKey: 'payments', icon: CircleDollarSign, group: 'finance', source: 'AC-08…11 bản 15' } },
    { path: ROUTES.PAYMENT_REQUEST_DETAIL, load: () => import('./pages/PaymentReviewDetailPage').then(m => m.PaymentReviewDetailPage), titleKey: 'salesPaymentDetail' },
    { path: ROUTES.CREDIT_REQUESTS, load: loadCreditRequestListPage, nav: { labelKey: 'creditRequests', icon: BadgeDollarSign, group: 'finance', source: 'AC-05…07 bản 15' } },
    { path: ROUTES.CREDIT_REQUEST_DETAIL, load: loadCreditRequestDetailPage, titleKey: 'creditRequestDetail' },
    // Held order of a credit request (Credit Request Detail, step 2.2), read-only.
    { path: ROUTES.ORDER_DETAIL, load: loadOrderDetailPage, titleKey: 'dealerOrderDetail' },
    // View Production Statistics (AC-13 bản 15); export (AC-12) = Đợt 2.
    { path: ROUTES.PRODUCTION_STATISTICS, load: loadProductionStatisticsPage, nav: { labelKey: 'productionStatistics', icon: ChartColumn, group: 'reports', source: 'AC-12…13 bản 15' } },
    { path: ROUTES.CATALOG_LOOKUP, load: loadLensBlankLookupPage, nav: { labelKey: 'lookup', icon: Search, group: 'catalog', source: 'UC-DR-09' } },
  ],
}
