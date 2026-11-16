import { Alert, Button } from '@heroui/react'
import { Plus } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { DescriptionItem, DescriptionList } from '@/components/common/DescriptionList'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { FilterSelect } from '@/components/common/FilterSelect'
import { CheckList, SelectField, TextInput } from '@/components/common/FormFields'
import { PageHeader } from '@/components/common/PageHeader'
import { Pagination } from '@/components/common/Pagination'
import { RowActions } from '@/components/common/RowActions'
import { SearchField } from '@/components/common/SearchField'
import { FilterBar } from '@/components/common/Toolbar'
import { apiErrorField, useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { useAllOption } from '@/hooks/useAllOption'
import { useDebounce } from '@/hooks/useDebounce'
import { notify } from '@/services/feedbackStore'
import type { AccountStatus, RoleResponse, UserAccountResponse } from '@/types/account'
import { formatDateTime } from '@/utils/format'
import { AccountStatusBadge } from '@/domains/account/components/AccountBadges'
import { ACCOUNT_KEYWORD_MAX, ACCOUNT_STATUSES, DEALER_ROLE_CODES, EMAIL_PATTERN, PHONE_PATTERN, USERNAME_PATTERN, ACCOUNT_STATUS_TONE } from '@/domains/account/constants/accountPolicy'
import {
  type AccountAction, useAccountAction, useAssignRoles, useCreateUser, useEmployees, usePermissions, useResetPin, useRoles, useUpdateUser, useUserAccounts,
} from '@/domains/account/hooks/useAccountAdmin'

const ALL = 'ALL'
type Dialog = { kind: 'form'; account: UserAccountResponse | null } | { kind: 'roles'; account: UserAccountResponse }
  | { kind: 'action'; account: UserAccountResponse; action: AccountAction | 'reset-pin' } | { kind: 'pin'; username: string; employeeCode: string; pin: string | null; created: boolean }

/** Roles an internal account may hold: not deleted, not a dealer role (or a custom role based on one). */
const internalRoles = (roles: RoleResponse[] | undefined) => (roles ?? []).filter(role => !DEALER_ROLE_CODES.includes(role.baseRole.code))

/**
 * User Accounts (UC-SA-02): internal accounts linked to employees. Dealer / Branch accounts are created by the Sales
 * (UC-SL-02/04), not here. Row actions: View / Edit, Assign Roles (UC-SA-03), Activate / Deactivate (UC-SA-04), Reset
 * Password or PIN (UC-SA-05). Credentials are never shown, except a new PIN once (PENDING: PIN delivery mechanism).
 */
export function UserListPage() {
  const { t } = useTranslation('admin'); const allOf = useAllOption(); const errorMessage = useApiErrorMessage()
  const [keyword, setKeyword] = useState('')
  const [employeeId, setEmployeeId] = useState(ALL)
  const [roleId, setRoleId] = useState(ALL)
  const [status, setStatus] = useState<AccountStatus | typeof ALL>(ALL)
  const [page, setPage] = useState(0)
  const [dialog, setDialog] = useState<Dialog | null>(null)
  const search = useDebounce(keyword.trim())
  const roles = useRoles()
  const employees = useEmployees({ page: 0, size: 200 })
  const { data, isLoading, isFetching, error, errorUpdatedAt } = useUserAccounts({ keyword: search || undefined, employeeId: employeeId === ALL ? undefined : Number(employeeId),
    roleId: roleId === ALL ? undefined : Number(roleId), status: status === ALL ? undefined : status, page, size: 20 })
  const changed = keyword !== '' || employeeId !== ALL || roleId !== ALL || status !== ALL
  const reset = (apply: () => void) => { apply(); setPage(0) }

  const columns: DataTableColumn<UserAccountResponse>[] = [
    { key: 'username', header: t('users.username'), cell: row => <div className="grid"><span className="font-semibold text-foreground">{row.username}</span><small>{row.email ?? '-'}</small></div> },
    { key: 'employee', header: t('users.employee'), cell: row => row.employee ? <div className="grid"><span>{row.employee.fullName}</span><small className="tabular-nums">{row.employee.employeeCode}</small></div> : '-' },
    { key: 'roles', header: t('users.roles'), wrap: true, cell: row => row.roles.map(role => role.name).join(', ') || '-' },
    { key: 'status', header: t('columns.status'), cell: row => <AccountStatusBadge status={row.status} /> },
    { key: 'lastLogin', header: t('users.lastLogin'), cell: row => <span className="tabular-nums">{formatDateTime(row.lastLoginAt)}</span> },
    { key: 'actions', header: t('columns.actions'), cell: row => <RowActions menuLabel={t('users.moreActions', { name: row.username })} menu={[
      { id: 'roles', label: t('users.assignRoles'), onAction: () => setDialog({ kind: 'roles', account: row }) },
      { id: 'password', label: t('users.resetPassword'), onAction: () => setDialog({ kind: 'action', account: row, action: 'reset-password' }) },
      ...(row.employee ? [{ id: 'pin', label: t('users.resetPin'), onAction: () => setDialog({ kind: 'action', account: row, action: 'reset-pin' }) }] : []),
      row.status === 'INACTIVE'
        ? { id: 'activate', label: t('users.activate'), onAction: () => setDialog({ kind: 'action', account: row, action: 'activate' }) }
        : { id: 'deactivate', label: t('users.deactivate'), danger: true, onAction: () => setDialog({ kind: 'action', account: row, action: 'deactivate' }) },
    ]}>
      <Button size="sm" variant="outline" onPress={() => setDialog({ kind: 'form', account: row })}>{t('viewEdit')}</Button>
    </RowActions> },
  ]

  return <>
    <PageHeader title={t('users.title')} description={t('users.description')}
      actions={<Button variant="primary" onPress={() => setDialog({ kind: 'form', account: null })}><Plus size={15} aria-hidden="true" />{t('users.create')}</Button>} />
    {error && <FeedbackNotice status="danger" message={errorMessage(error)} eventKey={errorUpdatedAt} />}
    <FilterBar label={t('filters')}>
      <SearchField className="flex-1 basis-[240px]" label={t('users.search')} maxLength={ACCOUNT_KEYWORD_MAX} value={keyword} onChange={event => reset(() => setKeyword(event.target.value))} />
      <FilterSelect label={t('users.employee')} value={employeeId} className="sm:w-56" onChange={value => reset(() => setEmployeeId(value))}
        options={[{ id: ALL, label: allOf(t('users.employee')) }, ...(employees.data?.content ?? []).map(row => ({ id: String(row.id), label: `${row.employeeCode} · ${row.fullName}` }))]} />
      <FilterSelect label={t('users.role')} value={roleId} onChange={value => reset(() => setRoleId(value))}
        options={[{ id: ALL, label: allOf(t('users.role')) }, ...internalRoles(roles.data?.content).map(role => ({ id: String(role.id), label: role.name }))]} />
      <FilterSelect label={t('columns.status')} value={status} onChange={value => reset(() => setStatus(value as AccountStatus | typeof ALL))}
        options={[{ id: ALL, label: allOf(t('columns.status')) }, ...ACCOUNT_STATUSES.map(id => ({ id, label: t(`accountStatus.${id}`), tone: ACCOUNT_STATUS_TONE[id] }))]} />
      {changed && <Button variant="ghost" onPress={() => reset(() => { setKeyword(''); setEmployeeId(ALL); setRoleId(ALL); setStatus(ALL) })}>{t('clear')}</Button>}
    </FilterBar>
    <DataTable columns={columns} data={data?.content} getRowKey={row => row.id} isLoading={isLoading || isFetching} label={t('users.title')} emptyText={t('noMatches')} />
    {data && <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements} onPageChange={setPage} />}

    {dialog?.kind === 'form' && <AccountFormDialog account={dialog.account} roles={internalRoles(roles.data?.content)} onClose={() => setDialog(null)}
      onCreated={result => setDialog({ kind: 'pin', username: result.username, employeeCode: result.employee?.employeeCode ?? '', pin: result.pin, created: true })} />}
    {dialog?.kind === 'roles' && <AssignRolesDialog account={dialog.account} roles={internalRoles(roles.data?.content)} onClose={() => setDialog(null)} />}
    {dialog?.kind === 'action' && <AccountActionDialog account={dialog.account} action={dialog.action} onClose={() => setDialog(null)}
      onPin={result => setDialog({ kind: 'pin', username: dialog.account.username, employeeCode: result.employeeCode, pin: result.pin, created: false })} />}
    {dialog?.kind === 'pin' && <AppModal open title={dialog.created ? t('users.createdTitle') : t('users.pinResetTitle')} onClose={() => setDialog(null)}
      footer={<Button variant="primary" onPress={() => setDialog(null)}>{t('close')}</Button>}>
      <div className="grid gap-3 text-sm">
        {dialog.created && <p>{t('users.createdMessage', { username: dialog.username })}</p>}
        <DescriptionList columns={2}>
          <DescriptionItem label={t('employees.code')}><span className="tabular-nums">{dialog.employeeCode || '-'}</span></DescriptionItem>
          <DescriptionItem label={t('users.newPin')}><span className="text-lg font-semibold tabular-nums tracking-widest text-foreground">{dialog.pin ?? '-'}</span></DescriptionItem>
        </DescriptionList>
        {/* PENDING: PIN delivery mechanism not decided (UC-SA-05 step 8); shown once here. */}
        <Alert status="warning"><Alert.Content><Alert.Description>{t('users.pinOnce')}</Alert.Description></Alert.Content></Alert>
      </div>
    </AppModal>}
  </>
}

/** Create (UC-SA-02 flow 6.1) or view / edit (flow 6.2: e-mail and phone only) an internal account. */
function AccountFormDialog({ account, roles, onClose, onCreated }: {
  account: UserAccountResponse | null; roles: RoleResponse[]; onClose: () => void
  onCreated: (result: UserAccountResponse & { pin: string | null }) => void
}) {
  const { t } = useTranslation('admin'); const { t: tc } = useTranslation(); const errorMessage = useApiErrorMessage()
  const create = useCreateUser(); const update = useUpdateUser()
  const employees = useEmployees({ status: 'ACTIVE', page: 0, size: 200 })
  const [username, setUsername] = useState(account?.username ?? '')
  const [employeeId, setEmployeeId] = useState('')
  const [email, setEmail] = useState(account?.email ?? '')
  const [phone, setPhone] = useState(account?.phone ?? '')
  const [roleIds, setRoleIds] = useState<string[]>([])
  const [showErrors, setShowErrors] = useState(false)
  const [server, setServer] = useState<{ field?: string; message: string } | null>(null)
  const busy = create.isPending || update.isPending
  const eligible = (employees.data?.content ?? []).filter(row => !row.linkedUser)
  const fieldError = (field: string) => (server?.field === field ? server.message : null)
  const errors = {
    username: account ? null : !username.trim() ? tc('validation.required', { field: t('users.username') }) : !USERNAME_PATTERN.test(username.trim()) ? t('users.usernameRule') : fieldError('username'),
    employeeId: account ? null : !employeeId ? tc('validation.required', { field: t('users.employee') }) : fieldError('employeeId'),
    email: !email.trim() ? tc('validation.required', { field: t('users.email') }) : !EMAIL_PATTERN.test(email.trim()) ? tc('validation.format', { field: t('users.email') }) : fieldError('email'),
    phone: !phone.trim() ? tc('validation.required', { field: t('users.phone') }) : !PHONE_PATTERN.test(phone.trim()) ? t('phoneRule') : fieldError('phone'),
    roleIds: account ? null : !roleIds.length ? t('users.roleRequired') : fieldError('roleIds'),
  }
  const dirty = account ? email !== (account.email ?? '') || phone !== (account.phone ?? '') : !!(username || employeeId || email || phone || roleIds.length)
  const save = () => {
    setShowErrors(true)
    if (Object.values(errors).some(Boolean)) return
    const onError = (error: Error) => setServer({ field: apiErrorField(error), message: errorMessage(error) })
    if (account) {
      update.mutate({ id: account.id, body: { email: email.trim(), phone: phone.trim(), version: account.version } }, {
        onSuccess: () => { notify('success', t('saved')); onClose() }, onError,
      })
    } else {
      create.mutate({ username: username.trim(), employeeId: Number(employeeId), email: email.trim(), phone: phone.trim(), roleIds: roleIds.map(Number) }, {
        onSuccess: result => { notify('success', t('saved')); onCreated(result) }, onError,
      })
    }
  }
  const change = (apply: () => void) => { apply(); setServer(null) }

  return <AppModal open size="lg" form dirty={dirty} busy={busy} onClose={onClose} title={account ? t('users.editTitle', { name: account.username }) : t('users.create')}
    footer={<><Button variant="outline" isDisabled={busy} onPress={onClose}>{tc('cancel')}</Button><Button variant="primary" isPending={busy} onPress={save}>{t('save')}</Button></>}>
    <div className="grid gap-4">
      <p className="text-sm text-muted">{t('users.formNote')}</p>
      {server && !server.field && <Alert status="danger"><Alert.Content><Alert.Description>{server.message}</Alert.Description></Alert.Content></Alert>}
      <div className="grid gap-4 sm:grid-cols-2">
        <TextInput label={t('users.username')} isRequired value={username} onChange={value => change(() => setUsername(value))} isReadOnly={!!account} maxLength={50} error={errors.username} forceError={showErrors} />
        {account
          ? <TextInput label={t('users.employee')} value={account.employee ? `${account.employee.employeeCode} · ${account.employee.fullName}` : '-'} onChange={() => undefined} isReadOnly />
          : <SelectField label={t('users.employee')} isRequired value={employeeId} onChange={value => change(() => setEmployeeId(value))} placeholder={t('select')}
            error={showErrors ? errors.employeeId : null} options={eligible.map(row => ({ id: String(row.id), label: `${row.employeeCode} · ${row.fullName}` }))} />}
        <TextInput label={t('users.email')} isRequired value={email} onChange={value => change(() => setEmail(value))} maxLength={100} error={errors.email} forceError={showErrors} />
        <TextInput label={t('users.phone')} isRequired value={phone} onChange={value => change(() => setPhone(value))} maxLength={10} inputMode="numeric" error={errors.phone} forceError={showErrors} />
      </div>
      {account
        ? <DescriptionList columns={2}>
          <DescriptionItem label={t('users.roles')}>{account.roles.map(role => role.name).join(', ') || '-'}</DescriptionItem>
          <DescriptionItem label={t('columns.status')}><AccountStatusBadge status={account.status} /></DescriptionItem>
        </DescriptionList>
        : <CheckList label={t('users.initialRoles')} value={roleIds} onChange={value => change(() => setRoleIds(value))} error={showErrors ? errors.roleIds : null}
          options={roles.map(role => ({ id: String(role.id), label: role.name, description: role.type === 'CUSTOM' ? t('roles.basedOn', { name: role.baseRole.name }) : undefined }))} />}
    </div>
  </AppModal>
}

/** Assign Roles (UC-SA-03): current roles, compatible options and the resulting permission groups for review. */
function AssignRolesDialog({ account, roles, onClose }: { account: UserAccountResponse; roles: RoleResponse[]; onClose: () => void }) {
  const { t } = useTranslation('admin'); const { t: tc } = useTranslation(); const errorMessage = useApiErrorMessage()
  const assign = useAssignRoles(); const permissions = usePermissions()
  const [roleIds, setRoleIds] = useState(account.roles.map(role => String(role.id)))
  const [serverError, setServerError] = useState<string | null>(null)
  const unchanged = [...roleIds].sort().join() === account.roles.map(role => String(role.id)).sort().join()
  const granted = new Set(roles.filter(role => roleIds.includes(String(role.id))).flatMap(role => role.permissionCodes))
  const groups = [...new Set((permissions.data ?? []).filter(row => granted.has(row.code)).map(row => row.group))]
  const save = () => {
    if (!roleIds.length) { setServerError(t('users.roleRequired')); return }
    if (unchanged) { onClose(); return }
    assign.mutate({ id: account.id, body: { roleIds: roleIds.map(Number), version: account.version } }, {
      onSuccess: () => { notify('success', t('saved')); onClose() },
      onError: error => setServerError(errorMessage(error)),
    })
  }
  return <AppModal open size="lg" form dirty={!unchanged} busy={assign.isPending} onClose={onClose} title={t('users.assignRolesTitle', { name: account.username })}
    footer={<><Button variant="outline" isDisabled={assign.isPending} onPress={onClose}>{tc('cancel')}</Button><Button variant="primary" isPending={assign.isPending} onPress={save}>{t('save')}</Button></>}>
    <div className="grid gap-4">
      <DescriptionList columns={3}>
        <DescriptionItem label={t('users.username')}>{account.username}</DescriptionItem>
        <DescriptionItem label={t('users.employee')}>{account.employee ? `${account.employee.employeeCode} · ${account.employee.fullName}` : '-'}</DescriptionItem>
        <DescriptionItem label={t('columns.status')}><AccountStatusBadge status={account.status} /></DescriptionItem>
      </DescriptionList>
      {serverError && <Alert status="danger"><Alert.Content><Alert.Description>{serverError}</Alert.Description></Alert.Content></Alert>}
      <CheckList label={t('users.roles')} value={roleIds} onChange={value => { setRoleIds(value); setServerError(null) }}
        options={roles.map(role => ({ id: String(role.id), label: role.name, description: role.type === 'CUSTOM' ? t('roles.basedOn', { name: role.baseRole.name }) : undefined }))} />
      <div className="grid gap-1 text-sm">
        <span className="font-medium">{t('users.resultingGroups')}</span>
        <span className="text-muted">{groups.length ? groups.map(group => t(`permissionGroups.${group}`)).join(', ') : '-'}</span>
      </div>
    </div>
  </AppModal>
}

/** Activate / Deactivate (UC-SA-04), Reset Password or PIN (UC-SA-05): confirmation, then the action endpoint. */
function AccountActionDialog({ account, action, onClose, onPin }: {
  account: UserAccountResponse; action: AccountAction | 'reset-pin'; onClose: () => void; onPin: (result: { employeeCode: string; pin: string | null }) => void
}) {
  const { t } = useTranslation('admin'); const { t: tc } = useTranslation(); const errorMessage = useApiErrorMessage()
  const run = useAccountAction(); const resetPin = useResetPin()
  const busy = run.isPending || resetPin.isPending
  const fail = (error: Error) => { notify('danger', errorMessage(error)); onClose() }
  const confirm = () => {
    if (action === 'reset-pin') { resetPin.mutate({ id: account.id, version: account.version }, { onSuccess: onPin, onError: fail }); return }
    run.mutate({ id: account.id, version: account.version, action }, {
      onSuccess: () => { notify('success', t(action === 'reset-password' ? 'users.passwordResetDone' : 'saved', { email: account.email })); onClose() },
      onError: fail,
    })
  }
  return <ConfirmDialog open busy={busy} tone={action === 'deactivate' ? 'danger' : 'primary'} title={t(`users.confirm.${action}.title`)}
    message={t(`users.confirm.${action}.message`, { name: account.username, email: account.email ?? '-', code: account.employee?.employeeCode ?? '-' })}
    confirmLabel={t(`users.confirm.${action}.action`)} cancelLabel={tc('cancel')} onConfirm={confirm} onClose={onClose} />
}
