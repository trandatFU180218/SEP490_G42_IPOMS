import { Button } from '@heroui/react'
import { useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { AppModal } from '@/components/common/AppModal'
import { ROUTES } from '@/constants/routes'
import { useAuth } from '@/hooks/useAuth'
import { useStationIdleMinutes } from '../hooks/useJobs'
import { runStationTimeouts } from '../hooks/useStationTimeout'

const WARNING_SECONDS = 30
const ACTIVITY_EVENTS = ['pointerdown', 'keydown', 'wheel', 'touchstart'] as const

/**
 * Shared shop-floor device: after the IDLE parameter (minutes) without input the worker is signed out
 * and the PIN sign-in opens for the next person. Rendered once by layouts/AppShell (station layout) for every station screen; screens
 * register what to clear first with useStationTimeout. A warning appears WARNING_SECONDS before.
 */
export function StationIdleGuard() {
  const { t } = useTranslation('production')
  const { logout } = useAuth()
  const navigate = useNavigate()
  const minutes = useStationIdleMinutes()
  const lastActivity = useRef(0)
  const [secondsLeft, setSecondsLeft] = useState<number | null>(null)

  useEffect(() => {
    lastActivity.current = Date.now()
    const touch = () => { lastActivity.current = Date.now(); setSecondsLeft(null) }
    ACTIVITY_EVENTS.forEach(name => window.addEventListener(name, touch, { passive: true }))
    const timer = window.setInterval(() => {
      const left = Math.ceil((lastActivity.current + minutes * 60_000 - Date.now()) / 1000)
      if (left <= 0) {
        window.clearInterval(timer)
        // UC-WK-01 step 5.4: the next worker starts with an empty scan list.
        runStationTimeouts()
        logout()
        navigate(ROUTES.LOGIN, { replace: true, state: { employeeLogin: true } })
      } else {
        setSecondsLeft(left <= WARNING_SECONDS ? left : null)
      }
    }, 1000)
    return () => {
      window.clearInterval(timer)
      ACTIVITY_EVENTS.forEach(name => window.removeEventListener(name, touch))
    }
  }, [minutes, logout, navigate])

  return <AppModal open={secondsLeft !== null} onClose={() => { lastActivity.current = Date.now(); setSecondsLeft(null) }} title={t('worker.idle.title')}>
    <div className="grid gap-5">
      <p className="text-sm leading-6 text-muted-foreground" aria-live="polite">{t('worker.idle.description', { count: secondsLeft ?? 0 })}</p>
      <div className="flex justify-end">
        <Button variant="primary" onPress={() => { lastActivity.current = Date.now(); setSecondsLeft(null) }}>{t('worker.idle.stay')}</Button>
      </div>
    </div>
  </AppModal>
}
