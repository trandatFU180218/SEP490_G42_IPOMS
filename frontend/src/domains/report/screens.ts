/** Screens of this domain shared by several roles; referenced from roles/<role>/routes.ts. */
export const loadKpiReportPage = () => import('./pages/KpiReportPage').then(m => m.KpiReportPage)
export const loadDashboardPage = () => import('./pages/DashboardPage').then(m => m.DashboardPage)
export const loadLegacyReportRedirect = () => import('./pages/LegacyReportRedirect').then(m => m.LegacyReportRedirect)
export const loadProductionStatisticsPage = () => import('./pages/ProductionStatisticsPage').then(m => m.ProductionStatisticsPage)
