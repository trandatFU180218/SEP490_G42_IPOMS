/**
 * Enums of the production domain (one file per domain, docs/api-wiring-guide.md). Values are the backend enum names
 * (vn.ipoms.entity.enums), labels come from locales/<lang>/production.json. JOB_DISPLAY_STATUS is the derived station
 * status (not stored): jobDisplayStatus(job) from the three backend enums.
 */
export { JOB_DISPLAY_STATUS, LENS_STATUSES, PRODUCTION_JOB_STATUSES, STAGE_EXECUTION_STATUSES, jobDisplayStatus, jobStatusesOf } from '@/constants/productionRules'
export type { JobStatuses } from '@/constants/productionRules'
export { LAB_ORDER_STATUS } from '@/types/production'
export type { JobDisplayStatus, LabOrderStatus, LensStatus, ProductionJobStatus, StageExecutionStatus } from '@/types/production'
