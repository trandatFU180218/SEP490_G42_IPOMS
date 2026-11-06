import { Dropdown } from '@heroui/react'
import { ChevronDown, LogOut, Settings, UserRound } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router'
import { LogoutDialog } from './LogoutDialog'
import { hasInternalSidebar } from '../navigation'
import { ROUTES } from '@/constants/routes'
import { useAuth } from '@/hooks/useAuth'

export function UserMenu() {
  const { t } = useTranslation(); const { user } = useAuth(); const navigate = useNavigate()
  const [confirm, setConfirm] = useState(false)
  if (!user) return null
  if (hasInternalSidebar(user.roles)) return <div className="flex h-10 min-w-0 items-center gap-2 px-2 text-primary">
    <span className="flex size-8 shrink-0 items-center justify-center overflow-hidden rounded-md border border-border">{user.avatarUrl ? <img src={user.avatarUrl} alt="" className="size-full object-cover" /> : <UserRound size={18} aria-hidden="true" />}</span>
    <span className="hidden min-w-0 sm:block"><span className="block max-w-40 truncate text-sm font-medium">{user.fullName || user.username}</span><span className="mt-0.5 block max-w-40 truncate text-xs text-muted-foreground">{user.roles.map(role => t(`navigation:roles.${role}`, { defaultValue: role })).join(' · ')}</span></span>
  </div>
  return <>
    <Dropdown>
      <Dropdown.Trigger aria-label={t('accountMenu')} className="flex h-10 items-center gap-2 rounded-md px-2 text-primary outline-none transition-colors hover:bg-ice focus-visible:ring-2 focus-visible:ring-highlight">
        <span className="flex size-8 items-center justify-center overflow-hidden rounded-md border border-border">{user.avatarUrl ? <img src={user.avatarUrl} alt="" className="size-full object-cover" /> : <UserRound size={18} aria-hidden="true" />}</span>
        <span className="hidden max-w-40 truncate text-sm font-medium sm:inline">{user.fullName || user.username}</span>
        <ChevronDown size={14} aria-hidden="true" />
      </Dropdown.Trigger>
      <Dropdown.Popover placement="bottom end" className="account-menu w-64 rounded-md border border-border p-2">
        <div className="mb-2 border-b border-border px-3 py-3 text-foreground"><p className="truncate text-sm font-medium">{user.fullName || user.username}</p><p className="mt-1 truncate text-xs text-steel">{user.roles.join(' · ')}</p></div>
        <Dropdown.Menu aria-label={t('accountMenu')}>
          <Dropdown.Item className="text-primary hover:bg-ice data-[hovered=true]:bg-ice data-[focused=true]:bg-ice" id="account" textValue={t('manageAccount')} onAction={() => navigate(ROUTES.ACCOUNT)}><Settings size={17} aria-hidden="true" />{t('manageAccount')}</Dropdown.Item>
          <Dropdown.Item id="logout" textValue={t('signOut')} onAction={() => setConfirm(true)} className="text-destructive hover:bg-destructive/10 data-[hovered=true]:bg-destructive/10 data-[focused=true]:bg-destructive/10"><LogOut size={17} aria-hidden="true" />{t('signOut')}</Dropdown.Item>
        </Dropdown.Menu>
      </Dropdown.Popover>
    </Dropdown>
    <LogoutDialog open={confirm} onClose={() => setConfirm(false)} />
  </>
}
