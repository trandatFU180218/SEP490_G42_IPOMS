import { useTranslation } from 'react-i18next'
import { LogOut } from 'lucide-react'
import { Button } from '@heroui/react'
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
        <p className="text-xs text-current opacity-75">{user.roles.join(', ')}</p>
      </div>
      <span className="flex size-9 items-center justify-center rounded-full bg-highlight text-sm font-semibold text-primary">
        {getInitials(user.fullName || user.username)}
      </span>
      <Button variant="ghost" className="text-inherit hover:bg-background/10" isIconOnly onPress={logout} aria-label={t('signOut')}><LogOut size={18} /></Button>
    </div>
  )
}
