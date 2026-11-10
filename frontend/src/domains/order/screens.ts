/** Screens of this domain shared by several roles; referenced from roles/<role>/routes.ts. */
export const loadOrderListPage = () => import('./pages/OrderListPage').then(m => m.OrderListPage)
export const loadRxOrderFormPage = () => import('./pages/RxOrderFormPage').then(m => m.RxOrderFormPage)
