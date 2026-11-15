import { PackageCheck, ScanLine } from 'lucide-react'
import { ROUTES } from '@/constants/routes'
import type { RoleModule } from '../types'

export const workerModule: RoleModule = {
  role: 'WORKER',
  home: ROUTES.STATION_PRODUCTION,
  screens: [
    { path: ROUTES.STATION_PRODUCTION, layout: 'station', load: () => import('./pages/ProductionStationPage').then(m => m.ProductionStationPage), nav: { labelKey: 'workerStation', icon: ScanLine, group: 'work', source: 'UC-WK-01…04' } },
    { path: ROUTES.PRODUCTION_PACKING, layout: 'station', load: () => import('./pages/PackingPage').then(m => m.PackingPage), nav: { labelKey: 'packing', icon: PackageCheck, group: 'work', source: 'UC-WK-05' } },
  ],
}
