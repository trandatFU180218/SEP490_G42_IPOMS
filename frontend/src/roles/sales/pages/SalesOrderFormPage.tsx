import { Spinner } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useLocation, useParams, useSearchParams } from 'react-router'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { EmptyState } from '@/components/common/EmptyState'
import { PageHeader } from '@/components/common/PageHeader'
import { useDealer } from '@/domains/dealer/hooks/useDealerAccount'
import { usePrefetchOrderDealer } from '@/domains/order/hooks/useOrderForm'
import { useOrder } from '@/domains/order/hooks/useOrders'
import { RxOrderFormPage } from '@/domains/order/pages/RxOrderFormPage'
import { DealerCodePicker, type PickedDealer } from '../components/DealerCodePicker'

/**
 * RX order of a Sales (UC-DE-01 flow 1.1) for one of the Sales' assigned, active dealers (GBR-CM-11). New order (user 26/11):
 * the form opens at once; the first field of step 1 is the dealer code. The exact, full code finds the dealer
 * (GET /dealers/by-code) in a one-line dropdown; picking it fills the dealer fields (name, tax code, address, branches, Sales).
 * Until then the dealer fields stay empty and the order cannot be saved or sent. `?dealerId=` (from the dealer detail) starts
 * with that dealer. The first pick fills the open form in place (user 15/12: no reload, nothing typed is lost); changing to
 * another dealer reloads the form after a confirmation. A draft (`?draft=`) or a returned order
 * (`/orders/:id/edit`) keeps the dealer of that order.
 * PENDING: Report 3 UC-DE-01 flow 1.1 step 2–3 still says "Dealer dropdown of the assigned dealers"; update the SRS.
 */
export function SalesOrderFormPage() {
  const { t } = useTranslation('orders')
  const [params] = useSearchParams()
  // Saving a new draft writes ?draft= into the URL from inside the form (state fromForm): keep the same form mounted.
  const fromForm = !!(useLocation().state as { fromForm?: boolean } | null)?.fromForm
  const existingId = Number(useParams().orderId) || (fromForm ? null : Number(params.get('draft')) || null)
  const existing = useOrder(existingId ?? 0)
  const [picked, setPicked] = useState<PickedDealer | null>(null)
  const [pending, setPending] = useState<PickedDealer | null>(null)
  // Bumped only when the Sales confirms another dealer: the form then opens empty for it.
  const [formKey, setFormKey] = useState(0)
  const prefetchDealer = usePrefetchOrderDealer()
  // Opened from a dealer detail (?dealerId=): that dealer, already chosen.
  const fromDealer = useDealer(picked ? 0 : Number(params.get('dealerId')) || 0)
  const dealer =
    picked ??
    (fromDealer.data ? { id: fromDealer.data.id, dealerCode: fromDealer.data.dealerCode, dealerName: fromDealer.data.dealerName } : null)

  if (existingId) {
    if (existing.isLoading)
      return (
        <>
          <PageHeader title={t('form.titleDraft')} />
          <div className="flex items-center gap-3 text-sm text-muted-foreground">
            <Spinner size="sm" />
            {t('form.loading')}
          </div>
        </>
      )
    if (!existing.data)
      return (
        <>
          <PageHeader title={t('form.titleDraft')} />
          <EmptyState title={t('detail.notFound')} />
        </>
      )
    return <RxOrderFormPage salesDealerId={existing.data.dealerId} />
  }
  if (fromDealer.isLoading)
    return (
      <>
        <PageHeader title={t('form.title')} />
        <div className="flex items-center gap-3 text-sm text-muted-foreground">
          <Spinner size="sm" />
          {t('form.loading')}
        </div>
      </>
    )

  // No dealer yet → pick at once; a dealer already chosen → ask before reloading the form for another one.
  // The dealer header is loaded first, so the form switches without a loading screen (a failure shows the form's retry).
  const switchTo = async (next: PickedDealer, reload = false) => {
    await prefetchDealer(next.id).catch(() => undefined)
    if (reload) setFormKey(key => key + 1)
    setPicked(next)
  }
  const choose = async (next: PickedDealer) => {
    if (dealer && dealer.id !== next.id) setPending(next)
    else await switchTo(next)
  }

  return (
    <>
      <RxOrderFormPage
        key={formKey}
        salesDealerId={dealer?.id ?? null}
        dealerSlot={<DealerCodePicker selected={dealer} onSelect={choose} />}
      />
      <ConfirmDialog
        open={pending !== null}
        title={t('sales.changeDealerTitle')}
        tone="danger"
        message={t('sales.changeDealer')}
        confirmLabel={t('sales.changeDealerConfirm')}
        cancelLabel={t('form.actions.keepEditing')}
        onConfirm={() => {
          const next = pending
          setPending(null)
          if (next) void switchTo(next, true)
        }}
        onClose={() => setPending(null)}
      />
    </>
  )
}
