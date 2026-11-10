import { Alert, Button, Checkbox, Spinner } from '@heroui/react'
import { useMemo, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useLocation, useNavigate, useSearchParams } from 'react-router'
import { AppModal } from '@/components/common/AppModal'
import { DateInput } from '@/components/common/DateInput'
import { DescriptionItem, DescriptionList } from '@/components/common/DescriptionList'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { PageHeader } from '@/components/common/PageHeader'
import { Section } from '@/components/common/Section'
import { ROUTES } from '@/constants/routes'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { useAuth } from '@/hooks/useAuth'
import { ApiError } from '@/services/apiClient'
import { showFeedback } from '@/services/feedbackStore'
import type { AdditionalServiceResponse, DealerContextResponse, FrameType, LensCatalogItem, PriorityResponse, RxOrderResponse, TechnicalLimitResponse } from '@/types/order'
import { formatCurrency, formatDate } from '@/utils/format'
import { SelectField, TextInput } from '../components/RxFormFields'
import { emptyForm, emptyItem, fromOrder, toRequest, type FormState, type ItemState } from '../components/rxOrderFormState'
import { LensItemCard } from '../components/RxLensItemCard'
import {
  hasOrderedEye, itemPrice, limitFor, ORDER_TEXT_MAX, OVER_SPEC_NOTE, OVER_SPEC_SERVICE_CODE, overLimit, PHOTO_LIMIT, resolveLens, validateEye,
} from '../constants/rxOrderRules'
import { useOrder } from '../hooks/useOrders'
import { useOrderFormData, useSaveDraft, useSubmitOrder } from '../hooks/useOrderForm'

/** PENDING (BE): frame types and tint colours have no master data yet; sample lists from the mock. */
const FRAME_TYPES: FrameType[] = ['FULL_RIM', 'HALF_RIM', 'RIMLESS']
const TINT_COLORS = ['Grey', 'Brown', 'Green', 'Blue', 'Pink']

/**
 * Create RX Order (UC-DE-01) for a Dealer Head Office or Branch account; also continues a saved draft (`?draft=id`,
 * flow 10.1). Head Office picks the branch, a Branch account is fixed to its own; everything else is the same form.
 */
export function RxOrderFormPage() {
  const { t } = useTranslation('orders')
  const errorMessage = useApiErrorMessage()
  const draftId = Number(useSearchParams()[0].get('draft')) || null
  // Saving a new draft puts its id in the URL (state fromForm): keep the same form mounted. Opening another draft or a
  // blank form from the menu remounts it.
  const fromForm = !!(useLocation().state as { fromForm?: boolean } | null)?.fromForm
  const [formKey, setFormKey] = useState(String(draftId ?? 'new'))
  const [seenDraft, setSeenDraft] = useState(draftId)
  if (draftId !== seenDraft) { setSeenDraft(draftId); if (!fromForm) setFormKey(String(draftId ?? 'new')) }
  const data = useOrderFormData()
  const draft = useOrder(draftId ?? 0)
  const back = { to: ROUTES.ORDERS, label: t('title') }

  if (data.isLoading || (draftId && draft.isLoading && !fromForm)) return <>
    <PageHeader title={t(draftId ? 'form.titleDraft' : 'form.title')} back={back} />
    <div className="flex items-center gap-3 text-sm text-muted-foreground"><Spinner size="sm" />{t('form.loading')}</div>
  </>
  const failure = data.error ?? (draftId ? draft.error : null)
  if (failure || !data.lenses || !data.dealer) return <>
    <PageHeader title={t(draftId ? 'form.titleDraft' : 'form.title')} back={back} />
    {failure && <FeedbackNotice status="danger" message={errorMessage(failure)} />}
    <Button variant="outline" onPress={() => { data.refetch(); void draft.refetch() }}>{t('form.retry')}</Button>
  </>
  if (draft.data && draft.data.status !== 'DRAFT') return <>
    <PageHeader title={t('form.titleDraft')} back={back} />
    <p className="text-sm text-muted-foreground">{t('form.messages.notDraft', { code: draft.data.orderCode })}</p>
  </>
  return <OrderForm key={formKey} draft={draft.data ?? null} lenses={data.lenses} services={data.services ?? []} limits={data.limits ?? []}
    priorities={data.priorities ?? []} dealer={data.dealer} />
}

interface OrderFormProps {
  draft: RxOrderResponse | null
  lenses: LensCatalogItem[]
  services: AdditionalServiceResponse[]
  limits: TechnicalLimitResponse[]
  priorities: PriorityResponse[]
  dealer: DealerContextResponse
}

function OrderForm({ draft, lenses, services, limits, priorities, dealer }: OrderFormProps) {
  const { t } = useTranslation('orders')
  const errorMessage = useApiErrorMessage()
  const navigate = useNavigate()
  const [, setParams] = useSearchParams()
  const { user } = useAuth()
  const [initial] = useState<FormState>(() => draft ? fromOrder(draft, lenses) : emptyForm(dealer.branchId))
  const [form, setForm] = useState<FormState>(initial)
  const [draftId, setDraftId] = useState<number | null>(draft?.id ?? null)
  const [showErrors, setShowErrors] = useState(false)
  const [dialog, setDialog] = useState<'submit' | 'credit' | 'discard' | null>(null)
  const saveDraft = useSaveDraft()
  const submitOrder = useSubmitOrder()
  const busy = saveDraft.isPending || submitOrder.isPending
  const dirty = form !== initial
  const headOffice = dealer.branchId == null
  const noTaxCode = !dealer.taxCode

  const set = <K extends keyof FormState>(key: K, value: FormState[K]) => setForm(current => ({ ...current, [key]: value }))
  const setItem = (index: number, item: ItemState) => setForm(current => ({ ...current, items: current.items.map((entry, i) => i === index ? item : entry) }))
  const lensOf = (item: ItemState) => resolveLens(lenses, item.choice).lens

  // GBR-CM-02: any eye over the limit ticks the over-spec service, which cannot be unticked while it stays over.
  const overSpec = form.items.some(item => { const lens = lensOf(item); return !!lens && (['R', 'L'] as const).some(side => overLimit(item.eyes[side], limitFor(lens, limits)) != null) })
  const overSpecService = services.find(service => service.serviceCode === OVER_SPEC_SERVICE_CODE)
  const serviceIds = overSpec && overSpecService && !form.serviceIds.includes(overSpecService.id) ? [...form.serviceIds, overSpecService.id] : form.serviceIds
  const chosenServices = services.filter(service => serviceIds.includes(service.id))
  const groups = useMemo(() => [...new Set(services.map(service => service.groupName))], [services])

  // GBR-CM-15: retail total = lens prices + selected services. Dealers never see discount (GBR-CM-08).
  const lines = form.items.map((item, index) => ({ index, lens: lensOf(item), price: itemPrice(lensOf(item), Number(item.eyes.R.quantity || 0), Number(item.eyes.L.quantity || 0)) }))
  const retailTotal = lines.reduce((sum, line) => sum + line.price, 0) + chosenServices.reduce((sum, service) => sum + service.retailPrice, 0)

  const headerErrors = {
    branchId: headOffice && dealer.branches.length > 0 && !form.branchId ? t('form.errors.required', { field: t('form.header.branch') }) : null,
    expectedDate: form.expectedDate && form.expectedDate < today() ? t('form.errors.pastDate') : null,
  }
  const valid = () => !headerErrors.branchId && !headerErrors.expectedDate && form.items.every(item => !!lensOf(item) && hasOrderedEye(item.eyes)
    && Object.keys(validateEye(item.eyes.R)).length === 0 && Object.keys(validateEye(item.eyes.L)).length === 0)

  const body = () => toRequest({ ...form, serviceIds }, lensOf, overSpec)
  const rememberDraft = (id: number) => { setDraftId(id); setParams({ draft: String(id) }, { replace: true, state: { fromForm: true } }) }

  const onSaveDraft = () => saveDraft.mutate({ id: draftId, body: body() }, {
    onSuccess: order => { rememberDraft(order.id); showFeedback({ key: `draft:${Date.now()}`, status: 'success', message: t('form.messages.draftSaved') }) },
  })
  const onSubmit = () => {
    setShowErrors(true)
    if (!valid()) {
      showFeedback({ key: `invalid:${Date.now()}`, status: 'danger', message: t('form.messages.fixErrors') })
      requestAnimationFrame(() => document.querySelector('[aria-invalid="true"], [data-invalid="true"]')?.scrollIntoView({ block: 'center', behavior: 'smooth' }))
      return
    }
    setDialog('submit')
  }
  const send = (creditApprovalConfirmed: boolean) => submitOrder.mutate({ id: draftId, body: body(), submit: { creditApprovalConfirmed } }, {
    onSuccess: order => {
      setDialog(null)
      const held = order.holdCredit || order.holdDiscount
      showFeedback({ key: `submitted:${order.id}`, status: 'success', message: t(held ? 'form.messages.submittedOnHold' : 'form.messages.submitted', { code: order.orderCode }) })
      navigate(ROUTES.ORDERS)
    },
    onError: error => {
      const id = (error as { draftId?: number }).draftId
      if (id) rememberDraft(id)
      // MSG-CM-34: over the credit limit; the order is still submitted once the user confirms (GBR-CM-17).
      setDialog(error instanceof ApiError && error.code === 'CREDIT_APPROVAL_CONFIRMATION_REQUIRED' ? 'credit' : null)
    },
  })
  const cancel = () => dirty ? setDialog('discard') : navigate(ROUTES.ORDERS)

  const addPhotos = (files: FileList | null) => {
    if (!files) return
    const accepted = [...files].filter(file => file.type.startsWith('image/') && file.size <= PHOTO_LIMIT.bytes).map(file => file.name)
    set('photoNames', [...form.photoNames, ...accepted].slice(0, PHOTO_LIMIT.count))
    if (accepted.length < files.length) showFeedback({ key: `photo:${Date.now()}`, status: 'danger', message: t('form.photos.rejected', { size: PHOTO_LIMIT.bytes / 1024 / 1024 }) })
  }

  const actionError = saveDraft.error ?? submitOrder.error
  const branch = dealer.branches.find(item => String(item.id) === form.branchId)

  return <>
    <PageHeader title={t(draft ? 'form.titleDraft' : 'form.title')} description={t('form.description')} back={{ to: ROUTES.ORDERS, label: t('title') }} />
    {noTaxCode && <Alert status="danger" className="mb-6"><Alert.Indicator /><Alert.Content><Alert.Description>{t('form.messages.noTaxCode')}</Alert.Description></Alert.Content></Alert>}
    {actionError && dialog !== 'credit' && <FeedbackNotice status="danger" message={errorMessage(actionError)} eventKey={saveDraft.submittedAt + submitOrder.submittedAt} />}

    <div className="grid items-start gap-6 lg:grid-cols-[minmax(0,1fr)_320px]">
      <div className="grid min-w-0 gap-6">
        <Section title={t('form.header.title')}>
          <DescriptionList columns={3}>
            <DescriptionItem label={t('form.header.dealer')}>{dealer.dealerCode} · {dealer.dealerName}</DescriptionItem>
            <DescriptionItem label={t('form.header.taxCode')}>{dealer.taxCode ?? '—'}</DescriptionItem>
            <DescriptionItem label={t('form.header.sales')}>{dealer.salesName ?? '—'}</DescriptionItem>
            <DescriptionItem label={t('form.header.orderDate')}>{formatDate(draft?.createdAt ?? new Date())}</DescriptionItem>
            <DescriptionItem label={t('form.header.createdBy')}>{user?.fullName || user?.username}</DescriptionItem>
            {!headOffice && <DescriptionItem label={t('form.header.branch')}>{branch?.nameBranch ?? '—'}</DescriptionItem>}
          </DescriptionList>
          <div className="mt-6 grid gap-4 sm:grid-cols-2">
            {headOffice && dealer.branches.length > 0 && <SelectField label={t('form.header.branch')} isRequired value={form.branchId}
              placeholder={t('form.header.chooseBranch')} error={showErrors ? headerErrors.branchId : null}
              options={dealer.branches.map(item => ({ id: String(item.id), label: `${item.nameBranch} (${item.branchCode})` }))} onChange={value => set('branchId', value)} />}
            <TextInput label={t('form.header.customer')} value={form.customerName} maxLength={ORDER_TEXT_MAX.customerName} onChange={value => set('customerName', value)} />
            <TextInput label={t('form.header.storeStaff')} value={form.storeStaffName} maxLength={ORDER_TEXT_MAX.storeStaffName} onChange={value => set('storeStaffName', value)} />
            <SelectField label={t('form.header.priority')} value={form.priorityId} placeholder={t('form.lens.choose')}
              options={priorities.map(item => ({ id: String(item.id), label: t(`form.priorities.${item.priorityName}`, { defaultValue: item.priorityName }) }))}
              onChange={value => set('priorityId', value)} />
            <DateInput label={t('form.header.expectedDate')} value={form.expectedDate} min={today()} isInvalid={!!headerErrors.expectedDate}
              errorMessage={headerErrors.expectedDate ?? undefined} onChange={value => set('expectedDate', value)} />
          </div>
        </Section>

        {form.items.map((item, index) => <LensItemCard key={item.key} index={index} item={item} lenses={lenses} limit={limitFor(lensOf(item), limits)}
          frameTypes={FRAME_TYPES} tintColors={TINT_COLORS} showErrors={showErrors} onChange={next => setItem(index, next)}
          onRemove={form.items.length > 1 ? () => set('items', form.items.filter((_, i) => i !== index)) : undefined} />)}
        <div><Button variant="outline" onPress={() => set('items', [...form.items, emptyItem()])}>{t('form.item.add')}</Button></div>

        <Section title={t('form.services.title')} description={t('form.services.description')}>
          <div className="grid gap-5">
            {groups.map(group => <fieldset key={group} className="grid gap-2">
              <legend className="mb-2 text-xs font-medium uppercase tracking-wide text-muted-foreground">{group}</legend>
              {services.filter(service => service.groupName === group).map(service => {
                const locked = overSpec && service.serviceCode === OVER_SPEC_SERVICE_CODE
                return <Checkbox key={service.id} isSelected={serviceIds.includes(service.id)} isDisabled={locked}
                  onChange={selected => set('serviceIds', selected ? [...form.serviceIds, service.id] : form.serviceIds.filter(id => id !== service.id))}>
                  <Checkbox.Content className="w-full"><Checkbox.Control><Checkbox.Indicator /></Checkbox.Control>
                    <span className="flex min-w-0 flex-1 flex-wrap items-baseline justify-between gap-x-4 text-sm">
                      <span>{service.serviceName} <span className="text-xs text-muted-foreground tabular-nums">({service.serviceCode})</span>
                        {locked && <span className="ml-2 text-xs text-warning-text">{t('form.services.required')}</span>}</span>
                      <span className="tabular-nums text-muted-foreground">{formatCurrency(service.retailPrice)}</span>
                    </span>
                  </Checkbox.Content>
                </Checkbox>
              })}
            </fieldset>)}
          </div>
        </Section>

        <Section title={t('form.notes.title')}>
          <div className="grid gap-5">
            {overSpec && <p className="rounded-md bg-warning-soft px-3 py-2 text-sm">{t('form.notes.auto')}: {OVER_SPEC_NOTE}</p>}
            <TextInput multiline label={t('form.notes.note')} value={form.note} maxLength={ORDER_TEXT_MAX.note} onChange={value => set('note', value)} />
            <div className="grid gap-2">
              <span className="text-sm font-medium">{t('form.photos.title')}</span>
              <p className="text-xs text-muted-foreground">{t('form.photos.hint', { count: PHOTO_LIMIT.count, size: PHOTO_LIMIT.bytes / 1024 / 1024 })}</p>
              {form.photoNames.length > 0 && <ul className="grid gap-1 text-sm">{form.photoNames.map((name, index) => <li key={`${name}-${index}`} className="flex items-center justify-between gap-3 rounded-md border border-border px-3 py-1.5">
                <span className="truncate">{name}</span>
                <Button size="sm" variant="ghost" onPress={() => set('photoNames', form.photoNames.filter((_, i) => i !== index))}>{t('form.photos.remove')}</Button>
              </li>)}</ul>}
              {form.photoNames.length < PHOTO_LIMIT.count && <label className="w-fit">
                <input type="file" accept="image/*" multiple className="sr-only" onChange={event => { addPhotos(event.target.files); event.target.value = '' }} />
                <span className="inline-flex min-h-10 cursor-pointer items-center rounded-full border border-border px-4 text-sm font-medium hover:bg-default">{t('form.photos.add')}</span>
              </label>}
            </div>
          </div>
        </Section>
      </div>

      <aside className="section-panel order-summary grid gap-4 p-5" aria-label={t('form.summary.title')}>
        <h2 className="text-base">{t('form.summary.title')}</h2>
        <dl className="grid gap-2 text-sm">
          {lines.map(line => <div key={line.index} className="flex justify-between gap-3">
            <dt className="min-w-0 truncate text-muted-foreground">{line.lens?.nameDaisy ?? t('form.item.title', { n: line.index + 1 })}</dt>
            <dd className="tabular-nums">{line.lens ? formatCurrency(line.price) : '—'}</dd>
          </div>)}
          {chosenServices.map(service => <div key={service.id} className="flex justify-between gap-3">
            <dt className="min-w-0 truncate text-muted-foreground">{service.serviceName}</dt><dd className="tabular-nums">{formatCurrency(service.retailPrice)}</dd>
          </div>)}
        </dl>
        <div className="flex items-baseline justify-between gap-3 border-t border-border pt-4">
          <span className="text-sm font-medium">{t('form.summary.retailTotal')}</span>
          <span className="text-xl font-semibold tabular-nums">{formatCurrency(retailTotal)}</span>
        </div>
        <p className="text-xs text-muted-foreground">{t('form.summary.vat')}</p>
        <div className="grid gap-2">
          <Button fullWidth variant="primary" isDisabled={noTaxCode || busy} isPending={submitOrder.isPending} onPress={onSubmit}>{t('form.actions.submit')}</Button>
          <Button fullWidth variant="outline" isDisabled={noTaxCode || busy} isPending={saveDraft.isPending} onPress={onSaveDraft}>{t('form.actions.saveDraft')}</Button>
          <Button fullWidth variant="ghost" isDisabled={busy} onPress={cancel}>{t('form.actions.cancel')}</Button>
        </div>
        {draftId && <p className="text-xs text-muted-foreground">{t('form.summary.draftNote')}</p>}
      </aside>
    </div>

    <AppModal open={dialog === 'submit'} onClose={() => !busy && setDialog(null)} title={t('form.dialogs.submitTitle')}>
      <p className="text-sm text-muted-foreground">{t('form.dialogs.submit')}</p>
      <div className="mt-6 flex justify-end gap-3">
        <Button variant="outline" isDisabled={busy} onPress={() => setDialog(null)}>{t('form.actions.back')}</Button>
        <Button variant="primary" isPending={busy} onPress={() => send(false)}>{t('form.actions.confirmSubmit')}</Button>
      </div>
    </AppModal>
    <AppModal open={dialog === 'credit'} onClose={() => !busy && setDialog(null)} title={t('form.dialogs.creditTitle')}>
      <p className="text-sm text-muted-foreground">{t('form.dialogs.credit')}</p>
      <div className="mt-6 flex justify-end gap-3">
        <Button variant="outline" isDisabled={busy} onPress={() => setDialog(null)}>{t('form.actions.back')}</Button>
        <Button variant="primary" isPending={busy} onPress={() => send(true)}>{t('form.actions.continue')}</Button>
      </div>
    </AppModal>
    <AppModal open={dialog === 'discard'} onClose={() => setDialog(null)} title={t('form.dialogs.discardTitle')}>
      <p className="text-sm text-muted-foreground">{t('form.dialogs.discard')}</p>
      <div className="mt-6 flex justify-end gap-3">
        <Button variant="outline" onPress={() => setDialog(null)}>{t('form.actions.keepEditing')}</Button>
        <Button variant="danger" onPress={() => navigate(ROUTES.ORDERS)}>{t('form.actions.discard')}</Button>
      </div>
    </AppModal>
  </>
}

function today() {
  const now = new Date()
  return `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`
}
