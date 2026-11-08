import type { ReactNode } from 'react'
import { cn } from '@/utils/cn'
import { MotionSurface } from './MotionSurface'

export function Toolbar({ children, className }: { children: ReactNode; className?: string }) {
  return <MotionSurface><div className={cn('work-panel work-toolbar', className)}>{children}</div></MotionSurface>
}
