/** Screens of this domain shared by several roles; referenced from roles/<role>/routes.ts. */
export const loadOrderListPage = () => import('./pages/OrderListPage').then(m => m.OrderListPage)
export const loadOrderPrintPage = () => import('./pages/OrderPrintPage').then(m => m.OrderPrintPage)
export const loadRxOrderFormPage = () => import('./pages/RxOrderFormPage').then(m => m.RxOrderFormPage)
/** Read-only for staff roles (CS, Accountant, Director); dealer accounts and Sales use their own detail page. */
export const loadOrderDetailPage = () => import('./pages/OrderDetailPage').then(m => m.OrderDetailPage)
