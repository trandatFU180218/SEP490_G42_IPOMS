import { Spinner } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useLocation, useParams, useSearchParams } from 'react-router'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { EmptyState } from '@/components/common/EmptyState'
import { SelectField } from '@/components/common/FormFields'
import { PageHeader } from '@/components/common/PageHeader'
import { Section } from '@/components/common/Section'
import { useDealers } from '@/domains/dealer/hooks/useDealerAccount'
import { useOrder } from '@/domains/order/hooks/useOrders'
import { RxOrderFormPage } from '@/domains/order/pages/RxOrderFormPage'

/**
 * RX order of a Sales (UC-DE-01 flow 1.1): the same form as the dealer, for one of the Sales' assigned, active dealers
 * (GBR-CM-11). New order: pick the dealer first (also from `?dealerId=`), then the form opens with that dealer's header
 * and the business discount; changing the dealer reloads the form after a confirmation. A draft (`?draft=`), a returned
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
  const [dealerId, setDealerId] = useState(params.get('dealerId') ?? '')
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
    <Section title={t('sales.pickTitle')} description={t('sales.pickHint')}>
      <div className="max-w-md">{picker}</div>
      {dealers.data && !dealers.data.content.length && <p className="mt-4 text-sm text-muted-foreground">{t('sales.noDealer')}</p>}
    </Section>
  </>

  return <>
    <RxOrderFormPage key={dealerId} salesDealerId={Number(dealerId)} dealerSlot={picker} />
    <ConfirmDialog open={pending !== null} title={t('sales.changeDealerTitle')} tone="danger" message={t('sales.changeDealer')}
      confirmLabel={t('sales.changeDealerConfirm')} cancelLabel={t('form.actions.keepEditing')}
      onConfirm={() => { setDealerId(pending!); setPending(null) }} onClose={() => setPending(null)} />
  </>
}
