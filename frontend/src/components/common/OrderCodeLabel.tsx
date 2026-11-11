import { Flame, ShieldCheck } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { isWarrantyOrderCode } from '@/constants/orderCode'
import { isDueSoon } from '@/constants/productionRules'
import { cn } from '@/utils/cn'
import { StatusBadge } from './StatusBadge'

interface OrderFlagsProps {
  code: string
  /** Pass what the response carries; a missing field is not used for "Due soon". */
  priority?: string | null
  dueDate?: string | null
}

/**
 * Flags of an order on the Lab screens: "Due soon" (isDueSoon, PENDING) and "Warranty" for a "-BH" order.
 * Always text + icon, never colour alone.
 */
export function OrderFlags({ code, priority, dueDate }: OrderFlagsProps) {
  const { t } = useTranslation()
  const dueSoon = isDueSoon({ priority, dueDate })
  const warranty = isWarrantyOrderCode(code)
  if (!dueSoon && !warranty) return null
  return <span className="inline-flex flex-wrap items-center gap-1">
    {dueSoon && <StatusBadge tone="danger" icon={Flame}>{t('orderCode.dueSoon')}</StatusBadge>}
    {/* PENDING: nhãn đơn bảo hành "-BH" (cô My đang hỏi lại; ĐX: "Warranty Rework" + mã đơn gốc + mắt + Free/Chargeable). */}
    {warranty && <StatusBadge tone="info" icon={ShieldCheck}>{t('orderCode.warranty')}</StatusBadge>}
  </span>
}

/** Order code in bold tabular figures, red when due soon (DN 10/11), followed by its flags. */
export function OrderCodeLabel({ code, priority, dueDate, size = 'md' }: OrderFlagsProps & { size?: 'sm' | 'md' }) {
  const dueSoon = isDueSoon({ priority, dueDate })
  return <span className="inline-flex flex-wrap items-center gap-x-2 gap-y-1">
    <span className={cn('tabular-nums', dueSoon ? 'font-bold text-danger' : 'font-semibold text-foreground', size === 'sm' && 'text-xs')}>{code}</span>
    <OrderFlags code={code} priority={priority} dueDate={dueDate} />
  </span>
}
