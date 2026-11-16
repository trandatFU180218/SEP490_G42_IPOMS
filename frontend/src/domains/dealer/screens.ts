/** Screens of this domain shared by several roles; referenced from roles/<role>/routes.ts. */
export const loadDealerListPage = () => import('./pages/DealerListPage').then(m => m.DealerListPage)
export const loadDealerDetailPage = () => import('./pages/DealerDetailPage').then(m => m.DealerDetailPage)
