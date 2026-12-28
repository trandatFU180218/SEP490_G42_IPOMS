import { Spinner } from '@heroui/react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useLocation, useParams, useSearchParams } from 'react-router'
import { ConfirmDialog } from '@/components/common/ConfirmDialog'
import { EmptyState } from '@/components/common/EmptyState'
import { PageHeader } from '@/components/common/PageHeader'
import { useDealer } from '@/domains/dealer/hooks/useDealerAccount'
import { usePrefetchOrderDealer } from '@/domains/order/hooks/useOrderForm'
import { useOrder } from '@/domains/order/hooks/useOrders'
import { RxOrderFormPage } from '@/domains/order/pages/RxOrderFormPage'
import { DealerCodePicker, type PickedDealer } from '../components/DealerCodePicker'

/**
 * Sales lên đơn RX (UC-DE-01 luồng 1.1) cho một đại lý đang được giao và đang hoạt động (GBR-CM-11). Đơn mới (user 26/11):
 * form mở ngay; ô đầu tiên của bước 1 là mã đại lý. Nhập đúng và đủ mã thì tìm được đại lý (GET /dealers/by-code), hiện
 * trong dropdown một dòng; chọn vào thì điền các trường đại lý (tên, MST, địa chỉ, chi nhánh, Sales).
 * Trước khi chọn, các trường đại lý để trống và đơn không lưu / gửi được. `?dealerId=` (mở từ chi tiết đại lý) thì bắt đầu
 * với đại lý đó. Lần chọn đầu điền thẳng vào form đang mở (user 15/12: không tải lại, không mất gì đã nhập); đổi sang
 * đại lý khác thì hỏi xác nhận rồi tải lại form. Đơn nháp (`?draft=`) hoặc đơn bị trả lại (`/orders/:id/edit`)
 * giữ đại lý của đơn đó.
 * PENDING: Report 3 UC-DE-01 luồng 1.1 bước 2–3 vẫn ghi "dropdown các đại lý được giao"; cần cập nhật SRS.
 */
export function SalesOrderFormPage() {
  const { t } = useTranslation('orders')
  const [params] = useSearchParams()
  // Lưu nháp đơn mới thì form tự ghi ?draft= lên URL (state fromForm): giữ nguyên form đang mở, không mount lại.
  const fromForm = !!(useLocation().state as { fromForm?: boolean } | null)?.fromForm
  const existingId = Number(useParams().orderId) || (fromForm ? null : Number(params.get('draft')) || null)
  const existing = useOrder(existingId ?? 0)
  const [picked, setPicked] = useState<PickedDealer | null>(null)
  const [pending, setPending] = useState<PickedDealer | null>(null)
  // Chỉ tăng khi Sales xác nhận đổi sang đại lý khác: form mở lại trống cho đại lý mới.
  const [formKey, setFormKey] = useState(0)
  const prefetchDealer = usePrefetchOrderDealer()
  // Mở từ chi tiết đại lý (?dealerId=): đại lý đó đã được chọn sẵn.
  const fromDealer = useDealer(picked ? 0 : Number(params.get('dealerId')) || 0)
  const dealer =
    picked ??
    (fromDealer.data ? { id: fromDealer.data.id, dealerCode: fromDealer.data.dealerCode, dealerName: fromDealer.data.dealerName } : null)

  if (existingId) {
    if (existing.isLoading)
      return (
        <>
          <PageHeader title={t('form.titleDraft')} />
          <div className="flex items-center gap-3 text-sm text-muted-foreground">
            <Spinner size="sm" />
            {t('form.loading')}
          </div>
        </>
      )
    if (!existing.data)
      return (
        <>
          <PageHeader title={t('form.titleDraft')} />
          <EmptyState title={t('detail.notFound')} />
        </>
      )
    return <RxOrderFormPage salesDealerId={existing.data.dealerId} />
  }
  if (fromDealer.isLoading)
    return (
      <>
        <PageHeader title={t('form.title')} />
        <div className="flex items-center gap-3 text-sm text-muted-foreground">
          <Spinner size="sm" />
          {t('form.loading')}
        </div>
      </>
    )

  // Chưa có đại lý → chọn luôn; đã có đại lý → hỏi trước khi tải lại form cho đại lý khác.
  // Tải trước thông tin đại lý nên form đổi mà không hiện màn chờ (lỗi thì form hiện nút thử lại).
  const switchTo = async (next: PickedDealer, reload = false) => {
    await prefetchDealer(next.id).catch(() => undefined)
    if (reload) setFormKey(key => key + 1)
    setPicked(next)
  }
  const choose = async (next: PickedDealer) => {
    if (dealer && dealer.id !== next.id) setPending(next)
    else await switchTo(next)
  }

  return (
    <>
      <RxOrderFormPage
        key={formKey}
        salesDealerId={dealer?.id ?? null}
        dealerSlot={<DealerCodePicker selected={dealer} onSelect={choose} />}
      />
      <ConfirmDialog
        open={pending !== null}
        title={t('sales.changeDealerTitle')}
        tone="danger"
        message={t('sales.changeDealer')}
        confirmLabel={t('sales.changeDealerConfirm')}
        cancelLabel={t('form.actions.keepEditing')}
        onConfirm={() => {
          const next = pending
          setPending(null)
          if (next) void switchTo(next, true)
        }}
        onClose={() => setPending(null)}
      />
    </>
  )
}
