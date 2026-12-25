import { Alert, Button, Tabs } from '@heroui/react'
import { useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, useLocation, useNavigate, useParams, useSearchParams } from 'react-router'
import { DetailGroup, DetailGroups, DetailRow, DetailRows } from '@/components/common/DetailGroups'
import { EmptyState } from '@/components/common/EmptyState'
import { PageHeader } from '@/components/common/PageHeader'
import { Section } from '@/components/common/Section'
import { StatusBadge, type StatusTone } from '@/components/common/StatusBadge'
import { isFreeWarrantyOrder } from '@/constants/orderCode'
import { EDITABLE_RETURNED_STATUS, RECALL_ALLOWED_STATUSES, canEntrantHandleReturned } from '@/constants/orderRules'
import { hasRole, isDealerAccount } from '@/constants/permissions'
import { ROUTES } from '@/constants/routes'
import { useAuth } from '@/hooks/useAuth'
import type { ItemDeliveryState, LensCatalogItem, OrderDeliveryResponse, OrderEye, RecallRequestStatus, RxOrderResponse } from '@/types/order'
import { formatCurrency, formatDate, formatDateTime } from '@/utils/format'
import { OrderChangedFields } from '../components/OrderChangedFields'
import { OrderStatusBadge } from '../components/OrderStatusBadge'
import { RecallRequestDialog } from '../components/RecallRequestDialog'
import { WithdrawOrderDialog } from '../components/WithdrawOrderDialog'
import { useLensCatalog } from '../hooks/useOrderForm'
import { useOrder, useDeliveryPhotoUrls, useOrderPhotoUrls } from '../hooks/useOrders'
import { DateTime } from '@/components/common/DateTime'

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
 * `renderExtra` lets a role add sections from another domain under the order; `renderTabs` adds tabs beside "Order detail"
 * (Warranty, UC-SL-11/16, user 08/12).
 * CS (UC-CS-10, 15/11): no price at all (UC-CS-09 / GBR-CM-25); the Lab Leader's Cannot produce record, Waiting blank
 * date, rejection, JOB numbers and delivery state of each pair, status history. `renderActions` adds the actions of the
 * role in the header (CS: Received / Return / Reject / On delivering…), `renderDeliveryAction` one action per delivery.
 */
export function OrderDetailPage({ renderExtra, renderTabs, renderActions, renderDeliveryAction, renderItemExtra, renderSummaryExtra }: {
  renderExtra?: (order: RxOrderResponse) => ReactNode
  /** Tabs beside "Order detail" on the same screen (user 08/12: Warranty in its own tab); the open tab is kept in ?tab=. */
  renderTabs?: (order: RxOrderResponse) => { id: string; label: ReactNode; content: ReactNode }[]
  renderActions?: (order: RxOrderResponse) => ReactNode
  renderDeliveryAction?: (order: RxOrderResponse, delivery: OrderDeliveryResponse) => ReactNode
  /** Extra block at the top of each lens pair (Lab Leader: technical limit check, GBR-LL-06). */
  renderItemExtra?: (order: RxOrderResponse, item: RxOrderResponse['items'][number]) => ReactNode
  /** Extra block under the "Order summary" card (Lab Leader: stage progress once released, UC-LL-02). */
  renderSummaryExtra?: (order: RxOrderResponse) => ReactNode
} = {}) {
  const { t } = useTranslation('orders'); const navigate = useNavigate()
  const { user } = useAuth()
  const dealerAccount = isDealerAccount(user?.roles)
  // Lab Leader (UC-LL-02, user 27/11): the Sales layout without price, dealer, Sales or customer contact (GBR-05).
  const factoryView = hasRole(user?.roles, 'LAB_LEADER')
  const showPrices = !hasRole(user?.roles, 'CS') && !factoryView
  const orderId = Number(useParams().orderId)
  const from = (useLocation().state as { from?: string } | null)?.from
  const { data: order, isLoading, error } = useOrder(orderId)
  const lenses = useLensCatalog().data ?? []
  const [recallOpen, setRecallOpen] = useState(false)
  const [withdrawOpen, setWithdrawOpen] = useState(false)
  const [searchParams, setSearchParams] = useSearchParams()
  const back ={ to: from ?? ROUTES.ORDERS, label: t('detail.back') }

  if (isLoading) return <PageHeader title={t('detail.loading')} back={back} />
  if (error || !order) return <><PageHeader title={t('detail.draftTitle')} back={back} /><EmptyState title={t('detail.notFound')} /></>

  const pendingRecall = order.recallRequests?.some(request => request.status === 'PENDING')
  // Dealer / Branch and the Sales in charge edit a returned order (UC-DE-13) and recall a submitted one (UC-DE-03, GBR-DE-01/02).
  const canEdit = dealerAccount || hasRole(user?.roles, 'SALES')
  const canRecall = canEdit && RECALL_ALLOWED_STATUSES.includes(order.status) && !pendingRecall && !isFreeWarrantyOrder(order)
  const path = (route: string) => generatePath(route, { orderId: String(order.id) })
  const actions = order.status === 'DRAFT'
    ? <Button variant="primary" onPress={() => navigate(`${ROUTES.ORDER_CREATE}?draft=${order.id}`)}>{t('detail.continueDraft')}</Button>
    // A returned "-BH" warranty order is handled by CS (UC-CS-14 step 8.1): no edit or withdraw for the entrant.
    : canEdit && canEntrantHandleReturned(order)
      ? <>
        <Button variant="outline" onPress={() => setWithdrawOpen(true)}>{t('withdraw.action')}</Button>
        <Button variant="primary" onPress={() => navigate(path(ROUTES.ORDER_EDIT_RETURNED))}>{t('detail.editReturned')}</Button>
      </>
      : canRecall ? <Button variant="outline" onPress={() => setRecallOpen(true)}>{t('detail.recall')}</Button> : undefined

  const roleActions = renderActions?.(order)
  const tabs = renderTabs?.(order) ?? []
  const activeTab = tabs.find(tab => tab.id === searchParams.get('tab'))
  const selectTab = (id: string) => setSearchParams(params => {
    const next = new URLSearchParams(params)
    if (id === 'detail') next.delete('tab'); else next.set('tab', id)
    return next
  }, { replace: true, state: from ? { from } : undefined })
  return <>
    <PageHeader title={order.orderCode ? t('detail.title', { code: order.orderCode }) : t('detail.draftTitle')} description={t('detail.description')}
      back={back} actions={roleActions || actions ? <>{actions}{roleActions}</> : undefined}
      meta={<><OrderStatusBadge status={order.status} />{pendingRecall && <StatusBadge tone="warning">{t('recall.pendingLabel')}</StatusBadge>}</>} />
    {canEdit && <WithdrawOrderDialog order={order} open={withdrawOpen} onClose={() => setWithdrawOpen(false)} />}
    <div className="mb-5 grid gap-2 empty:hidden">
      {order.status === EDITABLE_RETURNED_STATUS && <Alert status="warning"><Alert.Indicator /><Alert.Content>
        <Alert.Title>{t(canEntrantHandleReturned(order) ? 'detail.returnedTitle' : 'detail.returnedWarrantyTitle')}</Alert.Title><Alert.Description>{order.returnReason || '-'}</Alert.Description></Alert.Content></Alert>}
      {order.status === 'CANCELLED' && <Alert status="danger"><Alert.Indicator /><Alert.Content>
        <Alert.Title>{t('detail.cancelledTitle')}</Alert.Title><Alert.Description>{order.closeReason || '-'}</Alert.Description></Alert.Content></Alert>}
      {order.holdCredit && <Alert status="warning"><Alert.Indicator /><Alert.Content><Alert.Description>{t('detail.holdCredit')}</Alert.Description></Alert.Content></Alert>}
      {order.holdDiscount && <Alert status="warning"><Alert.Indicator /><Alert.Content><Alert.Description>{t('detail.holdDiscount')}</Alert.Description></Alert.Content></Alert>}
      {/* MSG-CS-05: a change request waits; CS processes it before receiving the order. */}
      {!dealerAccount && order.status === 'PENDING' && pendingRecall && <Alert status="warning"><Alert.Indicator /><Alert.Content><Alert.Description>{t('cs.recallWaiting')}</Alert.Description></Alert.Content></Alert>}
      {order.cannotProduce && order.status === 'RECEIVED' && <Alert status="danger"><Alert.Indicator /><Alert.Content>
        <Alert.Title>{t('cs.cannotProduceTitle')}</Alert.Title>
        <Alert.Description>{order.cannotProduce.reason} · {order.cannotProduce.reportedBy}, <span className="tabular-nums"><DateTime value={order.cannotProduce.reportedAt} /></span></Alert.Description></Alert.Content></Alert>}
      {order.status === 'WAITING_BLANK' && order.expectedBlankDate && <Alert status="accent"><Alert.Indicator /><Alert.Content>
        <Alert.Title>{t('cs.waitingBlankTitle', { date: formatDate(order.expectedBlankDate) })}</Alert.Title>
        {order.waitingBlankNote && <Alert.Description>{order.waitingBlankNote}</Alert.Description>}</Alert.Content></Alert>}
      {order.rejection && <Alert status="danger"><Alert.Indicator /><Alert.Content>
        <Alert.Title>{t('cs.rejectedTitle', { by: order.rejection.by, at: formatDateTime(order.rejection.at) })}</Alert.Title>
        <Alert.Description>{order.rejection.reason}{order.rejection.note ? ` · ${order.rejection.note}` : ''}</Alert.Description></Alert.Content></Alert>}
    </div>
    {tabs.length > 0 && <Tabs className="order-detail-tabs" selectedKey={activeTab?.id ?? 'detail'} onSelectionChange={key => selectTab(String(key))}>
      <Tabs.ListContainer className="mb-5">
        <Tabs.List aria-label={order.orderCode ?? t('detail.tabDetail')}>
          <Tabs.Tab id="detail">{t('detail.tabDetail')}<Tabs.Indicator /></Tabs.Tab>
          {tabs.map(tab => <Tabs.Tab key={tab.id} id={tab.id}>{tab.label}<Tabs.Indicator /></Tabs.Tab>)}
        </Tabs.List>
      </Tabs.ListContainer>
    </Tabs>}
    {activeTab ? <div className="grid min-w-0 gap-5">{activeTab.content}</div> : <>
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
    {/* User 19/11 redesign: the sections follow the 3 steps of the order form (general, lens & R/L, fitting & services), each
        with small titled groups of label / value rows; the summary card on the right keeps status, dates, prices and a jump list. */}
    <div className="rx-layout order-detail">
      <div className="grid min-w-0 gap-5">
        {/* Factory view: no general section, the BE sends no dealer, branch, Sales, customer or address (GBR-CM-05). */}
        {!factoryView && <Section id="detail-general" title={<StepTitle label={t('reference.steps.general')} />}>
          <DetailGroups>
              <DetailGroup title={t('detail.groups.customer')}>
                <DetailRow label={t('form.header.customer')}>{order.customerName}</DetailRow>
                <DetailRow label={t('form.header.phone')} numeric>{order.contactPhone}</DetailRow>
              </DetailGroup>
              <DetailGroup title={t('detail.groups.dealer')}>
                {!dealerAccount && <DetailRow label={t('columns.dealer')}>{order.dealerName} <span className="tabular-nums text-muted-foreground">({order.dealerCode})</span></DetailRow>}
                <DetailRow label={t('form.header.taxCode')} numeric>{order.taxCode || order.dealerTaxCode}</DetailRow>
                <DetailRow label={t('form.header.branch')}>{order.branchName ?? t('list.headOffice')}</DetailRow>
                <DetailRow label={t('form.header.address')}>{order.contactAddress}</DetailRow>
              </DetailGroup>
              <DetailGroup title={t('detail.groups.people')}>
                <DetailRow label={t('form.header.storeStaff')}>{order.storeStaffName}</DetailRow>
                <DetailRow label={t('form.header.sales')}>{order.salesName}</DetailRow>
              </DetailGroup>
            </DetailGroups>
        </Section>}
        {order.items.map((item, index) => <LensSection key={item.id} order={order} item={item} index={index} lenses={lenses} showPrices={showPrices} showLwCode={!dealerAccount && !hasRole(user?.roles, 'SALES')}
          extra={renderItemExtra?.(order, item)} />)}
        <FittingSection order={order} showPrices={showPrices} />
        {/* The Lab Leader receives no deliveries (GET /rx-orders/{id} loads them for the requester and CS only). */}
        {!factoryView && <Deliveries order={order} deliveries={order.deliveries ?? []} renderAction={renderDeliveryAction} />}
        {renderExtra?.(order)}
        {!!order.recallRequests?.length && <RecallRequests order={order} />}
        {/* User 29/11: no status history section on the order detail (it was CS only). */}
      </div>
      <OrderDetailSummary order={order} showPrices={showPrices} showParties={!factoryView} dealerAccount={dealerAccount} extra={renderSummaryExtra?.(order)} />
    </div>
    </>}
    <RecallRequestDialog order={order} open={recallOpen} onClose={() => setRecallOpen(false)} />
  </>
}

/**
 * The lens and fitting sections of the factory view on their own (no price, dealer or Sales data), so Order Setup
 * (UC-LL-01) shows exactly the fields of the Lab Leader's order detail (user 29/11).
 */
export function OrderSpecSections({ order, renderItemExtra }: {
  order: RxOrderResponse
  renderItemExtra?: (item: RxOrderResponse['items'][number]) => ReactNode
}) {
  const lenses = useLensCatalog().data ?? []
  return <div className="order-detail"><div className="grid min-w-0 gap-5">
    {order.items.map((item, index) => <LensSection key={item.id} order={order} item={item} index={index} lenses={lenses} showPrices={false} showLwCode
      extra={renderItemExtra?.(item)} />)}
    <FittingSection order={order} showPrices={false} />
  </div></div>
}

/** Section title in the order of the form steps. User 19/11: no "Bước n" caption; sections and their parts are numbered by CSS
 * counters (reference.css "order-detail": 1., 1.1, 1.2…), so hidden sections never leave a gap. */
function StepTitle({ label, suffix }: { label: string; suffix?: string }) {
  return <>{label}{suffix ? ` · ${suffix}` : ''}</>
}

/**
 * Right card (sticky on wide screens): lens, status, dates, prices (not for CS / Lab Leader), and links to the sections.
 * `showParties` = false hides the dealer and the branch (Lab Leader, GBR-05); `extra` sits under the card.
 */
function OrderDetailSummary({ order, showPrices, showParties, dealerAccount, extra }: {
  order: RxOrderResponse; showPrices: boolean; showParties: boolean; dealerAccount: boolean; extra?: ReactNode
}) {
  const { t } = useTranslation('orders')
  const servicesTotal = order.additionalServices.reduce((sum, service) => sum + (service.lineTotal ?? service.unitPrice ?? 0), 0)
  const links: [string, string][] = [...(showParties ? [['detail-general', t('reference.steps.general')] as [string, string]] : []),
    ['detail-lens-0', t('reference.steps.lens')], ['detail-fitting', t('reference.steps.fitting')],
    ...(showParties ? [['detail-delivery', t('delivery.title')] as [string, string]] : [])]
  return <aside className={`rx-summary order-summary${extra ? ' order-summary--extra' : ''}`} aria-label={t('detail.summaryTitle')}>
    <Section title={t('detail.summaryTitle')}>
      <div className="detail-summary-lens">
        <span className="rx-summary__label">{t('reference.summaryLens')}</span>
        <strong>{order.items.map(item => item.lensName).join(', ') || '-'}</strong>
      </div>
      <dl className="rx-summary__rows">
        <div><dt>{t('detail.status')}</dt><dd><OrderStatusBadge status={order.status} /></dd></div>
        {showParties && !dealerAccount && <div><dt>{t('columns.dealer')}</dt><dd className="detail-wrap">{order.dealerName}</dd></div>}
        {showParties && <div><dt>{t('reference.summaryBranch')}</dt><dd className="detail-wrap">{order.branchName ?? t('list.headOffice')}</dd></div>}
        {/* BE 2175770: the order date is submittedAt (no separate created / sent dates any more). */}
        <div><dt>{t('form.header.orderDate')}</dt><dd><DateTime value={order.submittedAt} /></dd></div>
        <div><dt>{t('form.header.expectedDate')}</dt><dd>{formatDate(order.expectedDate, '-')}</dd></div>
      </dl>
      {showPrices && <>
        <dl className="rx-summary__rows rx-summary__meta">
          {order.items.map((item, index) => <div key={item.id}><dt>{order.items.length > 1 ? `${t('detail.unitPrice')} · ${t('form.item.title', { n: index + 1 })}` : t('detail.unitPrice')}</dt><dd>{formatCurrency(item.unitPrice)}</dd></div>)}
          <div><dt>{t('detail.servicesFee')}</dt><dd>{order.additionalServices.length ? formatCurrency(servicesTotal) : '-'}</dd></div>
        </dl>
        <div className="rx-summary__total"><span>{t('detail.total')}</span><strong className="tabular-nums">{formatCurrency(order.retailTotal)}</strong></div>
        {!dealerAccount && order.total != null && <dl className="rx-summary__rows"><div className="rx-summary__strong"><dt>{t('columns.total')}</dt><dd>{formatCurrency(order.total)}</dd></div></dl>}
      </>}
      <nav className="detail-jump" aria-label={t('detail.jumpTo')}>
        <span className="rx-summary__label">{t('detail.jumpTo')}</span>
        <ul>{links.map(([id, label]) => <li key={id}><a href={`#${id}`} onClick={event => { event.preventDefault(); document.getElementById(id)?.scrollIntoView({ behavior: 'smooth', block: 'start' }) }}>{label}</a></li>)}</ul>
      </nav>
    </Section>
    {extra}
  </aside>
}

/** Step 2 of the form for one lens pair: lens configuration, material, then the R/L and prism tables. */
function LensSection({ order, item, index, lenses, showPrices, showLwCode, extra }: {
  order: RxOrderResponse; item: RxOrderResponse['items'][number]; index: number; lenses: LensCatalogItem[]; showPrices: boolean; showLwCode: boolean; extra?: ReactNode
}) {
  const { t } = useTranslation('orders')
  const lens = lenses.find(entry => entry.id === item.lensId)
  const daisyCode = item.daisyCode ?? lens?.daisyCode ?? null
  const progress = order.itemProgress?.find(entry => entry.itemId === item.id)
  // LW code of the line (decision 14/11): CS / factory accounts only. The BE still sends it to dealers (E2E 28/11), so the FE hides it too.
  const lwCode = showLwCode ? item.lwCode : null
  const many = order.items.length > 1
  // User 19/11: the lens name is the line under the section title (not a heading floating above the first group).
  return <Section id={`detail-lens-${index}`} title={<StepTitle label={t('reference.steps.lens')} suffix={many ? t('form.item.title', { n: index + 1 }) : undefined} />}
    description={item.lensName}
    actions={!showPrices && progress ? <StatusBadge tone={ITEM_DELIVERY_TONE[progress.deliveryState]}>{t(`cs.itemDelivery.${progress.deliveryState}`)}</StatusBadge> : undefined}>
    {extra}
    {(daisyCode || lwCode || (progress && progress.jobs.length > 0)) && <div className="detail-lens">
      {/* Daisy code of the lens: OrderItemResponse.daisyCode (BE develop aaf3f69); the catalog only for an old mock order. */}
      {daisyCode && <span>{t('detail.daisyCode')} <b className="tabular-nums detail-code">{daisyCode}</b></span>}
      {lwCode && <span>{t('detail.lwCode')} <b className="tabular-nums">{lwCode}</b></span>}
      {progress && progress.jobs.length > 0 && <span className="detail-job">{t('cs.jobs')}: {progress.jobs.map(job => `${job.jobNumber} (${job.stageName ?? '-'} · ${t(`cs.jobStatus.${job.status}`, { defaultValue: job.status })})`).join(', ')}</span>}
    </div>}
    {lens && <DetailGroups>
      <DetailGroup title={t('detail.groups.lensConfig')}>
        <DetailRow label={t('detail.product.brand')}>{lens.brand}</DetailRow>
        <DetailRow label={t('detail.product.type')}>{lens.lensTypeName}</DetailRow>
        <DetailRow label={t('detail.product.design')}>{lens.designName}</DetailRow>
        <DetailRow label={t('form.lens.visualPriorityName')}>{lens.visualPriorityName}</DetailRow>
        <DetailRow label={t('form.lens.corridor')} numeric>{item.corridor}</DetailRow>
      </DetailGroup>
      <DetailGroup title={t('reference.material')}>
        <DetailRow label={t('detail.product.index')} numeric>{lens.refractiveIndexLabel ?? lens.refractiveIndex.toFixed(2)}</DetailRow>
        <DetailRow label={t('detail.product.material')}>{lens.materialName}</DetailRow>
        <DetailRow label={t('detail.product.color')}>{lens.colorName}</DetailRow>
        <DetailRow label={t('detail.product.feature')}>{lens.polarxName}</DetailRow>
        <DetailRow label={t('detail.product.coating')}>{lens.coatingName}</DetailRow>
      </DetailGroup>
    </DetailGroups>}
    <h3 className="detail-subtitle">{t('form.eye.title')}</h3>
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
    <h3 className="detail-subtitle">{t('form.eye.prismTitle')}</h3>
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
  </Section>
}

/** Step 3 of the form: frame and fitting, tint (per pair), additional services, photos and the special note. */
function FittingSection({ order, showPrices }: { order: RxOrderResponse; showPrices: boolean }) {
  const { t } = useTranslation('orders')
  const many = order.items.length > 1
  return <Section id="detail-fitting" title={<StepTitle label={t('reference.steps.fitting')} />}>
    {order.items.map((item, index) => <div key={item.id} className="detail-block">
      {many && <h3 className="detail-subtitle">{t('form.item.title', { n: index + 1 })}</h3>}
      <DetailGroups>
        <DetailGroup title={t('detail.groups.frame')}>
          <DetailRow label={t('form.frame.frameType')}>{item.frame?.frameType ? t(`form.frameTypes.${item.frame.frameType}`) : null}</DetailRow>
          <DetailRow label={t('form.frame.lensShape')}>{item.frame?.lensShape ? t(`form.shapes.${item.frame.lensShape}`, { defaultValue: item.frame.lensShape }) : null}</DetailRow>
          {FITTING_FIELDS.map(key => <DetailRow key={key} label={t(`form.frame.${key}`)} numeric>{item.frame?.[key]}</DetailRow>)}
        </DetailGroup>
        <DetailGroup title={t('form.tint.title')}>
          <DetailRow label={t('form.tint.type')}>{item.tint?.type ? t(`form.tint.types.${item.tint.type}`) : t('form.tint.none')}</DetailRow>
          <DetailRow label={t('form.tint.color')}>{item.tint?.color}</DetailRow>
          <DetailRow label={t('form.tint.density')} numeric>{item.tint?.density}</DetailRow>
        </DetailGroup>
      </DetailGroups>
      <div className="mt-4 overflow-x-auto">
        <table className="power-table rx-eye-table">
          <thead><tr>{FRAME_TABLE_FIELDS.map(key => <th key={key} scope="col">{t(`form.frame.${key}`)}</th>)}</tr></thead>
          <tbody><tr>{FRAME_TABLE_FIELDS.map(key => <td key={key} className="tabular-nums">{show(item.frame?.[key])}</td>)}</tr></tbody>
        </table>
      </div>
    </div>)}
    <h3 className="detail-subtitle">{t('detail.services')}</h3>
    {order.additionalServices.length
      ? <ul className="detail-services">{order.additionalServices.map(service => <li key={service.additionalServiceId}>
        <span>{t(`reference.serviceNames.${service.serviceCode}`, { defaultValue: service.serviceName })}{service.quantity && service.quantity > 1 ? ` × ${service.quantity}` : ''}</span>
        {showPrices && <span className="tabular-nums">{formatCurrency(service.lineTotal ?? service.unitPrice)}</span>}</li>)}</ul>
      : <p className="text-muted-foreground">{t('detail.noServices')}</p>}
    {(order.mirrorColor || order.serviceCode) && <dl className="detail-rows detail-rows--inline">
      {order.mirrorColor && <DetailRow label={t('form.services.mirrorColor')}>{order.mirrorColor}</DetailRow>}
      {order.serviceCode && <DetailRow label={t('form.services.daisyCode')} numeric>{order.serviceCode}</DetailRow>}
    </dl>}
    <h3 className="detail-subtitle">{t('form.photos.title')}</h3>
    {order.photoNames.length > 0 ? <OrderPhotos order={order} /> : <p className="text-muted-foreground">{t('detail.noPhotos')}</p>}
    <h3 className="detail-subtitle">{t('reference.notes')}</h3>
    <p className="whitespace-pre-line">{order.note || <span className="text-muted-foreground">{t('detail.noNote')}</span>}</p>
  </Section>
}

/** Delivery section (UC-DE-02 step 3, flow 3.2 "Not delivered yet"): code, method, carrier, delivered at, proof, fail reason. */
function Deliveries({ order, deliveries, renderAction }: {
  order: RxOrderResponse; deliveries: OrderDeliveryResponse[]; renderAction?: (order: RxOrderResponse, delivery: OrderDeliveryResponse) => ReactNode
}) {
  const { t } = useTranslation('orders')
  // One pair per order (user 19/11): the lens name; the pair number only on an older order with several.
  const pair = (itemId: number) => order.items.length > 1 ? t('form.item.title', { n: order.items.findIndex(item => item.id === itemId) + 1 }) : order.items.find(item => item.id === itemId)?.lensName ?? '-'
  return <Section id="detail-delivery" title={t('delivery.title')}>
    {deliveries.length === 0 ? <p className="text-muted-foreground">{t('delivery.none')}</p>
      : <div className="grid gap-6 detail-blocks">{deliveries.map(delivery => <div key={delivery.deliveryCode} className="grid gap-3"><DetailRows>
        <DetailRow label={t('delivery.code')}><span className="tabular-nums">{delivery.deliveryCode}</span></DetailRow>
        <DetailRow label={t('delivery.status')}><StatusBadge tone={DELIVERY_TONE[delivery.status]}>{t(`delivery.statuses.${delivery.status}`)}</StatusBadge></DetailRow>
        <DetailRow label={t('delivery.method')}>{t(`delivery.methods.${delivery.method}`)}{delivery.carrier ? `: ${delivery.carrier}` : delivery.salesName ? `: ${delivery.salesName}` : ''}</DetailRow>
        <DetailRow label={t('delivery.tracking')}><span className="tabular-nums">{delivery.trackingCode ?? '-'}</span></DetailRow>
        <DetailRow label={t('delivery.deliveredAt')}><span className="tabular-nums"><DateTime value={delivery.deliveredAt} /></span></DetailRow>
        {/* Proof photos with an id open below in their own block; names only (mock / older data) stay a text value here. */}
        {!delivery.proofPhotos?.length && <DetailRow label={t('delivery.proof')}>{delivery.proofImageNames?.length ? delivery.proofImageNames.join(', ') : delivery.proofImageName ?? '-'}</DetailRow>}
        {!!delivery.itemIds?.length && <DetailRow label={t('cs.dispatch.pairs')}>{delivery.itemIds.map(pair).join(', ')}</DetailRow>}
        {delivery.dispatchedAt && <DetailRow label={t('cs.dispatch.sentAt')}>{delivery.dispatchedBy} · <span className="tabular-nums"><DateTime value={delivery.dispatchedAt} /></span></DetailRow>}
        {delivery.failReason && <DetailRow label={t('delivery.failReason')}>{delivery.failReason}</DetailRow>}
      </DetailRows>
      {!!delivery.proofPhotos?.length && delivery.id != null && <DetailRows><DetailRow label={t('delivery.proof')}><DeliveryPhotos orderId={order.id} deliveryId={delivery.id} photos={delivery.proofPhotos} /></DetailRow></DetailRows>}
      {renderAction?.(order, delivery)}</div>)}</div>}
  </Section>
}

/** Proof photos of a delivery (BE GET /rx-orders/{id}/deliveries/{deliveryId}/photos/{photoId}): thumbnails that open full size. */
function DeliveryPhotos({ orderId, deliveryId, photos }: { orderId: number; deliveryId: number; photos: { id: number; fileName: string }[] }) {
  const urls = useDeliveryPhotoUrls(orderId, deliveryId, photos)
  return <div className="flex flex-wrap gap-3">{photos.map(photo => <figure key={photo.id} className="order-photo">
    {urls[photo.fileName] ? <a href={urls[photo.fileName]} target="_blank" rel="noreferrer"><img src={urls[photo.fileName]} alt={photo.fileName} /></a> : <span className="order-photo__name">{photo.fileName}</span>}
    <figcaption>{photo.fileName}</figcaption>
  </figure>)}</div>
}

/** Recall requests (UC-DE-03): status, who and when, reason, CS decision note. */
function RecallRequests({ order }: { order: RxOrderResponse }) {
  const { t } = useTranslation('orders')
  return <Section title={t('recall.listTitle')}>
    <div className="grid gap-5">{order.recallRequests!.map(request => <div key={request.id} className="grid gap-2">
      <div className="flex flex-wrap items-center gap-3"><StatusBadge tone={RECALL_TONE[request.status]}>{t(`recall.statuses.${request.status}`)}</StatusBadge>
        {/* The Lab Leader and QC receive no requester name (GBR-CM-05): the date only. */}
        <span className="text-muted-foreground">{request.requestedBy ? t('recall.by', { name: request.requestedBy, date: formatDateTime(request.requestedAt) }) : formatDateTime(request.requestedAt)}</span></div>
      <p><span className="text-muted-foreground">{t('recall.reason')}: </span>{request.reason}</p>
      {request.decisionNote && <p><span className="text-muted-foreground">{t('recall.decisionNote')}: </span>{request.decisionNote}</p>}
    </div>)}</div>
  </Section>
}

/** Product photos of the order (UC-DE-02): thumbnails read through the API (token), the file name under each; a photo kept
 * by name only (mock of an older draft) shows its name. */
function OrderPhotos({ order }: { order: RxOrderResponse }) {
  const urls = useOrderPhotoUrls(order.id, order.photos)
  return <div className="flex flex-wrap gap-3">{order.photoNames.map(name => <figure key={name} className="order-photo">
      {urls[name] ? <a href={urls[name]} target="_blank" rel="noreferrer"><img src={urls[name]} alt={name} /></a> : <span className="order-photo__name">{name}</span>}
      <figcaption>{name}</figcaption>
    </figure>)}</div>
}
