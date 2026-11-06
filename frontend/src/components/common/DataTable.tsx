import { Spinner, Table } from '@heroui/react'
import { useTranslation } from 'react-i18next'
import type { ReactNode } from 'react'

export interface DataTableColumn<T> { key: string; header: ReactNode; cell: (row: T) => ReactNode; className?: string }
interface DataTableProps<T> {
  columns: DataTableColumn<T>[]; data: T[] | undefined; getRowKey: (row: T) => string | number;
  isLoading?: boolean; emptyText?: string; onRowClick?: (row: T) => void
}
export function DataTable<T>({ columns, data, getRowKey, isLoading = false, emptyText, onRowClick }: DataTableProps<T>) {
  const { t } = useTranslation()
  const rows = data ?? []
  return <Table className="rounded-lg border border-border bg-card shadow-none">
    <Table.ScrollContainer>
      <Table.Content aria-label={t('dataTable')} onRowAction={onRowClick ? key => {
        const row = rows.find(item => getRowKey(item) === key); if (row) onRowClick(row)
      } : undefined}>
        <Table.Header className="bg-ice text-primary">{columns.map((column, index) => <Table.Column key={column.key} id={column.key} isRowHeader={index === 0} className={`bg-ice text-primary ${column.className ?? ''}`}>{column.header}</Table.Column>)}</Table.Header>
        <Table.Body renderEmptyState={() => <div className="flex min-h-32 items-center justify-center text-muted-foreground">
          {isLoading ? <Spinner size="sm" color="current" aria-label={t('loading')} /> : (emptyText ?? t('noData'))}
        </div>}>
          {rows.map(row => <Table.Row key={getRowKey(row)} id={getRowKey(row)} className={isLoading ? 'opacity-60' : undefined}>
            {columns.map(column => <Table.Cell key={column.key} className={column.className}>{column.cell(row)}</Table.Cell>)}
          </Table.Row>)}
        </Table.Body>
      </Table.Content>
    </Table.ScrollContainer>
  </Table>
}
