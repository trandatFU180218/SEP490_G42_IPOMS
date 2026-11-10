import { ArrowLeft } from 'lucide-react'
import type { ReactNode } from 'react'
import { Link } from 'react-router'
import { MotionSurface } from './MotionSurface'

interface PageHeaderProps {
  title: ReactNode
  description?: ReactNode
  /** Buttons on the right, e.g. "Tạo đơn hàng". One primary action at most. */
  actions?: ReactNode
  /** Link back to the list this page was opened from. */
  back?: { to: string; label: string }
  /** Status badges or short facts shown next to the title. */
  meta?: ReactNode
}

/** Page title block: back link → title + meta → description; actions aligned right, wrapping on mobile. */
export function PageHeader({ title, description, actions, back, meta }: PageHeaderProps) {
  return <MotionSurface><header className="page-header">
    <div className="min-w-0">
      {back && <Link to={back.to} className="page-header__back"><ArrowLeft size={15} aria-hidden="true" />{back.label}</Link>}
      <div className="flex flex-wrap items-center gap-x-3 gap-y-2">
        <h1 className="page-header__title">{title}</h1>
        {meta}
      </div>
      {description && <p className="page-header__description">{description}</p>}
    </div>
    {actions && <div className="form-actions">{actions}</div>}
  </header></MotionSurface>
}
