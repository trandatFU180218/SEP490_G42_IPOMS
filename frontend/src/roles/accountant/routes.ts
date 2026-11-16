import { BadgeCheck, BadgeDollarSign, ChartColumn, CircleDollarSign, FileSpreadsheet, Search, Store, Wallet } from 'lucide-react'
import { ROUTES } from '@/constants/routes'
import { loadLensBlankLookupPage } from '@/domains/catalog/screens'
import { loadDealerDetailPage, loadDealerListPage } from '@/domains/dealer/screens'
import { loadCreditRequestDetailPage, loadCreditRequestListPage } from '@/domains/finance/screens'
import { loadOrderDetailPage } from '@/domains/order/screens'
import { loadProductionStatisticsPage } from '@/domains/report/screens'
import type { RoleModule } from '../types'

export const accountantModule: RoleModule = {
  role: 'ACCOUNTANT',
  home: ROUTES.DEALERS,
  screens: [
    { path: ROUTES.DEALERS, load: loadDealerListPage, nav: { labelKey: 'dealers', icon: Store, group: 'work', source: 'UC-SL-01…04; UC-AC-01…04' } },
    // View Dealer Detail (AC-02). PENDING: Update Credit Terms / Reassign Sales / Verify Code actions (AC-03, AC-04, AC-14).
    { path: ROUTES.DEALER_DETAIL, load: loadDealerDetailPage, titleKey: 'dealerDetail' },
    { path: '/dealers/verification', nav: { labelKey: 'verifyDealer', icon: BadgeCheck, group: 'finance', source: 'UC-AC-16' } },
    { path: '/finance/debts', nav: { labelKey: 'debts', icon: Wallet, group: 'finance', source: 'UC-SL-05…07; UC-AC-02/05' } },
    { path: '/finance/debt-import', nav: { labelKey: 'debtImport', icon: FileSpreadsheet, group: 'finance', source: 'UC-AC-05' } },
    { path: '/finance/payments', nav: { labelKey: 'payments', icon: CircleDollarSign, group: 'finance', source: 'UC-SL-08…10; UC-AC-09…12' } },
    { path: ROUTES.CREDIT_REQUESTS, load: loadCreditRequestListPage, nav: { labelKey: 'creditRequests', icon: BadgeDollarSign, group: 'finance', source: 'UC-AC-06…08' } },
    { path: ROUTES.CREDIT_REQUEST_DETAIL, load: loadCreditRequestDetailPage, titleKey: 'creditRequestDetail' },
    // Held order of a credit request (Credit Request Detail, step 2.2), read-only.
    { path: ROUTES.ORDER_DETAIL, load: loadOrderDetailPage, titleKey: 'dealerOrderDetail' },
    // View Production Statistics (AC-13 bản 15); export (AC-12) = Đợt 2.
    { path: ROUTES.PRODUCTION_STATISTICS, load: loadProductionStatisticsPage, nav: { labelKey: 'productionStatistics', icon: ChartColumn, group: 'reports', source: 'AC-12…13 bản 15' } },
    { path: ROUTES.CATALOG_LOOKUP, load: loadLensBlankLookupPage, nav: { labelKey: 'lookup', icon: Search, group: 'catalog', source: 'UC-DR-09' } },
  ],
}
