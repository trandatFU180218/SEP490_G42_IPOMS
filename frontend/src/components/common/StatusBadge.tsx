import { Chip } from '@heroui/react'
import type { LucideIcon } from 'lucide-react'
import type { ReactNode } from 'react'
import { MotionSurface } from './MotionSurface'

export type StatusTone = 'neutral' | 'info' | 'success' | 'warning' | 'danger'
export function StatusBadge({ tone, icon: Icon, children }: { tone: StatusTone; icon?: LucideIcon; children: ReactNode }) {
  return <Chip size="sm" variant="soft" className={`status-badge status-badge--${tone}`}>
    <MotionSurface key={tone} distance={0}><span className="inline-flex items-center gap-1.5">
      {Icon && <Icon size={13} aria-hidden="true" />}{children}
    </span></MotionSurface>
  </Chip>
}
