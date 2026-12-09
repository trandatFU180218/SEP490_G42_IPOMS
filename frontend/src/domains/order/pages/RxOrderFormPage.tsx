import { Alert, Button, Spinner } from '@heroui/react'
import { ArrowLeft, ArrowRight, Check } from 'lucide-react'
import { motion } from 'motion/react'
import { useRef, useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, useLocation, useNavigate, useParams } from 'react-router'
import { AppModal } from '@/components/common/AppModal'
import { DateInput } from '@/components/common/DateInput'
import { EmptyState } from '@/components/common/EmptyState'
import { FeedbackNotice } from '@/components/common/FeedbackNotice'
import { PageHeader } from '@/components/common/PageHeader'
import { Section } from '@/components/common/Section'
import {
  BUSINESS_PRICE_MODES,
  CUSTOMER_NAME_MAX,
  CUSTOMER_PHONE_MAX,
  DISCOUNT_REASON_MAX,
  EDITABLE_RETURNED_STATUS,
  ORDER_NOTE_MAX,
  STORE_STAFF_MAX,
  ORDER_AMOUNT_MAX,
  returnedOrderChanges,
  salesOrderTotal,
} from '@/constants/orderRules'
import { ROUTES } from '@/constants/routes'
import { useApiErrorMessage } from '@/hooks/useApiErrorMessage'
import { useAuth } from '@/hooks/useAuth'
import { useGoBack } from '@/hooks/useGoBack'
import { ApiError } from '@/services/apiClient'
import { showFeedback } from '@/services/feedbackStore'
import type {
  AdditionalServiceResponse,
  BusinessPriceMode,
  DealerContextResponse,
  LensCatalogItem,
  RxOrderResponse,
  TechnicalLimitResponse,
} from '@/types/order'
import { formatCurrency, formatDate, formatDateTime } from '@/utils/format'
import { getVietnamToday } from '@/utils/zenoptic/dateOnly.mjs'
import { SelectField, TextInput } from '../components/RxFormFields'
import { emptyForm, fromOrder, lensRetailAmount, splitServiceIds, toRequest, type FormState, type ItemState, withoutHiddenGift } from '../components/rxOrderFormState'
import { LensItemCard } from '../components/RxLensItemCard'
import { RxAdditionalServices } from '../components/RxAdditionalServices'
import { RxOrderPhotos } from '../components/RxOrderPhotos'
import { OrderChangedFields } from '../components/OrderChangedFields'
import { isOverLimitService, referenceData, referenceMessage, serviceAnalysis, validateReference } from '../utils/referenceOrder'
import { mapServerOrderErrors, type ServerOrderErrors } from '../utils/serverFieldErrors'
import { resolveLens } from '../constants/rxOrderRules'
import { useOrder, useOrderPhotoUrls } from '../hooks/useOrders'
import { useOrderFormData, useResubmitOrder, useSubmitOrder } from '../hooks/useOrderForm'
import { clearSessionDraft, readSessionDraft, sessionDraftKey, writeSessionDraft } from '@/utils/sessionDraft'

/** "new" = create or continue a draft; "returned" = edit a returned order and resubmit it (UC-DE-13). A recall (UC-DE-03) is a
 * reason only, sent from the order detail (RecallRequestDialog). */
type FormMode = 'new' | 'returned'

/**
 * Create RX Order (UC-DE-01) for a Dealer Head Office or Branch account; also continues a saved draft (`?draft=id`,
 * flow 10.1). Head Office picks the branch, a Branch account is fixed to its own; everything else is the same form.
 * The same form edits a returned order (/orders/:id/edit) and proposes a change (/orders/:id/change), header read only.
 * A Sales uses the same form for an assigned dealer (UC-DE-01 flow 1.1): `salesDealerId` loads that dealer's header and adds
 * the business price (GBR-CM-15: discount % or net amount of the order; gift = Zenoptic "hàng tặng"); above the permitted
 * maximum the Sales enters a reason (MSG-CM-22) and the order is held for the Director (GBR-CM-19). `dealerSlot` is the
 * dealer picker the Sales role puts in step 1.
 */
/** `salesDealerId = null`: a Sales order whose dealer is not chosen yet (the dealer code is typed in `dealerSlot`). */
export function RxOrderFormPage({ salesDealerId, dealerSlot }: { salesDealerId?: number | null; dealerSlot?: ReactNode } = {}) {
  const { t } = useTranslation('orders')
  const errorMessage = useApiErrorMessage()
  const orderParam = Number(useParams().orderId) || null
  const mode: FormMode = orderParam ? 'returned' : 'new'
  // BE 3abe8a3 has no drafts: the form loads a server order only to correct a returned one ("Lưu nháp" stays in the session).
  const draftId = orderParam
  // Saving a new draft puts its id in the URL (state fromForm): keep the same form mounted. Opening another draft or a
  // blank form from the menu remounts it.
  const fromForm = !!(useLocation().state as { fromForm?: boolean } | null)?.fromForm
  const [formKey, setFormKey] = useState(String(draftId ?? 'new'))
  const [seenDraft, setSeenDraft] = useState(draftId)
  if (draftId !== seenDraft) {
    setSeenDraft(draftId)
    if (!fromForm) setFormKey(String(draftId ?? 'new'))
  }
  const data = useOrderFormData(salesDealerId)
  const draft = useOrder(draftId ?? 0)

  if (data.isLoading || (draftId && draft.isLoading && !fromForm))
    return (
      <>
        <PageHeader title={draftId ? t('form.titleDraft') : t('form.title')} />
        <div className="flex items-center gap-3 text-sm text-muted-foreground">
          <Spinner size="sm" />
          {t('form.loading')}
        </div>
      </>
    )
  const failure = data.error ?? (draftId ? draft.error : null)
  if (failure || !data.lenses || !data.dealer)
    return (
      <>
        <PageHeader title={draftId ? t('form.titleDraft') : t('form.title')} />
        {failure && <FeedbackNotice status="danger" message={errorMessage(failure)} />}
        <Button
          variant="outline"
          onPress={() => {
            data.refetch()
            void draft.refetch()
          }}
        >
          {t('form.retry')}
        </Button>
      </>
    )
  const back = orderParam
    ? { to: generatePath(ROUTES.ORDER_DETAIL, { orderId: String(orderParam) }), label: t('returned.backToOrder') }
    : undefined
  if (draft.data && mode === 'new' && draft.data.status !== 'DRAFT')
    return (
      <>
        <PageHeader title={t('form.titleDraft')} />
        <p className="text-sm text-muted-foreground">{t('form.messages.notDraft', { code: draft.data.orderCode })}</p>
      </>
    )
  // MSG-DE-23: the order is no longer returned.
  if (draft.data && mode === 'returned' && draft.data.status !== EDITABLE_RETURNED_STATUS)
    return (
      <>
        <PageHeader title={t('returned.title', { code: draft.data.orderCode })} back={back} />
        <EmptyState title={t('returned.notReturned', { code: draft.data.orderCode, status: t(`status.${draft.data.status}`) })} />
      </>
    )
  return (
    <OrderForm
      key={`${mode}-${formKey}`}
      mode={mode}
      draft={draft.data ?? null}
      lenses={data.lenses}
      services={data.services ?? []}
      limits={data.limits ?? []}
      dealer={data.dealer}
      salesDealerId={salesDealerId}
      dealerSlot={dealerSlot}
    />
  )
}

/** The 4 steps of the reference RX order editor; validation keys say which step holds the field. */
/** Steps of the editor (user 17/11: no separate review step; photos and notes close step 3). */
const STEPS = ['general', 'lens', 'fitting'] as const
const GENERAL_KEYS = new Set([
  'agent_code',
  'business_pair_price',
  'business_staff',
  'customer_name',
  'customer_phone',
  'delivery_date',
  'order_date',
  'sales_staff',
  'store_name',
  'tax_code',
  'retail_price',
  'discount_percent',
  'amount',
])
const FITTING_KEYS = new Set([
  'frame_a',
  'frame_b',
  'frame_c',
  'frame_d',
  'fh_r',
  'fh_l',
  'bvd',
  'panto',
  'ztilt',
  'additional_services',
  'tinting_type',
  'tinting_density',
  'tinting_color_code',
  'mirror_coating_color',
  'service_code',
  'gift',
])
const stepOf = (key: string) => (GENERAL_KEYS.has(key) ? 0 : FITTING_KEYS.has(key) ? 2 : 1)
/** Price fields shown in the summary card (Sales business price), not in a step. */
const SUMMARY_KEYS = new Set(['business_pair_price', 'retail_price', 'discount_percent', 'amount'])
type StepState = 'done' | 'current' | 'todo' | 'error'

/** Steps of the order editor, above the form: number (or check when done), "Step n · state" and the step name. Tabs of the
 * editor panel (role tab), drawn as a progress line rather than buttons. */
function OrderStepper({
  current,
  states,
  onSelect,
  label,
}: {
  current: number
  states: StepState[]
  onSelect: (index: number) => void
  label: string
}) {
  const { t } = useTranslation('orders')
  return (
    <nav id="rx-stepper" className="rx-stepper" aria-label={label}>
      <ol role="tablist">
        {STEPS.map((key, index) => (
          <li key={key} role="presentation" className="rx-stepper__item" data-state={states[index]}>
            <button
              type="button"
              role="tab"
              id={`rx-tab-${key}`}
              aria-selected={index === current}
              aria-controls="rx-step"
              className="rx-stepper__tab"
              onClick={() => onSelect(index)}
            >
              <span className="rx-stepper__dot" aria-hidden="true">
                {states[index] === 'done' ? <Check size={16} strokeWidth={3} /> : index + 1}
              </span>
              <span className="rx-stepper__text">
                <span className="rx-stepper__caption">
                  {t('reference.stepCaption', { n: index + 1 })} · {t(`reference.stepState.${states[index]}`)}
                </span>
                <span className="rx-stepper__label">{t(`reference.steps.${key}`)}</span>
              </span>
            </button>
          </li>
        ))}
      </ol>
    </nav>
  )
}

/**
 * A titled group of fields in a step (blue title, short hint). The grid follows the width of the editor card (container query):
 * 4 columns from about 900px, 2 from about 450px, 1 below; short fields take 1 column, long ones span with WIDE / FULL (user 19/11).
 */
function FormGroup({ title, hint, children }: { title: string; hint?: string; children: ReactNode }) {
  return (
    <section className="rx-group @container">
      <div className="rx-group__head">
        <h3>{title}</h3>
        {hint && <p>{hint}</p>}
      </div>
      <div className="grid gap-x-5 gap-y-3.5 @md:grid-cols-2 @4xl:grid-cols-4">{children}</div>
    </section>
  )
}
/**
 * Trial navy look of the order form (user 08/12/2026, styles/ui-trial.css). Set to '' to go back to the reference look.
 */
const RX_FORM_THEME: string = 'ui-trial'
/** Field spanning 2 of the 4 columns (whole row at 2 columns). */
const WIDE = '@md:col-span-2'
/** Field taking the whole row. */
const FULL = '@md:col-span-2 @4xl:col-span-4'

interface OrderFormProps {
  draft: RxOrderResponse | null
  lenses: LensCatalogItem[]
  services: AdditionalServiceResponse[]
  limits: TechnicalLimitResponse[]
  dealer: DealerContextResponse
  mode: FormMode
  salesDealerId?: number | null
  dealerSlot?: ReactNode
}
function OrderForm({ draft, lenses, services, dealer, mode, salesDealerId, dealerSlot }: OrderFormProps) {
  const { t, i18n } = useTranslation('orders')
  const errorMessage = useApiErrorMessage()
  const navigate = useNavigate()
  const goBack = useGoBack()
  const { user } = useAuth()
  // User 19/11: drafts live in the browser session only ("Lưu nháp" no longer writes to the database). New order: one draft per
  // user (and dealer for a Sales); returned order: one per order. A server draft opened by ?draft= (saved before 19/11) keeps its content.
  // Sales without a dealer yet: nothing to restore or save until the dealer is chosen.
  const noDealer = salesDealerId === null
  const sessionKey =
    mode === 'returned' && draft
      ? sessionDraftKey.returned(draft.id)
      : !draft && !noDealer
        ? sessionDraftKey.order(user?.id ?? 'anon', salesDealerId ?? undefined)
        : null
  const [sessionDraft, setSessionDraft] = useState(() => (sessionKey ? readSessionDraft<FormState>(sessionKey) : null))
  // Sales (user 26/11): the business discount starts at the chosen dealer's default discount; the Sales may change it.
  const blankForm = (): FormState => ({
    ...emptyForm(dealer.branchId),
    discountPercent: salesDealerId && dealer.defaultDiscountPercent != null ? String(dealer.defaultDiscountPercent) : '',
    contactAddress: dealer.branches.find(branch => branch.id === dealer.branchId)?.address ?? dealer.address ?? '',
    contactPhone: dealer.phone ?? '',
    taxCode: dealer.taxCode ?? '',
  })
  const makeInitial = (): FormState => withoutHiddenGift(sessionDraft?.value ?? (draft ? fromOrder(draft, lenses) : blankForm()))
  const [form, setForm] = useState<FormState>(makeInitial)
  const [showErrors, setShowErrors] = useState(false)
  // BE 400 VALIDATION_FAILED of the last submission, shown under the fields until the form changes (user 26/11).
  const [serverErrors, setServerErrors] = useState<ServerOrderErrors | null>(null)
  const [reviewed, setReviewed] = useState<{ form: FormState; lenses: LensCatalogItem[]; services: AdditionalServiceResponse[] } | null>(
    null,
  )
  const feedbackSequence = useRef(0)
  const [step, setStep] = useState(0)
  // Direction of the last step change, so the next step slides in from that side.
  const [direction, setDirection] = useState(1)
  // Photos (BE 5266d7f, drafts only): files picked in this session wait in pendingPhotos (previews as object URLs) and are
  // uploaded when the draft is saved or submitted; removing a saved photo is applied at the same moment.
  const [pendingPhotos, setPendingPhotos] = useState<Record<string, File>>({})
  const [photoPreviews, setPhotoPreviews] = useState<Record<string, string>>({})
  const [removedPhotoIds, setRemovedPhotoIds] = useState<number[]>([])
  const savedPhotos = (draft?.photos ?? []).filter(photo => !removedPhotoIds.includes(photo.id))
  const savedPreviews = useOrderPhotoUrls(draft?.id, savedPhotos)
  // BE 3abe8a3: the photos picked go with the submission (multipart); a returned order is resubmitted without new photos.
  const newPhotos = mode === 'new' ? Object.values(pendingPhotos) : undefined
  const [creditOpen, setCreditOpen] = useState(false)
  // MSG-CM-06: eyes over the technical limit; the server's message (eye, |SPH|+|CYL|, limit) while the dialog is open.
  const [overLimitDetail, setOverLimitDetail] = useState<string | null>(null)
  // Answers already given in this submission (kept when another dialog follows, e.g. over limit then credit).
  const [answers, setAnswers] = useState<{ creditApprovalConfirmed?: boolean; overLimitConfirmed?: boolean }>({})
  // GBR-CM-19: reason of a Sales discount above the permitted maximum (MSG-CM-22), sent with the submission.
  const [discountOpen, setDiscountOpen] = useState(false)
  const [discountReason, setDiscountReason] = useState('')
  const [discountReasonError, setDiscountReasonError] = useState<string | null>(null)
  // Returned mode: header read only (GBR-DE-12), confirmation before sending.
  const editing = mode !== 'new'
  const [confirmOpen, setConfirmOpen] = useState(false)
  const [discardOpen, setDiscardOpen] = useState(false)
  // Content when the form opened: Cancel asks before discarding only when something changed (MSG-DE-22).
  const [initialForm] = useState(form)
  const submitOrder = useSubmitOrder()
  const resubmitOrder = useResubmitOrder()
  const busy = submitOrder.isPending || resubmitOrder.isPending
  // Save draft (new or returned order): the form content into this tab's session; photos are files and are not kept.
  const keepDraft = (message: string) => {
    if (noDealer) {
      showFeedback({ key: `no-dealer:${Date.now()}`, status: 'danger', message: t('sales.dealerRequired') })
      setStep(0)
      return
    }
    if (!sessionKey) return
    const savedAt = writeSessionDraft<FormState>(sessionKey, form)
    if (!savedAt) {
      showFeedback({ key: `draft-fail:${Date.now()}`, status: 'danger', message: t('form.messages.draftNotSaved') })
      return
    }
    setSessionDraft({ value: form, savedAt })
    showFeedback({
      key: `draft:${savedAt}`,
      status: 'success',
      message: Object.keys(pendingPhotos).length ? `${message} ${t('form.messages.draftNoPhotos')}` : message,
    })
  }
  const discardSessionDraft = () => {
    if (sessionKey) clearSessionDraft(sessionKey)
    setSessionDraft(null)
    setForm(draft ? fromOrder(draft, lenses) : blankForm())
    setShowErrors(false)
    setReviewed(null)
    setStep(0)
  }
  const headOffice = dealer.branchId == null
  const analysis = serviceAnalysis(form, lenses, services, dealer)
  const lensOf = (item: ItemState) => resolveLens(lenses, item.choice).lens
  const scope = { ...dealer, taxCode: form.taxCode }
  // Sales order: business price (GBR-CM-15/19); store staff not required.
  // A Sales account always enters the business price, on new, draft and returned orders alike: the BE takes the discount
  // from a Sales on resubmission (RxOrderServiceImpl.resubmitReturnedOrder, canEditDiscount = SALES role). The old check
  // on `sourceCode` hid it on every saved order, as the BE never sends that field.
  const sales = noDealer || !!salesDealerId
  const data = form.items.map(item => referenceData(form, item, lensOf(item), services, scope))
  // The form's own message first; a field only the server refused shows the server message.
  const errors = data.map((row, index) => ({
    ...(serverErrors?.items[index] ?? {}),
    ...(index === 0 ? (serverErrors?.header ?? {}) : {}),
    ...validateReference(row, scope),
  }))
  const header = errors[0] ?? {}
  const branchError =
    (headOffice && dealer.branches.length > 0 && !form.branchId
      ? t('form.errors.required', { field: t('form.header.branch') })
      : undefined) ?? serverErrors?.branch
  const isReviewed = reviewed?.form === form && reviewed.lenses === lenses && reviewed.services === services
  // Pairs at the pair price, extra lenses at the piece price, as the server prices them.
  const lensTotal = form.items.reduce(
    (sum, item) => sum + lensRetailAmount(lensOf(item), { R: item.eyes.R.quantity, L: item.eyes.L.quantity }),
    0,
  )
  // Sales business price (GBR-CM-15): estimated on the retail total of the form (lenses + services); the server recalculates.
  const allLenses = form.items.every(item => lensOf(item))
  const retailEstimate = lensTotal + analysis.total
  // Order-level fees (price unit ORDER, e.g. rush fee): BE adds them in full after a net amount (develop 86b6907).
  const orderFee = analysis.lines.filter(line => line.service.priceUnit === 'ORDER').reduce((sum, line) => sum + line.amount, 0)
  const netAmountMax = retailEstimate - orderFee
  const priceInput = form.businessMode === 'AMOUNT' ? form.netAmount.trim() : form.discountPercent.trim().replace(',', '.')
  const pricingError =
    !sales || form.businessMode === 'GIFT'
      ? undefined
      : form.businessMode === 'PERCENT'
        ? !priceInput
          ? t('form.errors.required', { field: t('reference.businessDiscount') })
          : !/^\d+(\.\d{1,2})?$/.test(priceInput) || Number(priceInput) > 100
            ? t('reference.discountRange')
            : undefined
        : !priceInput
          ? t('form.errors.required', { field: t('reference.netAmount') })
          : !/^\d+$/.test(priceInput) || Number(priceInput) > ORDER_AMOUNT_MAX
            ? t('reference.netAmountInvalid')
            : allLenses && Number(priceInput) > netAmountMax
              ? t('reference.netAboveRetail', { amount: formatCurrency(netAmountMax) })
              : undefined
  const salesPrice =
    sales && !pricingError && allLenses
      ? salesOrderTotal(form.businessMode, retailEstimate, form.businessMode === 'GIFT' ? null : Number(priceInput), orderFee)
      : null
  const change = (next: FormState) => {
    setServerErrors(null)
    const normalized = serviceAnalysis(next, lenses, services, dealer)
    setForm({ ...next, serviceIds: normalized.normalizedIds })
  }
  const set = <K extends keyof FormState>(key: K, value: FormState[K]) => change({ ...form, [key]: value })
  const removePhoto = (name: string) => {
    if (pendingPhotos[name]) {
      URL.revokeObjectURL(photoPreviews[name])
      setPendingPhotos(({ [name]: _file, ...rest }) => rest)
      setPhotoPreviews(({ [name]: _url, ...rest }) => rest)
    } else {
      const saved = savedPhotos.find(photo => photo.fileName === name)
      if (saved) setRemovedPhotoIds(ids => [...ids, saved.id])
    }
    set(
      'photoNames',
      form.photoNames.filter(item => item !== name),
    )
  }
  const setItem = (index: number, item: ItemState) => change({ ...form, items: form.items.map((row, i) => (i === index ? item : row)) })
  // The over-limit service is added by the server (GBR-CM-02, MSG-CM-06): never sent by the form.
  const overLimitIds = new Set(services.filter(isOverLimitService).map(service => service.id))
  // ORDER services (e.g. urgent fee) go in orderServiceIds, the others on the lens line (BE develop 090af1ce).
  const body = () => {
    const { lineServiceIds, orderServiceIds } = splitServiceIds(analysis.normalizedIds.filter(id => !overLimitIds.has(id)), services)
    return {
      ...toRequest({ ...form, serviceIds: lineServiceIds }, lensOf, salesDealerId ?? undefined, sales),
      orderServiceIds,
      // A dealer's own order attaches the Sales in charge of /dealers/me; a Sales order gets its Sales on the server.
      ...(salesDealerId ? {} : { salesEmployeeCode: dealer.salesEmployeeCode ?? undefined }),
    }
  }
  // UC-DE-13: save the corrections of a returned order; it stays Returned (not in the credit used) until it is resubmitted.
  const saveReturned = () => {
    if (draft) keepDraft(t('returned.savedDraft', { code: draft.orderCode }))
  }
  const resubmittedMessage = (order: RxOrderResponse) =>
    order.holdCredit && order.holdDiscount
      ? 'returned.resubmittedHeldBoth'
      : order.holdCredit
        ? 'returned.resubmittedHeldCredit'
        : order.holdDiscount
          ? 'returned.resubmittedHeldDiscount'
          : 'returned.resubmitted'
  const save = () => keepDraft(t('form.messages.draftSaved'))
  // The 422 asking for the confirmation is not an input error: clear it so it is not shown once the dialog closes.
  const clearAnswerError = () => {
    submitOrder.reset()
    resubmitOrder.reset()
  }
  const declineCredit = () => {
    setCreditOpen(false)
    clearAnswerError()
    if (mode === 'new') keepDraft(t('form.messages.creditKeptDraft'))
  }
  const detailPath = draft ? generatePath(ROUTES.ORDER_DETAIL, { orderId: String(draft.id) }) : ROUTES.ORDERS
  const discountApprovalReason = discountReason.trim() || undefined
  /**
   * Submission answers (BE SubmitRxOrderRequest): a 422 asks for one of them (MSG-CM-06 over limit, MSG-CM-22 discount
   * reason, MSG-CM-34 credit hold); the dialog then sends the same content again with the answer. Nothing is saved meanwhile.
   */
  const onSubmitError = (error: unknown) => {
    const code = error instanceof ApiError ? error.code : null
    setConfirmOpen(false)
    if (code === 'VALIDATION_FAILED' && (error as ApiError).fieldErrors.length) {
      // Request item i = the i-th form line that has a lens (lines without a lens are not sent).
      const lines = form.items.map((item, index) => (lensOf(item) ? index : -1)).filter(index => index >= 0)
      const mapped = mapServerOrderErrors((error as ApiError).fieldErrors, lines)
      setServerErrors(mapped)
      setShowErrors(true)
      setReviewed(null)
      const firstKey = mapped.branch
        ? 'store_name'
        : (Object.keys(mapped.header)[0] ?? Object.keys(Object.values(mapped.items)[0] ?? {})[0])
      if (firstKey) setStep(stepOf(firstKey))
      showFeedback({
        key: `server-invalid:${++feedbackSequence.current}`,
        status: 'danger',
        message: mapped.other[0] ?? t('form.messages.fixErrors'),
      })
      return
    }
    setCreditOpen(code === 'CREDIT_APPROVAL_CONFIRMATION_REQUIRED')
    setDiscountOpen(code === 'DISCOUNT_APPROVAL_REASON_REQUIRED')
    setOverLimitDetail(code === 'OVER_LIMIT_CONFIRMATION_REQUIRED' ? (error as ApiError).message : null)
  }
  const send = (answer: { creditApprovalConfirmed?: boolean; overLimitConfirmed?: boolean } = {}) => {
    const given = { ...answers, ...answer }
    setAnswers(given)
    const submit = { ...given, creditApprovalConfirmed: !!given.creditApprovalConfirmed, discountApprovalReason }
    if (mode === 'returned' && draft) {
      resubmitOrder.mutate(
        { id: draft.id, body: { ...body(), version: draft.version, ...submit } },
        {
          onSuccess: order => {
            if (sessionKey) clearSessionDraft(sessionKey)
            setCreditOpen(false)
            setOverLimitDetail(null)
            setConfirmOpen(false)
            showFeedback({
              key: `resubmit:${order.id}`,
              status: 'success',
              message: t(resubmittedMessage(order), { code: order.orderCode }),
            })
            navigate(detailPath, { replace: true })
          },
          onError: onSubmitError,
        },
      )
      return
    }
    submitOrder.mutate(
      { body: body(), submit, photos: newPhotos },
      {
        onSuccess: order => {
          if (sessionKey) clearSessionDraft(sessionKey)
          setCreditOpen(false)
          setOverLimitDetail(null)
          showFeedback({
            key: `submit:${order.id}`,
            status: 'success',
            message: (order.holdCredit || order.holdDiscount ? t('form.messages.submittedOnHold', {
              code: order.orderCode,
            }) : t('form.messages.submitted', {
              code: order.orderCode,
            })),
          })
          navigate(ROUTES.ORDERS, { replace: true })
        },
        onError: onSubmitError,
      },
    )
  }
  const check = () => {
    if (noDealer) {
      setShowErrors(true)
      showFeedback({ key: `no-dealer:${++feedbackSequence.current}`, status: 'danger', message: t('sales.dealerRequired') })
      setStep(0)
      return
    }
    setShowErrors(true)
    if (branchError || pricingError || errors.some(row => Object.keys(row).length)) {
      setReviewed(null)
      showFeedback({
        key: `invalid:${++feedbackSequence.current}`,
        status: 'danger',
        message:
          branchError ??
          pricingError ??
          referenceMessage(Object.values(errors.find(row => Object.keys(row).length) ?? {})[0], i18n.language) ??
          t('form.messages.fixErrors'),
      })
      const firstKey = branchError
        ? 'store_name'
        : pricingError
          ? 'discount_percent'
          : (Object.keys(errors.find(row => Object.keys(row).length) ?? {})[0] ?? '')
      setStep(firstKey ? stepOf(firstKey) : STEPS.length - 1)
      window.setTimeout(() => {
        const first = document.querySelector<HTMLElement>('[aria-invalid="true"], [data-invalid="true"]')
        first?.focus()
        first?.scrollIntoView({
          block: 'center',
          behavior: window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth',
        })
      }, 60)
      return
    }
    if (!isReviewed) {
      setReviewed({ form, lenses, services })
      showFeedback({ key: `review:${++feedbackSequence.current}`, status: 'success', message: t('reference.reviewReady') })
      return
    }
    if (editing) {
      setConfirmOpen(true)
      return
    }
    send()
  }
  // Cancel / Discard: back to the screen the form was opened from (the order detail when opened directly).
  const cancel = () => {
    if (form !== initialForm) setDiscardOpen(true)
    else goBack(detailPath)
  }
  const reset = () => {
    setForm({
      ...emptyForm(dealer.branchId),
      contactAddress: dealer.branches.find(branch => branch.id === dealer.branchId)?.address ?? dealer.address ?? '',
      contactPhone: dealer.phone ?? '',
      taxCode: dealer.taxCode ?? '',
    })
    setReviewed(null)
    setShowErrors(false)
  }
  const first = form.items[0]
  const reduceMotion = () => window.matchMedia('(prefers-reduced-motion: reduce)').matches
  /** Changes step; scrolls back to the stepper only when it is out of view (e.g. "Next" at the bottom of a long step),
   * so clicking a step at the top does not move the page. */
  const goto = (next: number) => {
    setDirection(next >= step ? 1 : -1)
    setStep(next)
    const stepper = document.getElementById('rx-stepper')
    if (stepper && stepper.getBoundingClientRect().top < 0)
      stepper.scrollIntoView({ block: 'start', behavior: reduceMotion() ? 'auto' : 'smooth' })
  }
  const fieldError = (key: string) => referenceMessage(header[key], i18n.language)
  const selectedBranch = dealer.branches.find(branch => String(branch.id) === form.branchId)
  const unitLens = lensOf(first)
  const actionError = submitOrder.error ?? resubmitOrder.error
  const lensReady = form.items.every(item => lensOf(item))
  const changes =
    mode === 'returned' && draft?.returnedContent
      ? returnedOrderChanges(
          draft.returnedContent,
          body(),
          {
            lens: id => lenses.find(lens => lens.id === id)?.nameDaisy ?? String(id),
            service: id => services.find(service => service.id === id)?.serviceName ?? String(id),
            branch: id => (id === null ? null : (dealer.branches.find(branch => branch.id === id)?.nameBranch ?? String(id))),
            urgent: flag => (flag ? t('changed.urgentYes') : t('changed.urgentNo')),
          },
          sales,
        )
      : []
  const returnInfo = draft?.returnInfo
  const branchName =
    (editing ? draft?.branchName : undefined) ??
    selectedBranch?.nameBranch ??
    (headOffice && dealer.branches.length > 0 ? '' : dealer.dealerName)
  // Step state (user 17/11): nothing is marked until "Kiểm tra"; after it every step is green when complete and valid, red
  // when something is missing or wrong (prices live in the summary card, not a step), and it follows the corrections.
  const stepHasError = (index: number) =>
    (index === 0 && !!branchError) ||
    (index === 1 && !lensReady) ||
    Object.keys(header).some(key => !SUMMARY_KEYS.has(key) && stepOf(key) === index)
  // The last step has optional fields only: it turns green only when the steps before it are green too (the order is ready).
  const stepStates = STEPS.map(
    (_, index): StepState =>
      !showErrors
        ? index === step
          ? 'current'
          : 'todo'
        : stepHasError(index)
          ? 'error'
          : index === STEPS.length - 1 && STEPS.some((_key, before) => before < index && stepHasError(before))
            ? index === step
              ? 'current'
              : 'todo'
            : 'done',
  )
  return (
    <div className={RX_FORM_THEME || undefined}>
      <PageHeader
        title={mode === 'returned' ? t('returned.title', { code: draft?.orderCode }) : (draft ? t('form.titleDraft') : t('form.title'))}
        description={mode === 'returned' ? t('returned.description') : t('reference.description')}
        back={editing ? { to: detailPath, label: t('returned.backToOrder') } : undefined}
      />
      {actionError && !creditOpen && !discountOpen && overLimitDetail === null && (
        <FeedbackNotice
          status="danger"
          message={
            // BE resubmitReturnedOrder: a Dealer / Branch account cannot resubmit an order whose discount is above the dealer's
            // default (a Sales discount; UC-DE-13 "only the Sales edits it") and gets 403 FORBIDDEN.
            mode === 'returned' && !sales && actionError instanceof ApiError && actionError.code === 'FORBIDDEN'
              ? t('returned.salesDiscountOnly')
              : errorMessage(actionError)
          }
          eventKey={submitOrder.submittedAt + resubmitOrder.submittedAt}
        />
      )}
      {sessionDraft && (
        <div className="mb-5">
          <Alert status="accent">
            <Alert.Indicator />
            <Alert.Content>
              <Alert.Description>{t('form.messages.draftRestored', { at: formatDateTime(sessionDraft.savedAt) })}</Alert.Description>
            </Alert.Content>
            <Button size="sm" variant="outline" onPress={discardSessionDraft}>
              {t('form.actions.discardDraft')}
            </Button>
          </Alert>
        </div>
      )}
      {mode === 'returned' && (
        <div className="mb-5 grid gap-3">
          <Alert status="warning">
            <Alert.Indicator />
            <Alert.Content>
              <Alert.Title>{t('detail.returnedTitle')}</Alert.Title>
              <Alert.Description>
                <span className="block whitespace-pre-line">{returnInfo?.reason ?? draft?.returnReason ?? '-'}</span>
                {returnInfo && (
                  <span className="mt-1 block text-xs">
                    {t(`changed.source.${returnInfo.source}`)} ·{' '}
                    {t('changed.returnedBy', { by: returnInfo.by, at: formatDateTime(returnInfo.at) })}
                  </span>
                )}
              </Alert.Description>
            </Alert.Content>
          </Alert>
          {draft?.returnedContent && (
            <Section title={t('changed.title')} description={changes.length ? t('changed.count', { count: changes.length }) : undefined}>
              <div aria-live="polite">
                <OrderChangedFields rows={changes} emptyText={t('changed.none')} />
              </div>
            </Section>
          )}
        </div>
      )}
      <div className="rx-layout">
        {/* The stepper spans the editor card only (user 17/11), not the summary column. */}
        <div className="min-w-0">
          <OrderStepper current={step} states={stepStates} onSelect={goto} label={t('reference.navigation')} />
          <Section id="rx-editor" className="rx-editor">
            <motion.div
              key={step}
              id="rx-step"
              role="tabpanel"
              aria-labelledby={`rx-tab-${STEPS[step]}`}
              className="grid min-w-0 gap-8"
              initial={{ opacity: 0, x: 18 * direction }}
              animate={{ opacity: 1, x: 0 }}
              transition={{ duration: 0.36, ease: [0.16, 1, 0.3, 1] }}
            >
              {/* User 16/11: one group as before (not split); the prices moved to the summary card. */}
              {step === 0 && (
                <div id="create-order-general">
                  <FormGroup title={t('reference.customerGroup')} hint={t('reference.customerHint')}>
                    {/* 4 columns (user 19/11): customer (2) | dealer | dealer code; branch (2) | phone | tax code; address (4);
        order date | due date | Sales | store staff. */}
                    <div className={WIDE}>
                      <TextInput
                        label={t('form.header.customer')}
                        value={form.customerName}
                        maxLength={CUSTOMER_NAME_MAX}
                        forceError={showErrors}
                        error={fieldError('customer_name')}
                        placeholder={t('reference.hints.customer')}
                        onChange={value => set('customerName', value)}
                      />
                    </div>
                    {/* Sales (user 26/11): the dealer code is typed first (exact code → pick the dealer); the assigned dealer name follows. */}
                    {dealerSlot && !editing ? (
                      <>
                        <div>{dealerSlot}</div>
                        <TextInput label={t('reference.assignedDealer')} value={dealer.dealerName} isReadOnly onChange={() => {}} />
                      </>
                    ) : (
                      <>
                        <TextInput label={t('reference.assignedDealer')} value={dealer.dealerName} isReadOnly onChange={() => {}} />
                        <TextInput
                          label={t('reference.dealerCode')}
                          value={dealer.dealerCode}
                          isReadOnly
                          maxLength={100}
                          onChange={() => {}}
                        />
                      </>
                    )}
                    <div className={WIDE}>
                      {headOffice && dealer.branches.length > 0 && !editing ? (
                        <SelectField
                          label={t('form.header.branch')}
                          value={form.branchId}
                          isRequired
                          placeholder={t('form.header.chooseBranch')}
                          error={showErrors ? branchError : undefined}
                          options={dealer.branches.map(branch => ({
                            id: String(branch.id),
                            label: `${branch.nameBranch} (${branch.branchCode})`,
                          }))}
                          onChange={value =>
                            change({
                              ...form,
                              branchId: value,
                              contactAddress: dealer.branches.find(branch => String(branch.id) === value)?.address ?? dealer.address ?? '',
                            })
                          }
                        />
                      ) : (
                        <TextInput label={t('reference.store')} value={branchName} isReadOnly isRequired onChange={() => {}} />
                      )}
                    </div>
                    <TextInput
                      label={t('form.header.phone')}
                      value={form.contactPhone}
                      maxLength={CUSTOMER_PHONE_MAX}
                      isReadOnly={!!dealer.phone}
                      forceError={showErrors}
                      error={fieldError('customer_phone')}
                      placeholder={t('reference.hints.phone')}
                      description={dealer.phone ? undefined : t('reference.hints.phoneHelp')}
                      onChange={value => set('contactPhone', value)}
                    />
                    <TextInput
                      label={t('form.header.taxCode')}
                      value={form.taxCode}
                      maxLength={50}
                      isReadOnly={!!dealer.taxCode}
                      isRequired
                      forceError={showErrors}
                      error={fieldError('tax_code')}
                      placeholder={t('reference.hints.taxCode')}
                      onChange={value => set('taxCode', value)}
                    />
                    <div className={FULL}>
                      <TextInput
                        label={t('form.header.address')}
                        value={form.contactAddress}
                        isReadOnly={!!(selectedBranch?.address ?? dealer.address)}
                        forceError={showErrors}
                        placeholder={t('reference.hints.address')}
                        onChange={value => set('contactAddress', value)}
                      />
                    </div>
                    <DateInput
                      fullWidth
                      label={t('form.header.orderDate')}
                      value={getVietnamToday()}
                      isDisabled
                      isRequired
                      onChange={() => {}}
                    />
                    <DateInput
                      fullWidth
                      label={t('form.header.expectedDate')}
                      value={form.expectedDate}
                      min={getVietnamToday()}
                      isRequired
                      isInvalid={showErrors && !!header.delivery_date}
                      errorMessage={showErrors ? fieldError('delivery_date') : undefined}
                      onChange={value => set('expectedDate', value)}
                    />
                    <TextInput
                      label={t('form.header.sales')}
                      value={dealer.salesName ?? ''}
                      isReadOnly
                      maxLength={100}
                      forceError={showErrors}
                      error={fieldError('business_staff')}
                      onChange={() => {}}
                    />
                    <TextInput
                      label={t('form.header.storeStaff')}
                      value={form.storeStaffName}
                      maxLength={STORE_STAFF_MAX}
                      forceError={showErrors}
                      error={fieldError('sales_staff')}
                      placeholder={t('reference.staffPlaceholder')}
                      onChange={value => set('storeStaffName', value)}
                    />
                  </FormGroup>
                </div>
              )}
              {/* User 16/11: one lens pair per order (MAX_ORDER_ITEMS = 1), no "add pair"; more pairs go into a new order. */}
              {(step === 1 || step === 2) &&
                form.items.map((item, index) => (
                  <LensItemCard
                    key={item.key}
                    part={step === 1 ? 'lens' : 'fitting'}
                    item={item}
                    lenses={lenses}
                    errors={errors[index] ?? {}}
                    warnings={analysis.rows[index]?.technical.warnings ?? {}}
                    showErrors={showErrors}
                    onChange={item => setItem(index, item)}
                  />
                ))}
              {step === 2 && (
                <RxAdditionalServices
                  form={form}
                  services={services}
                  analysis={analysis}
                  errors={errors}
                  showErrors={showErrors}
                  setItem={setItem}
                  setField={set}
                  setServices={ids =>
                    change({
                      ...form,
                      serviceIds: ids,
                      ...(!ids.some(id => services.find(s => s.id === id)?.mirrorCoating) ? { mirrorColor: '' } : {}),
                    })
                  }
                />
              )}
              {/* End of step 3 (user 17/11, no review step): product photos (UC-DE-01 step 7), then the special notes. */}
              {step === 2 && (
                <Section id="create-order-photos" title={t('form.photos.title')}>
                  <RxOrderPhotos
                    names={form.photoNames}
                    previews={{ ...savedPreviews, ...photoPreviews }}
                    onRemove={removePhoto}
                    onAdd={files => {
                      setPendingPhotos(pending => ({ ...pending, ...Object.fromEntries(files.map(file => [file.name, file])) }))
                      setPhotoPreviews(previews => ({
                        ...previews,
                        ...Object.fromEntries(files.map(file => [file.name, URL.createObjectURL(file)])),
                      }))
                      set('photoNames', [...form.photoNames, ...files.map(file => file.name)])
                    }}
                  />
                </Section>
              )}
              {step === 2 && (
                <Section id="create-order-notes" title={t('reference.notes')}>
                  {form.expectedDate && Math.round((Date.parse(form.expectedDate) - Date.parse(getVietnamToday())) / 86400000) <= 2 && (
                    <div className="mb-4">
                      <Alert status="warning">
                        <Alert.Indicator />
                        <Alert.Content>
                          <Alert.Description>{t('reference.dueSoon', { date: form.expectedDate })}</Alert.Description>
                        </Alert.Content>
                      </Alert>
                    </div>
                  )}
                  <TextInput
                    label={t('form.notes.note')}
                    value={form.note}
                    multiline
                    maxLength={ORDER_NOTE_MAX}
                    placeholder={t('reference.hints.note')}
                    onChange={value => set('note', value)}
                  />
                </Section>
              )}
            </motion.div>
            <div className="rx-step-nav">
              {step > 0 && (
                <Button variant="outline" onPress={() => goto(step - 1)}>
                  <ArrowLeft size={16} aria-hidden />
                  {t(`reference.steps.${STEPS[step - 1]}`)}
                </Button>
              )}
              <span className="flex-1" />
              {step < STEPS.length - 1 && (
                <Button variant="primary" onPress={() => goto(step + 1)}>
                  {t(`reference.steps.${STEPS[step + 1]}`)}
                  <ArrowRight size={16} aria-hidden />
                </Button>
              )}
            </div>
          </Section>
        </div>
        <aside className="rx-summary order-summary" aria-label={t('reference.summary')}>
          <Section title={t('reference.summary')}>
            <div className="rx-summary__lens">
              <span className="rx-summary__label">{t('reference.summaryLens')}</span>
              <strong>{unitLens ? unitLens.nameDaisy || unitLens.nameLw : t('reference.summaryNoLens')}</strong>
              {unitLens && (
                <span className="text-sm tabular-nums text-muted">
                  {t('reference.reviewEyes', { r: first.eyes.R.quantity || '1', l: first.eyes.L.quantity || '1' })}
                </span>
              )}
            </div>
            <dl className="rx-summary__rows">
              <div>
                <dt>{t('reference.pairPrice')}</dt>
                <dd>{unitLens ? formatCurrency(unitLens.unitPricePair) : '-'}</dd>
              </div>
              <div>
                <dt>{t('reference.unitPrice')}</dt>
                <dd>{unitLens ? formatCurrency(unitLens.unitPriceSingle) : '-'}</dd>
              </div>
              {analysis.lines.length ? (
                analysis.lines.map(line => (
                  <div key={line.service.id}>
                    <dt>
                      {line.service.serviceName}
                      {line.quantity > 1 ? ` × ${line.quantity}` : ''}
                    </dt>
                    <dd>{formatCurrency(line.amount)}</dd>
                  </div>
                ))
              ) : (
                <div>
                  <dt>{t('reference.serviceTotal')}</dt>
                  <dd className="font-normal text-muted">{t('reference.noServices')}</dd>
                </div>
              )}
            </dl>
            <div className="rx-summary__total" aria-live="polite">
              <span>{t('reference.retailTotal')}</span>
              <strong className="tabular-nums">{lensReady ? formatCurrency(retailEstimate) : '-'}</strong>
            </div>
            {sales && (
              <div className="grid gap-4">
                <SelectField
                  label={t('reference.businessMode')}
                  value={form.businessMode}
                  isRequired
                  options={BUSINESS_PRICE_MODES.map(id => ({ id, label: t(`reference.businessModes.${id}`) }))}
                  onChange={value => set('businessMode', (value || 'PERCENT') as BusinessPriceMode)}
                />
                {form.businessMode === 'PERCENT' && (
                  <TextInput
                    label={t('reference.businessDiscount')}
                    value={form.discountPercent}
                    inputMode="decimal"
                    maxLength={6}
                    isRequired
                    forceError={showErrors}
                    error={pricingError}
                    placeholder={t('reference.hints.discount')}
                    description={t('reference.hints.discountHelp')}
                    onChange={value => set('discountPercent', value)}
                  />
                )}
                {form.businessMode === 'AMOUNT' && (
                  <TextInput
                    label={t('reference.netAmount')}
                    value={form.netAmount}
                    inputMode="numeric"
                    maxLength={13}
                    isRequired
                    forceError={showErrors}
                    error={pricingError}
                    placeholder={t('reference.hints.netAmount')}
                    description={t('reference.hints.netAmountHelp')}
                    onChange={value => set('netAmount', value.replace(/[\s.,]/g, ''))}
                  />
                )}
                {form.businessMode === 'GIFT' && (
                  <TextInput label={t('reference.giftLabel')} value={t('reference.giftValue')} isReadOnly onChange={() => {}} />
                )}
                <dl className="rx-summary__rows">
                  <div>
                    <dt>{t('reference.equivalentDiscount')}</dt>
                    <dd>{salesPrice ? `${salesPrice.discountPercent}%` : '-'}</dd>
                  </div>
                  <div className="rx-summary__strong">
                    <dt>{t('reference.orderTotal')}</dt>
                    <dd>{salesPrice ? formatCurrency(salesPrice.total) : '-'}</dd>
                  </div>
                </dl>
              </div>
            )}
            <p className="rx-summary__note">{sales ? t('reference.salesPriceNote') : t('reference.retailOnly')}</p>
            <dl className="rx-summary__rows rx-summary__meta">
              <div>
                <dt>{t('reference.summaryBranch')}</dt>
                <dd>{branchName || '-'}</dd>
              </div>
              <div>
                <dt>{t('reference.summaryDue')}</dt>
                <dd>{form.expectedDate ? formatDate(form.expectedDate) : '-'}</dd>
              </div>
            </dl>
            <div className="rx-summary__actions">
              <p className="text-xs text-muted">{isReviewed ? t('reference.reviewedHint') : t('reference.checkHint')}</p>
              <Button
                variant="primary"
                className="w-full"
                isDisabled={busy}
                isPending={submitOrder.isPending || resubmitOrder.isPending}
                onPress={check}
              >
                {/* One t() per label (not t(condition ? key : key)) so i18n Ally can show each text in the editor. */}
                {!isReviewed ? t('reference.check') : mode === 'returned' ? t('returned.resubmit') : t('reference.saveOrder')}
              </Button>
              <div className="grid grid-cols-2 gap-2">
                {editing ? (
                  <>
                    <Button variant="outline" className="w-full" isDisabled={busy} onPress={cancel}>
                      {t('form.actions.cancel')}
                    </Button>
                    {mode === 'returned' && (
                      <Button variant="outline" className="w-full" isDisabled={busy} onPress={saveReturned}>
                        {t('form.actions.saveDraft')}
                      </Button>
                    )}
                  </>
                ) : (
                  <>
                    <Button variant="outline" className="w-full" isDisabled={busy} onPress={save}>
                      {t('form.actions.saveDraft')}
                    </Button>
                    <Button variant="danger-soft" className="w-full" isDisabled={busy} onPress={reset}>
                      {t('reference.resetForm')}
                    </Button>
                  </>
                )}
              </div>
            </div>
          </Section>
        </aside>
      </div>
      <AppModal open={confirmOpen} onClose={() => !busy && setConfirmOpen(false)} title={t('returned.confirmTitle')}>
        <p className="text-sm">{t('returned.confirm', { code: draft?.orderCode })}</p>
        <div className="mt-6 flex justify-end gap-3">
          <Button variant="outline" isDisabled={busy} onPress={() => setConfirmOpen(false)}>
            {t('form.actions.back')}
          </Button>
          <Button variant="primary" isPending={busy} onPress={() => send()}>
            {t('returned.resubmit')}
          </Button>
        </div>
      </AppModal>
      <AppModal open={discardOpen} onClose={() => setDiscardOpen(false)} title={t('returned.discardTitle')}>
        <p className="text-sm">{t('returned.discard', { code: draft?.orderCode })}</p>
        <div className="mt-6 flex justify-end gap-3">
          <Button variant="outline" onPress={() => setDiscardOpen(false)}>
            {t('form.actions.keepEditing')}
          </Button>
          <Button variant="danger" onPress={() => goBack(detailPath)}>
            {t('form.actions.discard')}
          </Button>
        </div>
      </AppModal>
      <AppModal
        open={discountOpen}
        onClose={() => {
          if (!busy) {
            setDiscountOpen(false)
            clearAnswerError()
          }
        }}
        title={t('reference.discountReasonTitle')}
      >
        <p className="mb-4 text-sm">{t('reference.discountReasonMessage', { percent: salesPrice?.discountPercent ?? '-' })}</p>
        <TextInput
          label={t('reference.discountReason')}
          value={discountReason}
          isRequired
          multiline
          maxLength={DISCOUNT_REASON_MAX}
          forceError
          error={discountReasonError}
          onChange={value => {
            setDiscountReason(value)
            setDiscountReasonError(null)
          }}
        />
        <div className="mt-6 flex justify-end gap-3">
          <Button
            variant="outline"
            isDisabled={busy}
            onPress={() => {
              setDiscountOpen(false)
              clearAnswerError()
            }}
          >
            {t('form.actions.back')}
          </Button>
          <Button
            variant="primary"
            isPending={busy}
            onPress={() => {
              if (!discountReason.trim()) {
                setDiscountReasonError(t('form.errors.required', { field: t('reference.discountReason') }))
                return
              }
              setDiscountOpen(false)
              if (editing) setConfirmOpen(true)
              else send()
            }}
          >
            {t('form.actions.continue')}
          </Button>
        </div>
      </AppModal>
      {/* UC-DE-01 step 12.2 (MSG-CM-35): the user does not confirm an order over the credit limit → it is not submitted and is kept as
     a draft to submit later without entering it again (BE has no drafts: the session draft of the form). */}
      <AppModal
        open={creditOpen}
        onClose={() => {
          if (!busy) declineCredit()
        }}
        title={t('form.dialogs.creditTitle')}
      >
        <p className="text-sm">{t('form.dialogs.credit')}</p>
        <div className="mt-6 flex justify-end gap-3">
          <Button variant="outline" onPress={declineCredit}>
            {t('form.actions.back')}
          </Button>
          <Button variant="primary" isPending={busy} onPress={() => send({ creditApprovalConfirmed: true })}>
            {t('form.actions.continue')}
          </Button>
        </div>
      </AppModal>
      <AppModal
        open={overLimitDetail !== null}
        onClose={() => {
          if (!busy) {
            setOverLimitDetail(null)
            clearAnswerError()
          }
        }}
        title={t('form.dialogs.overLimitTitle')}
      >
        <p className="text-sm">{t('form.dialogs.overLimit')}</p>
        {overLimitDetail && <p className="mt-2 text-xs text-muted">{overLimitDetail}</p>}
        <div className="mt-6 flex justify-end gap-3">
          <Button
            variant="outline"
            isDisabled={busy}
            onPress={() => {
              setOverLimitDetail(null)
              clearAnswerError()
            }}
          >
            {t('form.actions.back')}
          </Button>
          <Button variant="primary" isPending={busy} onPress={() => send({ overLimitConfirmed: true })}>
            {t('form.actions.continue')}
          </Button>
        </div>
      </AppModal>
    </div>
  )
}
