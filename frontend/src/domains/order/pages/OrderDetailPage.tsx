import { Alert, Button } from '@heroui/react'
import { useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, useLocation, useNavigate, useParams } from 'react-router'
import { DescriptionItem, DescriptionList } from '@/components/common/DescriptionList'
import { EmptyState } from '@/components/common/EmptyState'
import { PageHeader } from '@/components/common/PageHeader'
import { Section } from '@/components/common/Section'
import { StatusBadge, type StatusTone } from '@/components/common/StatusBadge'
import { EDITABLE_RETURNED_STATUS, RECALL_ALLOWED_STATUSES } from '@/constants/orderRules'
import { hasRole, isDealerAccount } from '@/constants/permissions'
import { ROUTES } from '@/constants/routes'
import { useAuth } from '@/hooks/useAuth'
import type { ItemDeliveryState, LensCatalogItem, OrderDeliveryResponse, OrderEye, RecallRequestStatus, RxOrderResponse } from '@/types/order'
import { formatCurrency, formatDate, formatDateTime } from '@/utils/format'
import { OrderChangedFields } from '../components/OrderChangedFields'
import { OrderStatusBadge } from '../components/OrderStatusBadge'
import { RecallRequestDialog } from '../components/RecallRequestDialog'
import { useLensCatalog } from '../hooks/useOrderForm'
import { useOrder, useOrderPhotoUrls } from '../hooks/useOrders'

/** Values of the R/L table, in the order of the order form (GBR-CM-01: R and L, never OD/OS). */
const EYE_COLUMNS = ['sph', 'cyl', 'axis', 'addPower', 'pdFar', 'pdNear', 'decentration', 'base', 'dia', 'quantity'] as const
const SIGNED = new Set(['sph', 'cyl', 'addPower'])
/** Prism (free text) and the four base directions, the second R/L table of the order form. */
const PRISM_COLUMNS = ['prism', 'prismBaseIn', 'prismBaseOut', 'prismBaseUp', 'prismBaseDown'] as const
/** Frame and fitting as on the order form: tilts and BVD next to frame type / shape, the frame measurements as a one-row table. */
const FITTING_FIELDS = ['pantoscopicTilt', 'zTilt', 'bvd'] as const
const FRAME_TABLE_FIELDS = ['a', 'b', 'c', 'd', 'fhR', 'fhL'] as const
const show = (value: string | number | null | undefined) => value === null || value === undefined || value === '' ? '-' : String(value)
const RECALL_TONE: Record<RecallRequestStatus, StatusTone> = { PENDING: 'warning', APPROVED: 'success', DECLINED: 'danger' }
const DELIVERY_TONE: Record<OrderDeliveryResponse['status'], StatusTone> = { ON_DELIVERING: 'info', SUCCESS: 'success', FAILED: 'danger' }
const ITEM_DELIVERY_TONE: Record<ItemDeliveryState, StatusTone> = { NOT_SENT: 'neutral', SENT: 'info', DELIVERED: 'success', FAILED: 'danger' }

/** SPH / CYL / ADD with their sign and 2 decimals, other values as entered; empty as "-". */
function eyeValue(eye: OrderEye | undefined, key: typeof EYE_COLUMNS[number]): string {
  const value = eye?.[key]
  if (value === null || value === undefined) return '-'
  if (SIGNED.has(key)) return `${value > 0 ? '+' : ''}${value.toFixed(2)}`
  return String(value)
}

/**
 * Order detail (UC-DE-02, read only), opened from a row of the order list. GET /rx-orders/{id} (orderApi.getOrder) with
 * the FE extensions deliveries / returnReason / recallRequests. Order information; lens product of each pair (from the
 * catalog) with the R/L values; services; retail prices only for dealer accounts (GBR-CM-08 / GBR-CM-25); delivery
 * ("Not delivered yet" when none); recall requests (UC-DE-03).
 * Actions: "Edit order" on a returned order (UC-DE-13), "Recall order" before production while none is pending (UC-DE-03).
 * A draft is not shown here: the list opens it in the order form (flow 2.1).
 * Shared by Dealer / Branch and Sales (UC-DE-02 actors). Sales also sees the dealer and the total after discount.
 * `renderExtra` lets a role add sections from another domain (the Warranty section, UC-SL-11/16) under the order.
 * CS (UC-CS-10, 15/11): no price at all (UC-CS-09 / GBR-CM-25); the Lab Leader's Cannot produce record, Waiting blank
 * date, rejection, JOB numbers and delivery state of each pair, status history. `renderActions` adds the actions of the
 * role in the header (CS: Received / Return / Reject / On delivering…), `renderDeliveryAction` one action per delivery.
 */
export function OrderDetailPage({ renderExtra, renderActions, renderDeliveryAction }: {
  renderExtra?: (order: RxOrderResponse) => ReactNode
  renderActions?: (order: RxOrderResponse) => ReactNode
  renderDeliveryAction?: (order: RxOrderResponse, delivery: OrderDeliveryResponse) => ReactNode
} = {}) {
  const { t, i18n } = useTranslation('orders'); const navigate = useNavigate()
  const { user } = useAuth()
  const dealerAccount = isDealerAccount(user?.roles)
  const showPrices = !hasRole(user?.roles, 'CS')
  const orderId = Number(useParams().orderId)
  const from = (useLocation().state as { from?: string } | null)?.from
  const { data: order, isLoading, error } = useOrder(orderId)
  const lenses = useLensCatalog().data ?? []
  const [recallOpen, setRecallOpen] = useState(false)
  const back = { to: from ?? ROUTES.ORDERS, label: t('detail.back') }

  if (isLoading) return <PageHeader title={t('detail.loading')} back={back} />
  if (error || !order) return <><PageHeader title={t('detail.draftTitle')} back={back} /><EmptyState title={t('detail.notFound')} /></>

  const pendingRecall = order.recallRequests?.some(request => request.status === 'PENDING')
  // Dealer / Branch and the Sales in charge edit a returned order (UC-DE-13) and recall a submitted one (UC-DE-03, GBR-DE-01/02).
  const canEdit = dealerAccount || hasRole(user?.roles, 'SALES')
  const canRecall = canEdit && RECALL_ALLOWED_STATUSES.includes(order.status) && !pendingRecall
  const path = (route: string) => generatePath(route, { orderId: String(order.id) })
  const actions = order.status === 'DRAFT'
    ? <Button variant="primary" onPress={() => navigate(`${ROUTES.ORDER_CREATE}?draft=${order.id}`)}>{t('detail.continueDraft')}</Button>
    : canEdit && order.status === EDITABLE_RETURNED_STATUS
      ? <Button variant="primary" onPress={() => navigate(path(ROUTES.ORDER_EDIT_RETURNED))}>{t('detail.editReturned')}</Button>
      : canRecall ? <Button variant="outline" onPress={() => setRecallOpen(true)}>{t('detail.recall')}</Button> : undefined

  const roleActions = renderActions?.(order)
  // "CHANGE_REJECTED: reason" → label + reason; other notes (reasons, delivery codes) as written.
  const historyNote = (note: string) => {
    const [key, ...rest] = note.split(': ')
    return i18n.exists(`orders:cs.historyNotes.${key}`) ? [t(`cs.historyNotes.${key}`), ...rest].join(': ') : note
  }
  return <>
    <PageHeader title={order.orderCode ? t('detail.title', { code: order.orderCode }) : t('detail.draftTitle')} description={t('detail.description')}
      back={back} actions={roleActions || actions ? <>{actions}{roleActions}</> : undefined}
      meta={<><OrderStatusBadge status={order.status} />{pendingRecall && <StatusBadge tone="warning">{t('recall.pendingLabel')}</StatusBadge>}</>} />
    <div className="mb-5 grid gap-2 empty:hidden">
      {order.status === EDITABLE_RETURNED_STATUS && <Alert status="warning"><Alert.Indicator /><Alert.Content>
        <Alert.Title>{t('detail.returnedTitle')}</Alert.Title><Alert.Description>{order.returnReason || '-'}</Alert.Description></Alert.Content></Alert>}
      {order.holdCredit && <Alert status="warning"><Alert.Indicator /><Alert.Content><Alert.Description>{t('detail.holdCredit')}</Alert.Description></Alert.Content></Alert>}
      {order.holdDiscount && <Alert status="warning"><Alert.Indicator /><Alert.Content><Alert.Description>{t('detail.holdDiscount')}</Alert.Description></Alert.Content></Alert>}
      {/* MSG-CS-05: a change request waits; CS processes it before receiving the order. */}
      {!dealerAccount && order.status === 'PENDING' && pendingRecall && <Alert status="warning"><Alert.Indicator /><Alert.Content><Alert.Description>{t('cs.recallWaiting')}</Alert.Description></Alert.Content></Alert>}
      {order.cannotProduce && order.status === 'RECEIVED' && <Alert status="danger"><Alert.Indicator /><Alert.Content>
        <Alert.Title>{t('cs.cannotProduceTitle')}</Alert.Title>
        <Alert.Description>{order.cannotProduce.reason} · {order.cannotProduce.reportedBy}, <span className="tabular-nums">{formatDateTime(order.cannotProduce.reportedAt)}</span></Alert.Description></Alert.Content></Alert>}
      {order.status === 'WAITING_BLANK' && order.expectedBlankDate && <Alert status="accent"><Alert.Indicator /><Alert.Content>
        <Alert.Title>{t('cs.waitingBlankTitle', { date: formatDate(order.expectedBlankDate) })}</Alert.Title>
        {order.waitingBlankNote && <Alert.Description>{order.waitingBlankNote}</Alert.Description>}</Alert.Content></Alert>}
      {order.rejection && <Alert status="danger"><Alert.Indicator /><Alert.Content>
        <Alert.Title>{t('cs.rejectedTitle', { by: order.rejection.by, at: formatDateTime(order.rejection.at) })}</Alert.Title>
        <Alert.Description>{order.rejection.reason}{order.rejection.note ? ` · ${order.rejection.note}` : ''}</Alert.Description></Alert.Content></Alert>}
    </div>
    {/* UC-DE-13 (nhóm chốt 13/11): CS / Lab review a resubmitted order with the previous return reason and the fields edited since. */}
    {!dealerAccount && order.status !== EDITABLE_RETURNED_STATUS && order.lastResubmission && <Section title={t('changed.afterResubmit')} description={t('changed.afterResubmitHint')}>
      <div className="grid gap-4">
        {order.returnInfo && <div className="grid gap-1 text-sm">
          <span className="font-medium">{t('changed.previousReason')}</span>
          <p className="whitespace-pre-line">{order.returnInfo.reason}</p>
          <p className="text-xs text-muted-foreground">{t(`changed.source.${order.returnInfo.source}`)} · {t('changed.returnedBy', { by: order.returnInfo.by, at: formatDateTime(order.returnInfo.at) })}
            {' · '}{t('changed.resubmittedBy', { by: order.lastResubmission.by, at: formatDateTime(order.lastResubmission.at) })}</p>
        </div>}
        <OrderChangedFields rows={order.lastResubmission.changedFields} emptyText={t('changed.noChanges')} />
      </div>
    </Section>}
    <Section title={t('detail.general')}>
      <DescriptionList columns={4} className="description-list--lg">
        {!dealerAccount && <DescriptionItem label={t('columns.dealer')}>{order.dealerName}<span className="block tabular-nums text-muted-foreground">{order.dealerCode}</span></DescriptionItem>}
        <DescriptionItem label={t('form.header.customer')}>{order.customerName || '-'}</DescriptionItem>
        <DescriptionItem label={t('form.header.branch')}>{order.branchName ?? t('list.headOffice')}</DescriptionItem>
        <DescriptionItem label={t('form.header.address')}>{order.contactAddress || '-'}</DescriptionItem>
        <DescriptionItem label={t('form.header.phone')}>{order.contactPhone || '-'}</DescriptionItem>
        <DescriptionItem label={t('form.header.taxCode')}><span className="tabular-nums">{order.taxCode || order.dealerTaxCode || '-'}</span></DescriptionItem>
        <DescriptionItem label={t('form.header.storeStaff')}>{order.storeStaffName || '-'}</DescriptionItem>
        <DescriptionItem label={t('form.header.sales')}>{order.salesName ?? '-'}</DescriptionItem>
        <DescriptionItem label={t('form.header.orderDate')}><span className="tabular-nums">{formatDate(order.createdAt)}</span></DescriptionItem>
        <DescriptionItem label={t('detail.submittedAt')}><span className="tabular-nums">{formatDate(order.submittedAt, '-')}</span></DescriptionItem>
        <DescriptionItem label={t('form.header.expectedDate')}><span className="tabular-nums">{formatDate(order.expectedDate, '-')}</span></DescriptionItem>
        {showPrices && <DescriptionItem label={t('detail.total')}><strong className="tabular-nums text-foreground">{formatCurrency(order.retailTotal)}</strong></DescriptionItem>}
        {showPrices && !dealerAccount && order.total != null && <DescriptionItem label={t('columns.total')}><strong className="tabular-nums text-foreground">{formatCurrency(order.total)}</strong></DescriptionItem>}
      </DescriptionList>
    </Section>
    <OrderItems order={order} lenses={lenses} showPrices={showPrices} />
    <Section title={t('detail.services')}>
      {order.additionalServices.length
        ? <ul className="grid gap-2">{order.additionalServices.map(service => <li key={service.additionalServiceId} className="flex justify-between gap-4">
          <span>{t(`reference.serviceNames.${service.serviceCode}`, { defaultValue: service.serviceName })}{service.quantity && service.quantity > 1 ? ` × ${service.quantity}` : ''}</span>
          {showPrices && <span className="tabular-nums">{formatCurrency(service.lineTotal ?? service.unitPrice)}</span>}</li>)}</ul>
        : <p className="text-muted-foreground">{t('detail.noServices')}</p>}
      {(order.mirrorColor || order.serviceCode) && <DescriptionList columns={4} className="description-list--lg mt-5">
        {order.mirrorColor && <DescriptionItem label={t('form.services.mirrorColor')}>{order.mirrorColor}</DescriptionItem>}
        {order.serviceCode && <DescriptionItem label={t('form.services.daisyCode')}><span className="tabular-nums">{order.serviceCode}</span></DescriptionItem>}
      </DescriptionList>}
    </Section>
    <Deliveries order={order} deliveries={order.deliveries ?? []} renderAction={renderDeliveryAction} />
    {renderExtra?.(order)}
    {!!order.recallRequests?.length && <RecallRequests order={order} />}
    <RecallRequestDialog order={order} open={recallOpen} onClose={() => setRecallOpen(false)} />
    <Section title={t('detail.note')}><p className="whitespace-pre-line">{order.note || t('detail.noNote')}</p>
      {order.photoNames.length > 0 && <OrderPhotos order={order} />}</Section>
    {!!order.history?.length && <Section title={t('cs.history')}>
      <ol className="grid gap-2">{[...order.history].reverse().map((entry, index) => <li key={index} className="flex flex-wrap items-center gap-x-3 gap-y-1 text-sm">
        <OrderStatusBadge status={entry.status} /><span>{entry.by}</span><span className="tabular-nums text-muted-foreground">{formatDateTime(entry.at)}</span>
        {entry.note && <span className="text-muted-foreground">{historyNote(entry.note)}</span>}</li>)}</ol>
    </Section>}
  </>
}

/** One block per lens pair: product attributes (catalog), unit price, then R and L values as a table. */
function OrderItems({ order, lenses, showPrices }: { order: RxOrderResponse; lenses: LensCatalogItem[]; showPrices: boolean }) {
  const { t } = useTranslation('orders')
  return <>{order.items.map((item, index) => {
    const lens = lenses.find(entry => entry.id === item.lensId)
    const progress = order.itemProgress?.find(entry => entry.itemId === item.id)
    return <Section key={item.id} title={`${t('form.item.title', { n: index + 1 })}: ${item.lensName}`}
      actions={showPrices ? <span className="text-muted-foreground">{t('detail.unitPrice')} <strong className="tabular-nums text-foreground">{formatCurrency(item.unitPrice)}</strong></span>
        : progress ? <StatusBadge tone={ITEM_DELIVERY_TONE[progress.deliveryState]}>{t(`cs.itemDelivery.${progress.deliveryState}`)}</StatusBadge> : undefined}>
      {progress && progress.jobs.length > 0 && <p className="mb-4 text-sm"><span className="text-muted-foreground">{t('cs.jobs')}: </span>
        {progress.jobs.map(job => `${job.jobNumber} (${job.stageName ?? '-'} · ${t(`cs.jobStatus.${job.status}`, { defaultValue: job.status })})`).join(', ')}</p>}
      {lens && <DescriptionList columns={4} className="description-list--lg mb-5">
        <DescriptionItem label={t('detail.product.brand')}>{lens.brand}</DescriptionItem>
        <DescriptionItem label={t('detail.product.type')}>{lens.lensTypeName}</DescriptionItem>
        <DescriptionItem label={t('detail.product.design')}>{lens.designName}</DescriptionItem>
        <DescriptionItem label={t('form.lens.visualPriorityName')}>{lens.visualPriorityName || '-'}</DescriptionItem>
        {item.corridor && <DescriptionItem label={t('form.lens.corridor')}>{item.corridor}</DescriptionItem>}
        <DescriptionItem label={t('detail.product.index')}>{lens.refractiveIndexLabel ?? lens.refractiveIndex.toFixed(2)}</DescriptionItem>
        <DescriptionItem label={t('detail.product.material')}>{lens.materialName}</DescriptionItem>
        <DescriptionItem label={t('detail.product.color')}>{lens.colorName ?? '-'}</DescriptionItem>
        <DescriptionItem label={t('detail.product.feature')}>{lens.polarxName ?? '-'}</DescriptionItem>
        <DescriptionItem label={t('detail.product.coating')}>{lens.coatingName}</DescriptionItem>
      </DescriptionList>}
      {/* LW code of the line (decision 14/11): only CS / factory accounts receive it. */}
      {item.lwCode && <p className="mb-2 text-sm text-muted-foreground">{t('detail.lwCode')} <strong className="font-semibold tabular-nums text-foreground">{item.lwCode}</strong></p>}
      <div className="overflow-x-auto">
        <table className="power-table rx-eye-table">
          <thead><tr><th scope="col">{t('form.eye.side')}</th>{EYE_COLUMNS.map(key => <th key={key} scope="col">{t(`form.eye.${key}`)}</th>)}</tr></thead>
          <tbody>{(['R', 'L'] as const).map(side => {
            const eye = item.eyes.find(entry => entry.side === side)
            return <tr key={side}><th scope="row" aria-label={side === 'R' ? t('reference.eyeR') : t('reference.eyeL')}>{side}</th>
              {EYE_COLUMNS.map(key => <td key={key} className="tabular-nums">{eyeValue(eye, key)}</td>)}</tr>
          })}</tbody>
        </table>
      </div>
      <h3 className="mb-3 mt-6">{t('form.eye.prismTitle')}</h3>
      <div className="overflow-x-auto">
        <table className="power-table rx-eye-table">
          <thead><tr><th scope="col">{t('form.eye.side')}</th>{PRISM_COLUMNS.map(key => <th key={key} scope="col">{t(`form.eye.${key}`)}</th>)}</tr></thead>
          <tbody>{(['R', 'L'] as const).map(side => {
            const eye = item.eyes.find(entry => entry.side === side)
            return <tr key={side}><th scope="row" aria-label={side === 'R' ? t('reference.eyeR') : t('reference.eyeL')}>{side}</th>
              {PRISM_COLUMNS.map(key => <td key={key} className="tabular-nums">{key === 'prism' ? show(eye?.prismText || eye?.prism) : show(eye?.[key])}</td>)}</tr>
          })}</tbody>
        </table>
      </div>
      <h3 className="mb-3 mt-6">{t('reference.fitting')}</h3>
      <DescriptionList columns={4} className="description-list--lg">
        <DescriptionItem label={t('form.frame.frameType')}>{item.frame?.frameType ? t(`form.frameTypes.${item.frame.frameType}`) : '-'}</DescriptionItem>
        <DescriptionItem label={t('form.frame.lensShape')}>{item.frame?.lensShape ? t(`form.shapes.${item.frame.lensShape}`, { defaultValue: item.frame.lensShape }) : '-'}</DescriptionItem>
        {FITTING_FIELDS.map(key => <DescriptionItem key={key} label={t(`form.frame.${key}`)}><span className="tabular-nums">{show(item.frame?.[key])}</span></DescriptionItem>)}
      </DescriptionList>
      <div className="mt-5 overflow-x-auto">
        <table className="power-table rx-eye-table">
          <thead><tr>{FRAME_TABLE_FIELDS.map(key => <th key={key} scope="col">{t(`form.frame.${key}`)}</th>)}</tr></thead>
          <tbody><tr>{FRAME_TABLE_FIELDS.map(key => <td key={key} className="tabular-nums">{show(item.frame?.[key])}</td>)}</tr></tbody>
        </table>
      </div>
      <h3 className="mb-3 mt-6">{t('form.tint.title')}</h3>
      <DescriptionList columns={4} className="description-list--lg">
        <DescriptionItem label={t('form.tint.type')}>{item.tint?.type ? t(`form.tint.types.${item.tint.type}`) : t('form.tint.none')}</DescriptionItem>
        <DescriptionItem label={t('form.tint.color')}>{show(item.tint?.color)}</DescriptionItem>
        <DescriptionItem label={t('form.tint.density')}><span className="tabular-nums">{show(item.tint?.density)}</span></DescriptionItem>
      </DescriptionList>
    </Section>
  })}</>
}

/** Delivery section (UC-DE-02 step 3, flow 3.2 "Not delivered yet"): code, method, carrier, delivered at, proof, fail reason. */
function Deliveries({ order, deliveries, renderAction }: {
  order: RxOrderResponse; deliveries: OrderDeliveryResponse[]; renderAction?: (order: RxOrderResponse, delivery: OrderDeliveryResponse) => ReactNode
}) {
  const { t } = useTranslation('orders')
  const pair = (itemId: number) => t('form.item.title', { n: order.items.findIndex(item => item.id === itemId) + 1 })
  return <Section title={t('delivery.title')}>
    {deliveries.length === 0 ? <p className="text-muted-foreground">{t('delivery.none')}</p>
      : <div className="grid gap-6">{deliveries.map(delivery => <div key={delivery.deliveryCode} className="grid gap-3"><DescriptionList columns={4} className="description-list--lg">
        <DescriptionItem label={t('delivery.code')}><span className="tabular-nums">{delivery.deliveryCode}</span></DescriptionItem>
        <DescriptionItem label={t('delivery.status')}><StatusBadge tone={DELIVERY_TONE[delivery.status]}>{t(`delivery.statuses.${delivery.status}`)}</StatusBadge></DescriptionItem>
        <DescriptionItem label={t('delivery.method')}>{t(`delivery.methods.${delivery.method}`)}{delivery.carrier ? `: ${delivery.carrier}` : delivery.salesName ? `: ${delivery.salesName}` : ''}</DescriptionItem>
        <DescriptionItem label={t('delivery.tracking')}><span className="tabular-nums">{delivery.trackingCode ?? '-'}</span></DescriptionItem>
        <DescriptionItem label={t('delivery.deliveredAt')}><span className="tabular-nums">{formatDateTime(delivery.deliveredAt)}</span></DescriptionItem>
        <DescriptionItem label={t('delivery.proof')}>{delivery.proofImageNames?.length ? delivery.proofImageNames.join(', ') : delivery.proofImageName ?? '-'}</DescriptionItem>
        {!!delivery.itemIds?.length && <DescriptionItem label={t('cs.dispatch.pairs')}>{delivery.itemIds.map(pair).join(', ')}</DescriptionItem>}
        {delivery.dispatchedAt && <DescriptionItem label={t('cs.dispatch.sentAt')}>{delivery.dispatchedBy} · <span className="tabular-nums">{formatDateTime(delivery.dispatchedAt)}</span></DescriptionItem>}
        {delivery.failReason && <DescriptionItem label={t('delivery.failReason')} wide>{delivery.failReason}</DescriptionItem>}
      </DescriptionList>{renderAction?.(order, delivery)}</div>)}</div>}
  </Section>
}

/** Recall requests (UC-DE-03): status, who and when, reason, CS decision note. */
function RecallRequests({ order }: { order: RxOrderResponse }) {
  const { t } = useTranslation('orders')
  return <Section title={t('recall.listTitle')}>
    <div className="grid gap-5">{order.recallRequests!.map(request => <div key={request.id} className="grid gap-2">
      <div className="flex flex-wrap items-center gap-3"><StatusBadge tone={RECALL_TONE[request.status]}>{t(`recall.statuses.${request.status}`)}</StatusBadge>
        <span className="text-muted-foreground">{t('recall.by', { name: request.requestedBy, date: formatDateTime(request.requestedAt) })}</span></div>
      <p><span className="text-muted-foreground">{t('recall.reason')}: </span>{request.reason}</p>
      {request.decisionNote && <p><span className="text-muted-foreground">{t('recall.decisionNote')}: </span>{request.decisionNote}</p>}
    </div>)}</div>
  </Section>
}

/** Product photos of the order (UC-DE-02): thumbnails read through the API (token), the file name under each; a photo kept
 * by name only (mock of an older draft) shows its name. */
function OrderPhotos({ order }: { order: RxOrderResponse }) {
  const { t } = useTranslation('orders')
  const urls = useOrderPhotoUrls(order.id, order.photos)
  return <div className="mt-4 grid gap-2">
    <span className="text-sm font-semibold">{t('detail.photos')}</span>
    <div className="flex flex-wrap gap-3">{order.photoNames.map(name => <figure key={name} className="order-photo">
      {urls[name] ? <a href={urls[name]} target="_blank" rel="noreferrer"><img src={urls[name]} alt={name} /></a> : <span className="order-photo__name">{name}</span>}
      <figcaption>{name}</figcaption>
    </figure>)}</div>
  </div>
}
