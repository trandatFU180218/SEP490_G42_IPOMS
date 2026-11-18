import { UserAvatar } from '@/components/common/UserAvatar'
import { Dropdown } from '@heroui/react'
import { ChevronDown, LogOut, Settings } from 'lucide-react'
import { useState } from 'react'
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
  if (!user) return null
  const name = user.fullName || user.username
  return <>
    <Dropdown>
      <Dropdown.Trigger aria-label={`${t('accountMenu')} · ${name}`} className={compact
        ? 'flex size-10 items-center justify-center rounded-full outline-none transition-colors hover:bg-default focus-visible:ring-2 focus-visible:ring-focus'
        : 'flex h-10 items-center gap-2 rounded-md px-1.5 text-primary outline-none transition-colors hover:bg-ice focus-visible:ring-2 focus-visible:ring-focus'}>
        <UserAvatar className="size-9 rounded-full bg-ice" size={18} />
        {!compact && <><span className="hidden max-w-40 truncate text-sm font-medium sm:inline">{name}</span><ChevronDown size={14} aria-hidden="true" /></>}
      </Dropdown.Trigger>
      <Dropdown.Popover placement="bottom end" className="w-64 p-2">
        <div className="mb-2 border-b border-border px-3 py-3 text-foreground">
          <p className="truncate text-sm font-medium">{name}</p>
          <p className="mt-1 truncate text-xs text-muted-foreground">{user.roles.map(role => t(`navigation:roles.${role === 'DEALER' && user.branchId ? 'DEALER_BRANCH' : role}`, { defaultValue: role })).join(' · ')}</p>
        </div>
        <Dropdown.Menu aria-label={t('accountMenu')} onAction={key => {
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
    <LogoutDialog open={confirm} onClose={() => setConfirm(false)} />
  </>
}
