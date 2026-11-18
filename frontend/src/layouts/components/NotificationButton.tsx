import { Button, Tooltip } from '@heroui/react'
import { Bell } from 'lucide-react'
import { useTranslation } from 'react-i18next'

/** Notification bell next to the account avatar. */
// PENDING: notification list / unread count not built yet (no API); the button only shows its name for now.
export function NotificationButton() {
  const { t } = useTranslation()
  return <Tooltip delay={300}>
    <Tooltip.Trigger>
      <Button isIconOnly variant="ghost" aria-label={t('notifications')} className="size-10 min-w-10 rounded-full">
        <Bell size={19} aria-hidden="true" />
      </Button>
    </Tooltip.Trigger>
    <Tooltip.Content>{t('notifications')}</Tooltip.Content>
  </Tooltip>
}
