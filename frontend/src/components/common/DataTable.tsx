import { Skeleton, Table } from '@heroui/react'
import { useTranslation } from 'react-i18next'
import { useEffect, useState, type CSSProperties, type KeyboardEvent, type ReactNode } from 'react'
import { ArrowDown, ArrowUp, ArrowUpDown, Inbox } from 'lucide-react'
import { MotionSurface } from './MotionSurface'

export interface DataTableColumn<T> {
  key: string; header: ReactNode; cell: (row: T) => ReactNode; className?: string
  /**
   * Let the cell wrap when the table is narrow (pinned sidebar, 1024–1366px screens) instead of forcing one line.
   * Use it for cells made of several badges (code + "Due soon", status + expected date); text cells stay on one line.
   */
  wrap?: boolean
  /** Server property this column sorts on (sent as `sort=<sortKey>,asc|desc`); absent = not sortable. */
  sortKey?: string
}
/** Current sort of a list: the server property and the direction. */
export interface TableSort { key: string; direction: 'asc' | 'desc' }
interface DataTableProps<T> {
  columns: DataTableColumn<T>[]; data: T[] | undefined; getRowKey: (row: T, index: number) => string | number;
  isLoading?: boolean; emptyText?: string; onRowClick?: (row: T) => void
  /** Row shown as selected (e.g. the one open in a DetailPanel). */
  selectedKey?: string | number | null
  /** Accessible name of the table. */
  label?: string
  /** Highlights a row (light danger background); the cells still say why in text, never colour alone. */
  getRowTone?: (row: T) => 'danger' | undefined
  /** Sort shown in the header; with onSortChange, columns that have a sortKey can be clicked to sort (server side). */
  sort?: TableSort | null
  onSortChange?: (sort: TableSort) => void
}

/**
 * One solid data surface (8px): light header, horizontal dividers only, hover / selected rows, scrolls sideways when
 * the viewport is a little narrow. The first non-select column is the row header; an `actions` column is pushed right.
 * Below 640px the same columns render as a list of items (row header as title, other columns as label / value, actions
 * at the bottom), so the code, status and actions of a row stay visible on a phone without sideways scrolling.
 */
export function DataTable<T>({ columns, data, getRowKey, isLoading = false, emptyText, onRowClick, selectedKey, label, getRowTone, sort, onSortChange }: DataTableProps<T>) {
  const { t } = useTranslation(); const rows = data ?? []
  // Rows slide in only when the table first gets data (performance, user 19/11): filtering, searching or paging shows them at once.
  const [intro, setIntro] = useState(true)
  const hasRows = rows.length > 0 && !isLoading
  useEffect(() => { if (!hasRows || !intro) return; const timer = window.setTimeout(() => setIntro(false), 600); return () => window.clearTimeout(timer) }, [hasRows, intro])
  const rowHeaderKey = columns.find(column => column.key !== 'select' && column.key !== 'actions')?.key
  const sortedColumn = sort ? columns.find(column => column.sortKey === sort.key) : undefined
  const sortable = (column: DataTableColumn<T>) => !!column.sortKey && !!onSortChange
  const sortIcon = (column: DataTableColumn<T>) => !sortable(column) ? null
    : sortedColumn?.key !== column.key ? <ArrowUpDown size={12} className="ml-1 inline text-muted-foreground" aria-hidden="true" />
      : sort?.direction === 'asc' ? <ArrowUp size={12} className="ml-1 inline" aria-hidden="true" /> : <ArrowDown size={12} className="ml-1 inline" aria-hidden="true" />
  const columnClass = (column: DataTableColumn<T>) => `${column.key === 'actions' ? 'table-action-column' : ''} ${column.className ?? ''}`
  const cellClass = (column: DataTableColumn<T>) => `${column.wrap ? 'table-cell-wrap' : 'whitespace-nowrap'} ${columnClass(column)}`
  const empty = <div className="data-table__empty flex min-h-40 flex-col items-center justify-center gap-3 px-4 py-8 text-center text-sm text-muted-foreground">
    <span className="flex size-11 items-center justify-center rounded-lg bg-ice"><Inbox size={20} strokeWidth={1.6} className="text-steel" aria-hidden="true" /></span>{emptyText ?? t('noData')}
  </div>
  return <MotionSurface distance={0}><div className="min-w-0" aria-busy={isLoading} data-intro={intro || undefined}>
    {isLoading && <span role="status" className="sr-only">{t('loading')}</span>}
    <Table className="data-table data-table--wide">
      <Table.ScrollContainer>
        <Table.Content aria-label={label ?? t('dataTable')} className="min-w-full tabular-nums"
          sortDescriptor={sortedColumn && sort ? { column: sortedColumn.key, direction: sort.direction === 'asc' ? 'ascending' : 'descending' } : undefined}
          onSortChange={onSortChange ? descriptor => {
            const column = columns.find(item => item.key === descriptor.column)
            if (column?.sortKey) onSortChange({ key: column.sortKey, direction: descriptor.direction === 'ascending' ? 'asc' : 'desc' })
          } : undefined}
          onRowAction={onRowClick ? key => {
          const row = rows.find((item, idx) => getRowKey(item, idx) === key); if (row) onRowClick(row)
        } : undefined}>
          <Table.Header>{columns.map(column => <Table.Column key={column.key} id={column.key} isRowHeader={column.key === rowHeaderKey} allowsSorting={sortable(column)} className={`whitespace-nowrap ${columnClass(column)} ${sortable(column) ? 'cursor-pointer select-none' : ''}`}>{column.header}{sortIcon(column)}</Table.Column>)}</Table.Header>
          <Table.Body renderEmptyState={() => empty}>
            {isLoading && !rows.length ? Array.from({ length: 5 }, (_, index) => <Table.Row key={`loading-${index}`} id={`loading-${index}`} aria-hidden="true">
              {columns.map(column => <Table.Cell key={column.key}><Skeleton className="h-4 w-24 max-w-full rounded-sm" /></Table.Cell>)}
            </Table.Row>) : rows.map((row, index) => {
              const key = getRowKey(row, index)
              // --row staggers the entry of the first rows (reference.css, row-in).
              return <Table.Row key={key} id={key} style={{ '--row': index } as CSSProperties} data-selected-row={selectedKey === key || undefined} data-row-tone={getRowTone?.(row)} className={isLoading ? 'opacity-60' : onRowClick ? 'cursor-pointer' : undefined}>
                {columns.map(column => <Table.Cell key={column.key} className={cellClass(column)}>{column.key === 'actions' ? <div className="table-actions">{column.cell(row)}</div> : column.cell(row)}</Table.Cell>)}
              </Table.Row>
            })}
          </Table.Body>
        </Table.Content>
      </Table.ScrollContainer>
    </Table>
    <DataList columns={columns} rows={rows} getRowKey={getRowKey} isLoading={isLoading} rowHeaderKey={rowHeaderKey}
      onRowClick={onRowClick} selectedKey={selectedKey} label={label ?? t('dataTable')} empty={empty} getRowTone={getRowTone} />
  </div></MotionSurface>
}

interface DataListProps<T> {
  columns: DataTableColumn<T>[]; rows: T[]; getRowKey: (row: T, index: number) => string | number; isLoading: boolean
  rowHeaderKey: string | undefined; onRowClick?: (row: T) => void; selectedKey?: string | number | null; label: string; empty: ReactNode
  getRowTone?: (row: T) => 'danger' | undefined
}

/** Phone layout of DataTable (shown below 640px by CSS; the table is hidden there). */
function DataList<T>({ columns, rows, getRowKey, isLoading, rowHeaderKey, onRowClick, selectedKey, label, empty, getRowTone }: DataListProps<T>) {
  const title = columns.find(column => column.key === rowHeaderKey)
  const select = columns.find(column => column.key === 'select')
  const actions = columns.find(column => column.key === 'actions')
  const fields = columns.filter(column => column !== title && column !== select && column !== actions)
  if (isLoading && !rows.length) {
    return <div className="data-list" aria-hidden="true">{Array.from({ length: 3 }, (_, index) => <div key={index} className="data-list__item grid gap-2">
      <Skeleton className="h-4 w-40 rounded-sm" /><Skeleton className="h-3 w-56 rounded-sm" /><Skeleton className="h-3 w-32 rounded-sm" />
    </div>)}</div>
  }
  if (!rows.length) return <div className="data-list">{empty}</div>
  return <ul className="data-list" aria-label={label}>
    {rows.map((row, index) => {
      const key = getRowKey(row, index)
      const open = onRowClick ? () => onRowClick(row) : undefined
      const onKeyDown = open ? (event: KeyboardEvent) => { if (event.target === event.currentTarget && (event.key === 'Enter' || event.key === ' ')) { event.preventDefault(); open() } } : undefined
      return <li key={key} className="data-list__item" data-selected-row={selectedKey === key || undefined} data-row-tone={getRowTone?.(row)} data-clickable={open ? true : undefined}
        tabIndex={open ? 0 : undefined} onClick={open} onKeyDown={onKeyDown} style={isLoading ? { opacity: 0.6 } : undefined}>
        <div className="data-list__title">{select?.cell(row)}{title?.cell(row)}</div>
        {fields.length > 0 && <dl className="data-list__fields">
          {fields.map(column => <div key={column.key} className="data-list__field">
            <dt>{column.header}</dt><dd>{column.cell(row)}</dd>
          </div>)}
        </dl>}
        {actions && <div className="data-list__actions table-actions" onClick={event => event.stopPropagation()}>{actions.cell(row)}</div>}
      </li>
    })}
  </ul>
}
