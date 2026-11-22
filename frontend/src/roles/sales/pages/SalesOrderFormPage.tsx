import { Spinner } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useLocation, useParams, useSearchParams } from 'react-router'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { EmptyState } from '@/components/common/EmptyState'
import { SelectField } from '@/components/common/FormFields'
import { PageHeader } from '@/components/common/PageHeader'
import { useDealers } from '@/domains/dealer/hooks/useDealerAccount'
import { useOrder } from '@/domains/order/hooks/useOrders'
import { RxOrderFormPage } from '@/domains/order/pages/RxOrderFormPage'

/**
 * RX order of a Sales (UC-DE-01 flow 1.1): the same form as the dealer, for one of the Sales' assigned, active dealers
 * (GBR-CM-11). New order (user 22/11: no separate "pick a dealer" step): the form opens at once for the dealer of
 * `?dealerId=` or, by default, the first assigned dealer by code; the dealer picker is the first field of step 1 and changing the
 * dealer reloads the form after a confirmation. A draft (`?draft=`), a returned
 * order (`/orders/:id/edit`) or a change request (`/orders/:id/change`) keeps the dealer of that order.
 */
export function SalesOrderFormPage() {
  const { t } = useTranslation('orders')
  const [params] = useSearchParams()
  // Saving a new draft writes ?draft= into the URL from inside the form (state fromForm): keep the same form mounted.
  const fromForm = !!(useLocation().state as { fromForm?: boolean } | null)?.fromForm
  const existingId = Number(useParams().orderId) || (fromForm ? null : Number(params.get('draft')) || null)
  const existing = useOrder(existingId ?? 0)
  const dealers = useDealers({ status: 'ACTIVE', sort: 'dealerCode', page: 0, size: 200 })
  const [chosenId, setDealerId] = useState(params.get('dealerId') ?? '')
  const firstDealer = dealers.data?.content[0]
  const dealerId = chosenId || (firstDealer ? String(firstDealer.id) : '')
  const [pending, setPending] = useState<string | null>(null)

  if (existingId) {
    if (existing.isLoading) return <><PageHeader title={t('form.titleDraft')} /><div className="flex items-center gap-3 text-sm text-muted-foreground"><Spinner size="sm" />{t('form.loading')}</div></>
    if (!existing.data) return <><PageHeader title={t('form.titleDraft')} /><EmptyState title={t('detail.notFound')} /></>
    return <RxOrderFormPage salesDealerId={existing.data.dealerId} />
  }

  const picker = <SelectField label={t('sales.dealer')} value={dealerId} isRequired placeholder={t('sales.chooseDealer')}
    options={(dealers.data?.content ?? []).map(row => ({ id: String(row.id), label: `${row.dealerCode} · ${row.dealerName}` }))}
    onChange={value => { if (!value || value === dealerId) return; if (dealerId) setPending(value); else setDealerId(value) }} />

  if (!dealerId) return <>
    <PageHeader title={t('form.title')} description={t('sales.description')} />
    {dealers.isLoading || !dealers.data
      ? <div className="flex items-center gap-3 text-sm text-muted-foreground"><Spinner size="sm" />{t('form.loading')}</div>
      : <EmptyState title={t('sales.noDealer')} />}
  </>

  return <>
    <RxOrderFormPage key={dealerId} salesDealerId={Number(dealerId)} dealerSlot={picker} />
    <ConfirmDialog open={pending !== null} title={t('sales.changeDealerTitle')} tone="danger" message={t('sales.changeDealer')}
      confirmLabel={t('sales.changeDealerConfirm')} cancelLabel={t('form.actions.keepEditing')}
      onConfirm={() => { setDealerId(pending!); setPending(null) }} onClose={() => setPending(null)} />
  </>
}
