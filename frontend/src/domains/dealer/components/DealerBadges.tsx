import { useTranslation } from 'react-i18next'
import { StatusBadge } from '@/components/common/StatusBadge'
import type { CreditStatus, DealerAccountStatus } from '@/types/dealer'
import { CREDIT_STATUS_TONE, DEALER_STATUS_TONE } from '../constants/dealerPolicy'

/** Credit status calculated by the server (GBR-DE-05, GBR-SL-27). */
export function CreditStatusBadge({ status }: { status: CreditStatus }) {
  const { t } = useTranslation('dealer')
  return <StatusBadge tone={CREDIT_STATUS_TONE[status]}>{t(`credit.status.${status}`)}</StatusBadge>
}

/** Dealer account status (UC-SL-01): Active, Pending Approval, Rejected, Inactive. */
export function DealerStatusBadge({ status }: { status: DealerAccountStatus }) {
  const { t } = useTranslation('dealer')
  return <StatusBadge tone={DEALER_STATUS_TONE[status]}>{t(`accountStatus.${status}`)}</StatusBadge>
}
