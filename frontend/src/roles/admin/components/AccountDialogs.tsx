import { Alert, Button, Checkbox } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { SearchableSelectField } from '@/components/common/SearchableSelectField'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { DescriptionItem, DescriptionList } from '@/components/common/DescriptionList'
import { CheckList, SelectField, TextInput } from '@/components/common/FormFields'
import { apiErrorField, useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { notify } from '@/services/feedbackStore'
import type { CreatedUserAccountResponse, EmployeeResponse, EmployeeStatus, RoleResponse, UserAccountResponse } from '@/types/account'
import { AccountStatusBadge } from '@/domains/account/components/AccountBadges'
import {
  DEPARTMENTS,
  EMAIL_PATTERN,
  EMPLOYEE_CODE_PATTERN,
  internalRoles,
  PHONE_PATTERN,
  USERNAME_PATTERN,
  roleLabel,
  permissionGroupLabel,
} from '@/domains/account/constants/accountPolicy'
import {
  type AccountAction,
  useAccountAction,
  useAssignRoles,
  useCreateUser,
  useEmployees,
  usePermissions,
  useResetPin,
  useRoles,
  useSaveEmployee,
  useUpdateUser,
} from '@/domains/account/hooks/useAccountAdmin'

/**
 * Dialogs of the System Admin employee / account screens (UC-SA-02…06), shared by the Employees list, the User Accounts list
 * and the Employee detail so an account is managed the same way wherever it is opened.
 */

const roleOptions = (roles: RoleResponse[], t: (key: string, options?: Record<string, string>) => string) =>
  roles.map(role => ({
    id: String(role.id),
    label: roleLabel(role),
    description: role.type === 'CUSTOM' ? t('roles.basedOn', { name: roleLabel(role.baseRole) }) : undefined,
  }))
/** Username suggested from the employee code (lower case), when it fits the username rule. */
const suggestedUsername = (employee: EmployeeResponse | null | undefined) => {
  const code = employee?.employeeCode.trim().toLowerCase() ?? ''
  return USERNAME_PATTERN.test(code) ? code : ''
}

/** Which account dialog is open. `employee` on 'form': create the account of that employee (fields prefilled, picker hidden). */
export type AccountDialogState =
  | { kind: 'form'; account: UserAccountResponse | null; employee?: EmployeeResponse }
  | { kind: 'roles'; account: UserAccountResponse }
  | { kind: 'action'; account: UserAccountResponse; action: AccountAction | 'reset-pin' }
  /** Credentials shown once (nhóm chốt 25/11: no e-mail): the temporary password and / or the station PIN. */
  | { kind: 'credentials'; username: string; employeeCode: string; pin: string | null; temporaryPassword: string | null; created: boolean }

/** Renders the open account dialog; the result of a creation or PIN reset (shown once) replaces it. */
export function AccountDialogs({
  dialog,
  onChange,
}: {
  dialog: AccountDialogState | null
  onChange: (dialog: AccountDialogState | null) => void
}) {
  const { t } = useTranslation('admin')
  const roles = internalRoles(useRoles().data?.content)
  const close = () => onChange(null)
  if (!dialog) return null
  if (dialog.kind === 'form')
    return (
      <AccountFormDialog
        account={dialog.account}
        employee={dialog.employee}
        roles={roles}
        onClose={close}
        onCreated={result =>
          onChange({
            kind: 'credentials',
            username: result.username,
            employeeCode: result.employee?.employeeCode ?? '',
            pin: result.pin,
            temporaryPassword: result.temporaryPassword,
            created: true,
          })
        }
      />
    )
  if (dialog.kind === 'roles') return <AssignRolesDialog account={dialog.account} roles={roles} onClose={close} />
  if (dialog.kind === 'action')
    return (
      <AccountActionDialog
        account={dialog.account}
        action={dialog.action}
        onClose={close}
        onCredentials={result =>
          onChange({
            kind: 'credentials',
            username: dialog.account.username,
            employeeCode: result.employeeCode ?? dialog.account.employee?.employeeCode ?? '',
            pin: result.pin ?? null,
            temporaryPassword: result.temporaryPassword ?? null,
            created: false,
          })
        }
      />
    )
  const title = dialog.created
    ? t('users.createdTitle')
    : dialog.temporaryPassword
      ? t('users.passwordResetTitle')
      : t('users.pinResetTitle')
  const secret = 'text-lg font-semibold tabular-nums tracking-widest text-foreground'
  return (
    <AppModal
      open
      title={title}
      onClose={close}
      footer={
        <Button variant="primary" onPress={close}>
          {t('close')}
        </Button>
      }
    >
      <div className="grid gap-3 text-sm">
        {dialog.created && (
          <p>
            {dialog.temporaryPassword
              ? t('users.createdShown', { username: dialog.username })
              : t('users.createdMessage', { username: dialog.username })}
          </p>
        )}
        <DescriptionList columns={2}>
          <DescriptionItem label={t('users.username')}>{dialog.username}</DescriptionItem>
          <DescriptionItem label={t('employees.code')}>
            <span className="tabular-nums">{dialog.employeeCode || '-'}</span>
          </DescriptionItem>
          {dialog.temporaryPassword && (
            <DescriptionItem label={t('users.temporaryPassword')}>
              <span className={secret}>{dialog.temporaryPassword}</span>
            </DescriptionItem>
          )}
          {dialog.pin && (
            <DescriptionItem label={t('users.newPin')}>
              <span className={secret}>{dialog.pin}</span>
            </DescriptionItem>
          )}
        </DescriptionList>
        {/* Nhóm chốt 25/11: IPOMS sends no e-mail; the Admin hands the temporary password / PIN over in person. Shown once. */}
        <Alert status="warning">
          <Alert.Content>
            <Alert.Description>{dialog.temporaryPassword ? t('users.credentialsOnce') : t('users.pinOnce')}</Alert.Description>
          </Alert.Content>
        </Alert>
      </div>
    </AppModal>
  )
}

/**
 * Create (UC-SA-02 flow 6.1) or edit the e-mail / phone (flow 6.2) of an internal account. Created from an employee, the
 * employee is fixed, the phone comes from the record and the username is suggested from the employee code.
 */
function AccountFormDialog({
  account,
  employee,
  roles,
  onClose,
  onCreated,
}: {
  account: UserAccountResponse | null
  employee?: EmployeeResponse
  roles: RoleResponse[]
  onClose: () => void
  onCreated: (result: CreatedUserAccountResponse) => void
}) {
  const { t } = useTranslation('admin')
  const { t: tc } = useTranslation()
  const errorMessage = useApiErrorMessage()
  const create = useCreateUser()
  const update = useUpdateUser()
  const employees = useEmployees({ status: 'ACTIVE', page: 0, size: 200 })
  const [username, setUsername] = useState(account?.username ?? suggestedUsername(employee))
  const [employeeId, setEmployeeId] = useState(employee ? String(employee.id) : '')
  const [email, setEmail] = useState(account?.email ?? '')
  const [phone, setPhone] = useState(account?.phone ?? employee?.phone ?? '')
  const [roleIds, setRoleIds] = useState<string[]>([])
  const [showErrors, setShowErrors] = useState(false)
  const [server, setServer] = useState<{ field?: string; message: string } | null>(null)
  const busy = create.isPending || update.isPending
  const eligible = (employees.data?.content ?? []).filter(row => !row.linkedUser)
  const picked = employee ?? eligible.find(row => String(row.id) === employeeId)
  const fieldError = (field: string) => (server?.field === field ? server.message : null)
  const errors = {
    username: account
      ? null
      : !username.trim()
        ? tc('validation.required', { field: t('users.username') })
        : !USERNAME_PATTERN.test(username.trim())
          ? t('users.usernameRule')
          : fieldError('username'),
    employeeId: account ? null : !employeeId ? tc('validation.required', { field: t('users.employee') }) : fieldError('employeeId'),
    email: !email.trim()
      ? tc('validation.required', { field: t('users.email') })
      : !EMAIL_PATTERN.test(email.trim())
        ? tc('validation.format', { field: t('users.email') })
        : fieldError('email'),
    phone: !phone.trim()
      ? tc('validation.required', { field: t('users.phone') })
      : !PHONE_PATTERN.test(phone.trim())
        ? t('phoneRule')
        : fieldError('phone'),
    roleIds: account ? null : !roleIds.length ? t('users.roleRequired') : fieldError('roleIds'),
  }
  const dirty = account
    ? email !== (account.email ?? '') || phone !== (account.phone ?? '')
    : !!(email || roleIds.length || (!employee && (username || employeeId || phone)))
  const save = () => {
    setShowErrors(true)
    if (Object.values(errors).some(Boolean)) return
    const onError = (error: Error) => setServer({ field: apiErrorField(error), message: errorMessage(error) })
    if (account) {
      update.mutate(
        { id: account.id, body: { email: email.trim(), phone: phone.trim(), version: account.version } },
        {
          onSuccess: () => {
            notify('success', t('saved'))
            onClose()
          },
          onError,
        },
      )
    } else {
      create.mutate(
        {
          username: username.trim(),
          employeeId: Number(employeeId),
          email: email.trim(),
          phone: phone.trim(),
          roleIds: roleIds.map(Number),
        },
        {
          onSuccess: result => {
            notify('success', t('saved'))
            onCreated(result)
          },
          onError,
        },
      )
    }
  }
  const change = (apply: () => void) => {
    apply()
    setServer(null)
  }
  // Picking an employee in the general form fills the same suggestions as opening it from that employee.
  const pickEmployee = (value: string) =>
    change(() => {
      const row = eligible.find(item => String(item.id) === value)
      setEmployeeId(value)
      if (row && !username.trim()) setUsername(suggestedUsername(row))
      if (row?.phone && !phone.trim()) setPhone(row.phone)
    })

  return (
    <AppModal
      open
      size="lg"
      form
      dirty={dirty}
      busy={busy}
      onClose={onClose}
      title={
        account
          ? t('users.editTitle', { name: account.username })
          : employee
            ? `${t('users.create')} · ${employee.fullName}`
            : t('users.create')
      }
      footer={
        <>
          <Button variant="outline" isDisabled={busy} onPress={onClose}>
            {tc('cancel')}
          </Button>
          <Button variant="primary" isPending={busy} onPress={save}>
            {t('save')}
          </Button>
        </>
      }
    >
      <div className="grid gap-4">
        {!account && (
          <p className="text-sm text-muted">{employee ? t('users.formNoteFor', { name: employee.fullName }) : t('users.formNote')}</p>
        )}
        {server && !server.field && (
          <Alert status="danger">
            <Alert.Content>
              <Alert.Description>{server.message}</Alert.Description>
            </Alert.Content>
          </Alert>
        )}
        {!account && !employee && employees.data && !eligible.length && (
          <Alert status="warning">
            <Alert.Content>
              <Alert.Description>{t('users.noEligible')}</Alert.Description>
            </Alert.Content>
          </Alert>
        )}
        <div className="grid gap-4 sm:grid-cols-2">
          {account || employee ? (
            <TextInput
              label={t('users.employee')}
              isReadOnly
              onChange={() => undefined}
              value={
                account
                  ? account.employee
                    ? `${account.employee.employeeCode} · ${account.employee.fullName}`
                    : '-'
                  : `${employee?.employeeCode} · ${employee?.fullName}`
              }
            />
          ) : (
            <SearchableSelectField
              label={t('users.employee')}
              isRequired
              value={employeeId}
              onChange={pickEmployee}
              placeholder={t('select')}
              error={showErrors ? errors.employeeId : null}
              options={eligible.map(row => ({ id: String(row.id), label: `${row.employeeCode} · ${row.fullName}` }))}
            />
          )}
          <TextInput
            label={t('users.username')}
            isRequired
            value={username}
            onChange={value => change(() => setUsername(value))}
            isReadOnly={!!account}
            maxLength={50}
            error={errors.username}
            forceError={showErrors}
            description={!account && picked && username === suggestedUsername(picked) && username ? t('users.usernameHint') : undefined}
          />
          <TextInput
            label={t('users.email')}
            isRequired
            value={email}
            onChange={value => change(() => setEmail(value))}
            maxLength={100}
            error={errors.email}
            forceError={showErrors}
            placeholder="ten@congty.vn"
          />
          <TextInput
            label={t('users.phone')}
            isRequired
            value={phone}
            onChange={value => change(() => setPhone(value))}
            maxLength={10}
            inputMode="numeric"
            error={errors.phone}
            forceError={showErrors}
            description={!account && picked?.phone && phone === picked.phone ? t('users.phoneHint') : undefined}
          />
        </div>
        {!account && (
          <CheckList
            label={t('users.initialRoles')}
            value={roleIds}
            onChange={value => change(() => setRoleIds(value))}
            error={showErrors ? errors.roleIds : null}
            options={roleOptions(roles, t)}
          />
        )}
      </div>
    </AppModal>
  )
}

/** Assign Roles (UC-SA-03): current roles, compatible options and the resulting permission groups for review. */
function AssignRolesDialog({ account, roles, onClose }: { account: UserAccountResponse; roles: RoleResponse[]; onClose: () => void }) {
  const { t } = useTranslation('admin')
  const { t: tc } = useTranslation()
  const errorMessage = useApiErrorMessage()
  const assign = useAssignRoles()
  const permissions = usePermissions()
  const [roleIds, setRoleIds] = useState(account.roles.map(role => String(role.id)))
  const [serverError, setServerError] = useState<string | null>(null)
  const unchanged =
    [...roleIds].sort().join() ===
    account.roles
      .map(role => String(role.id))
      .sort()
      .join()
  const granted = new Set(roles.filter(role => roleIds.includes(String(role.id))).flatMap(role => role.permissionCodes))
  const groups = [...new Set((permissions.data ?? []).filter(row => granted.has(row.code)).map(row => row.group))]
  const save = () => {
    if (!roleIds.length) {
      setServerError(t('users.roleRequired'))
      return
    }
    if (unchanged) {
      onClose()
      return
    }
    assign.mutate(
      { id: account.id, body: { roleIds: roleIds.map(Number), version: account.version } },
      {
        onSuccess: () => {
          notify('success', t('saved'))
          onClose()
        },
        onError: error => setServerError(errorMessage(error)),
      },
    )
  }
  return (
    <AppModal
      open
      size="lg"
      form
      dirty={!unchanged}
      busy={assign.isPending}
      onClose={onClose}
      title={t('users.assignRolesTitle', { name: account.username })}
      footer={
        <>
          <Button variant="outline" isDisabled={assign.isPending} onPress={onClose}>
            {tc('cancel')}
          </Button>
          <Button variant="primary" isPending={assign.isPending} onPress={save}>
            {t('save')}
          </Button>
        </>
      }
    >
      <div className="grid gap-4">
        <DescriptionList columns={3}>
          <DescriptionItem label={t('users.username')}>{account.username}</DescriptionItem>
          <DescriptionItem label={t('users.employee')}>
            {account.employee ? `${account.employee.employeeCode} · ${account.employee.fullName}` : '-'}
          </DescriptionItem>
          <DescriptionItem label={t('columns.status')}>
            <AccountStatusBadge status={account.status} />
          </DescriptionItem>
        </DescriptionList>
        {serverError && (
          <Alert status="danger">
            <Alert.Content>
              <Alert.Description>{serverError}</Alert.Description>
            </Alert.Content>
          </Alert>
        )}
        <CheckList
          label={t('users.roles')}
          value={roleIds}
          onChange={value => {
            setRoleIds(value)
            setServerError(null)
          }}
          options={roleOptions(roles, t)}
        />
        <div className="grid gap-1 text-sm">
          <span className="font-medium">{t('users.resultingGroups')}</span>
          <span className="text-muted">{groups.length ? groups.map(permissionGroupLabel).join(', ') : '-'}</span>
        </div>
      </div>
    </AppModal>
  )
}

/** Lock / Unlock (UC-SA-04), Reset Password or PIN (UC-SA-05): confirmation, then the action endpoint. */
function AccountActionDialog({
  account,
  action,
  onClose,
  onCredentials,
}: {
  account: UserAccountResponse
  action: AccountAction | 'reset-pin'
  onClose: () => void
  onCredentials: (result: { employeeCode?: string; pin?: string | null; temporaryPassword?: string | null }) => void
}) {
  const { t } = useTranslation('admin')
  const { t: tc } = useTranslation()
  const errorMessage = useApiErrorMessage()
  const run = useAccountAction()
  const resetPin = useResetPin()
  const busy = run.isPending || resetPin.isPending
  const fail = (error: Error) => {
    notify('danger', errorMessage(error))
    onClose()
  }
  const confirm = () => {
    if (action === 'reset-pin') {
      resetPin.mutate({ id: account.id, version: account.version }, { onSuccess: onCredentials, onError: fail })
      return
    }
    run.mutate(
      { id: account.id, version: account.version, action },
      {
        onSuccess: result => {
          if (result?.temporaryPassword) {
            onCredentials({ temporaryPassword: result.temporaryPassword })
            return
          }
          notify(
            'success',
            action === 'reset-password' ? t('users.passwordResetDone', { email: account.email }) : t('saved', { email: account.email }),
          )
          onClose()
        },
        onError: fail,
      },
    )
  }
  return (
    <ConfirmDialog
      open
      busy={busy}
      tone={action === 'deactivate' ? 'danger' : 'primary'}
      title={t(`users.confirm.${action}.title`)}
      message={t(`users.confirm.${action}.message`, {
        name: account.username,
        email: account.email ?? '-',
        code: account.employee?.employeeCode ?? '-',
      })}
      confirmLabel={t(`users.confirm.${action}.action`)}
      cancelLabel={tc('cancel')}
      onConfirm={confirm}
      onClose={onClose}
    />
  )
}

const formOf = (employee: EmployeeResponse | null) => ({
  employeeCode: employee?.employeeCode ?? '',
  fullName: employee?.fullName ?? '',
  phone: employee?.phone ?? '',
  department: employee?.department ?? '',
  position: employee?.position ?? '',
  salesCode: employee?.salesCode ?? '',
})

/**
 * Create (code unique, read-only afterwards) or edit an employee record (UC-SA-06). The status is changed by its own action
 * (EmployeeStatusDialog), the account on the Employee detail. Sales code only for the Sales department (GBR-CM-16).
 */
export function EmployeeFormDialog({
  employee,
  onClose,
  onCreated,
}: {
  employee: EmployeeResponse | null
  onClose: () => void
  onCreated?: (employee: EmployeeResponse) => void
}) {
  const { t } = useTranslation('admin')
  const { t: tc } = useTranslation()
  const errorMessage = useApiErrorMessage()
  const save = useSaveEmployee()
  const [form, setForm] = useState(formOf(employee))
  const [showErrors, setShowErrors] = useState(false)
  const [server, setServer] = useState<{ field?: string; message: string } | null>(null)
  const set = (field: keyof typeof form) => (value: string) => {
    setForm(current => ({ ...current, [field]: value }))
    setServer(null)
  }
  const fieldError = (field: string) => (server?.field === field ? server.message : null)
  const sales = form.department === 'SALES'
  const errors = {
    employeeCode: employee
      ? null
      : !form.employeeCode.trim()
        ? tc('validation.required', { field: t('employees.code') })
        : !EMPLOYEE_CODE_PATTERN.test(form.employeeCode.trim())
          ? t('employees.codeRule')
          : fieldError('employeeCode'),
    fullName: !form.fullName.trim() ? tc('validation.required', { field: t('employees.fullName') }) : fieldError('fullName'),
    phone: form.phone.trim() && !PHONE_PATTERN.test(form.phone.trim()) ? t('phoneRule') : fieldError('phone'),
    department: !form.department ? tc('validation.required', { field: t('employees.department') }) : null,
    salesCode: form.salesCode.trim() && !sales ? t('employees.salesCodeRule') : fieldError('salesCode'),
  }
  const dirty = JSON.stringify(form) !== JSON.stringify(formOf(employee))
  const submit = () => {
    setShowErrors(true)
    if (Object.values(errors).some(Boolean)) return
    if (employee && !dirty) {
      onClose()
      return
    }
    save.mutate(
      {
        id: employee?.id,
        body: {
          employeeCode: employee ? undefined : form.employeeCode.trim(),
          fullName: form.fullName.trim(),
          phone: form.phone.trim(),
          department: form.department,
          position: form.position.trim(),
          salesCode: sales ? form.salesCode.trim() : '',
          status: employee?.status ?? 'ACTIVE',
          version: employee?.version,
        },
      },
      {
        onSuccess: saved => {
          notify('success', t('saved'))
          if (!employee && onCreated) onCreated(saved)
          else onClose()
        },
        onError: error => setServer({ field: apiErrorField(error), message: errorMessage(error) }),
      },
    )
  }
  return (
    <AppModal
      open
      size="lg"
      form
      dirty={dirty}
      busy={save.isPending}
      onClose={onClose}
      title={employee ? t('employees.editTitle', { name: employee.fullName }) : t('employees.create')}
      footer={
        <>
          <Button variant="outline" isDisabled={save.isPending} onPress={onClose}>
            {tc('cancel')}
          </Button>
          <Button variant="primary" isPending={save.isPending} onPress={submit}>
            {t('save')}
          </Button>
        </>
      }
    >
      <div className="grid gap-4">
        {server && !server.field && (
          <Alert status="danger">
            <Alert.Indicator />
            <Alert.Content>
              <Alert.Description>{server.message}</Alert.Description>
            </Alert.Content>
          </Alert>
        )}
        <div className="grid gap-4 sm:grid-cols-2">
          <TextInput
            label={t('employees.code')}
            isRequired={!employee}
            isReadOnly={!!employee}
            value={form.employeeCode}
            maxLength={20}
            onChange={set('employeeCode')}
            error={errors.employeeCode}
            forceError={showErrors}
            description={employee ? undefined : t('employees.codeRule')}
          />
          <TextInput
            label={t('employees.fullName')}
            isRequired
            value={form.fullName}
            maxLength={100}
            onChange={set('fullName')}
            error={errors.fullName}
            forceError={showErrors}
          />
          <SelectField
            label={t('employees.department')}
            isRequired
            value={form.department}
            placeholder={t('select')}
            onChange={set('department')}
            error={showErrors ? errors.department : null}
            options={DEPARTMENTS.map(id => ({ id, label: t(`departments.${id}`) }))}
          />
          <TextInput label={t('employees.position')} value={form.position} maxLength={50} onChange={set('position')} />
          <TextInput
            label={t('users.phone')}
            value={form.phone}
            maxLength={10}
            inputMode="numeric"
            onChange={set('phone')}
            error={errors.phone}
            forceError={showErrors}
            placeholder="09xxxxxxxx"
          />
          {sales && (
            <TextInput
              label={t('employees.salesCode')}
              value={form.salesCode}
              maxLength={20}
              onChange={set('salesCode')}
              error={errors.salesCode}
              forceError={showErrors}
            />
          )}
        </div>
      </div>
    </AppModal>
  )
}

/**
 * Mark an employee as left / reactivate it (UC-SA-06: the status of the record). The backend does not touch the account, so
 * marking as left offers to lock the active account in the same step (UC-SA-04); a locked account stays locked on reactivation.
 */
export function EmployeeStatusDialog({
  employee,
  account,
  onClose,
}: {
  employee: EmployeeResponse
  account: UserAccountResponse | null | undefined
  onClose: () => void
}) {
  const { t } = useTranslation('admin')
  const { t: tc } = useTranslation()
  const errorMessage = useApiErrorMessage()
  const save = useSaveEmployee()
  const lock = useAccountAction()
  const target: EmployeeStatus = employee.status === 'ACTIVE' ? 'INACTIVE' : 'ACTIVE'
  const action = target === 'INACTIVE' ? 'deactivate' : 'activate'
  const canLock = target === 'INACTIVE' && !!account && account.status !== 'INACTIVE'
  const [lockAccount, setLockAccount] = useState(true)
  const busy = save.isPending || lock.isPending
  const confirm = () => {
    save.mutate(
      { id: employee.id, body: { ...formOf(employee), employeeCode: undefined, status: target, version: employee.version } },
      {
        onSuccess: () => {
          if (!(canLock && lockAccount && account)) {
            notify('success', t('employees.statusDone'))
            onClose()
            return
          }
          lock.mutate(
            { id: account.id, version: account.version, action: 'deactivate' },
            {
              onSuccess: () => {
                notify('success', t('employees.statusDone'))
                onClose()
              },
              onError: error => {
                notify('danger', t('employees.lockFailed', { message: errorMessage(error) }))
                onClose()
              },
            },
          )
        },
        onError: error => {
          notify('danger', errorMessage(error))
          onClose()
        },
      },
    )
  }
  const names = { name: employee.fullName, code: employee.employeeCode, username: account?.username ?? '' }
  return (
    <ConfirmDialog
      open
      busy={busy}
      tone={target === 'INACTIVE' ? 'danger' : 'primary'}
      title={t(`employees.confirm.${action}.title`)}
      message={t(`employees.confirm.${action}.message`, names)}
      confirmLabel={t(`employees.confirm.${action}.action`)}
      cancelLabel={tc('cancel')}
      onConfirm={confirm}
      onClose={onClose}
    >
      {canLock ? (
        <div className="grid gap-1.5">
          <Checkbox isSelected={lockAccount} onChange={setLockAccount}>
            <Checkbox.Content>
              <Checkbox.Control>
                <Checkbox.Indicator />
              </Checkbox.Control>
              <span className="text-sm font-medium">{t('employees.confirm.deactivate.lockAccount', names)}</span>
            </Checkbox.Content>
          </Checkbox>
          {!lockAccount && <p className="text-xs text-[#475569]">{t('employees.confirm.deactivate.accountStays', names)}</p>}
        </div>
      ) : target === 'ACTIVE' && account?.status === 'INACTIVE' ? (
        <p className="text-sm text-[#475569]">{t('employees.confirm.activate.lockedNote', names)}</p>
      ) : undefined}
    </ConfirmDialog>
  )
}
