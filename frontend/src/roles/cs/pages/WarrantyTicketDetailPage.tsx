import { Button, Tooltip } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate, useParams, useSearchParams } from 'react-router'
import { DetailGroup, DetailGroups, DetailRow } from '@/components/common/DetailGroups'
import { Section } from '@/components/common/Section'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { BackButton, PageHeader } from '@/components/common/PageHeader'
import { ROUTES } from '@/constants/routes'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { isConflictError } from '@/services/apiClient'
import { showFeedback } from '@/services/feedbackStore'
import type { WarrantyRequestRow, WarrantyTicketItem } from '@/types/warranty'
import { formatDate } from '@/utils/format'
import { WarrantyHistory } from '@/domains/warranty/components/WarrantyRequestSummary'
import { OldLensBadge, ProcessingStatusBadge, RequestStatusBadge } from '@/domains/warranty/components/WarrantyStatusBadges'
import { canDeleteTicket, isWarrantyExpired } from '@/domains/warranty/constants/warrantyPolicy'
import { useDeleteWarrantyTicket, useWarrantyTicket } from '@/domains/warranty/hooks/useWarrantyTickets'
import { ReasonDialog } from '../components/ReasonDialog'
import { WarrantyRequestPanel } from '../components/WarrantyRequestPanel'
import { DateTime } from '@/components/common/DateTime'

/** UC-CS-05 Warranty Ticket Detail: ticket, covered items, linked requests and the selected request (?request=id). */
export function WarrantyTicketDetailPage() {
  const { t } = useTranslation('warranty')
  const errorMessage = useApiErrorMessage()
  const navigate = useNavigate()
  const ticketId = Number(useParams().ticketId)
  const [params, setParams] = useSearchParams()
  const ticket = useWarrantyTicket(ticketId)
  const remove = useDeleteWarrantyTicket()
  const [deleting, setDeleting] = useState(false)
  const data = ticket.data
  const requested = Number(params.get('request'))
  const selectedId = data?.requests.some(request => request.id === requested)
    ? requested
    : (data?.requests.find(request => request.requestStatus === 'SUBMITTED')?.id ?? data?.requests[0]?.id ?? null)
  const eyes = (list: string[]) => list.map(eye => t(`eyes.${eye}`)).join(', ')

  const itemColumns: DataTableColumn<WarrantyTicketItem>[] = [
    { key: 'item', header: t('summary.item'), cell: item => item.itemLabel },
    { key: 'eyes', header: t('ticket.eyes'), cell: item => eyes(item.eyes) },
    { key: 'job', header: t('ticket.job'), cell: item => <span className="tabular-nums">{item.jobNumber ?? '-'}</span> },
  ]
  const requestColumns: DataTableColumn<WarrantyRequestRow>[] = [
    {
      key: 'code',
      header: t('columns.request'),
      cell: row => <span className={row.id === selectedId ? 'font-semibold text-brand' : 'font-medium'}>{row.requestCode}</span>,
    },
    {
      key: 'submitted',
      header: t('columns.submitted'),
      cell: row => (
        <div className="grid">
          <span>{row.submittedBy}</span>
          <span className="text-xs text-muted-foreground">
            <DateTime value={row.submittedAt} />
          </span>
        </div>
      ),
    },
    {
      key: 'item',
      header: t('columns.itemEye'),
      cell: row => (
        <div className="grid">
          <span>{row.itemLabel}</span>
          <span className="text-xs text-muted-foreground">{eyes(row.defectEyes)}</span>
        </div>
      ),
    },
    {
      key: 'group',
      header: t('columns.defectGroup'),
      cell: row => t(`defectGroups.${row.defectGroup}`, { defaultValue: row.defectGroup || '-' }),
    },
    {
      key: 'status',
      header: t('columns.statuses'),
      cell: row => (
        <div className="flex flex-wrap gap-1">
          <RequestStatusBadge status={row.requestStatus} />
          <ProcessingStatusBadge status={row.processingStatus} />
          <OldLensBadge status={row.oldLensStatus} />
        </div>
      ),
    },
    {
      key: 'result',
      header: t('columns.result'),
      cell: row => (row.closure ? t(`closureShort.${row.closure.outcome}`) : row.qcResult ? t(`result.${row.qcResult}`) : '-'),
    },
  ]

  const back = <BackButton to={ROUTES.WARRANTY_TICKETS} label={t('ticket.back')} />
  if (ticket.isLoading)
    return (
      <>
        {back}
        <p className="text-sm text-muted-foreground">{t('loading')}</p>
      </>
    )
  if (ticket.error || !data)
    return (
      <>
        {back}
        {ticket.error && <FeedbackNotice status="danger" message={errorMessage(ticket.error)} eventKey={ticket.errorUpdatedAt} />}
      </>
    )

  const deletable = canDeleteTicket(data)
  const deleteButton = (
    <Button variant="danger" isDisabled={!deletable} onPress={() => setDeleting(true)}>
      {t('ticket.delete')}
    </Button>
  )
  return (
    <>
      <PageHeader
        title={data.ticketCode}
        description={t('ticket.detailDescription')}
        back={{ to: ROUTES.WARRANTY_TICKETS, label: t('ticket.back') }}
        actions={
          deletable ? (
            deleteButton
          ) : (
            <Tooltip delay={200}>
              <Tooltip.Trigger>
                <span tabIndex={0} aria-label={t('ticket.cannotDelete')}>
                  {deleteButton}
                </span>
              </Tooltip.Trigger>
              <Tooltip.Content>{t('ticket.cannotDelete')}</Tooltip.Content>
            </Tooltip>
          )
        }
      />

      <div className={selectedId !== null ? 'split-layout split-layout--wide-aside' : undefined}>
        <div className="grid min-w-0 gap-6">
          <Section title={t('ticket.info')}>
            <DetailGroups>
              <DetailGroup title={t('summary.groups.ticket')}>
                <DetailRow label={t('summary.order')} numeric>
                  {data.orderCode}
                </DetailRow>
                <DetailRow label={t('summary.dealer')}>
                  {data.dealerName}
                  {data.branchName ? ` · ${data.branchName}` : ''}
                </DetailRow>
                <DetailRow label={t('columns.created')}>
                  {data.createdBy}
                  <span className="block tabular-nums text-muted-foreground">
                    <DateTime value={data.createdAt} />
                  </span>
                </DetailRow>
              </DetailGroup>
              <DetailGroup title={t('summary.groups.validity')}>
                <DetailRow label={t('ticket.delivered')} numeric>
                  {formatDate(data.deliveredAt)}
                </DetailRow>
                <DetailRow label={t('summary.validUntil')} numeric>
                  {formatDate(data.validUntil)}
                  {isWarrantyExpired(data.validUntil) ? ` · ${t('ticket.expired')}` : ''}
                </DetailRow>
              </DetailGroup>
            </DetailGroups>
            <div className="mt-5">
              <DataTable columns={itemColumns} data={data.items} getRowKey={item => item.itemId} isLoading={false} emptyText="-" />
            </div>
          </Section>
          <Section title={t('ticket.requests')} flush={data.requests.length > 0}>
            {data.requests.length === 0 ? (
              <p className="text-sm text-muted-foreground">{t('ticket.noRequests')}</p>
            ) : (
              <DataTable
                columns={requestColumns}
                data={data.requests}
                getRowKey={row => row.id}
                selectedKey={selectedId}
                onRowClick={row => setParams({ request: String(row.id) })}
                isLoading={ticket.isFetching}
                emptyText="-"
              />
            )}
          </Section>
          <WarrantyHistory entries={data.history} />
        </div>
        {selectedId !== null && (
          <aside className="split-layout__aside min-w-0">
            <WarrantyRequestPanel key={selectedId} requestId={selectedId} />
          </aside>
        )}
      </div>

      <ReasonDialog
        open={deleting}
        onClose={() => setDeleting(false)}
        title={t('ticket.deleteTitle')}
        description={t('ticket.deleteConfirm', { code: data.ticketCode })}
        reasonLabel={t('ticket.deleteReason')}
        confirmLabel={t('ticket.delete')}
        isPending={remove.isPending}
        error={remove.error && !isConflictError(remove.error) ? remove.error : null}
        failureCount={remove.failureCount}
        onSubmit={reason =>
          remove.mutate(
            { ticketId: data.id, reason },
            {
              onSuccess: () => {
                showFeedback({ key: `warranty-ticket-deleted-${data.id}-${Date.now()}`, status: 'success', message: t('saved') })
                navigate(ROUTES.WARRANTY_TICKETS, { replace: true })
              },
              onError: error => {
                if (isConflictError(error)) {
                  showFeedback({ key: `warranty-ticket-delete-${Date.now()}`, status: 'danger', message: errorMessage(error) })
                  setDeleting(false)
                }
              },
            },
          )
        }
      />
    </>
  )
}
