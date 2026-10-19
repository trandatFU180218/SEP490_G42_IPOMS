import { Badge, type BadgeVariant } from '@/components/ui/badge'
import type { OrderStatus } from '@/types/order'

const STATUS_CONFIG: Record<OrderStatus, { label: string; variant: BadgeVariant }> = {
  DRAFT: { label: 'Nháp', variant: 'outline' },
  SUBMITTED: { label: 'Đã gửi', variant: 'secondary' },
  WAITING_LAB: { label: 'Chờ kỹ thuật', variant: 'warning' },
  IN_PRODUCTION: { label: 'Đang sản xuất', variant: 'default' },
  QC: { label: 'Kiểm định', variant: 'warning' },
  READY_TO_SHIP: { label: 'Chờ giao', variant: 'secondary' },
  DELIVERED: { label: 'Đã giao', variant: 'success' },
  CANCELLED: { label: 'Đã hủy', variant: 'destructive' },
}

export function OrderStatusBadge({ status }: { status: OrderStatus }) {
  const { label, variant } = STATUS_CONFIG[status] ?? { label: status, variant: 'outline' }
  return <Badge variant={variant}>{label}</Badge>
}
