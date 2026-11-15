import { BadgeCheck, BadgeDollarSign, ChartColumn, CircleDollarSign, FileSpreadsheet, Search, Store, Wallet } from 'lucide-react'
import { ROUTES } from '@/constants/routes'
import { loadDealerListPage } from '@/domains/dealer/screens'
import type { RoleModule } from '../types'

export const accountantModule: RoleModule = {
  role: 'ACCOUNTANT',
  home: ROUTES.DEALERS,
  screens: [
    { path: ROUTES.DEALERS, load: loadDealerListPage, nav: { labelKey: 'dealers', icon: Store, group: 'work', source: 'UC-SL-01…04; UC-AC-01…04' } },
    { path: '/dealers/verification', nav: { labelKey: 'verifyDealer', icon: BadgeCheck, group: 'finance', source: 'UC-AC-16' } },
    { path: '/finance/debts', nav: { labelKey: 'debts', icon: Wallet, group: 'finance', source: 'UC-SL-05…07; UC-AC-02/05' } },
    { path: '/finance/debt-import', nav: { labelKey: 'debtImport', icon: FileSpreadsheet, group: 'finance', source: 'UC-AC-05' } },
    { path: '/finance/payments', nav: { labelKey: 'payments', icon: CircleDollarSign, group: 'finance', source: 'UC-SL-08…10; UC-AC-09…12' } },
    { path: '/finance/credit-requests', nav: { labelKey: 'creditRequests', icon: BadgeDollarSign, group: 'finance', source: 'UC-SL-12…13; UC-AC-06…08' } },
    { path: '/reports/production', nav: { labelKey: 'productionStatistics', icon: ChartColumn, group: 'reports', source: 'UC-AC-13…14; UC-LL-11' } },
    { path: '/catalog/lookup', nav: { labelKey: 'lookup', icon: Search, group: 'catalog', source: 'UC-DR-09' } },
  ],
}
