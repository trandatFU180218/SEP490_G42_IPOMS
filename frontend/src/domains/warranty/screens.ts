/** Screens of this domain shared by several roles; referenced from roles/<role>/routes.ts. */
export const loadWarrantyListPage = () => import('./pages/WarrantyListPage').then(m => m.WarrantyListPage)
