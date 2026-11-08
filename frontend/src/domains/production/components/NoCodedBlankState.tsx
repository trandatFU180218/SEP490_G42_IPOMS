import { Button } from '@heroui/react'
import { Ban, CirclePause, PackageX } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { SHOW_NO_CODED_BLANK_ACTIONS } from '../constants/labLeaderPolicy'

interface NoCodedBlankStateProps {
  disabled?: boolean
  onRecordWaitingBlank?: () => void
  onCannotProduce?: () => void
}

/** B7: no coded blank matches the lens. Uncoded blanks are never offered. */
// PENDING: chờ DN chốt – xem labLeaderPolicy.ts (B7: SHOW_NO_CODED_BLANK_ACTIONS)
export function NoCodedBlankState({ disabled, onRecordWaitingBlank, onCannotProduce }: NoCodedBlankStateProps) {
  const { t } = useTranslation('production')
  return <div className="flex flex-col gap-3 rounded-md border border-dashed border-border bg-background p-4">
    <div className="flex items-start gap-3">
      <PackageX className="mt-0.5 size-5 shrink-0 text-steel" aria-hidden="true" />
      <div>
        <p className="text-sm font-medium">{t('blank.noneTitle')}</p>
        <p className="mt-1 text-sm leading-6 text-muted-foreground">{t('blank.noneDescription')}</p>
      </div>
    </div>
    {SHOW_NO_CODED_BLANK_ACTIONS && onRecordWaitingBlank && onCannotProduce && <div className="flex flex-wrap gap-2">
      <Button size="sm" variant="outline" isDisabled={disabled} onPress={onRecordWaitingBlank}><CirclePause size={14} aria-hidden="true" />{t('actions.waitingBlank')}</Button>
      <Button size="sm" variant="outline" isDisabled={disabled} onPress={onCannotProduce}><Ban size={14} aria-hidden="true" />{t('actions.cannotProduce')}</Button>
    </div>}
  </div>
}
