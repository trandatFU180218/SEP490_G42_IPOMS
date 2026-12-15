import { useShouldReduceMotion } from '@animate-ui/react/utils/motion'
import { AnimatePresence, motion } from 'motion/react'
import { useLocation, useOutlet } from 'react-router'
import { AuthBrand } from '@/components/common/AuthBrand'
import { LanguageSwitcher } from '@/components/common/LanguageSwitcher'
import { ROUTES } from '@/constants/routes'
import { useAuthBackground } from './hooks/useAuthBackground'

/** Full-screen photograph with one centered glass form; no split hero or marketing panel. */
export function AuthLayout() {
  const { pathname } = useLocation(); const background = useAuthBackground()
  const outlet = useOutlet()
  const reduceMotion = useShouldReduceMotion()
  const login = pathname === ROUTES.LOGIN || pathname === ROUTES.EMPLOYEE_LOGIN
  return <div className="auth-layout auth-photo-layout ui-trial relative isolate min-h-svh text-foreground">
    <img src={background} alt="" aria-hidden="true" draggable={false} fetchPriority="high" className="auth-photo" />
    <div className="auth-photo-wash" aria-hidden="true" />
    <div className="auth-language-switcher absolute right-4 top-4 z-20 sm:right-8 sm:top-6"><LanguageSwitcher /></div>
    <main className="grid min-h-svh place-items-center px-4 py-20 sm:px-6 sm:py-16">
      <div className="w-full max-w-[460px]">
        <AnimatePresence initial={false} mode="wait">
          <motion.div key={pathname}
            initial={reduceMotion ? false : { opacity: 0, y: 6 }}
            animate={{ opacity: 1, y: 0, transition: { duration: reduceMotion ? 0 : 0.19, ease: 'easeOut' } }}
            exit={reduceMotion ? undefined : { opacity: 0, y: -4, pointerEvents: 'none', transition: { duration: 0.1 } }}>
            {login ? outlet : <section className="auth-glass-card"><div className="mb-7"><AuthBrand compact /></div>{outlet}</section>}
          </motion.div>
        </AnimatePresence>
      </div>
    </main>
  </div>
}
