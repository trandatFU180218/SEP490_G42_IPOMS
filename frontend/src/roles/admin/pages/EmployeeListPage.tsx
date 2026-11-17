import { Alert, Button } from '@heroui/react'
import { Plus } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { DataTable, type DataTableColumn } from '@/components/common/DataTable'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { FilterSelect } from '@/components/common/FilterSelect'
import { SelectField, TextInput } from '@/components/common/FormFields'
import { PageHeader } from '@/components/common/PageHeader'
import { Pagination } from '@/components/common/Pagination'
import { SearchField } from '@/components/common/SearchField'
import { FilterBar } from '@/components/common/Toolbar'
import { apiErrorField, useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { useAllOption } from '@/hooks/useAllOption'
import { useDebounce } from '@/hooks/useDebounce'
import { notify } from '@/services/feedbackStore'
import type { EmployeeResponse, EmployeeStatus } from '@/types/account'
import { AccountStatusBadge, EmployeeStatusBadge } from '@/domains/account/components/AccountBadges'
import { ACCOUNT_KEYWORD_MAX, DEPARTMENTS, EMPLOYEE_CODE_PATTERN, PHONE_PATTERN } from '@/domains/account/constants/accountPolicy'
import { useEmployees, useSaveEmployee } from '@/domains/account/hooks/useAccountAdmin'

const ALL = 'ALL'

/**
 * Employees (UC-SA-06): employee records independent of accounts (creating an employee does not create an account; a
 * production worker may have none). The linked account is read-only here; accounts are managed in User Accounts.
 */
export function EmployeeListPage() {
  const { t } = useTranslation('admin'); const allOf = useAllOption(); const errorMessage = useApiErrorMessage()
  const [keyword, setKeyword] = useState('')
  const [department, setDepartment] = useState(ALL)
  const [status, setStatus] = useState<EmployeeStatus | typeof ALL>(ALL)
  const [page, setPage] = useState(0)
  const [open, setOpen] = useState<EmployeeResponse | 'new' | null>(null)
  const search = useDebounce(keyword.trim())
  const { data, isLoading, isFetching, error, errorUpdatedAt } = useEmployees({ keyword: search || undefined, department: department === ALL ? undefined : department,
    status: status === ALL ? undefined : status, page, size: 20 })
  const changed = keyword !== '' || department !== ALL || status !== ALL
  const reset = (apply: () => void) => { apply(); setPage(0) }

  const columns: DataTableColumn<EmployeeResponse>[] = [
    { key: 'code', header: t('employees.code'), cell: row => <span className="font-semibold tabular-nums text-foreground">{row.employeeCode}</span> },
    { key: 'name', header: t('employees.fullName'), cell: row => <div className="grid"><span>{row.fullName}</span><small className="tabular-nums">{row.phone ?? '-'}</small></div> },
    { key: 'department', header: t('employees.departmentPosition'), cell: row => `${t(`departments.${row.department}`, { defaultValue: row.department })} / ${row.position ?? '-'}` },
    { key: 'account', header: t('employees.linkedAccount'), cell: row => row.linkedUser
      ? <div className="flex items-center gap-2"><span>{row.linkedUser.username}</span><AccountStatusBadge status={row.linkedUser.status} /></div> : <span className="text-muted">{t('employees.noAccount')}</span> },
    { key: 'status', header: t('columns.status'), cell: row => <EmployeeStatusBadge status={row.status} /> },
    { key: 'actions', header: t('columns.actions'), cell: row => <Button size="sm" variant="outline" onPress={() => setOpen(row)}>{t('viewEdit')}</Button> },
  ]

  return <>
    <PageHeader title={t('employees.title')} description={t('employees.description')}
      actions={<Button variant="primary" onPress={() => setOpen('new')}><Plus size={15} aria-hidden="true" />{t('employees.create')}</Button>} />
    {error && <FeedbackNotice status="danger" message={errorMessage(error)} eventKey={errorUpdatedAt} />}
    <FilterBar label={t('filters')}>
      <SearchField className="flex-1 basis-[240px]" label={t('employees.search')} maxLength={ACCOUNT_KEYWORD_MAX} value={keyword} onChange={event => reset(() => setKeyword(event.target.value))} />
      <FilterSelect label={t('employees.department')} value={department} className="sm:w-52" onChange={value => reset(() => setDepartment(value))}
        options={[{ id: ALL, label: allOf(t('employees.department')) }, ...DEPARTMENTS.map(id => ({ id, label: t(`departments.${id}`) }))]} />
      <FilterSelect label={t('columns.status')} value={status} onChange={value => reset(() => setStatus(value as EmployeeStatus | typeof ALL))}
        options={[{ id: ALL, label: allOf(t('columns.status')) }, { id: 'ACTIVE', label: t('activeStatus.ACTIVE'), tone: 'success' }, { id: 'INACTIVE', label: t('activeStatus.INACTIVE'), tone: 'neutral' }]} />
      {changed && <Button variant="ghost" onPress={() => reset(() => { setKeyword(''); setDepartment(ALL); setStatus(ALL) })}>{t('clear')}</Button>}
    </FilterBar>
    <DataTable columns={columns} data={data?.content} getRowKey={row => row.id} isLoading={isLoading || isFetching} label={t('employees.title')} emptyText={t('noMatches')}
      selectedKey={open && open !== 'new' ? open.id : null} />
    {data && <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements} onPageChange={setPage} />}
    {open && <EmployeeDialog employee={open === 'new' ? null : open} onClose={() => setOpen(null)} />}
  </>
}

/** Create (code unique, read-only afterwards) or update an employee. Sales code only for the Sales department (GBR-CM-16). */
function EmployeeDialog({ employee, onClose }: { employee: EmployeeResponse | null; onClose: () => void }) {
  const { t } = useTranslation('admin'); const { t: tc } = useTranslation(); const errorMessage = useApiErrorMessage()
  const save = useSaveEmployee()
  const [form, setForm] = useState({ employeeCode: employee?.employeeCode ?? '', fullName: employee?.fullName ?? '', phone: employee?.phone ?? '',
    department: employee?.department ?? '', position: employee?.position ?? '', salesCode: employee?.salesCode ?? '', status: employee?.status ?? 'ACTIVE' as EmployeeStatus })
  const [showErrors, setShowErrors] = useState(false)
  const [server, setServer] = useState<{ field?: string; message: string } | null>(null)
  const set = (field: keyof typeof form) => (value: string) => { setForm(current => ({ ...current, [field]: value })); setServer(null) }
  const fieldError = (field: string) => (server?.field === field ? server.message : null)
  const errors = {
    employeeCode: employee ? null : !form.employeeCode.trim() ? tc('validation.required', { field: t('employees.code') })
      : !EMPLOYEE_CODE_PATTERN.test(form.employeeCode.trim()) ? t('employees.codeRule') : fieldError('employeeCode'),
    fullName: !form.fullName.trim() ? tc('validation.required', { field: t('employees.fullName') }) : fieldError('fullName'),
    phone: form.phone.trim() && !PHONE_PATTERN.test(form.phone.trim()) ? t('phoneRule') : fieldError('phone'),
    department: !form.department ? tc('validation.required', { field: t('employees.department') }) : null,
    salesCode: form.salesCode.trim() && form.department !== 'SALES' ? t('employees.salesCodeRule') : fieldError('salesCode'),
  }
  const initial = { employeeCode: employee?.employeeCode ?? '', fullName: employee?.fullName ?? '', phone: employee?.phone ?? '', department: employee?.department ?? '',
    position: employee?.position ?? '', salesCode: employee?.salesCode ?? '', status: employee?.status ?? 'ACTIVE' }
  const dirty = JSON.stringify(form) !== JSON.stringify(initial)
  const submit = () => {
    setShowErrors(true)
    if (Object.values(errors).some(Boolean)) return
    if (employee && !dirty) { onClose(); return }
    save.mutate({ id: employee?.id, body: { employeeCode: employee ? undefined : form.employeeCode.trim(), fullName: form.fullName.trim(), phone: form.phone.trim(),
      department: form.department, position: form.position.trim(), salesCode: form.salesCode.trim(), status: form.status, version: employee?.version } }, {
      onSuccess: () => { notify('success', t('saved')); onClose() },
      onError: error => setServer({ field: apiErrorField(error), message: errorMessage(error) }),
    })
  }
  return <AppModal open size="lg" form dirty={dirty} busy={save.isPending} onClose={onClose} title={employee ? t('employees.editTitle', { name: employee.fullName }) : t('employees.create')}
    footer={<><Button variant="outline" isDisabled={save.isPending} onPress={onClose}>{tc('cancel')}</Button><Button variant="primary" isPending={save.isPending} onPress={submit}>{t('save')}</Button></>}>
    <div className="grid gap-4">
      {server && !server.field && <Alert status="danger"><Alert.Indicator /><Alert.Content><Alert.Description>{server.message}</Alert.Description></Alert.Content></Alert>}
      <div className="grid gap-4 sm:grid-cols-2">
        <TextInput label={t('employees.code')} isRequired={!employee} isReadOnly={!!employee} value={form.employeeCode} maxLength={20} onChange={set('employeeCode')} error={errors.employeeCode} forceError={showErrors} />
        <TextInput label={t('employees.fullName')} isRequired value={form.fullName} maxLength={100} onChange={set('fullName')} error={errors.fullName} forceError={showErrors} />
        <SelectField label={t('employees.department')} isRequired value={form.department} placeholder={t('select')} onChange={set('department')} error={showErrors ? errors.department : null}
          options={DEPARTMENTS.map(id => ({ id, label: t(`departments.${id}`) }))} />
        <TextInput label={t('employees.position')} value={form.position} maxLength={50} onChange={set('position')} />
        <TextInput label={t('users.phone')} value={form.phone} maxLength={10} inputMode="numeric" onChange={set('phone')} error={errors.phone} forceError={showErrors} />
        <TextInput label={t('employees.salesCode')} value={form.salesCode} maxLength={20} onChange={set('salesCode')} error={errors.salesCode} forceError={showErrors}
          isDisabled={form.department !== 'SALES' && !form.salesCode} />
        <SelectField label={t('columns.status')} value={form.status} onChange={set('status')}
          options={[{ id: 'ACTIVE', label: t('activeStatus.ACTIVE') }, { id: 'INACTIVE', label: t('activeStatus.INACTIVE') }]} />
        <TextInput label={t('employees.linkedAccount')} value={employee?.linkedUser?.username ?? t('employees.noAccount')} onChange={() => undefined} isReadOnly />
      </div>
    </div>
  </AppModal>
}
