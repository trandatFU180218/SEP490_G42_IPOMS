import { Spinner } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { TextInput } from '@/components/common/FormFields'
import { useDebounce } from '@/hooks/useDebounce'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { ApiError } from '@/services/apiClient'
import { useDealerByCode } from '@/domains/dealer/hooks/useDealerAccount'

export interface PickedDealer {
  id: number
  dealerCode: string
  dealerName: string
}

/**
 * Dealer of a Sales order (UC-DE-01 flow 1.1, BE GET /dealers/by-code, develop 3ca57b3): one input; only the exact, full code of
 * a dealer assigned to the Sales finds it (no suggestions while typing). The match is offered as a one-line dropdown; choosing it
 * opens the form. Unknown code or a dealer of another Sales → 404 (not found); dealer not Active → 409.
 */
export function DealerCodePicker({ selected, onSelect }: { selected: PickedDealer | null; onSelect: (dealer: PickedDealer) => void }) {
  const { t } = useTranslation('orders')
  const errorMessage = useApiErrorMessage()
  const [code, setCode] = useState(selected?.dealerCode ?? '')
  const typed = useDebounce(code.trim(), 400)
  const isSelected = !!selected && typed.toLowerCase() === selected.dealerCode.toLowerCase()
  const lookup = useDealerByCode(isSelected ? '' : typed)
  const status = lookup.error instanceof ApiError ? lookup.error.code : null
  const error =
    !typed || isSelected || !lookup.error
      ? undefined
      : status === 'DEALER_STATUS_NOT_ALLOWED'
        ? t('sales.dealerNotActive', { code: typed })
        : status === 'RESOURCE_NOT_FOUND'
          ? t('sales.dealerNotFound')
          : errorMessage(lookup.error)
  const match = !isSelected && lookup.data ? lookup.data : null

  return (
    <div className="relative grid gap-1">
      <TextInput
        label={t('sales.dealerCode')}
        value={code}
        isRequired
        placeholder={t('sales.dealerCodePlaceholder')}
        maxLength={20}
        description={error || selected ? undefined : t('sales.dealerCodeHint')}
        error={error}
        forceError
        onChange={setCode}
      />
      {typed && !isSelected && lookup.isFetching && (
        <span className="flex items-center gap-2 text-xs text-muted-foreground">
          <Spinner size="sm" />
          {t('sales.dealerSearching')}
        </span>
      )}
      {match && (
        <div role="listbox" aria-label={t('sales.dealerFound')} className="rounded-md border border-border bg-surface shadow-sm">
          <button
            type="button"
            role="option"
            aria-selected={false}
            className="flex w-full items-center justify-between gap-3 px-3 py-2 text-left text-sm hover:bg-default focus-visible:bg-default"
            onClick={() => onSelect({ id: match.id, dealerCode: match.dealerCode, dealerName: match.dealerName })}
          >
            <span>
              <span className="font-semibold tabular-nums">{match.dealerCode}</span> · {match.dealerName}
            </span>
            <span className="text-xs text-brand">{t('sales.dealerFound')}</span>
          </button>
        </div>
      )}
    </div>
  )
}
