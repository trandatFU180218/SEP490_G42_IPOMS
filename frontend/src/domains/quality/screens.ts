/** Screens of this domain shared by several roles; referenced from roles/<role>/routes.ts. */
export const loadQcInspectionListPage = () => import('./pages/QcInspectionListPage').then(m => m.QcInspectionListPage)
