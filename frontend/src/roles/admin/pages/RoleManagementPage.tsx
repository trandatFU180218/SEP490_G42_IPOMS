import { Alert, Button } from '@heroui/react'
import { Plus } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { DescriptionItem, DescriptionList } from '@/components/common/DescriptionList'
import { DetailPanel } from '@/components/common/DetailPanel'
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
import type { PermissionResponse, RoleResponse, RoleType } from '@/types/account'
import { RoleTypeBadge } from '@/domains/account/components/AccountBadges'
import {
  ACCOUNT_KEYWORD_MAX,
  PERMISSION_GROUP_ORDER,
  permissionGroupLabel,
  permissionLabel,
  ROLE_CODE_PATTERN,
  roleDescription,
  roleLabel,
} from '@/domains/account/constants/accountPolicy'
import { useDeleteRole, usePermissions, useRoles, useSaveRole } from '@/domains/account/hooks/useAccountAdmin'

const ALL = 'ALL'

/**
 * Roles & Permissions (UC-SA-01): default roles (read-only) and custom roles. A custom role inherits one immutable default
 * base role, its data scope, and never exceeds the base role's permissions; it is soft-deleted only when no account holds
 * it (BE RoleServiceImpl: any account, inactive ones included, blocks the delete).
 */
export function RoleManagementPage() {
  const { t } = useTranslation('admin')
  const allOf = useAllOption()
  const errorMessage = useApiErrorMessage()
  const [keyword, setKeyword] = useState('')
  const [type, setType] = useState<RoleType | typeof ALL>(ALL)
  const [baseRoleId, setBaseRoleId] = useState(ALL)
  const [page, setPage] = useState(0)
  const [open, setOpen] = useState<RoleResponse | 'new' | null>(null)
  const [deleting, setDeleting] = useState<RoleResponse | null>(null)
  const search = useDebounce(keyword.trim())
  const all = useRoles()
  const defaults = (all.data?.content ?? []).filter(role => role.type === 'DEFAULT')
  const { data, isLoading, isFetching, error, errorUpdatedAt } = useRoles({
    keyword: search || undefined,
    type: type === ALL ? undefined : type,
    baseRoleId: baseRoleId === ALL ? undefined : Number(baseRoleId),
    page,
    size: 20,
  })
  const remove = useDeleteRole()
  const changed = keyword !== '' || type !== ALL || baseRoleId !== ALL
  const reset = (apply: () => void) => {
    apply()
    setPage(0)
  }

  const columns: DataTableColumn<RoleResponse>[] = [
    { key: 'code', header: t('roles.code'), cell: row => <span className="font-semibold text-foreground">{row.code}</span> },
    {
      key: 'name',
      header: t('roles.name'),
      cell: row => (
        <div className="grid">
          <span>{roleLabel(row)}</span>
          <small>{roleDescription(row) || '-'}</small>
        </div>
      ),
    },
    { key: 'base', header: t('roles.baseRole'), cell: row => roleLabel(row.baseRole) },
    { key: 'type', header: t('roles.type'), cell: row => <RoleTypeBadge type={row.type} /> },
    { key: 'scope', header: t('roles.dataScope'), cell: row => t(`dataScope.${row.dataScope}`) },
    {
      key: 'users',
      header: t('roles.assignedUsers'),
      className: 'text-right',
      cell: row => <span className="tabular-nums">{row.assignedUsers}</span>,
    },
    {
      key: 'actions',
      header: t('columns.actions'),
      cell: row => (
        <RowActions
          menuLabel={t('roles.moreActions', { name: roleLabel(row) })}
          menu={row.type === 'CUSTOM' && row.assignedUsers === 0 ? [{ id: 'delete', label: t('delete'), danger: true, onAction: () => setDeleting(row) }] : []}
        />
      ),
    },
  ]

  return (
    <>
      <PageHeader
        title={t('roles.title')}
        description={t('roles.description')}
        actions={
          <Button variant="primary" onPress={() => setOpen('new')}>
            <Plus size={15} aria-hidden="true" />
            {t('roles.create')}
          </Button>
        }
      />
      {error && <FeedbackNotice status="danger" message={errorMessage(error)} eventKey={errorUpdatedAt} />}
      <FilterBar label={t('filters')}>
        <SearchField
          className="flex-1 basis-[240px]"
          label={t('roles.search')}
          maxLength={ACCOUNT_KEYWORD_MAX}
          value={keyword}
          onChange={event => reset(() => setKeyword(event.target.value))}
        />
        <FilterSelect
          label={t('roles.type')}
          value={type}
          onChange={value => reset(() => setType(value as RoleType | typeof ALL))}
          options={[
            { id: ALL, label: allOf(t('roles.type')) },
            { id: 'DEFAULT', label: t('roleType.DEFAULT') },
            { id: 'CUSTOM', label: t('roleType.CUSTOM') },
          ]}
        />
        <FilterSelect
          label={t('roles.baseRole')}
          value={baseRoleId}
          className="sm:w-56"
          onChange={value => reset(() => setBaseRoleId(value))}
          options={[
            { id: ALL, label: allOf(t('roles.baseRole')) },
            ...defaults.map(role => ({ id: String(role.id), label: roleLabel(role) })),
          ]}
        />
        {changed && (
          <Button
            variant="ghost"
            onPress={() =>
              reset(() => {
                setKeyword('')
                setType(ALL)
                setBaseRoleId(ALL)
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
        label={t('roles.title')}
        emptyText={t('noMatches')}
        onRowClick={setOpen}
        selectedKey={open && open !== 'new' ? open.id : null}
      />
      {data && <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements} onPageChange={setPage} />}
      {open && <RoleDialog role={open === 'new' ? null : open} defaults={defaults} onClose={() => setOpen(null)} />}
      {deleting && (
        <ConfirmDialog
          open
          tone="danger"
          busy={remove.isPending}
          title={t('roles.deleteTitle')}
          message={t('roles.deleteMessage', { name: deleting.name })}
          confirmLabel={t('delete')}
          cancelLabel={t('cancel')}
          onClose={() => setDeleting(null)}
          onConfirm={() =>
            remove.mutate(deleting.id, {
              onSuccess: () => {
                notify('success', t('deleted'))
                setDeleting(null)
              },
              onError: failure => {
                notify('danger', errorMessage(failure))
                setDeleting(null)
              },
            })
          }
        />
      )}
    </>
  )
}

function permissionGroups(permissions: PermissionResponse[]) {
  // Groups the FE does not know yet go last instead of being hidden (their permissions must stay assignable).
  const groups = [
    ...PERMISSION_GROUP_ORDER,
    ...new Set(permissions.map(row => row.group).filter(group => !PERMISSION_GROUP_ORDER.includes(group))),
  ]
  return groups.map(group => ({ group, rows: permissions.filter(row => row.group === group) })).filter(entry => entry.rows.length)
}

/** Role detail: default roles read-only; a custom role edits name, description and permissions within its base role. */
function RoleDialog({ role, defaults, onClose }: { role: RoleResponse | null; defaults: RoleResponse[]; onClose: () => void }) {
  const { t } = useTranslation('admin')
  const { t: tc } = useTranslation()
  const errorMessage = useApiErrorMessage()
  const permissions = usePermissions()
  const save = useSaveRole()
  const readOnly = role?.type === 'DEFAULT'
  const [code, setCode] = useState(role?.code ?? '')
  // Default roles (read-only) show their name / description in the UI language; custom roles keep what the Admin typed.
  const [name, setName] = useState(role ? roleLabel(role) : '')
  const [description, setDescription] = useState(role ? (roleDescription(role) ?? '') : '')
  const [baseRoleId, setBaseRoleId] = useState(role ? String(role.baseRole.id) : '')
  const [codes, setCodes] = useState<string[]>(role?.permissionCodes ?? [])
  const [showErrors, setShowErrors] = useState(false)
  const [server, setServer] = useState<{ field?: string; message: string } | null>(null)
  const base = defaults.find(item => String(item.id) === baseRoleId)
  // Selectable permissions: those of the base role (no privilege escalation); a default role shows its own, read-only.
  const allowed = new Set(readOnly ? role?.permissionCodes : (base?.permissionCodes ?? []))
  const fieldError = (field: string) => (server?.field === field ? server.message : null)
  const errors = {
    code: role
      ? null
      : !code.trim()
        ? tc('validation.required', { field: t('roles.code') })
        : !ROLE_CODE_PATTERN.test(code.trim().toUpperCase())
          ? t('roles.codeRule')
          : fieldError('code'),
    name: !name.trim()
      ? tc('validation.required', { field: t('roles.name') })
      : name.length > 100
        ? tc('validation.max', { max: 100 })
        : fieldError('name'),
    description: description.length > 255 ? tc('validation.max', { max: 255 }) : null,
    baseRoleId: !baseRoleId ? tc('validation.required', { field: t('roles.baseRole') }) : null,
    permissions: !codes.length ? t('roles.permissionRequired') : fieldError('permissionCodes'),
  }
  const dirty =
    !readOnly &&
    (name !== (role?.name ?? '') ||
      description !== (role?.description ?? '') ||
      code !== (role?.code ?? '') ||
      [...codes].sort().join() !== [...(role?.permissionCodes ?? [])].sort().join())
  const submit = () => {
    setShowErrors(true)
    if (Object.values(errors).some(Boolean)) return
    if (role && !dirty) {
      onClose()
      return
    }
    save.mutate(
      {
        id: role?.id,
        body: {
          code: role ? undefined : code.trim().toUpperCase(),
          name: name.trim(),
          description: description.trim(),
          baseRoleId: role ? undefined : Number(baseRoleId),
          permissionCodes: codes,
          version: role?.version,
        },
      },
      {
        onSuccess: () => {
          notify('success', t('saved'))
          onClose()
        },
        onError: error => setServer({ field: apiErrorField(error), message: errorMessage(error) }),
      },
    )
  }
  const change = (apply: () => void) => {
    apply()
    setServer(null)
  }

  return (
    <DetailPanel
      open
      size="md"
      form={!readOnly}
      dirty={dirty}
      busy={save.isPending}
      onClose={onClose}
      title={role ? t('roles.detailTitle', { name: roleLabel(role) }) : t('roles.create')}
      footer={
        readOnly ? (
          <Button variant="outline" onPress={onClose}>
            {t('close')}
          </Button>
        ) : (
          <>
            <Button variant="outline" isDisabled={save.isPending} onPress={onClose}>
              {tc('cancel')}
            </Button>
            <Button variant="primary" isPending={save.isPending} onPress={submit}>
              {t('save')}
            </Button>
          </>
        )
      }
    >
      <div className="grid gap-4">
        {readOnly && (
          <Alert status="accent">
            <Alert.Indicator />
            <Alert.Content>
              <Alert.Description>{t('roles.defaultReadOnly')}</Alert.Description>
            </Alert.Content>
          </Alert>
        )}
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
            label={t('roles.code')}
            isRequired={!role}
            isReadOnly={!!role}
            value={code}
            maxLength={30}
            onChange={value => change(() => setCode(value.toUpperCase()))}
            error={errors.code}
            forceError={showErrors}
          />
          <TextInput
            label={t('roles.name')}
            isRequired
            isReadOnly={readOnly}
            value={name}
            maxLength={100}
            onChange={value => change(() => setName(value))}
            error={errors.name}
            forceError={showErrors}
          />
          {role ? (
            <TextInput label={t('roles.baseRole')} value={roleLabel(role.baseRole)} onChange={() => undefined} isReadOnly />
          ) : (
            <SelectField
              label={t('roles.baseRole')}
              isRequired
              value={baseRoleId}
              placeholder={t('select')}
              error={showErrors ? errors.baseRoleId : null}
              onChange={value =>
                change(() => {
                  setBaseRoleId(value)
                  setCodes([])
                })
              }
              options={defaults.map(item => ({ id: String(item.id), label: roleLabel(item) }))}
            />
          )}
          <TextInput
            label={t('roles.descriptionField')}
            isReadOnly={readOnly}
            value={description}
            maxLength={255}
            onChange={value => change(() => setDescription(value))}
            error={errors.description}
            forceError={showErrors}
          />
        </div>
        <DescriptionList columns={3}>
          <DescriptionItem label={t('roles.type')}>{t(`roleType.${role?.type ?? 'CUSTOM'}`)}</DescriptionItem>
          <DescriptionItem label={t('roles.dataScope')}>
            {role ? t(`dataScope.${role.dataScope}`) : base ? t(`dataScope.${base.dataScope}`) : '-'}
          </DescriptionItem>
          <DescriptionItem label={t('roles.assignedUsers')}>
            <span className="tabular-nums">{role?.assignedUsers ?? 0}</span>
          </DescriptionItem>
        </DescriptionList>
        {!role && !base && <p className="text-sm text-muted">{t('roles.pickBaseFirst')}</p>}
        {permissionGroups((permissions.data ?? []).filter(row => allowed.has(row.code))).map(({ group, rows }) => (
          <CheckList
            key={group}
            label={permissionGroupLabel(group)}
            isDisabled={readOnly}
            value={codes}
            onChange={value => change(() => setCodes(value))}
            options={rows.map(row => ({ id: row.code, label: permissionLabel(row) }))}
          />
        ))}
        {showErrors && errors.permissions && (
          <p className="text-xs text-danger" role="alert">
            {errors.permissions}
          </p>
        )}
      </div>
    </DetailPanel>
  )
}
