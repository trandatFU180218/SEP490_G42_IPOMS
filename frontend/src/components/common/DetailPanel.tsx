import { Drawer } from '@heroui/react'
import type { ReactNode } from 'react'

/**
 * Right-hand panel for list → detail flows with long content or forms (desktop 560–720px, full width on phones).
 * HeroUI Drawer keeps focus trapping, Escape and outside-click closing. Short confirmations stay in AppModal.
 */
export function DetailPanel({ open, onClose, title, subtitle, children, size = 'md' }: {
  open: boolean
  onClose: () => void
  title: ReactNode
  subtitle?: ReactNode
  children: ReactNode
  size?: 'md' | 'lg'
}) {
  return <Drawer.Backdrop isOpen={open} onOpenChange={value => { if (!value) onClose() }} isDismissable>
    <Drawer.Content placement="right" className={size === 'lg' ? 'w-full sm:max-w-[720px]' : 'w-full sm:max-w-[560px]'}>
      <Drawer.Dialog className="detail-panel h-full rounded-none p-0">
        <div className="detail-panel__header">
          <div className="min-w-0">
            <Drawer.Heading className="text-lg font-semibold">{title}</Drawer.Heading>
            {subtitle && <p className="mt-1 text-sm text-muted-foreground">{subtitle}</p>}
          </div>
          <Drawer.CloseTrigger />
        </div>
        <div className="detail-panel__body">{children}</div>
      </Drawer.Dialog>
    </Drawer.Content>
  </Drawer.Backdrop>
}
