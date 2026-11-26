import { Button } from '@heroui/react'
import { useQueries } from '@tanstack/react-query'
import { Printer } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { useSearchParams } from 'react-router'
import { EmptyState } from '@/components/common/EmptyState'
import { PageHeader } from '@/components/common/PageHeader'
import { hasRole } from '@/constants/permissions'
import { QUERY_KEYS } from '@/constants/queryKeys'
import { ROUTES } from '@/constants/routes'
import { useAuth } from '@/hooks/useAuth'
import { useGoBack } from '@/hooks/useGoBack'
import type { OrderEye, RxOrderResponse } from '@/types/order'
import { formatCurrency, formatDate } from '@/utils/format'
import { orderApi } from '../api/orderApi'

const EYE_COLUMNS = ['sph', 'cyl', 'axis', 'addPower', 'pdFar', 'pdNear', 'base', 'dia', 'prism', 'quantity'] as const
const SIGNED = new Set(['sph', 'cyl', 'addPower'])
const eyeValue = (eye: OrderEye | undefined, key: typeof EYE_COLUMNS[number]) => {
  const value = eye?.[key]
  if (value === null || value === undefined) return '-'
  return typeof value === 'number' && SIGNED.has(key) ? `${value > 0 ? '+' : ''}${value.toFixed(2)}` : String(value)
}

/**
 * Print Order Form (UC-CS-13): one A4 page per order (?ids=1,2,3): header (code, dealer / branch, dates, Sales), each item
 * with R and L in separate rows (GBR-CM-01), services, fitting data, JOB numbers. Prices only for Sales, never for CS
 * (GBR-CM-05 / GBR-CM-25). An order no longer in scope is left out (MSG-CM-24). Print = browser print dialog.
 * PENDING(BE): record the print in the audit log (DR-11).
 */
export function OrderPrintPage() {
  const { t } = useTranslation('orders'); const goBack = useGoBack()
  const { user } = useAuth()
  const showPrices = hasRole(user?.roles, 'SALES')
  const ids = (useSearchParams()[0].get('ids') ?? '').split(',').map(Number).filter(id => id > 0)
  const queries = useQueries({ queries: ids.map(id => ({ queryKey: QUERY_KEYS.orders.detail(id), queryFn: () => orderApi.getOrder(id), retry: false })) })
  const orders = queries.map(query => query.data).filter((order): order is RxOrderResponse => !!order)
  const loading = queries.some(query => query.isLoading)
  const missing = queries.filter(query => query.isError).length

  return <>
    <PageHeader title={t('print.title')} description={t('print.description', { count: orders.length })} back={{ to: ROUTES.ORDERS, label: t('detail.back') }}
      actions={<div className="print-toolbar flex gap-2">
        <Button variant="outline" onPress={() => goBack(ROUTES.ORDERS)}>{t('print.cancel')}</Button>
        <Button variant="primary" isDisabled={!orders.length || loading} onPress={() => window.print()}><Printer size={15} aria-hidden="true" />{t('print.print')}</Button>
      </div>} />
    {missing > 0 && <p className="print-toolbar mb-4 text-sm text-danger" role="alert">{t('print.missing', { count: missing })}</p>}
    {!ids.length && <EmptyState title={t('print.noneSelected')} />}
    {loading && <p className="text-sm text-muted-foreground">{t('detail.loading')}</p>}
    {orders.map(order => <article key={order.id} className="print-sheet">
      <header className="mb-3 flex items-start justify-between gap-4">
        <div><p className="text-xs uppercase tracking-wide">{t('print.formTitle')}</p><h2 className="text-lg font-bold tabular-nums">{order.orderCode}</h2></div>
        <p className="text-right text-xs">{t('print.printedAt', { date: formatDate(new Date()) })}</p>
      </header>
      <table className="mb-3"><tbody>
        <tr><th>{t('columns.dealer')}</th><td>{order.dealerName}{order.branchName ? ` / ${order.branchName}` : ''}</td><th>{t('form.header.sales')}</th><td>{order.salesName ?? '-'}</td></tr>
        <tr><th>{t('form.header.orderDate')}</th><td className="tabular-nums">{formatDate(order.submittedAt, '-')}</td><th>{t('form.header.expectedDate')}</th><td className="tabular-nums">{formatDate(order.expectedDate)}</td></tr>
        <tr><th>{t('form.header.customer')}</th><td>{order.customerName || '-'}</td><th>{t('form.header.storeStaff')}</th><td>{order.storeStaffName || '-'}</td></tr>
      </tbody></table>
      {order.items.map((item, index) => {
        const jobs = order.itemProgress?.find(entry => entry.itemId === item.id)?.jobs.map(job => job.jobNumber).join(', ')
        return <section key={item.id} className="mb-3">
          <p className="mb-1 font-semibold">{order.items.length > 1 ? `${t('form.item.title', { n: index + 1 })}: ` : ''}{item.lensName}{jobs ? ` · JOB ${jobs}` : ''}{showPrices ? ` · ${formatCurrency(item.unitPrice)}` : ''}</p>
          <table><thead><tr><th>{t('form.eye.side')}</th>{EYE_COLUMNS.map(key => <th key={key}>{t(`form.eye.${key}`)}</th>)}</tr></thead>
            <tbody>{(['R', 'L'] as const).map(side => {
              const eye = item.eyes.find(entry => entry.side === side)
              return <tr key={side}><th>{side}</th>{EYE_COLUMNS.map(key => <td key={key} className="tabular-nums">{eyeValue(eye, key)}</td>)}</tr>
            })}</tbody></table>
          {item.frame && <p className="mt-1 text-xs">{t('print.frame')}: A {item.frame.a ?? '-'} · B {item.frame.b ?? '-'} · C {item.frame.c ?? '-'} · D {item.frame.d ?? '-'} · FH R/L {item.frame.fhR ?? '-'} / {item.frame.fhL ?? '-'}</p>}
        </section>
      })}
      <p className="mb-1"><strong>{t('detail.services')}:</strong> {order.additionalServices.map(service => service.serviceName).join(', ') || t('detail.noServices')}</p>
      {showPrices && order.total != null && <p className="mb-1"><strong>{t('columns.total')}:</strong> <span className="tabular-nums">{formatCurrency(order.total)}</span></p>}
      <p><strong>{t('detail.note')}:</strong> {order.note || '-'}</p>
    </article>)}
  </>
}
