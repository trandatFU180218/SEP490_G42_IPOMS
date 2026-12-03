import { Button, Checkbox } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, useNavigate } from 'react-router'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { DateInput } from '@/components/common/DateInput'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { PageHeader } from '@/components/common/PageHeader'
import { Pagination } from '@/components/common/Pagination'
import { SearchField } from '@/components/common/SearchField'
import { StatusBadge } from '@/components/common/StatusBadge'
import { Toolbar } from '@/components/common/Toolbar'
import { ROUTES } from '@/constants/routes'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { useDebounce } from '@/hooks/useDebounce'
import type { WarrantyTicketFilter, WarrantyTicketRow } from '@/types/warranty'
import { formatDate } from '@/utils/format'
import { WARRANTY_PAGE_SIZE, hasNewRequests, isWarrantyExpired } from '@/domains/warranty/constants/warrantyPolicy'
import { useWarrantyTickets } from '@/domains/warranty/hooks/useWarrantyTickets'
import { CreateTicketDialog } from '../components/CreateTicketDialog'
import { DateTime } from '@/components/common/DateTime'

type DateFilter = Pick<WarrantyTicketFilter, 'createdFrom' | 'createdTo' | 'validFrom' | 'validTo'>

/** UC-CS-05 Warranty tickets: not deleted, newest first, 20 per page; opens Ticket Detail. */
export function WarrantyTicketListPage() {
  const { t } = useTranslation('warranty')
  const errorMessage = useApiErrorMessage()
  const navigate = useNavigate()
  const [keyword, setKeyword] = useState('')
  const debouncedKeyword = useDebounce(keyword)
  const [dates, setDates] = useState<DateFilter>({})
  const [hasNew, setHasNew] = useState(false)
  const [hasOngoing, setHasOngoing] = useState(false)
  const [page, setPage] = useState(0)
  const [creating, setCreating] = useState(false)
  const query = useWarrantyTickets({
    keyword: debouncedKeyword || undefined,
    ...Object.fromEntries(Object.entries(dates).filter(([, value]) => value)),
    hasNew: hasNew || undefined,
    hasOngoing: hasOngoing || undefined,
    page,
    size: WARRANTY_PAGE_SIZE,
  })
  const open = (ticket: WarrantyTicketRow) => navigate(generatePath(ROUTES.WARRANTY_TICKET_DETAIL, { ticketId: String(ticket.id) }))
  const setDate = (key: keyof DateFilter, value: string) => {
    setDates(current => ({ ...current, [key]: value }))
    setPage(0)
  }

  const columns: DataTableColumn<WarrantyTicketRow>[] = [
    {
      key: 'ticket',
      header: t('columns.ticket'),
      cell: row => (
        <div className="grid">
          <span className="font-medium">{row.ticketCode}</span>
          <span className="text-xs text-muted-foreground">{row.orderCode}</span>
        </div>
      ),
    },
    {
      key: 'dealer',
      header: t('columns.dealerBranch'),
      cell: row => (
        <div className="grid">
          <span>{row.dealerName}</span>
          <span className="text-xs text-muted-foreground">{row.branchName ?? '-'}</span>
        </div>
      ),
    },
    {
      key: 'validity',
      header: t('columns.deliveredValid'),
      cell: row => (
        <div className="grid gap-1">
          <span>
            {formatDate(row.deliveredAt)} → {formatDate(row.validUntil)}
          </span>
          {isWarrantyExpired(row.validUntil) && <StatusBadge tone="neutral">{t('ticket.expired')}</StatusBadge>}
        </div>
      ),
    },
    {
      key: 'new',
      header: t('columns.newRequests'),
      cell: row => (hasNewRequests(row) ? <StatusBadge tone="warning">{row.newRequestCount}</StatusBadge> : '-'),
    },
    {
      key: 'ongoing',
      header: t('columns.ongoing'),
      cell: row => (row.hasOngoingRequest ? <StatusBadge tone="info">{t('ticket.ongoing')}</StatusBadge> : '-'),
    },
    {
      key: 'created',
      header: t('columns.created'),
      cell: row => (
        <div className="grid">
          <span>{row.createdBy}</span>
          <span className="text-xs text-muted-foreground">
            <DateTime value={row.createdAt} />
          </span>
        </div>
      ),
    },
  ]

  const dateField = (key: keyof DateFilter, label: string) => (
    <DateInput compactLabel label={label} value={dates[key] ?? ''} onChange={value => setDate(key, value)} />
  )

  // Two rows on purpose: search + quick toggles first, date ranges below, so nothing wraps on its own at 1440px.
  return (
    <>
      <PageHeader
        title={t('ticket.title')}
        description={t('ticket.description')}
        actions={
          <Button variant="primary" onPress={() => setCreating(true)}>
            {t('ticket.create')}
          </Button>
        }
      />
      <div className="mb-4 grid gap-3">
        <Toolbar className="items-center">
          <SearchField
            label={t('ticket.search')}
            maxLength={60}
            value={keyword}
            onChange={event => {
              setKeyword(event.target.value)
              setPage(0)
            }}
          />
          <Checkbox
            isSelected={hasNew}
            onChange={value => {
              setHasNew(value)
              setPage(0)
            }}
          >
            <Checkbox.Content>
              <Checkbox.Control>
                <Checkbox.Indicator />
              </Checkbox.Control>
              <span className="text-sm">{t('ticket.filterNew')}</span>
            </Checkbox.Content>
          </Checkbox>
          <Checkbox
            isSelected={hasOngoing}
            onChange={value => {
              setHasOngoing(value)
              setPage(0)
            }}
          >
            <Checkbox.Content>
              <Checkbox.Control>
                <Checkbox.Indicator />
              </Checkbox.Control>
              <span className="text-sm">{t('ticket.filterOngoing')}</span>
            </Checkbox.Content>
          </Checkbox>
        </Toolbar>
        <div className="flex flex-wrap items-end gap-3">
          {dateField('createdFrom', t('ticket.createdFrom'))}
          {dateField('createdTo', t('ticket.createdTo'))}
          <span className="hidden h-10 w-px bg-border sm:block" aria-hidden="true" />
          {dateField('validFrom', t('ticket.validFrom'))}
          {dateField('validTo', t('ticket.validTo'))}
        </div>
      </div>
      {query.error && <FeedbackNotice status="danger" message={errorMessage(query.error)} eventKey={query.errorUpdatedAt} />}
      <DataTable
        columns={columns}
        data={query.data?.content}
        getRowKey={row => row.id}
        onRowClick={open}
        isLoading={query.isLoading || query.isFetching}
        emptyText={t('empty.tickets')}
      />
      {query.data && (
        <Pagination
          page={query.data.page}
          totalPages={query.data.totalPages}
          totalElements={query.data.totalElements}
          onPageChange={setPage}
        />
      )}
      <CreateTicketDialog
        open={creating}
        onClose={() => setCreating(false)}
        onExisting={orderCode => {
          setKeyword(orderCode)
          setPage(0)
        }}
      />
    </>
  )
}
