import { Description, FieldError, Input, Label, Spinner, TextField } from '@heroui/react'
import { CircleX } from 'lucide-react'
import { useId, useState } from 'react'
import { useTranslation } from 'react-i18next'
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
 * a dealer assigned to the Sales finds it (no suggestions while typing). User 15/12: the match drops down right under the input
 * (like a combobox, over the fields below); click or Enter picks it and the open form takes the dealer in place.
 * Unknown code or a dealer of another Sales → 404 (not found); dealer not Active → 409.
 */
export function DealerCodePicker({
  selected,
  onSelect,
}: {
  selected: PickedDealer | null
  onSelect: (dealer: PickedDealer) => void | Promise<void>
}) {
  const { t } = useTranslation('orders')
  const errorMessage = useApiErrorMessage()
  const listId = useId()
  const [code, setCode] = useState(selected?.dealerCode ?? '')
  const [open, setOpen] = useState(false)
  const [picking, setPicking] = useState(false)
  // Dealer chosen outside the input (?dealerId=, or another dealer confirmed): show its code.
  const [shownId, setShownId] = useState(selected?.id ?? null)
  if ((selected?.id ?? null) !== shownId) {
    setShownId(selected?.id ?? null)
    if (selected) setCode(selected.dealerCode)
  }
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
  const match = !isSelected && lookup.data && lookup.data.dealerCode.toLowerCase() === typed.toLowerCase() ? lookup.data : null
  const searching = !!typed && !isSelected && lookup.isFetching
  const showList = open && (!!match || searching)

  const pick = async () => {
    if (!match || picking) return
    setPicking(true)
    try {
      await onSelect({ id: match.id, dealerCode: match.dealerCode, dealerName: match.dealerName })
      setCode(match.dealerCode)
      setOpen(false)
    } finally {
      setPicking(false)
    }
  }

  return (
    <TextField
      className="grid min-w-0 content-start gap-1.5"
      value={code}
      onChange={value => {
        setCode(value)
        setOpen(true)
      }}
      isInvalid={!!error}
      isRequired
      validationBehavior="aria"
      onFocus={() => setOpen(true)}
      onBlur={() => setOpen(false)}
      onKeyDown={event => {
        if (event.key === 'Enter' && match) {
          event.preventDefault()
          void pick()
        } else if (event.key === 'Escape') setOpen(false)
      }}
    >
      <Label className="text-sm font-medium">{t('sales.dealerCode')}</Label>
      <div className="relative">
        <Input
          maxLength={20}
          placeholder={t('sales.dealerCodePlaceholder')}
          role="combobox"
          aria-expanded={showList}
          aria-controls={listId}
          aria-autocomplete="list"
          className="w-full min-w-0 pr-9"
        />
        {code && (
          <button
            type="button"
            aria-label={t('sales.clearDealerCode')}
            className="absolute inset-y-0 right-2 my-auto flex size-6 items-center justify-center rounded-full text-danger hover:bg-danger-soft"
            onMouseDown={event => event.preventDefault()}
            onClick={() => {
              setCode('')
              setOpen(true)
            }}
          >
            <CircleX className="size-4" aria-hidden />
          </button>
        )}
        {showList && (
          <div
            id={listId}
            role="listbox"
            aria-label={t('sales.dealerFound')}
            className="absolute inset-x-0 top-full z-30 mt-1 overflow-hidden rounded-md border border-border bg-surface py-1 shadow-lg"
          >
            {match ? (
              <button
                type="button"
                role="option"
                aria-selected
                disabled={picking}
                className="flex w-full items-center gap-2 px-3 py-2 text-left text-sm hover:bg-default focus-visible:bg-default disabled:opacity-70"
                // Keep the focus in the input so its blur does not close the list before the click.
                onMouseDown={event => event.preventDefault()}
                onClick={() => void pick()}
              >
                <span className="min-w-0 flex-1 truncate">
                  <span className="font-semibold tabular-nums">{match.dealerCode}</span> — {match.dealerName}
                  {match.address && <span className="text-muted-foreground"> · {match.address}</span>}
                </span>
                {picking && <Spinner size="sm" />}
              </button>
            ) : (
              <span className="flex items-center gap-2 px-3 py-2 text-sm text-muted-foreground">
                <Spinner size="sm" />
                {t('sales.dealerSearching')}
              </span>
            )}
          </div>
        )}
      </div>
      {error ? (
        <FieldError className="text-xs">{error}</FieldError>
      ) : (
        !selected && <Description className="text-xs leading-snug text-[#475569]">{t('sales.dealerCodeHint')}</Description>
      )}
    </TextField>
  )
}
