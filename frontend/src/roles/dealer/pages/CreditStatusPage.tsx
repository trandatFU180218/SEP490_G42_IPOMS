import { Alert, Button } from '@heroui/react'
import { CircleAlert, Landmark, Scale, Wallet } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { generatePath, useNavigate } from 'react-router'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { PageHeader } from '@/components/common/PageHeader'
import { Section } from '@/components/common/Section'
import { StatStrip, StatTile } from '@/components/common/StatStrip'
import { ROUTES } from '@/constants/routes'
import { CreditStatusBadge } from '@/domains/dealer/components/DealerBadges'
import { useCreditStatus } from '@/domains/dealer/hooks/useDealerAccount'
import { PaymentStatusBadge } from '@/domains/finance/components/FinanceStatusBadges'
import { usePaymentRequests } from '@/domains/finance/hooks/usePaymentRequests'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { useAuth } from '@/hooks/useAuth'
import type { PaymentRequestResponse } from '@/types/finance'
import { formatCurrency, formatDate } from '@/utils/format'

/**
 * Credit status (UC-DE-05), Head Office only (GBR-DE-04). Figures are calculated by the server at load time and cannot be
 * edited (GBR-DE-05); available credit can be negative. Payment requests not confirmed yet (waiting for evidence, under
 * review) are listed apart and never deducted; "View payment requests" opens UC-DE-09 flow 1.1.
 * A warning while the dealer has overdue orders (debt per order, file 00 §6; MSG-DE-11/12 of the debt import are gone).
 */
export function CreditStatusPage() {
  const { t } = useTranslation('dealer')
  const errorMessage = useApiErrorMessage()
  const navigate = useNavigate()
  const { user } = useAuth()
  const credit = useCreditStatus(user?.dealerId)
  const requests = usePaymentRequests({ page: 0, size: 100 })
  const pending = requests.data?.content.filter(row => row.dealerStatus === 'WAITING_EVIDENCE' || row.dealerStatus === 'UNDER_REVIEW')
  const data = credit.data

  const columns: DataTableColumn<PaymentRequestResponse>[] = [
    {
      key: 'code',
      header: t('credit.pending.code'),
      cell: row => <span className="order-code order-code--link tabular-nums">{row.requestCode}</span>,
    },
    { key: 'date', header: t('credit.pending.date'), cell: row => <span className="tabular-nums">{formatDate(row.createdAt)}</span> },
    { key: 'status', header: t('credit.pending.status'), cell: row => <PaymentStatusBadge status={row.dealerStatus} /> },
    {
      key: 'amount',
      header: t('credit.pending.amount'),
      className: 'text-right',
      cell: row => <span className="tabular-nums font-semibold text-foreground">{formatCurrency(row.amount)}</span>,
    },
  ]

  return (
    <>
      <PageHeader
        title={t('credit.title')}
        description={t('credit.description')}
        meta={data && <CreditStatusBadge status={data.status} />}
      />
      {credit.error && <FeedbackNotice status="danger" message={errorMessage(credit.error)} eventKey={credit.errorUpdatedAt} />}
      {/* PENDING(minhpd): debt per order (file 00 §6) – no import / cut-off any more; warning = overdue orders. */}
      {data && data.overdueCount > 0 && (
        <div className="mb-5 grid gap-2">
          <Alert status="warning">
            <Alert.Indicator />
            <Alert.Content>
              <Alert.Description>
                {t('credit.warning', { count: data.overdueCount, amount: formatCurrency(data.overdueAmount) })}
              </Alert.Description>
            </Alert.Content>
          </Alert>
        </div>
      )}
      <StatStrip label={t('credit.title')}>
        <StatTile label={t('credit.limit')} value={data ? formatCurrency(data.creditLimit) : undefined} icon={Landmark} />
        <StatTile label={t('credit.debt')} value={data ? formatCurrency(data.currentDebt) : undefined} icon={Wallet} />
        <StatTile
          label={t('credit.available')}
          value={data ? formatCurrency(data.availableCredit) : undefined}
          icon={Scale}
          hint={data && data.availableCredit < 0 ? t('credit.negative') : undefined}
        />
        <StatTile
          label={t('credit.overdue')}
          value={data ? formatCurrency(data.overdueAmount) : undefined}
          icon={CircleAlert}
          hint={data ? t('credit.overdueOrders', { count: data.overdueCount }) : undefined}
        />
      </StatStrip>
      <Section
        title={t('credit.pending.title')}
        description={t('credit.pending.note')}
        flush
        actions={
          <Button size="sm" variant="outline" onPress={() => navigate(ROUTES.DEALER_PAYMENTS, { state: { waiting: true } })}>
            {t('credit.pending.viewAll')}
          </Button>
        }
      >
        <DataTable
          columns={columns}
          data={pending}
          getRowKey={row => row.id}
          isLoading={requests.isLoading}
          emptyText={t('credit.pending.none')}
          label={t('credit.pending.title')}
          onRowClick={row =>
            navigate(generatePath(ROUTES.DEALER_PAYMENT_DETAIL, { paymentId: String(row.id) }), { state: { from: ROUTES.DEALER_CREDIT } })
          }
        />
      </Section>
    </>
  )
}
