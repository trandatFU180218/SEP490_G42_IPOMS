export const ROUTES = {
  HOME: '/',
  LOGIN: '/login',
  FORBIDDEN: '/403',

  USERS: '/users',
  DEALERS: '/dealers',
  ORDERS: '/orders',
  PRODUCTION: '/production',
  QC: '/qc',
  SHIPPING: '/shipping',
  KPI_REPORTS: '/reports/kpi',

  // Full-screen pages used on shop-floor tablets / barcode stations
  STATION_PRODUCTION: '/station/production',
  STATION_QC: '/station/qc',
} as const
