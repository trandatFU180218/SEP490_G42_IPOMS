import { Button, Tooltip } from '@heroui/react'
import { useIsFetching, useQueryClient } from '@tanstack/react-query'
import { ArrowLeft, RotateCw } from 'lucide-react'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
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
 * Icon-only back button (white with a slate border, `outline`) pinned to the top-left corner of the content area (`.page-back`, see globals.css);
 * `label` is its accessible name and tooltip. Also usable alone (loading / error states). One per page.
 */
export function BackButton({ to, label }: { to: string; label: string }) {
  const navigate = useNavigate()
  return <Tooltip delay={300}>
    <Tooltip.Trigger>
      <Button isIconOnly variant="outline" aria-label={label} className="page-back" onPress={() => navigate(to)}>
        <ArrowLeft size={18} aria-hidden="true" />
      </Button>
    </Tooltip.Trigger>
    <Tooltip.Content>{label}</Tooltip.Content>
  </Tooltip>
}

/** Refresh button that reloads every query on screen; same height as the page's other actions. */
function PageTools() {
  const { t } = useTranslation(); const queryClient = useQueryClient(); const fetching = useIsFetching() > 0
  return <Button variant="outline" isDisabled={fetching} onPress={() => void queryClient.invalidateQueries({ type: 'active' })}>
    <RotateCw size={14} aria-hidden="true" className={fetching ? 'animate-spin' : undefined} />{t(fetching ? 'refreshing' : 'refresh')}
  </Button>
}

/**
 * Page title block (same layout on every screen): title + meta, description; refresh and `actions` on the right.
 * The back button sits outside the animated block so it is positioned against the content area, not the header.
 */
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
      <div className="form-actions"><PageTools />{actions}</div>
    </header></MotionSurface>
  </>
}
