import { useTranslation } from 'react-i18next'
import { waitingHours } from '../constants/approvalPolicy'

/** Waiting time of a Pending request (approval or credit request), in days and hours. */
export function WaitingTime({ requestedAt }: { requestedAt: string }) {
  const { t } = useTranslation('finance')
  const hours = waitingHours(requestedAt)
  return <span className="tabular-nums">{t('approvals.waiting', { days: Math.floor(hours / 24), hours: hours % 24 })}</span>
}
