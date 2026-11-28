import { UserAvatar } from '@/components/common/UserAvatar'
import { Dropdown } from '@heroui/react'
import { ChevronDown, LogOut, Settings } from 'lucide-react'
import { useEffect, useRef, useState, type PointerEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { LogoutDialog } from './LogoutDialog'
import { ROUTES } from '@/constants/routes'
import { useAuth } from '@/hooks/useAuth'

/**
 * Account menu: avatar → name + roles, "Cài đặt" (/account) and "Đăng xuất" (with confirmation).
 * `compact`: avatar only (internal roles, top-right corner); otherwise avatar + name + chevron (Dealer header).
 */
export function UserMenu({ compact = false }: { compact?: boolean }) {
  const { t } = useTranslation(); const { user } = useAuth(); const navigate = useNavigate()
  const [confirm, setConfirm] = useState(false)
  const [open, setOpen] = useState(false)
  const [openedByHover, setOpenedByHover] = useState(false)
  const closeTimer = useRef<ReturnType<typeof setTimeout> | null>(null)
  const trigger = useRef<HTMLButtonElement>(null)
  const popover = useRef<HTMLDivElement>(null)
  const cancelClose = () => { if (closeTimer.current !== null) { clearTimeout(closeTimer.current); closeTimer.current = null } }
  useEffect(() => () => { if (closeTimer.current !== null) clearTimeout(closeTimer.current) }, [])
  const enterMenu = (event: PointerEvent<HTMLElement>) => {
    if (event.pointerType !== 'mouse' || confirm) return
    cancelClose()
    if (!open) { setOpenedByHover(true); setOpen(true) }
  }
  const leaveMenu = (event: PointerEvent<HTMLElement>) => {
    if (event.pointerType !== 'mouse') return
    cancelClose()
    // The popover is portalled; allow crossing its small gap without closing it.
    closeTimer.current = setTimeout(() => {
      closeTimer.current = null
      if (!trigger.current?.matches(':hover') && !popover.current?.matches(':hover')) setOpen(false)
    }, 120)
  }
  if (!user) return null
  const name = user.fullName || user.username
  return <>
    <div onPointerEnter={enterMenu} onPointerLeave={leaveMenu}>
    <Dropdown isOpen={open} onOpenChange={next => { cancelClose(); setOpenedByHover(false); setOpen(next) }}>
      <Dropdown.Trigger ref={trigger} aria-label={`${t('accountMenu')} · ${name}`} className={compact
        ? 'flex size-10 items-center justify-center rounded-full outline-none transition-colors hover:bg-default focus-visible:ring-2 focus-visible:ring-focus'
        : 'flex h-10 items-center gap-2 rounded-md px-1.5 text-primary outline-none transition-colors hover:bg-ice focus-visible:ring-2 focus-visible:ring-focus'}>
        <UserAvatar className="size-9 rounded-full bg-ice" size={18} />
        {!compact && <><span className="hidden max-w-40 truncate text-sm font-medium sm:inline">{name}</span><ChevronDown size={14} aria-hidden="true" /></>}
      </Dropdown.Trigger>
      <Dropdown.Popover ref={popover} placement="bottom end" className="account-menu-popover w-64 p-2" isNonModal onPointerEnter={enterMenu} onPointerLeave={leaveMenu}>
        <div className="mb-2 border-b border-border px-3 py-3 text-foreground">
          <p className="truncate text-sm font-medium">{name}</p>
          <p className="mt-1 truncate text-xs text-muted-foreground">{user.roles.map(role => t(`navigation:roles.${role === 'DEALER' && user.branchId ? 'DEALER_BRANCH' : role}`, { defaultValue: role })).join(' · ')}</p>
        </div>
        <Dropdown.Menu aria-label={t('accountMenu')} autoFocus={openedByHover ? false : undefined} onAction={key => {
          cancelClose(); setOpen(false)
          if (key === 'settings') navigate(ROUTES.ACCOUNT)
          else if (key === 'logout') setConfirm(true)
        }}>
          <Dropdown.Item id="settings" textValue={t('settings')} className="gap-2.5">
            <Settings size={16} aria-hidden="true" className="shrink-0" />{t('settings')}
          </Dropdown.Item>
          <Dropdown.Item id="logout" textValue={t('signOut')} className="gap-2.5 text-destructive data-[hovered=true]:bg-destructive/10 data-[focused=true]:bg-destructive/10">
            <LogOut size={16} aria-hidden="true" className="shrink-0" />{t('signOut')}
          </Dropdown.Item>
        </Dropdown.Menu>
      </Dropdown.Popover>
    </Dropdown>
    </div>
    <LogoutDialog open={confirm} onClose={() => setConfirm(false)} />
  </>
}
