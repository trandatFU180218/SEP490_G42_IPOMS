import { Button, Tooltip } from '@heroui/react'
import { ArrowLeft } from 'lucide-react'
import type { ReactNode } from 'react'
import { useNavigate } from 'react-router'
import { MotionSurface } from './MotionSurface'

interface PageHeaderProps {
  title: ReactNode
  description?: ReactNode
  /** Buttons on the right, e.g. "Tạo đơn hàng". One primary action at most. */
  actions?: ReactNode
  /** Page this one was opened from; shown as a round back button in the top-left corner of the content area (next to the
   * sidebar logo, or under the Dealer header), `label` as its name and tooltip. */
  back?: { to: string; label: string }
  /** Status badges or short facts shown next to the title. */
  meta?: ReactNode
}

/**
 * Round icon-only back button pinned to the top-left corner of the content area (`.page-back`, see globals.css);
 * `label` is its accessible name and tooltip. Also usable alone (loading / error states). One per page.
 */
export function BackButton({ to, label }: { to: string; label: string }) {
  const navigate = useNavigate()
  return <Tooltip delay={300}>
    <Tooltip.Trigger>
      <Button isIconOnly variant="primary" aria-label={label} className="page-back" onPress={() => navigate(to)}>
        <ArrowLeft size={18} aria-hidden="true" />
      </Button>
    </Tooltip.Trigger>
    <Tooltip.Content>{label}</Tooltip.Content>
  </Tooltip>
}

/** Page title block: title + meta → description; actions aligned right, wrapping on mobile. The back button sits
 * outside the animated block so it is positioned against the content area, not the header. */
export function PageHeader({ title, description, actions, back, meta }: PageHeaderProps) {
  return <>
    {back && <BackButton to={back.to} label={back.label} />}
    <MotionSurface><header className="page-header">
      <div className="min-w-0">
        <div className="flex flex-wrap items-center gap-x-3 gap-y-2">
          <h1 className="page-header__title">{title}</h1>
          {meta}
        </div>
        {description && <p className="page-header__description">{description}</p>}
      </div>
      {actions && <div className="form-actions">{actions}</div>}
    </header></MotionSurface>
  </>
}
