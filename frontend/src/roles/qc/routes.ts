import { BadgeCheck, ClipboardCheck, Layers3, ShieldCheck } from 'lucide-react'
import { ROUTES } from '@/constants/routes'
import { loadQcInspectionListPage } from '@/domains/quality/screens'
import type { RoleModule } from '../types'

export const qcModule: RoleModule = {
  role: 'QC',
  home: ROUTES.STATION_QC,
  screens: [
    { path: ROUTES.STATION_QC, layout: 'station', load: () => import('./pages/QcStationPage').then(m => m.QcStationPage), nav: { labelKey: 'qcStation', icon: ShieldCheck, group: 'quality', source: 'UC-QC-01…02' } },
    { path: ROUTES.PRODUCTION_ITEMS, load: () => import('./pages/QcItemDetailPage').then(m => m.QcItemDetailPage), nav: { labelKey: 'orderItems', icon: Layers3, group: 'work', source: 'UC-LL-07; UC-QC-03' } },
    { path: ROUTES.QC, load: loadQcInspectionListPage, nav: { labelKey: 'qc', icon: ClipboardCheck, group: 'quality', source: 'UC-QC-04' } },
    { path: '/warranties/verification', load: () => import('./pages/WarrantyVerificationPage').then(m => m.WarrantyVerificationPage), nav: { labelKey: 'warrantyVerification', icon: BadgeCheck, group: 'quality', source: 'UC-QC-05' } },
  ],
}
