import { Chip } from '@heroui/react'
import type { LucideIcon } from 'lucide-react'
import type { ReactNode } from 'react'

export type StatusTone = 'neutral' | 'info' | 'success' | 'warning' | 'danger'
export function StatusBadge({ tone, icon: Icon, children }: { tone: StatusTone; icon?: LucideIcon; children: ReactNode }) {
  return <Chip size="sm" variant="soft" className={`status-badge status-badge--${tone}`}>
    {Icon && <Icon size={13} aria-hidden="true" />}{children}
  </Chip>
}
