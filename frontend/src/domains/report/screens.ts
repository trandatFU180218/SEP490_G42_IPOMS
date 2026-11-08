/** Screens of this domain shared by several roles; referenced from roles/<role>/routes.ts. */
export const loadWorkerStatisticsPage = () => import('./pages/WorkerStatisticsPage').then(m => m.WorkerStatisticsPage)
export const loadKpiReportPage = () => import('./pages/KpiReportPage').then(m => m.KpiReportPage)
