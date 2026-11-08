export const ROUTES = {
  HOME: '/',
  ACCOUNT: '/account',
  LOGIN: '/login',
  FORGOT_PASSWORD: '/forgot-password',
  RESET_PASSWORD: '/reset-password',
  EMPLOYEE_LOGIN: '/employee-login',
  FORBIDDEN: '/403',

  USERS: '/users',
  DEALERS: '/dealers',
  ORDERS: '/orders',
  PRODUCTION: '/production',
  PRODUCTION_ORDER_SETUP: '/production/orders/:orderId/setup',
  PRODUCTION_ORDER_DETAIL: '/production/orders/:orderId',
  PRODUCTION_ITEMS: '/production/items',
  PRODUCTION_PACKING: '/production/packing',
  QC: '/qc',
  SHIPPING: '/shipping',
  KPI_REPORTS: '/reports/kpi',
  OVERVIEW: '/reports/overview',

  // Full-screen pages used on shop-floor tablets / barcode stations
  STATION_PRODUCTION: '/station/production',
  STATION_QC: '/station/qc',
} as const
