import { Alert, Button } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, useNavigate } from 'react-router'
import { AppModal } from '@/components/common/AppModal'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { DescriptionItem, DescriptionList } from '@/components/common/DescriptionList'
import { TextInput } from '@/components/common/FormFields'
import { PageHeader } from '@/components/common/PageHeader'
import { Section } from '@/components/common/Section'
import { ROUTES } from '@/constants/routes'
import { useGoBack } from '@/hooks/useGoBack'
import { useAuth } from '@/hooks/useAuth'
import { ApiError } from '@/services/apiClient'
import { showFeedback } from '@/services/feedbackStore'
import { formatCurrency, formatDate, formatPercent } from '@/utils/format'
import { DEALER_TEXT_MAX, dealerFieldMax } from '@/domains/dealer/constants/dealerPolicy'
import { useCreateDealer, useDealerCreationDefaults } from '@/domains/dealer/hooks/useDealerAccount'
import { TemporaryPasswordNotice } from '@/domains/dealer/components/TemporaryPasswordNotice'
import { duplicateIssues, validateAccount, type FieldIssues } from '@/domains/dealer/utils/accountValidation'
import { salesDiscountMax } from '@/constants/orderRules'

const FIELDS = ['dealerName', 'taxCode', 'address', 'contactPerson', 'phone', 'email', 'discountPercent', 'discountNote'] as const
type Field = (typeof FIELDS)[number]
const REQUIRED: readonly Field[] = ['dealerName', 'taxCode', 'address', 'contactPerson', 'phone', 'email', 'discountPercent']
const EMPTY = Object.fromEntries(FIELDS.map(field => [field, ''])) as Record<Field, string>
type Dialog = null | 'confirm' | 'discard'

/**
 * Create dealer account (UC-SL-03). Read only: provisional dealer code generated when the form opens (GBR-SL-02), Sales in
 * charge = the logged-in Sales, created date, default credit limit (GBR-SL-11; the Sales never enters a
 * limit). Inline checks GBR-SL-03 / GBR-SL-04; confirmation MSG-SL-02. Discount above the maximum (default 65%): MSG-SL-06
 * with a mandatory reason, the account waits for the Director (MSG-SL-07). Same tax code / e-mail block with MSG-CM-16;
 * same phone or name + address warn with MSG-SL-05 and can still be created. After saving: dealer detail (add branches).
 */
export function CreateDealerPage() {
  const { t } = useTranslation('dealer'); const { t: tc } = useTranslation(); const navigate = useNavigate(); const goBack = useGoBack()
  const { user } = useAuth()
  const defaults = useDealerCreationDefaults()
  const create = useCreateDealer()
  const [values, setValues] = useState(EMPTY)
  const [issues, setIssues] = useState<FieldIssues<Field>>({})
  const [showErrors, setShowErrors] = useState(false)
  const [dialog, setDialog] = useState<Dialog>(null)
  const [reason, setReason] = useState('')
  const [reasonError, setReasonError] = useState<string | null>(null)
  const [banner, setBanner] = useState<string | null>(null)
  const [credentials, setCredentials] = useState<{ id: number; code: string; login: string; password: string } | null>(null)
  const max = defaults.data?.maxDiscountPercent ?? salesDiscountMax()
  const discount = Number(values.discountPercent.replace(',', '.'))
  const overMax = values.discountPercent.trim() !== '' && Number.isFinite(discount) && discount > max
  const dirty = FIELDS.some(field => values[field].trim())
  const label = (field: Field) => t(`dealerForm.${field}`)

  const check = (next: Record<Field, string>) => {
    const found = validateAccount(next, REQUIRED)
    const raw = next.discountPercent.trim().replace(',', '.')
    if (raw && found.discountPercent?.key !== 'required') {
      const value = Number(raw)
      if (!/^\d+(\.\d{1,2})?$/.test(raw)) found.discountPercent = { key: 'format' }
      else if (value < 0 || value > 100) found.discountPercent = { key: 'range', values: { min: 0, max: 100 } }
      else delete found.discountPercent
    }
    return found
  }
  const set = (field: Field, value: string) => { const next = { ...values, [field]: value }; setValues(next); setIssues(check(next)) }
  const message = (field: Field) => issues[field] && tc(`validation.${issues[field]!.key}`, { field: label(field), ...issues[field]!.values })

  const submit = () => {
    const found = check(values)
    setIssues(found); setShowErrors(true)
    if (!Object.keys(found).length) { setReasonError(null); setDialog('confirm') }
  }
  const save = () => {
    if (overMax && !reason.trim()) { setReasonError(tc('validation.required', { field: t('dealerForm.overMaxReason') })); return }
    const body = {
      dealerName: values.dealerName.trim(), taxCode: values.taxCode.trim(), address: values.address.trim(), contactPerson: values.contactPerson.trim(),
      phone: values.phone.trim(), email: values.email.trim(), discountPercent: discount, discountNote: values.discountNote.trim() || undefined,
      overMaxReason: overMax ? reason.trim() : undefined,
    }
    create.mutate(body, {
      onSuccess: ({ record, emailSent, temporaryPassword }) => {
        if (temporaryPassword) { setDialog(null); setCredentials({ id: record.id, code: record.dealerCode, login: record.email, password: temporaryPassword }); return }
        const key = record.status === 'PENDING_APPROVAL' ? 'dealerForm.createdPending' : emailSent ? 'dealerForm.created' : 'dealerForm.emailFailed'
        showFeedback({ key: `dealer:${record.id}`, status: record.status === 'ACTIVE' && !emailSent ? 'danger' : 'success', message: t(key, { code: record.dealerCode, email: record.email }) })
        navigate(generatePath(ROUTES.SALES_DEALER_DETAIL, { dealerId: String(record.id) }), { replace: true })
      },
      onError: error => {
        setDialog(null)
        // SRS 23/11 (UC-SL-03 step 8.1, GBR-SL-06): a duplicate tax code, phone or e-mail blocks the creation; MSG-CM-16 under each
        // duplicated field and MSG-SL-05 with the existing dealer code (the message of SIMILAR_DEALER).
        const duplicates = duplicateIssues(error, values)
        if (duplicates) { setIssues(duplicates); setShowErrors(true) }
        if (error instanceof ApiError && error.code === 'SIMILAR_DEALER') { setBanner(t('dealerForm.exists', { code: error.message })); return }
        if (duplicates) return
        setBanner(t('dealerForm.saveError'))
      },
    })
  }
  const openCreated = () => { if (credentials) navigate(generatePath(ROUTES.SALES_DEALER_DETAIL, { dealerId: String(credentials.id) }), { replace: true }) }
  const cancel = () => { if (dirty) setDialog('discard'); else goBack(ROUTES.DEALERS) }
  const field = (name: Field, extra: { inputMode?: 'text' | 'numeric' | 'decimal'; wide?: boolean; multiline?: boolean } = {}) =>
    <TextInput key={name} className={extra.wide ? 'sm:col-span-2' : undefined} label={label(name)} value={values[name]} isRequired={REQUIRED.includes(name)}
      maxLength={name === 'discountPercent' ? 6 : dealerFieldMax(name)} inputMode={extra.inputMode} multiline={extra.multiline} error={message(name)}
      forceError={showErrors} onChange={value => set(name, value)} />

  return <>
    <PageHeader title={t('dealerForm.title')} description={t('dealerForm.description')} back={{ to: ROUTES.DEALERS, label: t('sales.back') }} />
    {banner && <div className="mb-5"><Alert status="danger"><Alert.Indicator /><Alert.Content><Alert.Description>{banner}</Alert.Description></Alert.Content></Alert></div>}
    <Section title={t('dealerForm.account')}>
      <DescriptionList columns={4}>
        <DescriptionItem label={t('sales.fields.code')}><span className="font-semibold tabular-nums text-foreground">{defaults.data?.dealerCode ?? '-'}</span></DescriptionItem>
        <DescriptionItem label={t('sales.fields.sales')}>{user?.fullName ?? '-'}</DescriptionItem>
        <DescriptionItem label={t('sales.fields.createdAt')}><span className="tabular-nums">{formatDate(new Date())}</span></DescriptionItem>
        <DescriptionItem label={t('dealerForm.defaultCreditLimit')}>{defaults.data ? <span className="tabular-nums">{formatCurrency(defaults.data.defaultCreditLimit)}</span> : '-'}</DescriptionItem>
      </DescriptionList>
    </Section>
    <Section title={t('dealerForm.info')}>
      <div className="grid gap-5 sm:grid-cols-2">
        {field('dealerName')}{field('taxCode', { inputMode: 'numeric' })}
        {field('address', { wide: true })}
        {field('contactPerson')}{field('phone', { inputMode: 'numeric' })}{field('email')}
      </div>
    </Section>
    <Section title={t('dealerForm.terms')} description={t('dealerForm.termsNote', { max: formatPercent(max, 0) })}>
      <div className="grid gap-5 sm:grid-cols-2">
        {field('discountPercent', { inputMode: 'decimal' })}
        {field('discountNote', { multiline: true })}
      </div>
      {overMax && <div className="mt-4"><Alert status="warning"><Alert.Indicator /><Alert.Content>
        <Alert.Description>{t('dealerForm.overMax', { value: formatPercent(discount, 2), max: formatPercent(max, 0) })}</Alert.Description></Alert.Content></Alert></div>}
    </Section>
    <div className="form-actions">
      <Button variant="outline" onPress={cancel}>{t('form.cancel')}</Button>
      <Button variant="primary" isDisabled={!defaults.data} onPress={submit}>{t('dealerForm.create')}</Button>
    </div>

    <ConfirmDialog open={dialog === 'confirm'} title={t('dealerForm.confirmTitle')} busy={create.isPending}
      message={t('dealerForm.confirm', { name: values.dealerName.trim() })} confirmLabel={t('dealerForm.create')} cancelLabel={t('form.back')}
      onConfirm={() => save()} onClose={() => setDialog(null)}>
      {overMax && <TextInput label={t('dealerForm.overMaxReason')} value={reason} isRequired multiline maxLength={DEALER_TEXT_MAX} forceError
        error={reasonError} onChange={value => { setReason(value); setReasonError(null) }} />}
    </ConfirmDialog>
    {credentials && <AppModal open title={t('credentials.dealerTitle')} onClose={openCreated}
      footer={<Button variant="primary" onPress={openCreated}>{t('credentials.done')}</Button>}>
      <TemporaryPasswordNotice message={t('credentials.dealerCreated', { code: credentials.code })} login={credentials.login} password={credentials.password} />
    </AppModal>}
    <ConfirmDialog open={dialog === 'discard'} title={t('dealerForm.discardTitle')} tone="danger" message={t('dealerForm.discard')}
      confirmLabel={t('form.discard')} cancelLabel={t('form.keepEditing')} onConfirm={() => goBack(ROUTES.DEALERS)} onClose={() => setDialog(null)} />
  </>
}
