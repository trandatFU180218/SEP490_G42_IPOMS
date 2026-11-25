import { Alert } from '@heroui/react'
import { useTranslation } from 'react-i18next'
import { DescriptionItem, DescriptionList } from '@/components/common/DescriptionList'

/**
 * Login of a new dealer / branch account (UC-SL-03, UC-SL-04). Nhóm chốt 25/11: IPOMS sends no e-mail, so the temporary password
 * is shown once to the Sales, who hands it to the dealer; the account must change it at the first sign-in (UC-AU-03).
 */
export function TemporaryPasswordNotice({ message, login, password }: { message: string; login: string; password: string }) {
  const { t } = useTranslation('dealer')
  return <div className="grid gap-3 text-sm">
    <p>{message}</p>
    <DescriptionList columns={2}>
      <DescriptionItem label={t('credentials.login')}>{login}</DescriptionItem>
      <DescriptionItem label={t('credentials.password')}><span className="text-lg font-semibold tabular-nums tracking-widest text-foreground">{password}</span></DescriptionItem>
    </DescriptionList>
    <Alert status="warning"><Alert.Content><Alert.Description>{t('credentials.once')}</Alert.Description></Alert.Content></Alert>
  </div>
}
