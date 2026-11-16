/** Screens of this domain shared by several roles; referenced from roles/<role>/routes.ts. */
export const loadCreditRequestListPage = () => import('./pages/CreditRequestListPage').then(m => m.CreditRequestListPage)
export const loadCreditRequestDetailPage = () => import('./pages/CreditRequestDetailPage').then(m => m.CreditRequestDetailPage)
