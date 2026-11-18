import { DataTable, type DataTableColumn } from '@/components/common/DataTable'

interface WorkerWorklistProps<T> {
  columns: DataTableColumn<T>[]
  rows: T[]
  rowKey: (row: T) => number
  isLoading: boolean
  emptyText: string
}

/** Reuse the same data and controls in the desktop table and the station's narrow layout. */
export function WorkerWorklist<T>({ columns, rows, rowKey, isLoading, emptyText }: WorkerWorklistProps<T>) {
  const selection = columns.find(column => column.key === 'select')
  const actions = columns.find(column => column.key === 'actions')
  const [identity, ...details] = columns.filter(column => column !== selection && column !== actions)

  return <>
    <div className={rows.length ? 'hidden md:block' : undefined}>
      <DataTable columns={columns} data={rows} getRowKey={rowKey} isLoading={isLoading} emptyText={emptyText} />
    </div>
    {!!rows.length && <ul className="worker-records md:hidden" aria-busy={isLoading}>
      {rows.map(row => <li key={rowKey(row)}>
        <div className="flex items-start justify-between gap-4">
          {identity.cell(row)}
          {selection?.cell(row)}
        </div>
        <dl className="worker-record-details">
          {details.map(column => <div key={column.key} className="worker-record-field">
            <dt>{column.header}</dt>
            <dd>{column.cell(row)}</dd>
          </div>)}
        </dl>
        {actions && <div className="worker-record-actions">{actions.cell(row)}</div>}
      </li>)}
    </ul>}
  </>
}
