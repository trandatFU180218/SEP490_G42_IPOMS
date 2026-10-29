import { useTranslation } from 'react-i18next'
import { LogOut } from 'lucide-react'
import { Button } from '@/components/ui/button'
import { useAuth } from '@/hooks/useAuth'
import { getInitials } from '@/utils/string'

export function UserMenu() {
  const { t } = useTranslation()
  const { user, logout } = useAuth()
  if (!user) return null

  return (
    <div className="flex items-center gap-3">
      <div className="hidden text-right sm:block">
        <p className="text-sm leading-tight font-medium">{user.fullName}</p>
        <p className="text-xs text-muted-foreground">{user.roles.join(', ')}</p>
      </div>
      <span className="flex size-9 items-center justify-center rounded-full bg-primary text-sm font-semibold text-primary-foreground">
        {getInitials(user.fullName || user.username)}
      </span>
      <Button variant="ghost" size="icon" onClick={logout} aria-label={t('signOut')} title={t('signOut')}>
        <LogOut />
      </Button>
    </div>
  )
}
