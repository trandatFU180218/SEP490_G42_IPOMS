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
  production: {
    all: ['production'] as const,
    labOrders: (filter: LabOrderFilter) => ['production', 'lab-orders', filter] as const,
    setup: (orderId: number) => ['production', 'setup', orderId] as const,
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
  },
  quality: {
    defectCodes: ['quality', 'defect-codes'] as const,
    productionEmployees: ['quality', 'production-employees'] as const,
    defectReportsAll: ['quality', 'defect-reports'] as const,
    defectReports: (filter: DefectReportFilter) => ['quality', 'defect-reports', filter] as const,
  },
} as const
