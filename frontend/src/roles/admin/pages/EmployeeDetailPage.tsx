import { Button } from '@heroui/react'
import { KeyRound, Pencil, UserPlus } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useParams } from 'react-router'
import { DetailRow, DetailRows } from '@/components/common/DetailGroups'
import { EmptyState } from '@/components/common/EmptyState'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { PageHeader } from '@/components/common/PageHeader'
import { RowActions } from '@/components/common/RowActions'
import { Section } from '@/components/common/Section'
import { ROUTES } from '@/constants/routes'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import type { EmployeeResponse, UserAccountResponse } from '@/types/account'
import { AccountStatusBadge, EmployeeStatusBadge } from '@/domains/account/components/AccountBadges'
import { roleLabel, permissionGroupLabel } from '@/domains/account/constants/accountPolicy'
import { useEmployee, usePermissions, useRoles, useUserAccount } from '@/domains/account/hooks/useAccountAdmin'
import { AccountDialogs, type AccountDialogState, EmployeeFormDialog, EmployeeStatusDialog } from '../components/AccountDialogs'

/**
 * Employee detail (UC-SA-06) with its sign-in account (UC-SA-02…05) on the same screen: the record and the account are
 * managed together, whichever list the admin came from (Employees or User Accounts).
 */
export function EmployeeDetailPage() {
  const { t } = useTranslation('admin')
  const errorMessage = useApiErrorMessage()
  const id = Number(useParams().employeeId)
  const { data: employee, isLoading, error, errorUpdatedAt } = useEmployee(Number.isFinite(id) ? id : null)
  const account = useUserAccount(employee?.linkedUser?.id ?? null)
  const [editing, setEditing] = useState(false)
  const [changingStatus, setChangingStatus] = useState(false)
  const [dialog, setDialog] = useState<AccountDialogState | null>(null)
  const back = { to: ROUTES.EMPLOYEES, label: t('employees.title') }

  if (isLoading)
    return (
      <>
        <PageHeader back={back} title={t('employees.title')} />
        <p className="text-sm text-muted">{t('loading')}</p>
      </>
    )
  if (!employee)
    return (
      <>
        <PageHeader back={back} title={t('employees.title')} />
        {error && <FeedbackNotice status="danger" message={errorMessage(error)} eventKey={errorUpdatedAt} />}
        <EmptyState title={t('employees.notFound')} />
      </>
    )

  const department = t(`departments.${employee.department}`, { defaultValue: employee.department })
  return (
    <>
      <PageHeader
        back={back}
        title={employee.fullName}
        meta={<EmployeeStatusBadge status={employee.status} />}
        description={[employee.employeeCode, department, employee.position].filter(Boolean).join(' · ')}
        actions={
          <>
            <Button variant="outline" onPress={() => setChangingStatus(true)}>
              {employee.status === 'ACTIVE' ? t('employees.deactivate') : t('employees.activate')}
            </Button>
            <Button variant="primary" onPress={() => setEditing(true)}>
              <Pencil size={15} aria-hidden="true" />
              {t('employees.editProfile')}
            </Button>
          </>
        }
      />
      <div className="grid items-start gap-5 xl:grid-cols-[minmax(0,5fr)_minmax(0,7fr)]">
        <Section title={t('employees.profile')}>
          <DetailRows>
            <DetailRow label={t('employees.code')} numeric>
              {employee.employeeCode}
            </DetailRow>
            <DetailRow label={t('employees.fullName')}>{employee.fullName}</DetailRow>
            <DetailRow label={t('employees.department')}>{department}</DetailRow>
            <DetailRow label={t('employees.position')}>{employee.position}</DetailRow>
            <DetailRow label={t('users.phone')} numeric>
              {employee.phone}
            </DetailRow>
            {employee.department === 'SALES' && (
              <DetailRow label={t('employees.salesCode')} numeric>
                {employee.salesCode}
              </DetailRow>
            )}
            <DetailRow label={t('columns.status')}>
              <EmployeeStatusBadge status={employee.status} />
            </DetailRow>
          </DetailRows>
        </Section>
        <AccountSection employee={employee} account={account.data} loading={account.isLoading} onDialog={setDialog} />
      </div>
      {editing && <EmployeeFormDialog employee={employee} onClose={() => setEditing(false)} />}
      {changingStatus && <EmployeeStatusDialog employee={employee} account={account.data} onClose={() => setChangingStatus(false)} />}
      <AccountDialogs dialog={dialog} onChange={setDialog} />
    </>
  )
}

/** The sign-in account of the employee: its facts and every account action, or the way to create one. */
function AccountSection({
  employee,
  account,
  loading,
  onDialog,
}: {
  employee: EmployeeResponse
  account: UserAccountResponse | undefined
  loading: boolean
  onDialog: (dialog: AccountDialogState) => void
}) {
  const { t } = useTranslation('admin')
  const roles = useRoles()
  const permissions = usePermissions()
  const working = employee.status === 'ACTIVE'

  if (!employee.linkedUser)
    return (
      <Section title={t('employees.accountSection')} description={t('employees.accountSectionHint')}>
        <div className="grid justify-items-start gap-3 text-sm">
          <p>{working ? t('employees.noAccountText') : t('employees.inactiveNoAccount')}</p>
          <Button variant="primary" isDisabled={!working} onPress={() => onDialog({ kind: 'form', account: null, employee })}>
            <UserPlus size={15} aria-hidden="true" />
            {t('employees.createAccount')}
          </Button>
        </div>
      </Section>
    )
  if (loading || !account)
    return (
      <Section title={t('employees.accountSection')}>
        <p className="text-sm text-muted">{t('loading')}</p>
      </Section>
    )

  const granted = new Set(
    (roles.data?.content ?? []).filter(role => account.roles.some(item => item.id === role.id)).flatMap(role => role.permissionCodes),
  )
  const groups = [...new Set((permissions.data ?? []).filter(row => granted.has(row.code)).map(row => row.group))]
  // BE activate also unlocks a LOCKED account (failed sign-ins) and resets its counter; a LOCKED one can still be deactivated.
  const canActivate = account.status !== 'ACTIVE' && working
  const canDeactivate = account.status !== 'INACTIVE'
  return (
    <Section
      title={t('employees.accountSection')}
      description={t('employees.accountSectionHint')}
      actions={
        <RowActions
          menuLabel={t('users.moreActions', { name: account.username })}
          menu={[
            { id: 'contact', label: t('users.editContact'), onAction: () => onDialog({ kind: 'form', account }) },
            {
              id: 'password',
              label: t('users.resetPassword'),
              onAction: () => onDialog({ kind: 'action', account, action: 'reset-password' }),
            },
            { id: 'pin', label: t('users.resetPin'), onAction: () => onDialog({ kind: 'action', account, action: 'reset-pin' }) },
            ...(canActivate
              ? [{ id: 'activate', label: t('users.activate'), onAction: () => onDialog({ kind: 'action', account, action: 'activate' }) }]
              : []),
            ...(canDeactivate
              ? [
                  {
                    id: 'deactivate',
                    label: t('users.deactivate'),
                    danger: true,
                    onAction: () => onDialog({ kind: 'action', account, action: 'deactivate' }),
                  },
                ]
              : []),
          ]}
        >
          <Button size="sm" variant="outline" onPress={() => onDialog({ kind: 'roles', account })}>
            <KeyRound size={14} aria-hidden="true" />
            {t('users.assignRoles')}
          </Button>
        </RowActions>
      }
    >
      <div className="grid gap-4">
        {account.status !== 'ACTIVE' && !working &&<p className="text-sm text-[#475569]">{t('employees.inactiveAccountHint')}</p>}
        <DetailRows>
          <DetailRow label={t('users.username')}>
            <span className="font-semibold">{account.username}</span>
          </DetailRow>
          <DetailRow label={t('columns.status')}>
            <AccountStatusBadge status={account.status} />
          </DetailRow>
          <DetailRow label={t('users.email')}>{account.email}</DetailRow>
          <DetailRow label={t('users.phone')} numeric>
            {account.phone}
          </DetailRow>
          <DetailRow label={t('users.roles')}>{account.roles.map(roleLabel).join(', ')}</DetailRow>
          <DetailRow label={t('employees.permissionGroups')}>{groups.map(permissionGroupLabel).join(', ')}</DetailRow>
          <DetailRow label={t('users.password')}>
            {account.mustChangePassword ? t('users.tempPassword') : t('users.passwordChanged')}
          </DetailRow>
        </DetailRows>
      </div>
    </Section>
  )
}
