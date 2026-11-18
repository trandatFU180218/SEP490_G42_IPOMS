import { DashboardPage } from '@/domains/report/pages/DashboardPage'

/**
 * Lab Leader dashboard (decision 16/11): only Blanks and RX Technical (no revenue or prices, file 00 §2 / §7).
 * PENDING: GBR-DR-01 grants dashboard screens per account (System Admin); DB V11 has only role_permission.
 */
const LAB_TABS = ['blanks', 'rx-technical'] as const
export function LabDashboardPage() {
  return <DashboardPage tabs={LAB_TABS} />
}
