import { Alert } from '@heroui/react'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, Link, useParams } from 'react-router'
import { DescriptionItem, DescriptionList } from '@/components/common/DescriptionList'
import { EmptyState } from '@/components/common/EmptyState'
import { PageHeader } from '@/components/common/PageHeader'
import { Section } from '@/components/common/Section'
import { ROUTES } from '@/constants/routes'
import type { CreditRequestResponse, DiscountRequestResponse } from '@/types/finance'
import { formatCurrency, formatDateTime, formatPercent } from '@/utils/format'
import { ApprovalStatusBadge } from '@/domains/finance/components/FinanceStatusBadges'
import { useCreditRequest, useDiscountRequest } from '@/domains/finance/hooks/useApprovalRequests'

type Base = CreditRequestResponse | DiscountRequestResponse

/** Credit request detail (UC-SL-13): raise tier = requested tier, reason, snapshot; release held order = order and hold reasons. */
export function CreditRequestDetailPage() {
  const { t } = useTranslation('finance')
  const query = useCreditRequest(Number(useParams().requestId))
  return <RequestLayout query={query} render={row => <>
    <Section title={t('requests.snapshot')} description={t('requests.snapshotNote')}>
      <DescriptionList columns={4}>
        {/* PENDING(minhpd): snapshot now has open orders and credit used (file 00 §6); the tier is a label only. */}
        {row.snapshot.tierCode && <DescriptionItem label={t('tier.current')}>{t('tier.value', { tier: row.snapshot.tierCode })}</DescriptionItem>}
        <DescriptionItem label={t('create.creditLimit')}><span className="tabular-nums">{formatCurrency(row.snapshot.creditLimit)}</span></DescriptionItem>
        <DescriptionItem label={t('create.currentDebt')}><span className="tabular-nums">{formatCurrency(row.snapshot.currentDebt)}</span></DescriptionItem>
        <DescriptionItem label={t('tier.available')}><span className="tabular-nums">{formatCurrency(row.snapshot.availableCredit)}</span></DescriptionItem>
      </DescriptionList>
    </Section>
    <Section title={t('requests.requested')}>
      <DescriptionList columns={3}>
        {/* PENDING(minhpd): "raise credit limit" asks for a limit; the tier stays a label while UC-SL-12 has tiers. */}
        {row.requestedLimit != null && <>
          {row.requestedTierCode && <DescriptionItem label={t('tier.newTier')}>{t('tier.value', { tier: row.requestedTierCode })}</DescriptionItem>}
          <DescriptionItem label={t('tier.newLimit')}><span className="font-semibold tabular-nums text-foreground">{formatCurrency(row.requestedLimit)}</span></DescriptionItem>
        </>}
        {row.heldOrder && <>
          <DescriptionItem label={t('requests.order')}><OrderLink id={row.heldOrder.orderId} code={row.heldOrder.orderCode} /></DescriptionItem>
          <DescriptionItem label={t('requests.orderTotal')}><span className="tabular-nums">{formatCurrency(row.heldOrder.total)}</span></DescriptionItem>
          <DescriptionItem label={t('requests.holdReasons')}>{row.heldOrder.holdReasons.map(reason => t(`holdReason.${reason}`)).join(', ')}</DescriptionItem>
        </>}
        <DescriptionItem label={t('requests.reason')} wide>{row.reason ?? '-'}</DescriptionItem>
      </DescriptionList>
    </Section>
  </>} />
}

/** Discount request detail (UC-SL-15): dealer discount, new dealer terms (UC-SL-03) or order discount. */
export function DiscountRequestDetailPage() {
  const { t } = useTranslation('finance')
  const query = useDiscountRequest(Number(useParams().requestId))
  return <RequestLayout query={query} render={row => <Section title={t('requests.requested')} description={t('requests.snapshotNote')}>
    <DescriptionList columns={3}>
      {row.type === 'DEALER_DISCOUNT' && <DescriptionItem label={t('discount.current')}><span className="tabular-nums">{formatPercent(row.currentDiscount, 2)}</span></DescriptionItem>}
      {row.order && <>
        <DescriptionItem label={t('requests.order')}><OrderLink id={row.order.orderId} code={row.order.orderCode} /></DescriptionItem>
        <DescriptionItem label={t('requests.orderTotal')}><span className="tabular-nums">{formatCurrency(row.order.total)}</span></DescriptionItem>
      </>}
      {/* PENDING(minhpd): approval requests have 4 types (/approval-requests); WARRANTY_REMAKE_PRICE has no discount and no Sales screen yet. New dealer terms carry no credit limit any more. */}
      {row.requestedDiscount != null && <DescriptionItem label={t('discount.requested')}><span className={`font-semibold tabular-nums ${row.requestedDiscount > row.maxDiscount ? 'text-danger' : 'text-foreground'}`}>
        {formatPercent(row.requestedDiscount, 2)}</span></DescriptionItem>}
      <DescriptionItem label={t('discount.max')}><span className="tabular-nums">{formatPercent(row.maxDiscount, 2)}</span></DescriptionItem>
      <DescriptionItem label={t('requests.reason')} wide>{row.reason ?? '-'}</DescriptionItem>
    </DescriptionList>
  </Section>} />
}

function OrderLink({ id, code }: { id: number; code: string }) {
  return <Link className="order-code order-code--link tabular-nums hover:underline" to={generatePath(ROUTES.ORDER_DETAIL, { orderId: String(id) })}>{code}</Link>
}

/**
 * Shared frame (GBR-SL-33): code, type, status, requested by / at, dealer; decided → decided by / at and the note or reason;
 * closed → the closing reason. Read only. Back = the dealer detail (Requests tab) of the request's dealer.
 */
function RequestLayout<T extends Base>({ query, render }: { query: { data?: T; isLoading: boolean; error: unknown }; render: (row: T) => ReactNode }) {
  const { t } = useTranslation('finance')
  const row = query.data
  const back = { to: row ? generatePath(ROUTES.SALES_DEALER_DETAIL, { dealerId: String(row.dealerId) }) : ROUTES.DEALERS, label: t('detail.back') }
  if (query.isLoading) return <PageHeader title={t('loading')} back={back} />
  if (query.error || !row) return <><PageHeader title={t('requests.detailTitle')} back={back} /><EmptyState title={t('notFound')} /></>
  const decided = row.status === 'APPROVED' || row.status === 'REJECTED'
  return <>
    <PageHeader title={t('requests.titleCode', { code: row.requestCode })} back={back} meta={<ApprovalStatusBadge status={row.status} />} />
    {decided && <div className="mb-5"><Alert status={row.status === 'APPROVED' ? 'success' : 'danger'}><Alert.Indicator /><Alert.Content>
      <Alert.Title>{t(row.status === 'APPROVED' ? 'requests.approvedBy' : 'requests.rejectedBy', { by: row.decidedBy ?? '-', at: formatDateTime(row.decidedAt) })}</Alert.Title>
      <Alert.Description>{row.decisionNote ?? '-'}</Alert.Description></Alert.Content></Alert></div>}
    {row.status === 'CLOSED' && <div className="mb-5"><Alert status="default"><Alert.Indicator /><Alert.Content>
      <Alert.Title>{t('requests.closed')}</Alert.Title><Alert.Description>{row.closedReason ?? '-'}</Alert.Description></Alert.Content></Alert></div>}
    {row.status === 'PENDING' && <div className="mb-5"><Alert status="accent"><Alert.Indicator /><Alert.Content>
      <Alert.Description>{t('requests.pendingNote')}</Alert.Description></Alert.Content></Alert></div>}
    <Section title={t('requests.info')}>
      <DescriptionList columns={4}>
        <DescriptionItem label={t('requests.columns.code')}><span className="font-semibold tabular-nums text-foreground">{row.requestCode}</span></DescriptionItem>
        <DescriptionItem label={t('requests.columns.type')}>{t(`requestType.${row.type}`)}</DescriptionItem>
        <DescriptionItem label={t('columns.dealer')}>{row.dealerName}<span className="block tabular-nums text-muted-foreground">{row.dealerCode}</span></DescriptionItem>
        <DescriptionItem label={t('requests.requestedBy')}>{row.requestedBy}<span className="block tabular-nums text-muted-foreground">{formatDateTime(row.requestedAt)}</span></DescriptionItem>
      </DescriptionList>
    </Section>
    {render(row)}
  </>
}
