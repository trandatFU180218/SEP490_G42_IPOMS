import { Outlet, useLocation } from 'react-router'
import { AuthBrand } from '@/components/common/AuthBrand'
import { LanguageSwitcher } from '@/components/common/LanguageSwitcher'
import { ROUTES } from '@/constants/routes'
import { useAuthBackground } from '@/features/auth/hooks/useAuthBackground'

/** Full-screen photograph with one centered glass form; no split hero or marketing panel. */
export function AuthLayout() {
  const { pathname } = useLocation(); const background = useAuthBackground()
  const login = pathname === ROUTES.LOGIN || pathname === ROUTES.EMPLOYEE_LOGIN
  return <div className="auth-layout auth-photo-layout relative isolate min-h-svh text-foreground">
    <img src={background} alt="" aria-hidden="true" draggable={false} fetchPriority="high" className="auth-photo" />
    <div className="auth-photo-wash" aria-hidden="true" />
    <div className="auth-language-switcher absolute right-4 top-4 z-20 sm:right-8 sm:top-6"><LanguageSwitcher /></div>
    <main className="grid min-h-svh place-items-center px-4 py-20 sm:px-6 sm:py-16">
      <div className="w-full max-w-[460px]">
        {login ? <Outlet /> : <section className="auth-glass-card"><div className="mb-7"><AuthBrand compact /></div><Outlet /></section>}
      </div>
    </main>
  </div>
}
