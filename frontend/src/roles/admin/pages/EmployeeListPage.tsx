import { Button } from '@heroui/react'
import { Plus, UserPlus } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, useNavigate } from 'react-router'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { FilterSelect } from '@/components/common/FilterSelect'
import { PageHeader } from '@/components/common/PageHeader'
import { Pagination } from '@/components/common/Pagination'
import { SearchField } from '@/components/common/SearchField'
import { FilterBar } from '@/components/common/Toolbar'
import { ROUTES } from '@/constants/routes'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { useAllOption } from '@/hooks/useAllOption'
import { useDebounce } from '@/hooks/useDebounce'
import type { EmployeeResponse, EmployeeStatus } from '@/types/account'
import { AccountStatusBadge, EmployeeStatusBadge } from '@/domains/account/components/AccountBadges'
import { ACCOUNT_KEYWORD_MAX, DEPARTMENTS } from '@/domains/account/constants/accountPolicy'
import { useEmployees } from '@/domains/account/hooks/useAccountAdmin'
import { AccountDialogs, type AccountDialogState, EmployeeFormDialog } from '../components/AccountDialogs'

const ALL = 'ALL'
const employeeDetailPath = (id: number) => generatePath(ROUTES.EMPLOYEE_DETAIL, { employeeId: String(id) })

/**
 * Employees (UC-SA-06): employee records independent of accounts (creating an employee does not create an account; a
 * production worker may have none). A row opens the Employee detail, where the record and its account are managed; a working
 * employee without an account gets "Create account" right on the row.
 */
export function EmployeeListPage() {
  const { t } = useTranslation('admin')
  const allOf = useAllOption()
  const errorMessage = useApiErrorMessage()
  const navigate = useNavigate()
  const [keyword, setKeyword] = useState('')
  const [department, setDepartment] = useState(ALL)
  const [status, setStatus] = useState<EmployeeStatus | typeof ALL>(ALL)
  const [page, setPage] = useState(0)
  const [creating, setCreating] = useState(false)
  const [dialog, setDialog] = useState<AccountDialogState | null>(null)
  const search = useDebounce(keyword.trim())
  const { data, isLoading, isFetching, error, errorUpdatedAt } = useEmployees({
    keyword: search || undefined,
    department: department === ALL ? undefined : department,
    status: status === ALL ? undefined : status,
    page,
    size: 20,
  })
  const changed = keyword !== '' || department !== ALL || status !== ALL
  const reset = (apply: () => void) => {
    apply()
    setPage(0)
  }

  const columns: DataTableColumn<EmployeeResponse>[] = [
    {
      key: 'code',
      header: t('employees.code'),
      cell: row => <span className="font-semibold tabular-nums text-foreground">{row.employeeCode}</span>,
    },
    {
      key: 'name',
      header: t('employees.fullName'),
      cell: row => (
        <div className="grid">
          <span>{row.fullName}</span>
          <small className="tabular-nums">{row.phone ?? '-'}</small>
        </div>
      ),
    },
    {
      key: 'department',
      header: t('employees.departmentPosition'),
      cell: row => (
        <div className="grid">
          <span>{t(`departments.${row.department}`, { defaultValue: row.department })}</span>
          <small>{row.position ?? '-'}</small>
        </div>
      ),
    },
    { key: 'status', header: t('columns.status'), cell: row => <EmployeeStatusBadge status={row.status} /> },
    {
      key: 'account',
      header: t('employees.account'),
      cell: row =>
        row.linkedUser ? (
          <div className="flex items-center gap-2">
            <span className="font-medium">{row.linkedUser.username}</span>
            <AccountStatusBadge status={row.linkedUser.status} />
          </div>
        ) : row.status === 'ACTIVE' ? (
          <Button size="sm" variant="outline" onPress={() => setDialog({ kind: 'form', account: null, employee: row })}>
            <UserPlus size={14} aria-hidden="true" />
            {t('employees.createAccount')}
          </Button>
        ) : (
          <span className="text-muted">{t('employees.noAccount')}</span>
        ),
    },
  ]

  return (
    <>
      <PageHeader
        title={t('employees.title')}
        description={t('employees.description')}
        actions={
          <Button variant="primary" onPress={() => setCreating(true)}>
            <Plus size={15} aria-hidden="true" />
            {t('employees.create')}
          </Button>
        }
      />
      {error && <FeedbackNotice status="danger" message={errorMessage(error)} eventKey={errorUpdatedAt} />}
      <FilterBar label={t('filters')}>
        <SearchField
          className="flex-1 basis-[240px]"
          label={t('employees.search')}
          maxLength={ACCOUNT_KEYWORD_MAX}
          value={keyword}
          onChange={event => reset(() => setKeyword(event.target.value))}
        />
        <FilterSelect
          label={t('employees.department')}
          value={department}
          className="sm:w-52"
          onChange={value => reset(() => setDepartment(value))}
          options={[
            { id: ALL, label: allOf(t('employees.department')) },
            ...DEPARTMENTS.map(id => ({ id, label: t(`departments.${id}`) })),
          ]}
        />
        <FilterSelect
          label={t('columns.status')}
          value={status}
          onChange={value => reset(() => setStatus(value as EmployeeStatus | typeof ALL))}
          options={[
            { id: ALL, label: allOf(t('columns.status')) },
            { id: 'ACTIVE', label: t('employeeStatus.ACTIVE'), tone: 'success' },
            { id: 'INACTIVE', label: t('employeeStatus.INACTIVE'), tone: 'neutral' },
          ]}
        />
        {changed && (
          <Button
            variant="ghost"
            onPress={() =>
              reset(() => {
                setKeyword('')
                setDepartment(ALL)
                setStatus(ALL)
              })
            }
          >
            {t('clear')}
          </Button>
        )}
      </FilterBar>
      <DataTable
        columns={columns}
        data={data?.content}
        getRowKey={row => row.id}
        isLoading={isLoading || isFetching}
        label={t('employees.title')}
        emptyText={t('noMatches')}
        onRowClick={row => navigate(employeeDetailPath(row.id))}
      />
      {data && <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements} onPageChange={setPage} />}
      {creating && (
        <EmployeeFormDialog
          employee={null}
          onClose={() => setCreating(false)}
          onCreated={saved => navigate(employeeDetailPath(saved.id))}
        />
      )}
      <AccountDialogs dialog={dialog} onChange={setDialog} />
    </>
  )
}
