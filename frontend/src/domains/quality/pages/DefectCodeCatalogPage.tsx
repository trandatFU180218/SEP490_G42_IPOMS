import { Alert, Button } from '@heroui/react'
import { Pencil, Plus } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { FilterSelect } from '@/components/common/FilterSelect'
import { SelectField, TextInput } from '@/components/common/FormFields'
import { PageHeader } from '@/components/common/PageHeader'
import { RowActions } from '@/components/common/RowActions'
import { SearchField } from '@/components/common/SearchField'
import { Section } from '@/components/common/Section'
import { StatusBadge } from '@/components/common/StatusBadge'
import { FilterBar } from '@/components/common/Toolbar'
import { useAllOption } from '@/hooks/useAllOption'
import { apiErrorField, useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { notify } from '@/services/feedbackStore'
import type { DefectCodeResponse, DefectGroupResponse } from '@/types/quality'
import { useDefectCodeCatalog, useDefectGroups, useRenameDefectGroup, useSaveDefectCode, useSetDefectCodeActive } from '../hooks/useDefectCatalog'

const ALL = 'ALL'
const CODE_PATTERN = /^[A-Za-z0-9-]{1,10}$/

/**
 * Defect Codes (UC-SA-16), System Admin and Lab Leader: the 8 seeded defect groups (GBR-QC-11; only renamed) with their
 * codes, status and usage. A used code keeps its code and group: it is deactivated and replaced (GBR-SA-08). Inactive
 * codes are no longer offered to QC, workers and warranty requests; past reports keep them.
 */
export function DefectCodeCatalogPage() {
  const { t } = useTranslation('admin'); const allOf = useAllOption(); const errorMessage = useApiErrorMessage()
  const codes = useDefectCodeCatalog(); const groups = useDefectGroups(); const setActive = useSetDefectCodeActive()
  const [keyword, setKeyword] = useState('')
  const [status, setStatus] = useState(ALL)
  const [editing, setEditing] = useState<{ code: DefectCodeResponse | null; groupId: number } | null>(null)
  const [renaming, setRenaming] = useState<DefectGroupResponse | null>(null)
  const [toggling, setToggling] = useState<DefectCodeResponse | null>(null)
  const search = keyword.trim().toLowerCase()
  const shown = (codes.data ?? []).filter(row => (!search || row.code.toLowerCase().includes(search) || row.name.toLowerCase().includes(search))
    && (status === ALL || (status === 'ACTIVE') === row.isActive))
  const error = codes.error ?? groups.error

  const columns: DataTableColumn<DefectCodeResponse>[] = [
    { key: 'code', header: t('defects.code'), cell: row => <span className="font-semibold tabular-nums text-foreground">{row.code}</span> },
    { key: 'name', header: t('defects.name'), wrap: true, cell: row => row.name },
    { key: 'usage', header: t('defects.usage'), className: 'text-right', cell: row => <span className="tabular-nums">{row.usageCount ?? 0}</span> },
    { key: 'status', header: t('columns.status'), cell: row => <StatusBadge tone={row.isActive ? 'success' : 'neutral'}>{row.isActive ? t('activeStatus.ACTIVE') : t('activeStatus.INACTIVE')}</StatusBadge> },
    { key: 'actions', header: t('columns.actions'), cell: row => <RowActions menuLabel={t('defects.moreActions', { code: row.code })} menu={[row.isActive
      ? { id: 'off', label: t('deactivate'), danger: true, onAction: () => setToggling(row) }
      : { id: 'on', label: t('activate'), onAction: () => setToggling(row) }]}>
      <Button size="sm" variant="outline" onPress={() => setEditing({ code: row, groupId: row.defectGroupId ?? 0 })}>{t('edit')}</Button></RowActions> },
  ]

  return <>
    <PageHeader title={t('defects.title')} description={t('defects.description')} />
    {error && <FeedbackNotice status="danger" message={errorMessage(error)} eventKey={codes.errorUpdatedAt} />}
    <FilterBar label={t('filters')}>
      <SearchField className="flex-1 basis-[240px]" label={t('defects.search')} maxLength={100} value={keyword} onChange={event => setKeyword(event.target.value)} />
      <FilterSelect label={t('columns.status')} value={status} onChange={setStatus}
        options={[{ id: ALL, label: allOf(t('columns.status')) }, { id: 'ACTIVE', label: t('activeStatus.ACTIVE'), tone: 'success' }, { id: 'INACTIVE', label: t('activeStatus.INACTIVE'), tone: 'neutral' }]} />
      {(keyword || status !== ALL) && <Button variant="ghost" onPress={() => { setKeyword(''); setStatus(ALL) }}>{t('clear')}</Button>}
    </FilterBar>
    {(codes.isLoading || groups.isLoading) && <p className="text-sm text-muted">{t('loading')}</p>}
    <div className="grid gap-6">
      {(groups.data ?? []).map(group => {
        const rows = shown.filter(row => row.defectGroupId === group.id)
        if ((search || status !== ALL) && !rows.length) return null
        return <Section key={group.id} flush title={`${group.code} · ${group.name}`} description={t('defects.codeCount', { count: rows.length })}
          actions={<div className="flex gap-2">
            <Button size="sm" variant="ghost" onPress={() => setRenaming(group)}><Pencil size={14} aria-hidden="true" />{t('defects.rename')}</Button>
            <Button size="sm" variant="outline" onPress={() => setEditing({ code: null, groupId: group.id })}><Plus size={14} aria-hidden="true" />{t('defects.addCode')}</Button>
          </div>}>
          <DataTable columns={columns} data={rows} getRowKey={row => row.id} label={group.name} emptyText={t('defects.noCodes')} />
        </Section>
      })}
    </div>
    {editing && <CodeDialog code={editing.code} groupId={editing.groupId} groups={groups.data ?? []} onClose={() => setEditing(null)} />}
    {renaming && <RenameGroupDialog group={renaming} onClose={() => setRenaming(null)} />}
    {toggling && <ConfirmDialog open tone={toggling.isActive ? 'danger' : 'primary'} busy={setActive.isPending} onClose={() => setToggling(null)}
      title={toggling.isActive ? t('defects.deactivateTitle') : t('defects.activateTitle')} confirmLabel={toggling.isActive ? t('deactivate') : t('activate')} cancelLabel={t('cancel')}
      message={toggling.isActive ? t('defects.deactivateMessage', { code: toggling.code }) : t('defects.activateMessage', { code: toggling.code })}
      onConfirm={() => setActive.mutate({ id: toggling.id, active: !toggling.isActive, version: toggling.version ?? 0 }, {
        onSuccess: () => { notify('success', t('saved')); setToggling(null) },
        onError: failure => { notify('danger', errorMessage(failure)); setToggling(null) },
      })} />}
  </>
}

/** Add / edit a code: code ≤ 10 letters, digits or "-", unique; name; group. Used code: only the name changes. */
function CodeDialog({ code, groupId, groups, onClose }: { code: DefectCodeResponse | null; groupId: number; groups: DefectGroupResponse[]; onClose: () => void }) {
  const { t } = useTranslation('admin'); const { t: tc } = useTranslation(); const errorMessage = useApiErrorMessage()
  const save = useSaveDefectCode()
  const used = (code?.usageCount ?? 0) > 0
  const initial = { code: code?.code ?? '', name: code?.name ?? '', groupId: String(code?.defectGroupId ?? groupId) }
  const [form, setForm] = useState(initial)
  const [showErrors, setShowErrors] = useState(false)
  const [server, setServer] = useState<{ field?: string; message: string } | null>(null)
  const set = (field: keyof typeof form) => (value: string) => { setForm(current => ({ ...current, [field]: value })); setServer(null) }
  const fieldError = (field: string) => (server?.field === field ? server.message : null)
  const errors = {
    code: !form.code.trim() ? tc('validation.required', { field: t('defects.code') }) : !CODE_PATTERN.test(form.code.trim()) ? t('defects.codeRule') : fieldError('code'),
    name: !form.name.trim() ? tc('validation.required', { field: t('defects.name') }) : form.name.length > 150 ? tc('validation.max', { max: 150 }) : fieldError('name'),
    groupId: !form.groupId ? tc('validation.required', { field: t('defects.group') }) : fieldError('defectGroupId'),
  }
  const dirty = JSON.stringify(form) !== JSON.stringify(initial)
  const submit = () => {
    setShowErrors(true)
    if (Object.values(errors).some(Boolean)) return
    if (code && !dirty) { onClose(); return }
    save.mutate({ id: code?.id, body: { code: form.code.trim(), name: form.name.trim(), defectGroupId: Number(form.groupId), version: code?.version } }, {
      onSuccess: () => { notify('success', t('saved')); onClose() },
      onError: error => setServer({ field: apiErrorField(error), message: errorMessage(error) }),
    })
  }
  return <AppModal open form dirty={dirty} busy={save.isPending} onClose={onClose} title={code ? t('defects.editCode', { code: code.code }) : t('defects.addCode')}
    footer={<><Button variant="outline" isDisabled={save.isPending} onPress={onClose}>{tc('cancel')}</Button><Button variant="primary" isPending={save.isPending} onPress={submit}>{t('save')}</Button></>}>
    <div className="grid gap-4">
      {used && <Alert status="accent"><Alert.Indicator /><Alert.Content><Alert.Description>{t('defects.usedNote', { count: code?.usageCount ?? 0 })}</Alert.Description></Alert.Content></Alert>}
      {server && !server.field && <Alert status="danger"><Alert.Indicator /><Alert.Content><Alert.Description>{server.message}</Alert.Description></Alert.Content></Alert>}
      <TextInput label={t('defects.code')} isRequired isReadOnly={used} value={form.code} maxLength={10} onChange={set('code')} error={errors.code} forceError={showErrors} />
      <TextInput label={t('defects.name')} isRequired value={form.name} maxLength={150} onChange={set('name')} error={errors.name} forceError={showErrors} />
      <SelectField label={t('defects.group')} isRequired isDisabled={used} value={form.groupId} onChange={set('groupId')} error={showErrors ? errors.groupId : null}
        options={groups.map(group => ({ id: String(group.id), label: `${group.code} · ${group.name}` }))} />
    </div>
  </AppModal>
}

/** Rename a defect group (UC-SA-16 flow 3.2); groups cannot be added, deleted or deactivated. */
function RenameGroupDialog({ group, onClose }: { group: DefectGroupResponse; onClose: () => void }) {
  const { t } = useTranslation('admin'); const { t: tc } = useTranslation(); const errorMessage = useApiErrorMessage()
  const rename = useRenameDefectGroup()
  const [name, setName] = useState(group.name)
  const [serverError, setServerError] = useState<string | null>(null)
  const error = !name.trim() ? tc('validation.required', { field: t('defects.groupName') }) : name.length > 100 ? tc('validation.max', { max: 100 }) : null
  const submit = () => {
    if (error) return
    if (name.trim() === group.name) { onClose(); return }
    rename.mutate({ id: group.id, name: name.trim(), version: group.version }, {
      onSuccess: () => { notify('success', t('saved')); onClose() },
      onError: failure => setServerError(errorMessage(failure)),
    })
  }
  return <AppModal open form dirty={name !== group.name} busy={rename.isPending} onClose={onClose} title={t('defects.renameTitle', { code: group.code })}
    footer={<><Button variant="outline" isDisabled={rename.isPending} onPress={onClose}>{tc('cancel')}</Button><Button variant="primary" isPending={rename.isPending} onPress={submit}>{t('save')}</Button></>}>
    <div className="grid gap-4">
      {serverError && <Alert status="danger"><Alert.Indicator /><Alert.Content><Alert.Description>{serverError}</Alert.Description></Alert.Content></Alert>}
      <TextInput label={t('defects.groupName')} isRequired value={name} maxLength={100} onChange={value => { setName(value); setServerError(null) }} error={error} forceError />
      <p className="text-sm text-muted">{t('defects.renameHint')}</p>
    </div>
  </AppModal>
}
