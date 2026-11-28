import { useShouldReduceMotion } from '@animate-ui/react/utils/motion'
import { FORGOT_PASSWORD_ENABLED } from '@/constants/config'
import { AnimatePresence, motion } from 'motion/react'
import { createPortal } from 'react-dom'
import { Button, Separator } from '@heroui/react'
import { useEffect, useRef, useState, type MouseEvent, type KeyboardEvent, type PointerEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { Navigate, useLocation, useNavigate } from 'react-router'
import { ROUTES } from '@/constants/routes'
import { useAuth } from '@/hooks/useAuth'
import { AuthSupportDialog, type AuthSupportKind } from '@/domains/auth/components/AuthSupportDialog'
import { EmployeeLoginForm } from '@/domains/auth/components/EmployeeLoginForm'
import { AuthBrand } from '@/components/common/AuthBrand'
import { BrandLogo } from '@/components/common/BrandLogo'
import { LoadingScreen } from '@/components/common/LoadingScreen'
import { LoginForm } from '@/domains/auth/components/LoginForm'
import { isEmployeeLoginPreferred } from '@/services/loginPreference'
import { showFeedback } from '@/services/feedbackStore'
import type { LoginResponse } from '@/types/auth'
import { isDealerAccount } from '@/constants/permissions'

const REVEAL_DURATION_MS = 420
const INTERACTIVE_CARD_TARGET = 'form, input, button, a, label, textarea, select, [role="button"], [role="checkbox"], [contenteditable="true"]'
/** Start of the reveal: the full-screen panel scaled down onto the card (transform only, no layout work per frame). */
type RevealInset = { x: number; y: number; scaleX: number; scaleY: number }

export function LoginPage() {
  const { t } = useTranslation('auth')
  const { isAuthenticated, login } = useAuth()
  const reduceMotion = useShouldReduceMotion()
  const navigate = useNavigate()
  const location = useLocation()
  const [employeeOpen, setEmployeeOpen] = useState(() => (location.state as { employeeLogin?: boolean } | null)?.employeeLogin ?? isEmployeeLoginPreferred())
  const card = useRef<HTMLDivElement>(null)
  const flipGesture = useRef<{ x: number; y: number; allowed: boolean } | null>(null)
  const [revealInset, setRevealInset] = useState<RevealInset | null>(null)
  const [revealElapsed, setRevealElapsed] = useState(false)
  const isRevealing = isAuthenticated && revealInset !== null
  useEffect(() => {
    if (!isRevealing || reduceMotion) return
    // The transition is cosmetic. Routing continues even if the animation stalls.
    const timer = window.setTimeout(() => setRevealElapsed(true), REVEAL_DURATION_MS)
    return () => window.clearTimeout(timer)
  }, [isRevealing, reduceMotion])
  const [support, setSupport] = useState<AuthSupportKind | null>(null)
  const requestedFrom = (location.state as { from?: string } | null)?.from ?? ROUTES.HOME
  const previousFace = useRef(employeeOpen)
  useEffect(() => {
    if (previousFace.current === employeeOpen) return
    previousFace.current = employeeOpen
    const delay = window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 0 : 560
    const timer = window.setTimeout(() => document.getElementById(employeeOpen ? 'employee-code' : 'username')?.focus(), delay)
    return () => window.clearTimeout(timer)
  }, [employeeOpen])
  function showDealer() {
    setEmployeeOpen(false)
    if ((location.state as { employeeLogin?: boolean } | null)?.employeeLogin) navigate(ROUTES.LOGIN, { replace: true, state: { from: requestedFrom } })
  }
  function flipCard() { if (employeeOpen) showDealer(); else setEmployeeOpen(true) }
  function startFlipGesture(event: PointerEvent<HTMLDivElement>) {
    const target = event.target
    // A selection can end outside its input and produce a click on the card itself.
    // Remember where the gesture started instead of relying on the final click target or window selection.
    flipGesture.current = { x: event.clientX, y: event.clientY,
      allowed: event.isPrimary && event.button === 0 && target instanceof Element && !target.closest(INTERACTIVE_CARD_TARGET) }
  }
  function moveFlipGesture(event: PointerEvent<HTMLDivElement>) {
    const gesture = flipGesture.current
    if (gesture && Math.hypot(event.clientX - gesture.x, event.clientY - gesture.y) > 6) gesture.allowed = false
  }
  function flipFromCard(event: MouseEvent<HTMLElement>) {
    const gesture = flipGesture.current
    flipGesture.current = null
    const target = event.target
    if (!gesture?.allowed || !(target instanceof Element) || target.closest(INTERACTIVE_CARD_TARGET)) return
    if (window.getSelection()?.toString().trim()) return
    flipCard()
  }
  function flipFromKeyboard(event: KeyboardEvent<HTMLElement>) {
    if (event.target !== event.currentTarget || !['Enter', ' '].includes(event.key)) return
    event.preventDefault(); flipCard()
  }
  // HomeRedirect opens the requested page when the signed-in role may open it, otherwise the role's start page.
  const toHome = { replace: true, state: { from: requestedFrom } }
  function enterWorkspace(response: LoginResponse) {
    const bounds = card.current?.getBoundingClientRect()
    setRevealElapsed(false)
    setRevealInset(bounds && !reduceMotion
      ? { x: bounds.left + bounds.width / 2 - innerWidth / 2, y: bounds.top + bounds.height / 2 - innerHeight / 2, scaleX: bounds.width / innerWidth, scaleY: bounds.height / innerHeight }
      : null)
    login(response)
    const name = isDealerAccount(response.user.roles) ? '' : response.user.fullName?.trim()
    showFeedback({
      key: `login-${performance.now()}`,
      status: 'success',
      message: name ? t('welcomeBackNamed', { name }) : t('welcomeBack'),
    })
  }

  if (isAuthenticated && !isRevealing) {
    return <><LoadingScreen /><Navigate to={ROUTES.HOME} {...toHome} /></>
  }

  const credit = <footer className="mt-auto flex items-center justify-center gap-2 pt-4 text-xs text-muted-foreground">
    <span>{t('developedBy')}</span>
    <BrandLogo brand="vnoptictech" removeWhite className="w-16 shrink-0" />
  </footer>

  return <>
    <span id="login-flip-hint" className="sr-only">{t('flipCardHint')}</span>
    <div ref={card} className="auth-flip-scene" inert={isRevealing}
      onPointerDownCapture={startFlipGesture} onPointerMoveCapture={moveFlipGesture} onPointerCancelCapture={() => { flipGesture.current = null }}>
      <div className="auth-flipper" data-face={employeeOpen ? 'employee' : 'dealer'}>
        <section className="auth-glass-card auth-flip-face auth-flip-front cursor-pointer outline-none focus-visible:ring-2 focus-visible:ring-brand focus-visible:ring-offset-2" tabIndex={0} onClick={flipFromCard} onKeyDown={flipFromKeyboard} aria-describedby="login-flip-hint" inert={employeeOpen} aria-hidden={employeeOpen} aria-labelledby="dealer-signin-title">
          <div className="mb-6 flex justify-center"><AuthBrand compact /></div>
          <h1 id="dealer-signin-title" className="text-center text-[28px] font-semibold leading-tight tracking-tight text-brand">{t('title')}</h1>
          <p className="mt-3 text-sm leading-6 text-muted-foreground">{t('description')}</p>
          <LoginForm onSuccess={enterWorkspace} onForgot={FORGOT_PASSWORD_ENABLED ? () => navigate(ROUTES.FORGOT_PASSWORD, { state: location.state }) : undefined} />
          <div className="my-5 flex items-center gap-4"><Separator className="flex-1" /><span className="text-sm text-muted-foreground">{t('or')}</span><Separator className="flex-1" /></div>
          <Button size="lg" variant="outline" fullWidth onPress={() => setEmployeeOpen(true)}>{t('employeeLogin')}</Button>
          <div className="mt-2 flex justify-center"><Button variant="ghost" size="sm" onPress={() => setSupport('support')} className="auth-text-action h-auto max-w-full whitespace-normal py-2 text-xs text-muted-foreground">{t('assistance')}</Button></div>
          {credit}
        </section>
        <section className="auth-glass-card auth-flip-face auth-flip-back cursor-pointer outline-none focus-visible:ring-2 focus-visible:ring-brand focus-visible:ring-offset-2" tabIndex={0} onClick={flipFromCard} onKeyDown={flipFromKeyboard} aria-describedby="login-flip-hint" inert={!employeeOpen} aria-hidden={!employeeOpen} aria-labelledby="employee-signin-title">
          <div className="mb-6 flex justify-center"><AuthBrand compact /></div>
          <h1 id="employee-signin-title" className="mb-4 text-center text-[28px] font-semibold leading-tight tracking-tight text-brand">{t('employeeLogin')}</h1>
          <EmployeeLoginForm onClose={showDealer} onSuccess={enterWorkspace} />
          {credit}
        </section>
      </div>
    </div>
    {isRevealing && (revealElapsed || reduceMotion) && <Navigate to={ROUTES.HOME} {...toHome} />}
    {/* Own AnimatePresence: AuthLayout's <AnimatePresence initial={false}> passes "skip the initial state" down to every motion
        element of the page (portals included), so without this scope the panel jumped straight to full screen whenever /login
        was the first page loaded (user 19/11: "lúc có lúc không"). */}
    {createPortal(<AnimatePresence>
      {isRevealing && revealInset && <motion.div key="reveal"
        className="auth-workspace-reveal"
        initial={{ ...revealInset, opacity: 0.4 }}
        animate={{ x: 0, y: 0, scaleX: 1, scaleY: 1, opacity: 1 }}
        transition={{ duration: REVEAL_DURATION_MS / 1000, ease: [0.22, 1, 0.36, 1], opacity: { duration: 0.12 } }}
      >
        {revealElapsed && <div className="grid h-full place-items-center" role="status"><LoadingScreen /></div>}
      </motion.div>}
    </AnimatePresence>, document.body)}
    <AuthSupportDialog kind={support} onClose={() => setSupport(null)} />
  </>
}
