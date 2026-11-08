/** Screens of this domain shared by several roles; referenced from roles/<role>/routes.ts. */
export const loadShipmentListPage = () => import('./pages/ShipmentListPage').then(m => m.ShipmentListPage)
