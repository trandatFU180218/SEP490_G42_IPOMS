import { useTranslation } from 'react-i18next'
import { StatusBadge } from '@/components/common/StatusBadge'
import type { Availability, LensProductStatus, PriceListApplicability, PriceListStatus } from '@/types/catalog'
import { APPLICABILITY_TONE, AVAILABILITY_TONE, LENS_STATUS_TONE, PRICE_LIST_STATUS_TONE } from '../constants/catalogPolicy'

export function AvailabilityBadge({ value }: { value: Availability }) {
  const { t } = useTranslation('admin')
  return <StatusBadge tone={AVAILABILITY_TONE[value]}>{t(`availability.${value}`)}</StatusBadge>
}
export function LensStatusBadge({ status }: { status: LensProductStatus }) {
  const { t } = useTranslation('admin')
  return <StatusBadge tone={LENS_STATUS_TONE[status]}>{t(`lensStatus.${status}`)}</StatusBadge>
}
/** Draft / Archived, or for a published version whether it is in effect, future or past. */
export function PriceListStatusBadge({ status, applicability }: { status: PriceListStatus; applicability: PriceListApplicability | null }) {
  const { t } = useTranslation('admin')
  if (applicability && status === 'PUBLISHED') return <StatusBadge tone={APPLICABILITY_TONE[applicability]}>{t(`applicability.${applicability}`)}</StatusBadge>
  return <StatusBadge tone={PRICE_LIST_STATUS_TONE[status]}>{t(`priceListStatus.${status}`)}</StatusBadge>
}
