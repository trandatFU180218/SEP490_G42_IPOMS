import { Alert, Button, Spinner } from '@heroui/react'
import { ArrowLeft, ArrowRight, Check } from 'lucide-react'
import { motion } from 'motion/react'
import { useRef, useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { generatePath, useNavigate, useParams } from 'react-router'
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
  canEntrantHandleReturned,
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
} from '@/types/order'
import { formatCurrency, formatDate, formatDateTime } from '@/utils/format'
import { getVietnamToday } from '@/utils/zenoptic/dateOnly.mjs'
import { SelectField, TextInput } from '../components/RxFormFields'
import { emptyForm, fromOrder, lensPriceMissing, lensRetailAmount, splitServiceIds, toRequest, type FormState, type ItemState, withoutHiddenGift } from '../components/rxOrderFormState'
import { LensItemCard } from '../components/RxLensItemCard'
import { RxAdditionalServices } from '../components/RxAdditionalServices'
import { RxOrderPhotos } from '../components/RxOrderPhotos'
import { OrderChangedFields } from '../components/OrderChangedFields'
import { WithdrawOrderDialog } from '../components/WithdrawOrderDialog'
import { isOverLimitService, referenceData, referenceMessage, serviceAnalysis, validateReference } from '../utils/referenceOrder'
import { mapServerOrderErrors, type ServerOrderErrors } from '../utils/serverFieldErrors'
import { sentItemEyes } from '../mappers/orderMapper'
import { anyLensNotAvailable, resolveLens } from '../constants/rxOrderRules'
import { useOrder, useOrderPhotoUrls } from '../hooks/useOrders'
import { useOrderFormData, useResubmitOrder, useSubmitOrder } from '../hooks/useOrderForm'
import { clearSessionDraft, readSessionDraft, sessionDraftKey, writeSessionDraft } from '@/utils/sessionDraft'

/** "new" = tạo đơn mới; "returned" = sửa đơn bị trả về rồi gửi lại (UC-DE-13). Thu hồi đơn (UC-DE-03) làm ở chi tiết đơn. */
type FormMode = 'new' | 'returned'

/**
 * Màn tạo đơn RX (UC-DE-01) cho Head Office / Branch: Head Office chọn chi nhánh, Branch cố định chi nhánh của mình.
 * Cùng form dùng để sửa đơn bị trả về (/orders/:id/edit), phần đầu đơn chỉ đọc.
 * Sales dùng cùng form cho đại lý được giao (UC-DE-01 luồng 1.1): `salesDealerId` nạp thông tin đại lý đó và thêm giá kinh
 * doanh (GBR-CM-15: % chiết khấu hoặc số tiền); vượt ngưỡng thì nhập lý do (MSG-CM-22), đơn chờ Giám đốc duyệt (GBR-CM-19).
 * `salesDealerId = null`: Sales chưa chọn đại lý (mã đại lý nhập ở `dealerSlot`, ô chọn đại lý role Sales chèn vào bước 1).
 */
export function RxOrderFormPage({ salesDealerId, dealerSlot }: { salesDealerId?: number | null; dealerSlot?: ReactNode } = {}) {
  const { t } = useTranslation('orders')
  const errorMessage = useApiErrorMessage()
  // Có id trên URL = sửa đơn bị trả về. BE không có nháp: "Lưu nháp" chỉ ghi vào session của trình duyệt.
  const orderId = Number(useParams().orderId) || null
  const mode: FormMode = orderId ? 'returned' : 'new'
  const data = useOrderFormData(salesDealerId)
  const order = useOrder(orderId ?? 0)
  const title = orderId ? t('form.titleDraft') : t('form.title')

  if (data.isLoading || (orderId && order.isLoading))
    return (
      <>
        <PageHeader title={title} />
        <div className="flex items-center gap-3 text-sm text-muted-foreground">
          <Spinner size="sm" />
          {t('form.loading')}
        </div>
      </>
    )
  const failure = data.error ?? (orderId ? order.error : null)
  if (failure || !data.lenses || !data.dealer)
    return (
      <>
        <PageHeader title={title} />
        {failure && <FeedbackNotice status="danger" message={errorMessage(failure)} />}
        <Button
          variant="outline"
          onPress={() => {
            data.refetch()
            void order.refetch()
          }}
        >
          {t('form.retry')}
        </Button>
      </>
    )
  // MSG-DE-23: đơn không còn ở trạng thái bị trả về (đã có người xử lý) thì không cho sửa; đơn -BH do CS xử lý (UC-CS-14).
  if (order.data && mode === 'returned' && !canEntrantHandleReturned(order.data))
    return (
      <>
        <PageHeader
          title={t('returned.title', { code: order.data.orderCode })}
          back={{ to: generatePath(ROUTES.ORDER_DETAIL, { orderId: String(orderId) }), label: t('returned.backToOrder') }}
        />
        <EmptyState title={t('returned.notReturned', { code: order.data.orderCode, status: t(`status.${order.data.status}`) })} />
      </>
    )
  // key: mở đơn khác thì dựng lại form với state mới.
  return (
    <OrderForm
      key={`${mode}-${orderId ?? 'new'}`}
      mode={mode}
      draft={order.data ?? null}
      lenses={data.lenses}
      services={data.services ?? []}
      dealer={data.dealer}
      salesDealerId={salesDealerId}
      dealerSlot={dealerSlot}
    />
  )
}

/** Các bước của form (17/11: bỏ bước xem lại; ảnh và ghi chú nằm cuối bước 3). */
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
/** Bước chứa một ô lỗi: GENERAL_KEYS → bước 1, FITTING_KEYS → bước 3, còn lại (thông số tròng) → bước 2. */
const stepOf = (key: string) => (GENERAL_KEYS.has(key) ? 0 : FITTING_KEYS.has(key) ? 2 : 1)
/** Ô giá nằm ở thẻ tóm tắt (giá kinh doanh của Sales), lỗi ở đây không tô đỏ bước nào. */
const SUMMARY_KEYS = new Set(['business_pair_price', 'retail_price', 'discount_percent', 'amount'])
type StepState = 'done' | 'current' | 'todo' | 'error'

/** Thanh bước phía trên form: số (hoặc ✓ khi xong), "Bước n · trạng thái" và tên bước. Mỗi bước là một tab (role tab). */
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
 * Nhóm ô có tiêu đề trong một bước. Lưới theo độ rộng khung form (container query): khoảng 900px → 4 cột, khoảng 450px → 2 cột,
 * nhỏ hơn → 1 cột; ô ngắn 1 cột, ô dài dùng WIDE / FULL (19/11). Số La Mã do CSS counter đánh (ui-trial.css).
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
/** Giao diện navy thử nghiệm của form (08/12/2026, styles/ui-trial.css). Đặt '' để quay về giao diện cũ. */
const RX_FORM_THEME: string = 'ui-trial'
/** Ô chiếm 2 trong 4 cột (cả hàng khi lưới 2 cột). */
const WIDE = '@md:col-span-2'
/** Ô chiếm cả hàng. */
const FULL = '@md:col-span-2 @4xl:col-span-4'

interface OrderFormProps {
  /** Đơn bị trả về đang sửa; null khi tạo đơn mới. */
  draft: RxOrderResponse | null
  lenses: LensCatalogItem[]
  services: AdditionalServiceResponse[]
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
  // 19/11: nháp chỉ lưu trong session của trình duyệt, không ghi DB. Đơn mới: một nháp cho mỗi user (Sales: mỗi user + đại lý);
  // đơn bị trả về: một nháp cho mỗi đơn. Sales chưa chọn đại lý: không đọc / lưu nháp.
  const noDealer = salesDealerId === null
  const sessionKey =
    mode === 'returned' && draft
      ? sessionDraftKey.returned(draft.id)
      : !draft && !noDealer
        ? sessionDraftKey.order(user?.id ?? 'anon', salesDealerId ?? undefined)
        : null
  const [sessionDraft, setSessionDraft] = useState(() => (sessionKey ? readSessionDraft<FormState>(sessionKey) : null))
  // Form trống: chi nhánh, địa chỉ, SĐT, MST của đại lý điền sẵn; Sales (26/11) có sẵn % chiết khấu mặc định của đại lý.
  const blankForm = (): FormState => ({
    ...emptyForm(dealer.branchId),
    discountPercent: salesDealerId && dealer.defaultDiscountPercent != null ? String(dealer.defaultDiscountPercent) : '',
    contactAddress: dealer.branches.find(branch => branch.id === dealer.branchId)?.address ?? dealer.address ?? '',
    contactPhone: dealer.phone ?? '',
    taxCode: dealer.taxCode ?? '',
  })
  // Giá trị đầu: nháp trong session → đơn bị trả về → form trống.
  const makeInitial = (): FormState => withoutHiddenGift(sessionDraft?.value ?? (draft ? fromOrder(draft, lenses) : blankForm()))
  const [form, setForm] = useState<FormState>(makeInitial)
  // Chỉ hiện lỗi sau khi bấm "Kiểm tra".
  const [showErrors, setShowErrors] = useState(false)
  // Lỗi 400 VALIDATION_FAILED của lần gửi trước, hiện dưới ô cho tới khi form thay đổi (26/11).
  const [serverErrors, setServerErrors] = useState<ServerOrderErrors | null>(null)
  // Nội dung đã "Kiểm tra": sửa bất kỳ ô nào thì phải kiểm tra lại mới gửi được.
  const [reviewed, setReviewed] = useState<{ form: FormState; lenses: LensCatalogItem[]; services: AdditionalServiceResponse[] } | null>(
    null,
  )
  // Bộ đếm để mỗi toast có key riêng (cùng nội dung vẫn hiện lại).
  const feedbackSequence = useRef(0)
  const [step, setStep] = useState(0)
  // Hướng chuyển bước gần nhất (+1 / -1) để bước mới trượt vào đúng phía.
  const [direction, setDirection] = useState(1)
  // Ảnh: file mới chọn nằm ở pendingPhotos (xem trước bằng object URL), gửi kèm khi gửi đơn; ảnh đã lưu bị xoá ghi vào removedPhotoIds.
  const [pendingPhotos, setPendingPhotos] = useState<Record<string, File>>({})
  const [photoPreviews, setPhotoPreviews] = useState<Record<string, string>>({})
  const [removedPhotoIds, setRemovedPhotoIds] = useState<number[]>([])
  const savedPhotos = (draft?.photos ?? []).filter(photo => !removedPhotoIds.includes(photo.id))
  const savedPreviews = useOrderPhotoUrls(draft?.id, savedPhotos)
  // BE 3abe8a3: ảnh gửi kèm đơn mới (multipart); gửi lại đơn bị trả về không kèm ảnh mới.
  const newPhotos = mode === 'new' ? Object.values(pendingPhotos) : undefined
  // Hộp thoại vượt hạn mức (MSG-CM-34).
  const [creditOpen, setCreditOpen] = useState(false)
  // MSG-CM-06: mắt vượt giới hạn kỹ thuật; câu chi tiết của BE (mắt, |SPH|+|CYL|, giới hạn). null = đóng hộp thoại.
  const [overLimitDetail, setOverLimitDetail] = useState<string | null>(null)
  // Các câu đã trả lời trong lần gửi này (giữ lại khi BE hỏi tiếp, ví dụ vượt giới hạn rồi vượt hạn mức).
  const [answers, setAnswers] = useState<{ creditApprovalConfirmed?: boolean; overLimitConfirmed?: boolean }>({})
  // GBR-CM-19: lý do khi Sales chiết khấu vượt ngưỡng (MSG-CM-22), gửi kèm đơn.
  const [discountOpen, setDiscountOpen] = useState(false)
  const [discountReason, setDiscountReason] = useState('')
  const [discountReasonError, setDiscountReasonError] = useState<string | null>(null)
  // Sửa đơn bị trả về: phần đầu đơn chỉ đọc (GBR-DE-12), hỏi xác nhận trước khi gửi lại.
  const editing = mode === 'returned'
  const [confirmOpen, setConfirmOpen] = useState(false)
  const [discardOpen, setDiscardOpen] = useState(false)
  const [withdrawOpen, setWithdrawOpen] = useState(false)
  // Nội dung lúc mở form: nút Huỷ chỉ hỏi khi đã có thay đổi (MSG-DE-22).
  const [initialForm, setInitialForm] = useState(form)
  // Sales chọn đại lý ngay trong form (không dựng lại form): điền các ô lấy từ đại lý mới, giữ nguyên phần đã nhập.
  // Chưa nhập gì mà session có nháp của đại lý đó thì mở nháp như khi vào form.
  const [shownDealerId, setShownDealerId] = useState(dealer.dealerId)
  if (dealer.dealerId !== shownDealerId) {
    setShownDealerId(dealer.dealerId)
    const untouched = form === initialForm
    const saved = untouched && sessionKey ? readSessionDraft<FormState>(sessionKey) : null
    const base = blankForm()
    const next = saved
      ? withoutHiddenGift(saved.value)
      : {
          ...form,
          branchId: base.branchId,
          discountPercent: base.discountPercent,
          contactAddress: base.contactAddress,
          contactPhone: base.contactPhone,
          taxCode: base.taxCode,
        }
    setSessionDraft(saved)
    setForm(next)
    if (untouched) setInitialForm(next)
  }
  const submitOrder = useSubmitOrder()
  const resubmitOrder = useResubmitOrder()
  const busy = submitOrder.isPending || resubmitOrder.isPending
  // Lưu nháp (đơn mới hoặc đơn bị trả về) vào session của tab; ảnh là file nên không lưu được.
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
  // "Bỏ nháp": xoá nháp, đưa form về ban đầu.
  const discardSessionDraft = () => {
    if (sessionKey) clearSessionDraft(sessionKey)
    setSessionDraft(null)
    setForm(draft ? fromOrder(draft, lenses) : blankForm())
    setShowErrors(false)
    setReviewed(null)
    setStep(0)
  }
  // Tài khoản không gắn chi nhánh = Head Office.
  const headOffice = dealer.branchId == null
  // Dịch vụ hợp lệ, số mắt vượt giới hạn / SMART THIN, tiền từng dịch vụ (utils/referenceOrder).
  const analysis = serviceAnalysis(form, lenses, services, dealer)
  // Từ các lựa chọn cấu hình ra đúng một tròng trong danh mục; chưa chọn đủ = undefined.
  const lensOf = (item: ItemState) => resolveLens(lenses, item.choice).lens
  const scope = { ...dealer, taxCode: form.taxCode }
  // Đơn của Sales: có giá kinh doanh (GBR-CM-15/19), kể cả khi sửa đơn bị trả về (BE resubmitReturnedOrder cho Sales sửa chiết khấu).
  const sales = noDealer || !!salesDealerId
  const data = form.items.map(item => referenceData(form, item, lensOf(item), services, scope))
  // Lỗi của từng cặp tròng: lỗi server, lỗi phần đầu (gắn vào cặp đầu), rồi lỗi FE (ghi đè lỗi server cùng ô).
  const errors = data.map((row, index) => ({
    ...(serverErrors?.items[index] ?? {}),
    ...(index === 0 ? (serverErrors?.header ?? {}) : {}),
    ...validateReference(row, scope),
  }))
  const header = errors[0] ?? {}
  // Head Office có chi nhánh mà chưa chọn → bắt buộc; không thì lấy lỗi chi nhánh của BE.
  const branchError =
    (headOffice && dealer.branches.length > 0 && !form.branchId
      ? t('form.errors.required', { field: t('form.header.branch') })
      : undefined) ?? serverErrors?.branch
  // So sánh cùng đối tượng: sửa form tạo đối tượng mới nên phải kiểm tra lại.
  const isReviewed = reviewed?.form === form && reviewed.lenses === lenses && reviewed.services === services
  // Tiền tròng như BE: số cặp = min(R, L) tính giá cặp, mắt lẻ còn lại tính giá chiếc.
  const lensTotal = form.items.reduce(
    (sum, item) => sum + lensRetailAmount(lensOf(item), { R: item.eyes.R.quantity, L: item.eyes.L.quantity }),
    0,
  )
  // Giá ước tính (GBR-CM-15): tổng giá lẻ = tròng + dịch vụ; server tính lại khi lưu đơn.
  const allLenses = form.items.every(item => lensOf(item))
  // GBR-SA-01: tròng không có phôi vẫn giữ lựa chọn kèm câu báo (RxLensItemCard); nút Gửi / Gửi lại bị khoá.
  const lensUnavailable = anyLensNotAvailable(lenses, form.items)
  // MSG-CM-21: dòng cần giá cặp / giá chiếc mà tròng chưa có (vd R, L lệch số lượng, tròng thiếu giá chiếc) cũng bị chặn.
  const priceMissing = form.items.some(item => lensPriceMissing(lensOf(item), { R: item.eyes.R.quantity, L: item.eyes.L.quantity }))
  const lensBlocked = lensUnavailable || priceMissing
  const lensBlockMessage = lensUnavailable ? t('form.lens.notAvailable') : t('form.lens.priceMissing')
  const retailEstimate = lensTotal + analysis.total
  // Phí theo đơn: nhập theo số tiền thì BE cộng nguyên phí (develop 86b6907),
  // nên số tiền nhập không được vượt giá lẻ tròng + dịch vụ (netAmountMax).
  const orderFee = analysis.lines.filter(line => line.service.priceUnit === 'ORDER').reduce((sum, line) => sum + line.amount, 0)
  const netAmountMax = retailEstimate - orderFee
  // Giá trị Sales nhập (số tiền, hoặc % đổi dấu phẩy thành chấm) và lỗi của nó.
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
  // Tổng đơn và % quy đổi của Sales (constants/orderRules salesOrderTotal).
  const salesPrice =
    sales && !pricingError && allLenses
      ? salesOrderTotal(form.businessMode, retailEstimate, form.businessMode === 'GIFT' ? null : Number(priceInput), orderFee)
      : null
  // Mọi thay đổi form đi qua đây: xoá lỗi server cũ, lọc lại dịch vụ theo nội dung mới.
  const change = (next: FormState) => {
    setServerErrors(null)
    const normalized = serviceAnalysis(next, lenses, services, dealer)
    setForm({ ...next, serviceIds: normalized.normalizedIds })
  }
  const set = <K extends keyof FormState>(key: K, value: FormState[K]) => change({ ...form, [key]: value })
  // Xoá ảnh: ảnh mới thì thu hồi object URL, ảnh đã lưu thì ghi id để xoá khi gửi.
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
  // Dịch vụ vượt thông số do server tự thêm (GBR-CM-02, MSG-CM-06): form không gửi.
  const overLimitIds = new Set(services.filter(isOverLimitService).map(service => service.id))
  // Dữ liệu gửi BE: dịch vụ theo đơn (ví dụ phí gấp) vào orderServiceIds, còn lại gắn vào dòng tròng (BE 090af1ce).
  const body = () => {
    const { lineServiceIds, orderServiceIds } = splitServiceIds(analysis.normalizedIds.filter(id => !overLimitIds.has(id)), services)
    return {
      ...toRequest({ ...form, serviceIds: lineServiceIds }, lensOf, salesDealerId ?? undefined, sales),
      orderServiceIds,
      // Đại lý tự đặt: gắn Sales phụ trách của /dealers/me; đơn của Sales thì server tự gắn.
      ...(salesDealerId ? {} : { salesEmployeeCode: dealer.salesEmployeeCode ?? undefined }),
    }
  }
  // UC-DE-13: lưu phần sửa của đơn bị trả về; đơn vẫn Returned (không tính vào hạn mức) cho tới khi gửi lại.
  const saveReturned = () => {
    if (draft) keepDraft(t('returned.savedDraft', { code: draft.orderCode }))
  }
  // Câu báo sau khi gửi lại: bị giữ vì hạn mức, vì chiết khấu, cả hai, hay bình thường.
  const resubmittedMessage = (order: RxOrderResponse) =>
    order.holdCredit && order.holdDiscount
      ? 'returned.resubmittedHeldBoth'
      : order.holdCredit
        ? 'returned.resubmittedHeldCredit'
        : order.holdDiscount
          ? 'returned.resubmittedHeldDiscount'
          : 'returned.resubmitted'
  const save = () => keepDraft(t('form.messages.draftSaved'))
  // Lỗi 422 hỏi xác nhận không phải lỗi nhập: xoá đi để không hiện khi đóng hộp thoại.
  const clearAnswerError = () => {
    submitOrder.reset()
    resubmitOrder.reset()
  }
  // Không đồng ý vượt hạn mức: không gửi, đơn mới thì tự lưu nháp để gửi sau (MSG-CM-35).
  const declineCredit = () => {
    setCreditOpen(false)
    clearAnswerError()
    if (mode === 'new') keepDraft(t('form.messages.creditKeptDraft'))
  }
  const detailPath = draft ? generatePath(ROUTES.ORDER_DETAIL, { orderId: String(draft.id) }) : ROUTES.ORDERS
  const discountApprovalReason = discountReason.trim() || undefined
  /**
   * Lỗi khi gửi, theo ErrorCode của BE. 400 VALIDATION_FAILED: đưa lỗi về đúng ô và nhảy tới bước có lỗi.
   * 422 là BE hỏi xác nhận (MSG-CM-06 vượt giới hạn, MSG-CM-22 lý do chiết khấu, MSG-CM-34 vượt hạn mức): mở hộp thoại,
   * người dùng đồng ý thì gửi lại cùng nội dung kèm câu trả lời. Trong lúc đó chưa có gì được lưu.
   */
  const onSubmitError = (error: unknown) => {
    const code = error instanceof ApiError ? error.code : null
    setConfirmOpen(false)
    if (code === 'VALIDATION_FAILED' && (error as ApiError).fieldErrors.length) {
      // body.items chỉ có dòng đã chọn tròng; request lại bỏ thêm mắt số lượng 0 và dòng không còn mắt nào.
      // sentItemEyes cho biết item i / eyes[j] của request là dòng nào, mắt nào của form.
      const lensLines = form.items.map((item, index) => (lensOf(item) ? index : -1)).filter(index => index >= 0)
      const sent = sentItemEyes(body())
      const mapped = mapServerOrderErrors(
        (error as ApiError).fieldErrors,
        sent.map(entry => lensLines[entry.bodyIndex]),
        sent.map(entry => entry.sides),
      )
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
  // Gửi đơn (mới) hoặc gửi lại (đơn bị trả về, kèm version), mang theo mọi câu trả lời đã có.
  const send = (answer: { creditApprovalConfirmed?: boolean; overLimitConfirmed?: boolean } = {}) => {
    const given = { ...answers, ...answer }
    setAnswers(given)
    const submit = { ...given, creditApprovalConfirmed: !!given.creditApprovalConfirmed, discountApprovalReason }
    if (editing && draft) {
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
          // Cảnh báo BE trả kèm khi gửi thành công (warningCodes): MSG-CM-29 chưa có giới hạn kỹ thuật,
          // MSG-CM-33 công nợ gần hạn mức. Đơn vẫn được lưu; câu cảnh báo nối sau câu báo đã gửi.
          const warnings = order.warningCodes.flatMap(code =>
            code === 'MSG-CM-29' ? [t('form.messages.warningNoTechnicalLimit')]
              : code === 'MSG-CM-33' ? [t('form.messages.warningCreditNearLimit')]
                : [])
          const submitted = order.holdCredit || order.holdDiscount
            ? t('form.messages.submittedOnHold', { code: order.orderCode })
            : t('form.messages.submitted', { code: order.orderCode })
          showFeedback({
            key: `submit:${order.id}`,
            status: 'success',
            message: [submitted, ...warnings].join(' '),
          })
          navigate(ROUTES.ORDERS, { replace: true })
        },
        onError: onSubmitError,
      },
    )
  }
  // Nút chính: có lỗi → nhảy tới ô lỗi đầu; chưa kiểm tra nội dung này → đánh dấu đã kiểm tra; đã kiểm tra → gửi.
  const check = () => {
    if (noDealer) {
      setShowErrors(true)
      showFeedback({ key: `no-dealer:${++feedbackSequence.current}`, status: 'danger', message: t('sales.dealerRequired') })
      setStep(0)
      return
    }
    setShowErrors(true)
    if (lensBlocked) {
      setReviewed(null)
      showFeedback({ key: `not-available:${++feedbackSequence.current}`, status: 'danger', message: lensBlockMessage })
      setStep(1)
      return
    }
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
  // Huỷ: đã sửa thì hỏi trước; quay về màn mở form (mở trực tiếp thì về chi tiết đơn).
  const cancel = () => {
    if (form !== initialForm) setDiscardOpen(true)
    else goBack(detailPath)
  }
  // "Làm lại": về form trống như lúc mới mở (cả % chiết khấu mặc định của Sales).
  const reset = () => {
    setForm(blankForm())
    setReviewed(null)
    setShowErrors(false)
  }
  const first = form.items[0]
  const reduceMotion = () => window.matchMedia('(prefers-reduced-motion: reduce)').matches
  // Đổi bước; chỉ cuộn lên thanh bước khi nó đã khuất (bấm "Bước sau" ở cuối bước dài), bấm bước ở trên thì trang không nhảy.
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
  // Đơn bị trả về: các trường đã sửa so với lúc bị trả (hiện tên tròng, dịch vụ, chi nhánh thay vì id).
  const changes =
    editing && draft?.returnedContent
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
  // Tên chi nhánh hiển thị: của đơn đang sửa → chi nhánh đang chọn → trống (Head Office chưa chọn) → tên đại lý.
  const branchName =
    (editing ? draft?.branchName : undefined) ??
    selectedBranch?.nameBranch ??
    (headOffice && dealer.branches.length > 0 ? '' : dealer.dealerName)
  // Màu bước (17/11): chưa bấm "Kiểm tra" thì không tô; sau đó bước đủ và đúng thì xanh, thiếu hoặc sai thì đỏ
  // (ô giá ở thẻ tóm tắt không tính), và đổi theo khi người dùng sửa.
  const stepHasError = (index: number) =>
    (index === 0 && !!branchError) ||
    (index === 1 && (!lensReady || lensBlocked)) ||
    Object.keys(header).some(key => !SUMMARY_KEYS.has(key) && stepOf(key) === index)
  // Bước cuối toàn ô không bắt buộc: chỉ xanh khi các bước trước cũng xanh (đơn đã sẵn sàng).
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
        title={editing ? t('returned.title', { code: draft?.orderCode }) : t('form.title')}
        description={editing ? t('returned.description') : t('reference.description')}
        back={editing ? { to: detailPath, label: t('returned.backToOrder') } : undefined}
        actions={editing ? <Button variant="outline" isDisabled={busy} onPress={() => setWithdrawOpen(true)}>{t('withdraw.action')}</Button> : undefined}
      />
      {editing && draft && (
        <WithdrawOrderDialog
          order={draft}
          open={withdrawOpen}
          onClose={() => setWithdrawOpen(false)}
          onWithdrawn={() => {
            if (sessionKey) clearSessionDraft(sessionKey)
            navigate(detailPath, { replace: true })
          }}
        />
      )}
      {actionError && !creditOpen && !discountOpen && overLimitDetail === null && (
        <FeedbackNotice
          status="danger"
          message={
            // BE resubmitReturnedOrder: đại lý / chi nhánh gửi lại đơn có chiết khấu do Sales đặt (cao hơn mặc định) bị
            // 403 FORBIDDEN (UC-DE-13: chỉ Sales sửa chiết khấu).
            editing && !sales && actionError instanceof ApiError && actionError.code === 'FORBIDDEN'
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
      {editing && (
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
        {/* Thanh bước chỉ rộng bằng khung form (17/11), không trùm cột tóm tắt. */}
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
              {/* Bước 1 – Thông tin chung: một nhóm (16/11); giá chuyển sang thẻ tóm tắt. */}
              {step === 0 && (
                <div id="create-order-general">
                  <FormGroup title={t('reference.customerGroup')} hint={t('reference.customerHint')}>
                    {/* 4 cột (19/11): khách (2) | đại lý | mã đại lý; chi nhánh (2) | SĐT | MST; địa chỉ (4);
                        ngày đặt | ngày hẹn | Sales | nhân viên cửa hàng. */}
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
                    {/* Sales (26/11): nhập mã đại lý trước (đúng mã → chọn đại lý), sau đó hiện tên đại lý được giao. */}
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
              {/* Bước 2 – tròng & R/L, bước 3 – lắp kính. Mỗi đơn một cặp tròng (MAX_ORDER_ITEMS = 1, 16/11); cặp khác đặt đơn mới. */}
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
              {/* Cuối bước 3 (17/11, không có bước xem lại): ảnh sản phẩm (UC-DE-01 bước 7), rồi ghi chú. */}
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
              {lensBlocked ? (
                <p className="text-xs text-danger" role="alert">{lensBlockMessage}</p>
              ) : (
                <p className="text-xs text-muted">{isReviewed ? t('reference.reviewedHint') : t('reference.checkHint')}</p>
              )}
              <Button
                variant="primary"
                className="w-full"
                isDisabled={busy || lensBlocked}
                isPending={submitOrder.isPending || resubmitOrder.isPending}
                onPress={check}
              >
                {/* Mỗi nhãn một t() riêng (không viết t(điều kiện ? key : key)) để i18n Ally hiện được chữ trong editor. */}
                {!isReviewed ? t('reference.check') : editing ? t('returned.resubmit') : t('reference.saveOrder')}
              </Button>
              <div className="grid grid-cols-2 gap-2">
                {editing ? (
                  <>
                    <Button variant="outline" className="w-full" isDisabled={busy} onPress={cancel}>
                      {t('form.actions.cancel')}
                    </Button>
                    <Button variant="outline" className="w-full" isDisabled={busy} onPress={saveReturned}>
                      {t('form.actions.saveDraft')}
                    </Button>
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
      {/* Vượt hạn mức (UC-DE-01 bước 12.2, MSG-CM-35): không đồng ý thì đơn không gửi, được lưu nháp (session) để gửi sau. */}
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
