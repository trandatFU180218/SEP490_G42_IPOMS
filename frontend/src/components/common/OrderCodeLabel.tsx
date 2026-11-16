import { useTranslation } from 'react-i18next'
import { isWarrantyOrderCode } from '@/constants/orderCode'
import { isDueSoon } from '@/constants/productionRules'
import { cn } from '@/utils/cn'
import { StatusBadge } from './StatusBadge'

interface OrderFlagsProps {
  code: string
  /** Pass what the response carries; a missing field is not used for "Due soon". */
  /** rx_order.is_urgent. */
  isUrgent?: boolean | null
  dueDate?: string | null
  /** Order status when known: a cancelled order never shows "Due soon". */
  status?: string | null
}

/**
 * Flags of an order on the Lab screens: "Due soon" (isDueSoon, PENDING) and "Warranty" for a "-BH" order.
 * Always text + icon, never colour alone.
 */
export function OrderFlags({ code, isUrgent, dueDate, status }: OrderFlagsProps) {
  const { t } = useTranslation()
  const dueSoon = isDueSoon({ isUrgent, dueDate, status })
  const warranty = isWarrantyOrderCode(code)
  if (!dueSoon && !warranty) return null
  return <span className="inline-flex flex-wrap items-center gap-1">
    {dueSoon && <StatusBadge tone="danger">{t('orderCode.dueSoon')}</StatusBadge>}
    {/* PENDING: nhãn đơn bảo hành "-BH" (cô My đang hỏi lại; ĐX: "Warranty Rework" + mã đơn gốc + mắt + Free/Chargeable). */}
    {warranty && <StatusBadge tone="info">{t('orderCode.warranty')}</StatusBadge>}
  </span>
}

/** Order code in bold tabular figures, red and bold when due soon (DN 10/11), followed by its flags. */
export function OrderCodeLabel({ code, isUrgent, dueDate, status, size = 'md' }: OrderFlagsProps & { size?: 'sm' | 'md' }) {
  const dueSoon = isDueSoon({ isUrgent, dueDate, status })
  return <span className="inline-flex flex-wrap items-center gap-x-2 gap-y-1">
    <span className={cn('order-code whitespace-nowrap tabular-nums', dueSoon && 'font-bold text-danger', size === 'sm' && 'text-xs')}>{code}</span>
    <OrderFlags code={code} isUrgent={isUrgent} dueDate={dueDate} status={status} />
  </span>
}
