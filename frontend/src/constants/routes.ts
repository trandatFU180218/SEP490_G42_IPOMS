export const ROUTES = {
  HOME: '/',
  ACCOUNT: '/account',
  LOGIN: '/login',
  FORGOT_PASSWORD: '/forgot-password',
  RESET_PASSWORD: '/reset-password',
  EMPLOYEE_LOGIN: '/employee-login',
  FORBIDDEN: '/403',

  USERS: '/users',
  /** System Admin (UC-SA-06): employee records; the detail also manages the linked account (UC-SA-02…05). */
  EMPLOYEES: '/employees',
  EMPLOYEE_DETAIL: '/employees/:employeeId',
  /** System Admin start page: counts and entry to each module (demo "Administration"). */
  ADMIN_HOME: '/admin',
  PRICE_LISTS: '/pricing',
  PRICE_LIST_DETAIL: '/pricing/:priceListId',
  DEALERS: '/dealers',
  ORDERS: '/orders',
  ORDER_CREATE: '/orders/new',
  /** UC-CS-13: A4 print preview of one or several orders (?ids=1,2). */
  ORDER_PRINT: '/orders/print',
  ORDER_DETAIL: '/orders/:orderId',
  ORDER_EDIT_RETURNED: '/orders/:orderId/edit',
  DEALER_CATALOG: '/dealer/catalog',
  DEALER_BRANCHES: '/dealer/branches',
  DEALER_BRANCH_DETAIL: '/dealer/branches/:branchId',
  DEALER_CREDIT: '/dealer/credit',
  DEALER_PAYMENTS: '/dealer/payments',
  DEALER_PAYMENT_DETAIL: '/dealer/payments/:paymentId',
  /** Sales (UC-SL-01…17): assigned dealers, debt, payment requests, credit limit / discount requests. */
  SALES_DEALER_CREATE: '/dealers/new',
  SALES_DEALER_DETAIL: '/dealers/:dealerId',
  /** View Dealer Detail of the Accountant / Director (AC-02): same path as the Sales detail, other screen per role. */
  DEALER_DETAIL: '/dealers/:dealerId',
  /** Verify Dealer Code (AC-14 bản 15, Accountant). */
  DEALER_VERIFICATION: '/dealers/verification',
  /** Verify Dealer Code opened on one dealer (from the dealer list tag or the detail). */
  DEALER_VERIFY: '/dealers/verification/:dealerId',
  SALES_CREDIT_LIMIT_REQUEST: '/dealers/:dealerId/credit-limit-request',
  SALES_DISCOUNT_REQUEST: '/dealers/:dealerId/discount-request',
  DEBTS: '/finance/debts',
  DEBT_DETAIL: '/finance/debts/:dealerId',
  PAYMENT_REQUESTS: '/finance/payments',
  PAYMENT_REQUEST_CREATE: '/finance/payments/new',
  PAYMENT_REQUEST_DETAIL: '/finance/payments/:requestId',
  CREDIT_REQUESTS: '/finance/credit-requests',
  CREDIT_REQUEST_DETAIL: '/finance/credit-requests/:requestId',
  DISCOUNT_REQUEST_DETAIL: '/finance/discount-requests/:requestId',
  /** Director: Approval Request List / Detail (Review Approval Request). */
  APPROVAL_REQUESTS: '/finance/approvals',
  APPROVAL_REQUEST_DETAIL: '/finance/approvals/:requestId',
  /** Warranty request of an order (UC-SL-16), opened from the Warranty section of the order detail. */
  ORDER_WARRANTY_REQUEST: '/orders/:orderId/warranty-requests/:requestId',
  PRODUCTION: '/production',
  PRODUCTION_ORDER_SETUP: '/production/orders/:orderId/setup',
  PRODUCTION_ORDER_DETAIL: '/production/orders/:orderId',
  PRODUCTION_ITEMS: '/production/items',
  PRODUCTION_PACKING: '/production/packing',
  QC: '/qc',
  WARRANTY_TICKETS: '/warranties',
  WARRANTY_TICKET_DETAIL: '/warranties/:ticketId',
  WARRANTY_REQUESTS: '/warranties/requests',
  SHIPPING: '/shipping',
  KPI_REPORTS: '/reports/kpi',
  /** Production statistics: AC-13 (Accountant, Director) and UC-LL-11 Worker Statistics (Lab Leader). */
  PRODUCTION_STATISTICS: '/reports/production',
  OVERVIEW: '/reports/overview',
  /** UC-DR-01…04: one route, tab + filters in the query string (file 00 §7). */
  DASHBOARD: '/dashboard',
  /** UC-DR-09 Look Up Finished Lenses and Blanks (internal roles). */
  CATALOG_LOOKUP: '/catalog/lookup',

  // Full-screen pages used on shop-floor tablets / barcode stations
  STATION_PRODUCTION: '/station/production',
  STATION_QC: '/station/qc',
} as const
