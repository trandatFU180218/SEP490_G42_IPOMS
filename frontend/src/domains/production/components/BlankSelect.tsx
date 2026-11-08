import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { FieldError, Label, ListBox, Select, Skeleton } from '@heroui/react'
import { useEffect } from 'react'
import { useTranslation } from 'react-i18next'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import type { BlankSuggestionResponse } from '@/types/production'
import { useBlankSuggestions } from '../hooks/useOrderSetup'
import { NoCodedBlankState } from './NoCodedBlankState'

interface BlankSelectProps {
  id: string
  lensId: number
  value: number | null
  onChange: (value: number | null) => void
  error?: string
  disabled?: boolean
  /** Order Setup only: no-blank actions. Left out elsewhere (e.g. a new-blank decision for a defect). */
  onRecordWaitingBlank?: () => void
  onCannotProduce?: () => void
}

function blankLabel(blank: BlankSuggestionResponse): string {
  return [blank.blankCode, blank.name, blank.base !== null ? `B${blank.base}` : null, blank.dia ? `Ø${blank.dia}` : null].filter(Boolean).join(' · ')
}

/** Blank choice is limited to the coded blanks suggested for the lens; there is no free entry. */
export function BlankSelect({ id, lensId, value, onChange, error, disabled, onRecordWaitingBlank, onCannotProduce }: BlankSelectProps) {
  const { t } = useTranslation('production')
  const errorMessage = useApiErrorMessage()
  const query = useBlankSuggestions(lensId)
  const blanks = query.data
  const known = value !== null && !!blanks?.some(blank => blank.id === value)

  // A draft may point to a blank that is no longer suggested; drop it so Release cannot use it.
  useEffect(() => {
    if (blanks && value !== null && !known) onChange(null)
  }, [blanks, value, known, onChange])

  if (query.isLoading) return <div className="grid gap-2"><span className="text-sm font-medium">{t('blank.label')}</span><Skeleton className="h-10 w-full rounded-sm" /></div>
  if (query.error) return <div className="grid gap-2">
    <span className="text-sm font-medium">{t('blank.label')}</span>
    <FeedbackNotice status="danger" message={errorMessage(query.error)} eventKey={query.errorUpdatedAt} />

  </div>
  if (!blanks?.length) return <div className="grid gap-2">
    <span className="text-sm font-medium">{t('blank.label')}</span>
    <NoCodedBlankState disabled={disabled} onRecordWaitingBlank={onRecordWaitingBlank} onCannotProduce={onCannotProduce} />
  </div>

  return <Select id={id} className="w-full" isDisabled={disabled} isInvalid={!!error} placeholder={t('blank.placeholder')}
    value={known ? value : null} onChange={next => onChange(next === null ? null : Number(next))}>
    <Label>{t('blank.label')}<span aria-hidden="true" className="ml-1 text-destructive">*</span></Label>
    <Select.Trigger className="min-h-10"><Select.Value /><Select.Indicator /></Select.Trigger>
    <Select.Popover><ListBox aria-label={t('blank.label')}>
      {blanks.map(blank => <ListBox.Item key={blank.id} id={blank.id} textValue={blankLabel(blank)}>
        <Label className="tabular-nums">{blankLabel(blank)}</Label><ListBox.ItemIndicator />
      </ListBox.Item>)}
    </ListBox></Select.Popover>
    <p className="text-xs text-muted-foreground">{t('blank.hint')}</p>
    {error && <FieldError>{t(error)}</FieldError>}
  </Select>
}
