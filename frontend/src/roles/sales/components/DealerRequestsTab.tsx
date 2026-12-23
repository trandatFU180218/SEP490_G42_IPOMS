import { useTranslation } from 'react-i18next'
import { generatePath, useNavigate } from 'react-router'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { Section } from '@/components/common/Section'
import { ROUTES } from '@/constants/routes'
import type { ApprovalRequestStatus } from '@/types/finance'
import { formatCurrency, formatDate, formatPercent } from '@/utils/format'
import { ApprovalStatusBadge } from '@/domains/finance/components/FinanceStatusBadges'
import { useCreditRequests, useDealerDiscountRequests } from '@/domains/finance/hooks/useApprovalRequests'

interface Row {
  key: string
  kind: 'credit' | 'discount'
  id: number
  code: string
  type: string
  value: string
  status: ApprovalRequestStatus
  requestedAt: string
}

/**
 * Requests tab of the dealer detail (UC-SL-02 step 4.2): credit requests (raise limit, release held order) and discount
 * requests (dealer discount, new dealer terms, order discount) of the dealer, newest first (GBR-SL-33). A row opens the
 * credit request detail (UC-SL-13) or the discount request detail (UC-SL-15).
 */
export function DealerRequestsTab({ dealerId }: { dealerId: number }) {
  const { t } = useTranslation('finance')
  const navigate = useNavigate()
  const credit = useCreditRequests({ dealerId, page: 0, size: 100 })
  const discount = useDealerDiscountRequests(dealerId, { page: 0, size: 100 })
  const rows: Row[] | undefined =
    credit.data && discount.data
      ? [
          ...credit.data.content.map(row => ({
            key: `c${row.id}`,
            kind: 'credit' as const,
            id: row.id,
            code: row.requestCode,
            type: t(`requestType.${row.type}`),
            value: row.proposedLimit != null ? formatCurrency(row.proposedLimit) : row.heldOrder ? row.heldOrder.orderCode : '-',
            status: row.status,
            requestedAt: row.requestedAt,
          })),
          ...discount.data.content.map(row => ({
            key: `d${row.id}`,
            kind: 'discount' as const,
            id: row.id,
            code: row.requestCode,
            type: t(`requestType.${row.type}`),
            value: formatPercent(row.requestedDiscount, 2),
            status: row.status,
            requestedAt: row.requestedAt,
          })),
        ].sort((a, b) => b.requestedAt.localeCompare(a.requestedAt))
      : undefined

  const columns: DataTableColumn<Row>[] = [
    {
      key: 'code',
      header: t('requests.columns.code'),
      cell: row => <span className="order-code order-code--link tabular-nums">{row.code}</span>,
    },
    { key: 'type', header: t('requests.columns.type'), cell: row => row.type },
    { key: 'value', header: t('requests.columns.value'), cell: row => <span className="tabular-nums">{row.value}</span> },
    { key: 'status', header: t('requests.columns.status'), cell: row => <ApprovalStatusBadge status={row.status} /> },
    { key: 'date', header: t('requests.columns.date'), cell: row => <span className="tabular-nums">{formatDate(row.requestedAt)}</span> },
  ]
  return (
    <Section title={t('requests.title')} description={t('requests.description')} flush>
      <DataTable
        columns={columns}
        data={rows}
        getRowKey={row => row.key}
        isLoading={credit.isLoading || discount.isLoading}
        emptyText={t('requests.none')}
        label={t('requests.title')}
        onRowClick={row =>
          navigate(
            generatePath(row.kind === 'credit' ? ROUTES.CREDIT_REQUEST_DETAIL : ROUTES.DISCOUNT_REQUEST_DETAIL, {
              requestId: String(row.id),
            }),
          )
        }
      />
    </Section>
  )
}
