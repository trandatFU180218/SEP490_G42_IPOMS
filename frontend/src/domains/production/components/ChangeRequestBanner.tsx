import { Alert, Chip } from '@heroui/react'
import { FilePenLine } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import type { ChangeRequestInfoResponse, ChangeRequestState } from '@/types/production'
import { CHANGE_REQUEST_LOCKS_SETUP, HIGHLIGHT_CHANGED_FIELDS } from '../constants/labLeaderPolicy'

// PENDING: chờ DN chốt – xem labLeaderPolicy.ts (B4)
export function ChangeRequestBanner({ changeRequest }: { changeRequest: ChangeRequestInfoResponse | null }) {
  const { t } = useTranslation('production')
  if (!changeRequest) return null
  if (changeRequest.state === 'PENDING') {
    if (!CHANGE_REQUEST_LOCKS_SETUP) return null
    return <Alert status="warning" className="mb-6"><Alert.Indicator /><Alert.Content>
      <Alert.Title>{t('changeRequest.pendingTitle')}</Alert.Title>
      <Alert.Description>{t('changeRequest.pendingDescription')}</Alert.Description>
    </Alert.Content></Alert>
  }
  return <Alert status="accent" className="mb-6"><Alert.Indicator /><Alert.Content>
    <Alert.Title>{t('changeRequest.acceptedTitle')}</Alert.Title>
    <Alert.Description>{t(HIGHLIGHT_CHANGED_FIELDS ? 'changeRequest.acceptedDescription' : 'changeRequest.acceptedDescriptionPlain')}</Alert.Description>
  </Alert.Content></Alert>
}

// PENDING: chờ DN chốt – xem labLeaderPolicy.ts (B4: queue indicator)
export function ChangeRequestChip({ state }: { state: ChangeRequestState | null }) {
  const { t } = useTranslation('production')
  if (state !== 'PENDING') return null
  return <Chip size="sm" variant="soft" className="gap-1.5 whitespace-nowrap bg-warning-soft text-warning-text"><FilePenLine size={13} aria-hidden="true" />{t('changeRequest.chip')}</Chip>
}
