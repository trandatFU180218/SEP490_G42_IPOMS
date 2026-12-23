import { Button, Description } from '@heroui/react'
import { Plus } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, useNavigate } from 'react-router'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { FilterSelect } from '@/components/common/FilterSelect'
import { PageHeader } from '@/components/common/PageHeader'
import { Pagination } from '@/components/common/Pagination'
import { RowActions } from '@/components/common/RowActions'
import { SearchField } from '@/components/common/SearchField'
import { FilterBar } from '@/components/common/Toolbar'
import { ROUTES } from '@/constants/routes'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { useAllOption } from '@/hooks/useAllOption'
import { useDebounce } from '@/hooks/useDebounce'
import type { AccountStatus, UserAccountResponse } from '@/types/account'
import { AccountStatusBadge } from '@/domains/account/components/AccountBadges'
import {
  ACCOUNT_KEYWORD_MAX,
  ACCOUNT_STATUSES,
  ACCOUNT_STATUS_TONE,
  internalRoles,
  roleLabel,
} from '@/domains/account/constants/accountPolicy'
import { useRoles, useUserAccounts } from '@/domains/account/hooks/useAccountAdmin'
import { AccountDialogs, type AccountDialogState } from '../components/AccountDialogs'

const ALL = 'ALL'

/**
 * User Accounts (UC-SA-02): internal accounts linked to employees. Dealer / Branch accounts are created by the Sales
 * (UC-SL-02/04), not here. A row opens the Employee detail of the account (record + account together); the row menu keeps the
 * quick actions: Assign Roles (UC-SA-03), Lock / Unlock (UC-SA-04), Reset Password or PIN (UC-SA-05). Credentials are never
 * shown, except a new PIN once (PENDING: PIN delivery mechanism).
 */
export function UserListPage() {
  const { t } = useTranslation('admin')
  const allOf = useAllOption()
  const errorMessage = useApiErrorMessage()
  const navigate = useNavigate()
  const [keyword, setKeyword] = useState('')
  const [roleId, setRoleId] = useState(ALL)
  const [status, setStatus] = useState<AccountStatus | typeof ALL>(ALL)
  const [page, setPage] = useState(0)
  const [dialog, setDialog] = useState<AccountDialogState | null>(null)
  const search = useDebounce(keyword.trim())
  const roles = useRoles()
  const { data, isLoading, isFetching, error, errorUpdatedAt } = useUserAccounts({
    keyword: search || undefined,
    roleId: roleId === ALL ? undefined : Number(roleId),
    status: status === ALL ? undefined : status,
    page,
    size: 20,
  })
  const changed = keyword !== '' || roleId !== ALL || status !== ALL
  const reset = (apply: () => void) => {
    apply()
    setPage(0)
  }
  const open = (row: UserAccountResponse) => {
    if (row.employee) navigate(generatePath(ROUTES.EMPLOYEE_DETAIL, { employeeId: String(row.employee.id) }))
  }

  const columns: DataTableColumn<UserAccountResponse>[] = [
    {
      key: 'username',
      header: t('users.username'),
      cell: row => (
        <div className="grid">
          <span className="font-semibold text-foreground">{row.username}</span>
          <small>{row.email ?? '-'}</small>
        </div>
      ),
    },
    {
      key: 'employee',
      header: t('users.employee'),
      cell: row =>
        row.employee ? (
          <div className="grid">
            <span>{row.employee.fullName}</span>
            <Description>{row.employee.employeeCode}</Description>
            <Description>{t(`departments.${row.employee.department}`, { defaultValue: row.employee.department })}</Description>
          </div>
        ) : (
          '-'
        ),
    },
    { key: 'roles', header: t('users.roles'), wrap: true, cell: row => row.roles.map(roleLabel).join(', ') || '-' },
    { key: 'status', header: t('columns.status'), cell: row => <AccountStatusBadge status={row.status} /> },
    {
      key: 'actions',
      header: t('columns.actions'),
      cell: row => (
        <RowActions
          menuLabel={t('users.moreActions', { name: row.username })}
          menu={[
            { id: 'contact', label: t('users.editContact'), onAction: () => setDialog({ kind: 'form', account: row }) },
            {
              id: 'password',
              label: t('users.resetPassword'),
              onAction: () => setDialog({ kind: 'action', account: row, action: 'reset-password' }),
            },
            ...(row.employee
              ? [
                  {
                    id: 'pin',
                    label: t('users.resetPin'),
                    onAction: () => setDialog({ kind: 'action', account: row, action: 'reset-pin' }),
                  },
                ]
              : []),
            // BE activate also unlocks a LOCKED account (failed sign-ins); a LOCKED one can still be deactivated.
            ...(row.status !== 'ACTIVE'
              ? [{ id: 'activate', label: t('users.activate'), onAction: () => setDialog({ kind: 'action', account: row, action: 'activate' }) }]
              : []),
            ...(row.status !== 'INACTIVE'
              ? [
                  {
                    id: 'deactivate',
                    label: t('users.deactivate'),
                    danger: true,
                    onAction: () => setDialog({ kind: 'action', account: row, action: 'deactivate' }),
                  },
                ]
              : []),
          ]}
        >
          <Button size="sm" variant="outline" onPress={() => setDialog({ kind: 'roles', account: row })}>
            {t('users.assignRoles')}
          </Button>
        </RowActions>
      ),
    },
  ]

  return (
    <>
      <PageHeader
        title={t('users.title')}
        description={t('users.description')}
        actions={
          <Button variant="primary" onPress={() => setDialog({ kind: 'form', account: null })}>
            <Plus size={15} aria-hidden="true" />
            {t('users.create')}
          </Button>
        }
      />
      {error && <FeedbackNotice status="danger" message={errorMessage(error)} eventKey={errorUpdatedAt} />}
      <FilterBar label={t('filters')}>
        <SearchField
          className="flex-1 basis-[240px]"
          label={t('users.search')}
          maxLength={ACCOUNT_KEYWORD_MAX}
          value={keyword}
          onChange={event => reset(() => setKeyword(event.target.value))}
        />
        <FilterSelect
          label={t('users.role')}
          value={roleId}
          className="sm:w-56"
          onChange={value => reset(() => setRoleId(value))}
          options={[
            { id: ALL, label: allOf(t('users.role')) },
            ...internalRoles(roles.data?.content).map(role => ({ id: String(role.id), label: roleLabel(role) })),
          ]}
        />
        <FilterSelect
          label={t('columns.status')}
          value={status}
          onChange={value => reset(() => setStatus(value as AccountStatus | typeof ALL))}
          options={[
            { id: ALL, label: allOf(t('columns.status')) },
            ...ACCOUNT_STATUSES.map(id => ({ id, label: t(`accountStatus.${id}`), tone: ACCOUNT_STATUS_TONE[id] })),
          ]}
        />
        {changed && (
          <Button
            variant="ghost"
            onPress={() =>
              reset(() => {
                setKeyword('')
                setRoleId(ALL)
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
        label={t('users.title')}
        emptyText={t('noMatches')}
        onRowClick={open}
      />
      {data && <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements} onPageChange={setPage} />}
      <AccountDialogs dialog={dialog} onChange={setDialog} />
    </>
  )
}
