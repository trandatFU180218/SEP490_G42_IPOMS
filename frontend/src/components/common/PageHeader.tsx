import { Button, Tooltip } from '@heroui/react'
import { useIsFetching, useQueryClient } from '@tanstack/react-query'
import { ArrowLeft, RotateCw } from 'lucide-react'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { hasAppHistory, useGoBack } from '@/hooks/useGoBack'
import { MotionSurface } from './MotionSurface'

interface PageHeaderProps {
  title: ReactNode
  description?: ReactNode
  /** Buttons on the right, e.g. "Tạo đơn hàng". One primary action at most. */
  actions?: ReactNode
  /** Round back button in the top-left corner of the content area: goes back to the previous screen; `to` / `label` are the
   * fallback when the page was opened directly (see BackButton). */
  back?: { to: string; label: string }
  /** Status badges or short facts shown next to the title. */
  meta?: ReactNode
}

/**
 * Icon-only back button (white with a slate border, `outline`) in the top-left corner of the content area. It goes back to
 * the previous screen; `to` is only the fallback when the page was opened directly (no earlier screen in the app), and `label`
 * then names that screen. The wrapper `.page-back` carries the position (globals.css), so the tooltip sits next to the button.
 * Also usable alone (loading / error states). One per page.
 */
export function BackButton({ to, label }: { to: string; label: string }) {
  const { t } = useTranslation(); const goBack = useGoBack()
  const name = hasAppHistory() ? t('back') : label
  return <div className="page-back">
    <Tooltip delay={300}>
      <Tooltip.Trigger>
        <Button isIconOnly variant="outline" aria-label={name} className="page-back__button" onPress={() => goBack(to)}>
          <ArrowLeft size={18} aria-hidden="true" />
        </Button>
      </Tooltip.Trigger>
      <Tooltip.Content>{name}</Tooltip.Content>
    </Tooltip>
  </div>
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
