import { useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { NavLink, useLocation } from 'react-router'
import { BrandLogo } from '@/components/common/BrandLogo'
import { ROUTES } from '@/constants/routes'
import { useAuth } from '@/hooks/useAuth'
import { DealerNavigation } from './DealerNavigation'
import { NotificationButton } from './NotificationButton'
import { UserMenu } from './UserMenu'
import { isDealerAccount } from '@/constants/permissions'

/** A new route starts with a visible header, independently of the preceding scroll direction. */
export function DealerHeader() {
  const { pathname } = useLocation()
  return <ScrollHeader key={pathname} />
}

function ScrollHeader() {
  const { t } = useTranslation()
  const { user } = useAuth()
  const [hidden, setHidden] = useState(false)
  const header = useRef<HTMLElement>(null)

  useEffect(() => {
    const scrollPosition = () => Math.min(Math.max(0, window.scrollY), Math.max(0, document.documentElement.scrollHeight - window.innerHeight))
    let lastY = scrollPosition()
    let currentlyHidden = false
    const changeHidden = (next: boolean) => { if (next !== currentlyHidden) { currentlyHidden = next; setHidden(next) } }
    let anchor = lastY
    let direction = 0
    let frame = 0
    const keepVisible = () => !!header.current?.querySelector(':focus-visible') ||
      [...document.querySelectorAll<HTMLElement>('[role="menu"], [role="dialog"]')].some(node => {
        const rect = node.getBoundingClientRect()
        return rect.width > 0 && rect.height > 0
      })
    const update = () => {
      frame = 0
      const y = scrollPosition()
      const delta = y - lastY
      if (y < 32 || keepVisible()) {
        changeHidden(false)
        anchor = y
        direction = 0
      } else if (Math.abs(delta) >= 1) {
        const nextDirection = Math.sign(delta)
        if (nextDirection !== direction) { anchor = lastY; direction = nextDirection }
        if (direction > 0 && y > 80 && y - anchor >= 12) changeHidden(true)
        else if (direction < 0 && anchor - y >= 8) changeHidden(false)
      }
      lastY = y
    }
    const onScroll = () => { if (!frame) frame = window.requestAnimationFrame(update) }
    const onFocus = () => { if (header.current?.contains(document.activeElement) || keepVisible()) changeHidden(false) }
    window.addEventListener('scroll', onScroll, { passive: true })
    document.addEventListener('focusin', onFocus)
    return () => {
      window.removeEventListener('scroll', onScroll)
      document.removeEventListener('focusin', onFocus)
      window.cancelAnimationFrame(frame)
    }
  }, [])

  return <header ref={header} className="dealer-header px-4 sm:px-6 lg:px-8" data-scroll-hidden={hidden || undefined}>
    <div className="dealer-header__bar">
      <NavLink to={ROUTES.HOME} aria-label={t('home')} className="flex shrink-0 items-center rounded-md outline-none focus-visible:ring-2 focus-visible:ring-brand">
        <BrandLogo brand="zenoptic" removeWhite className="w-[84px]" />
      </NavLink>
      {isDealerAccount(user?.roles) && <DealerNavigation />}
      <div className="ms-auto flex shrink-0 items-center gap-1"><NotificationButton /><UserMenu /></div>
    </div>
  </header>
}
