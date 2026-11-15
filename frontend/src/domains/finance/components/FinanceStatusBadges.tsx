import { useTranslation } from 'react-i18next'
import { StatusBadge } from '@/components/common/StatusBadge'
import type { ApprovalRequestStatus, DealerPaymentStatus, PaymentRequestStatus } from '@/types/finance'
import { APPROVAL_STATUS_TONE, PAYMENT_STATUS_TONE } from '../constants/paymentPolicy'

/** Payment request status: Sales view (5 statuses) or dealer view (4, GBR-DE-09). */
export function PaymentStatusBadge({ status }: { status: PaymentRequestStatus | DealerPaymentStatus }) {
  const { t } = useTranslation('finance')
  return <StatusBadge tone={PAYMENT_STATUS_TONE[status]}>{t(`status.${status}`)}</StatusBadge>
}

/** Credit / discount request status: Pending, Approved, Rejected, Closed. */
export function ApprovalStatusBadge({ status }: { status: ApprovalRequestStatus }) {
  const { t } = useTranslation('finance')
  return <StatusBadge tone={APPROVAL_STATUS_TONE[status]}>{t(`approvalStatus.${status}`)}</StatusBadge>
}
