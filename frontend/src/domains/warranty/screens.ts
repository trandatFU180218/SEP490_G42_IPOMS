/** Screens of this domain shared by several roles; referenced from roles/<role>/routes.ts. */
export const loadWarrantyRequestViewPage = () => import('./pages/WarrantyRequestViewPage').then(m => m.WarrantyRequestViewPage)
