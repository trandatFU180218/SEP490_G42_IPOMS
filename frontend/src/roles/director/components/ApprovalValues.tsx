import { useTranslation } from 'react-i18next'
import type { ApprovalRequestResponse } from '@/types/finance'
import { formatCurrency, formatPercent } from '@/utils/format'
import { requestedVsStandard, waitingHours } from '@/domains/finance/constants/approvalPolicy'

/** Requested value or company standard of a request: discount in %, warranty remake price per eye. */
export function ApprovalValue({ row, side }: { row: ApprovalRequestResponse; side: 'requested' | 'standard' }) {
  const { t } = useTranslation('finance')
  const values = requestedVsStandard(row)
  const value = values[side]
  const above = side === 'requested' && values.unit === 'PERCENT' && value !== null && value > row.maxDiscount
  const text = value === null ? '-' : values.unit === 'PERCENT' ? formatPercent(value, 2) : t('approvals.perEye', { amount: formatCurrency(value) })
  return <span className={`tabular-nums ${side === 'requested' ? `font-semibold ${above ? 'text-danger' : 'text-foreground'}` : ''}`}>{text}</span>
}

/** Waiting time of a Pending request, in days and hours. */
export function WaitingTime({ requestedAt }: { requestedAt: string }) {
  const { t } = useTranslation('finance')
  const hours = waitingHours(requestedAt)
  return <span className="tabular-nums">{t('approvals.waiting', { days: Math.floor(hours / 24), hours: hours % 24 })}</span>
}
