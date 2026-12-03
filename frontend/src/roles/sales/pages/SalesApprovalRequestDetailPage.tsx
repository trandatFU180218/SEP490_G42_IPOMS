import { Alert } from '@heroui/react'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, Link, useParams } from 'react-router'
import { DetailGroup, DetailGroups, DetailRow } from '@/components/common/DetailGroups'
import { KeyFigure, KeyFigures, ReasonBlock } from '@/components/common/DetailLayout'
import { EmptyState } from '@/components/common/EmptyState'
import { PageHeader } from '@/components/common/PageHeader'
import { Section } from '@/components/common/Section'
import { ROUTES } from '@/constants/routes'
import type { CreditRequestResponse, DiscountRequestResponse } from '@/types/finance'
import { formatCurrency, formatDateTime, formatPercent } from '@/utils/format'
import { ApprovalStatusBadge } from '@/domains/finance/components/FinanceStatusBadges'
import { useCreditRequest, useDiscountRequest } from '@/domains/finance/hooks/useApprovalRequests'
import { DateTime } from '@/components/common/DateTime'

type Base = CreditRequestResponse | DiscountRequestResponse

/** Credit request detail (UC-SL-13): raise limit = proposed limit, reason, snapshot; release held order = order and hold reasons. */
export function SalesCreditRequestDetailPage() {
  const { t } = useTranslation('finance')
  const query = useCreditRequest(Number(useParams().requestId))
  return (
    <RequestLayout
      query={query}
      figures={row => (
        <>
          {row.proposedLimit != null && (
            <KeyFigure
              wide
              tone="accent"
              label={t('creditLimit.proposedValue')}
              value={formatCurrency(row.proposedLimit)}
              hint={t('requests.atRequest', { value: formatCurrency(row.snapshot.creditLimit) })}
            />
          )}
          {row.heldOrder && (
            <KeyFigure
              wide
              tone="accent"
              label={t('requests.orderTotal')}
              value={formatCurrency(row.heldOrder.total)}
              hint={row.heldOrder.orderCode}
            />
          )}
          <KeyFigure label={t('create.currentDebt')} value={formatCurrency(row.snapshot.currentDebt)} hint={t('requests.snapshotShort')} />
          <KeyFigure
            label={t('creditLimit.available')}
            tone={row.snapshot.availableCredit < 0 ? 'danger' : 'default'}
            value={formatCurrency(row.snapshot.availableCredit)}
            hint={t('requests.snapshotShort')}
          />
        </>
      )}
      group={row =>
        row.heldOrder && (
          <DetailGroup title={t('requests.groups.order')}>
            <DetailRow label={t('requests.order')}>
              <OrderLink id={row.heldOrder.orderId} code={row.heldOrder.orderCode} />
            </DetailRow>
            <DetailRow label={t('requests.orderTotal')} numeric>
              {formatCurrency(row.heldOrder.total)}
            </DetailRow>
            <DetailRow label={t('requests.holdReasons')}>
              {row.heldOrder.holdReasons.map(reason => t(`holdReason.${reason}`)).join(', ')}
            </DetailRow>
          </DetailGroup>
        )
      }
    />
  )
}

/** Discount request detail (UC-SL-15): dealer discount, new dealer terms (UC-SL-03) or order discount. */
export function SalesDiscountRequestDetailPage() {
  const { t } = useTranslation('finance')
  const query = useDiscountRequest(Number(useParams().requestId))
  return (
    <RequestLayout
      query={query}
      figures={row => (
        <>
          {/* PENDING(minhpd): approval requests have 4 types (/approval-requests); WARRANTY_PRICE has no discount and no Sales screen yet. New dealer terms carry no credit limit any more. */}
          {row.requestedDiscount != null && (
            <KeyFigure
              wide
              tone={row.requestedDiscount > row.maxDiscount ? 'danger' : 'accent'}
              label={t('discount.requested')}
              value={formatPercent(row.requestedDiscount, 2)}
              hint={row.type === 'DEALER_DISCOUNT' ? `${t('discount.current')}: ${formatPercent(row.currentDiscount, 2)}` : undefined}
            />
          )}
          <KeyFigure label={t('discount.max')} value={formatPercent(row.maxDiscount, 2)} />
          {row.order && <KeyFigure label={t('requests.orderTotal')} value={formatCurrency(row.order.total)} hint={row.order.orderCode} />}
        </>
      )}
      group={row =>
        row.order && (
          <DetailGroup title={t('requests.groups.order')}>
            <DetailRow label={t('requests.order')}>
              <OrderLink id={row.order.orderId} code={row.order.orderCode} />
            </DetailRow>
            <DetailRow label={t('requests.orderTotal')} numeric>
              {formatCurrency(row.order.total)}
            </DetailRow>
          </DetailGroup>
        )
      }
    />
  )
}

function OrderLink({ id, code }: { id: number; code: string }) {
  return (
    <Link
      className="order-code order-code--link tabular-nums hover:underline"
      to={generatePath(ROUTES.ORDER_DETAIL, { orderId: String(id) })}
    >
      {code}
    </Link>
  )
}

/**
 * Shared frame (GBR-SL-33), user 19/11 redesign (bento, same as the Director / Accountant review): the figures of the request as
 * tiles ("when requested" values are the snapshot), the request and dealer groups (plus the order group of the type), the reason
 * as a quote; decided → decided by / at and the note or reason; closed → the closing reason. Read only. Back = the dealer
 * detail (Requests tab) of the request's dealer.
 */
function RequestLayout<T extends Base>({
  query,
  figures,
  group,
}: {
  query: { data?: T; isLoading: boolean; error: unknown }
  figures: (row: T) => ReactNode
  group: (row: T) => ReactNode
}) {
  const { t } = useTranslation('finance')
  const row = query.data
  const back = {
    to: row ? generatePath(ROUTES.SALES_DEALER_DETAIL, { dealerId: String(row.dealerId) }) : ROUTES.DEALERS,
    label: t('detail.back'),
  }
  if (query.isLoading) return <PageHeader title={t('loading')} back={back} />
  if (query.error || !row)
    return (
      <>
        <PageHeader title={t('requests.detailTitle')} back={back} />
        <EmptyState title={t('notFound')} />
      </>
    )
  const decided = row.status === 'APPROVED' || row.status === 'REJECTED'
  return (
    <>
      <PageHeader
        title={t('requests.titleCode', { code: row.requestCode })}
        back={back}
        meta={<ApprovalStatusBadge status={row.status} />}
      />
      {decided && (
        <div className="mb-5">
          <Alert status={row.status === 'APPROVED' ? 'success' : 'danger'}>
            <Alert.Indicator />
            <Alert.Content>
              <Alert.Title>
                {row.status === 'APPROVED'
                  ? t('requests.approvedBy', { by: row.decidedBy ?? '-', at: formatDateTime(row.decidedAt) })
                  : t('requests.rejectedBy', { by: row.decidedBy ?? '-', at: formatDateTime(row.decidedAt) })}
              </Alert.Title>
              <Alert.Description>{row.decisionNote ?? '-'}</Alert.Description>
            </Alert.Content>
          </Alert>
        </div>
      )}
      {row.status === 'CLOSED' && (
        <div className="mb-5">
          <Alert status="default">
            <Alert.Indicator />
            <Alert.Content>
              <Alert.Title>{t('requests.closed')}</Alert.Title>
              <Alert.Description>{row.closedReason ?? '-'}</Alert.Description>
            </Alert.Content>
          </Alert>
        </div>
      )}
      {row.status === 'PENDING' && (
        <div className="mb-5">
          <Alert status="accent">
            <Alert.Indicator />
            <Alert.Content>
              <Alert.Description>{t('requests.pendingNote')}</Alert.Description>
            </Alert.Content>
          </Alert>
        </div>
      )}
      <div className="detail-layout grid gap-5">
        <KeyFigures label={t('requests.requested')}>{figures(row)}</KeyFigures>
        <Section title={t('requests.info')} description={t('requests.snapshotNote')}>
          <DetailGroups>
            <DetailGroup title={t('requests.groups.request')}>
              <DetailRow label={t('requests.columns.code')} numeric>
                {row.requestCode}
              </DetailRow>
              <DetailRow label={t('requests.columns.type')}>{t(`requestType.${row.type}`)}</DetailRow>
              <DetailRow label={t('requests.requestedBy')}>
                {row.requestedBy}
                <span className="block tabular-nums text-muted-foreground">
                  <DateTime value={row.requestedAt} />
                </span>
              </DetailRow>
            </DetailGroup>
            <DetailGroup title={t('requests.groups.dealer')}>
              <DetailRow label={t('columns.dealer')}>
                {row.dealerName}
                <span className="block tabular-nums text-muted-foreground">{row.dealerCode}</span>
              </DetailRow>
            </DetailGroup>
            {group(row)}
          </DetailGroups>
        </Section>
        <Section title={t('requests.reason')}>
          <ReasonBlock
            empty={t('requests.noReason')}
            author={
              <>
                {row.requestedBy} · <DateTime value={row.requestedAt} />
              </>
            }
          >
            {row.reason}
          </ReasonBlock>
        </Section>
      </div>
    </>
  )
}
