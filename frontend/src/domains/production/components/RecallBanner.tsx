import { StatusBadge } from '@/components/common/StatusBadge'
import { Alert } from '@heroui/react'
import { useTranslation } from 'react-i18next'
import type { RecallInfoResponse, RecallRequestStatus } from '@/types/production'
import { RECALL_LOCKS_SETUP } from '../constants/labLeaderPolicy'

/** Pending recall of the order (UC-DE-03): the setup is locked until CS decides. */
export function RecallBanner({ recall }: { recall: RecallInfoResponse | null }) {
  const { t } = useTranslation('production')
  if (!recall || recall.status !== 'PENDING' || !RECALL_LOCKS_SETUP) return null
  return <Alert status="warning" className="mb-6"><Alert.Indicator /><Alert.Content>
    <Alert.Title>{t('recall.pendingTitle')}</Alert.Title>
    <Alert.Description>{t('recall.pendingDescription', { reason: recall.reason })}</Alert.Description>
  </Alert.Content></Alert>
}

/** Queue indicator: a recall is waiting for CS. */
export function RecallChip({ status }: { status: RecallRequestStatus | null }) {
  const { t } = useTranslation('production')
  if (status !== 'PENDING') return null
  return <StatusBadge tone="warning">{t('recall.chip')}</StatusBadge>
}
