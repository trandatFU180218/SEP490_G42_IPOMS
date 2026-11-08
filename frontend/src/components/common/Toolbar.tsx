import type { ReactNode } from 'react'
import { cn } from '@/utils/cn'

export function Toolbar({ children, className }: { children: ReactNode; className?: string }) {
  return <div className={cn('work-panel work-toolbar', className)}>{children}</div>
}
