import type { PageParams } from '@/types/api/common'
import type { EmployeeFilter, RoleFilter, UserAccountFilter } from '@/types/account'
import type { AdditionalServiceFilter, BlankFilter, CatalogImportType, LensProductFilter, PriceListFilter, TechnicalLimitFilter } from '@/types/catalog'
import type { BranchFilter, DealerFilter } from '@/types/dealer'
import type { ApprovalRequestFilter, CreditRequestFilter, PaymentRequestFilter } from '@/types/finance'
import type { OrderFilter } from '@/types/order'
import type { JobFilter, LabOrderFilter, PackingOrderFilter, ProcessLogFilter } from '@/types/production'
import type { DefectReportFilter } from '@/types/quality'
import type { WorkerStatisticsFilter } from '@/types/report'
import type { WarrantyRequestFilter, WarrantyTicketFilter } from '@/types/warranty'

/**
 * TanStack Query keys, grouped per resource so a whole group can be invalidated,
 * e.g. queryClient.invalidateQueries({ queryKey: QUERY_KEYS.orders.all }).
 */
export const PERSONAL_PROFILE_KEY = (id?: number) => ['auth', 'personal-profile', id] as const

export const QUERY_KEYS = {
  auth: {
    me: ['auth', 'me'] as const,
  },
  orders: {
    all: ['orders'] as const,
    list: (filter: OrderFilter) => ['orders', 'list', filter] as const,
    detail: (id: number) => ['orders', 'detail', id] as const,
    /** Master data of the RX order form; changes rarely. */
    formData: (part: string) => ['orders', 'form-data', part] as const,
  },
  dealer: {
    all: ['dealer'] as const,
    list: (filter: DealerFilter) => ['dealer', 'list', filter] as const,
    detail: (id: number) => ['dealer', 'detail', id] as const,
    creationDefaults: ['dealer', 'creation-defaults'] as const,
    branches: (filter: BranchFilter) => ['dealer', 'branches', filter] as const,
    branch: (id: number) => ['dealer', 'branch', id] as const,
    branchSummary: (id: number) => ['dealer', 'branch-summary', id] as const,
    credit: (dealerId: number) => ['dealer', 'credit', dealerId] as const,
  },
  finance: {
    all: ['finance'] as const,
    paymentRequests: (filter: PaymentRequestFilter) => ['finance', 'payment-requests', filter] as const,
    paymentRequest: (id: number) => ['finance', 'payment-request', id] as const,
    bankAccount: ['finance', 'bank-account'] as const,
    creditRequests: (filter: CreditRequestFilter) => ['finance', 'credit-requests', filter] as const,
    creditRequest: (id: number) => ['finance', 'credit-request', id] as const,
    discountRequests: (filter: ApprovalRequestFilter) => ['finance', 'approval-requests', filter] as const,
    discountRequest: (id: number) => ['finance', 'discount-request', id] as const,
    dealerDiscountRequests: (dealerId: number, params: PageParams) => ['finance', 'dealer-discount-requests', dealerId, params] as const,
  },
  production: {
    all: ['production'] as const,
    labOrders: (filter: LabOrderFilter) => ['production', 'lab-orders', filter] as const,
    setup: (orderId: number) => ['production', 'setup', orderId] as const,
    orderPhoto: (orderId: number, photoId: number) => ['production', 'order-photo', orderId, photoId] as const,
    defectPhoto: (reportId: number, photoId: number) => ['production', 'defect-photo', reportId, photoId] as const,
    blanks: (lensId: number) => ['production', 'blanks', lensId] as const,
    stages: ['production', 'stages'] as const,
    reasonCategories: (group: string) => ['production', 'reason-categories', group] as const,
    parameter: (key: string) => ['production', 'parameter', key] as const,
    jobs: ['production', 'jobs'] as const,
    jobsByIds: (ids: readonly number[]) => ['production', 'jobs', 'ids', ids] as const,
    jobList: (filter: JobFilter) => ['production', 'jobs', 'list', filter] as const,
    jobDetail: (jobId: number) => ['production', 'jobs', 'detail', jobId] as const,
    packing: (filter: PackingOrderFilter) => ['production', 'packing', filter] as const,
    processLogs: (filter: ProcessLogFilter) => ['production', 'process-logs', filter] as const,
  },
  warranty: {
    all: ['warranty'] as const,
    requests: (filter: WarrantyRequestFilter) => ['warranty', 'requests', filter] as const,
    detail: (id: number) => ['warranty', 'detail', id] as const,
    tickets: (filter: WarrantyTicketFilter) => ['warranty', 'tickets', filter] as const,
    ticket: (id: number) => ['warranty', 'ticket', id] as const,
  },
  reports: {
    workerStatistics: (filter: WorkerStatisticsFilter) => ['reports', 'worker-statistics', filter] as const,
    dashboard: (screen: string, filter: object) => ['reports', 'dashboard', screen, filter] as const,
    productionStatistics: (filter: object) => ['reports', 'production-statistics', filter] as const,
    productionSources: (filter: object) => ['reports', 'production-statistics', 'sources', filter] as const,
    stages: ['reports', 'stages'] as const,
  },
  quality: {
    defectCodes: ['quality', 'defect-codes'] as const,
    productionEmployees: ['quality', 'production-employees'] as const,
    defectReportsAll: ['quality', 'defect-reports'] as const,
    defectReports: (filter: DefectReportFilter) => ['quality', 'defect-reports', filter] as const,
    /** System Admin / Lab Leader view (UC-SA-16): inactive codes and usage counts too. */
    defectCodesAdmin: ['quality', 'defect-codes', 'admin'] as const,
    defectGroups: ['quality', 'defect-groups'] as const,
  },
  /** System Admin: accounts, roles, employees (UC-SA-01…06). */
  account: {
    all: ['account'] as const,
    users: (filter: UserAccountFilter) => ['account', 'users', filter] as const,
    user: (id: number) => ['account', 'user', id] as const,
    roles: (filter: RoleFilter) => ['account', 'roles', filter] as const,
    permissions: ['account', 'permissions'] as const,
    employees: (filter: EmployeeFilter) => ['account', 'employees', filter] as const,
    employee: (id: number) => ['account', 'employee', id] as const,
  },
  /** System Admin master data (UC-SA-07…12, 14). */
  catalog: {
    all: ['catalog'] as const,
    attributes: ['catalog', 'attributes'] as const,
    lenses: (filter: LensProductFilter) => ['catalog', 'lenses', filter] as const,
    priceLists: (filter: PriceListFilter) => ['catalog', 'price-lists', filter] as const,
    priceList: (id: number) => ['catalog', 'price-list', id] as const,
    technicalLimits: (filter: TechnicalLimitFilter) => ['catalog', 'technical-limits', filter] as const,
    services: (filter: AdditionalServiceFilter) => ['catalog', 'services', filter] as const,
    imports: (type: CatalogImportType) => ['catalog', 'imports', type] as const,
    blankImport: (id: number) => ['catalog', 'blank-import', id] as const,
    lookupLenses: (filter: LensProductFilter) => ['catalog', 'lookup', 'lenses', filter] as const,
    lookupBlanks: (filter: BlankFilter) => ['catalog', 'lookup', 'blanks', filter] as const,
    mappedBlanks: (lensId: number) => ['catalog', 'lookup', 'mapped', lensId] as const,
  },
  /** system_parameter: the session cache read by the rules (useSystemParams) shares the first key part. */
  systemParameters: ['system-parameters'] as const,
} as const
