/** Screens of this domain shared by several roles; referenced from roles/<role>/routes.ts. */
export const loadProductionConfigPage = () => import('./pages/ProductionConfigPage').then(m => m.ProductionConfigPage)
