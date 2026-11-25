import { Alert, Button } from '@heroui/react'
import { useTranslation } from 'react-i18next'
import { AppModal } from '@/components/common/AppModal'
import { ApiError } from '@/services/apiClient'
import { useIssueTemporaryPassword } from '../hooks/useDealerAccount'
import { TemporaryPasswordNotice } from './TemporaryPasswordNotice'

export interface TemporaryPasswordTarget { kind: 'dealer' | 'branch'; id: number; code: string; login: string }

/**
 * Issue a new temporary password (UC-SL-03 step 11.1, UC-SL-04; nhóm chốt 25/11: IPOMS sends no e-mail). The Sales confirms,
 * the server replaces the password of the head-office / branch account and returns it once. Only while the account has not
 * changed its first password (else 409 DEALER_STATUS_NOT_ALLOWED); a dealer approved by the Director gets its first password here.
 */
export function IssueTemporaryPasswordDialog({ target, onClose }: { target: TemporaryPasswordTarget; onClose: () => void }) {
  const { t } = useTranslation('dealer'); const { t: tc } = useTranslation()
  const issue = useIssueTemporaryPassword()
  const password = issue.data?.temporaryPassword
  const code = issue.error instanceof ApiError ? issue.error.code : ''
  const error = !issue.error ? null : code === 'DEALER_STATUS_NOT_ALLOWED' ? t('credentials.reissueNotAllowed')
    : code === 'FORBIDDEN' || code === 'RESOURCE_NOT_FOUND' ? tc('errors.FORBIDDEN') : t('credentials.reissueError')
  const subject = t(`credentials.${target.kind}Subject`, { code: target.code })

  if (password) return <AppModal open title={t('credentials.reissueTitle')} onClose={onClose}
    footer={<Button variant="primary" onPress={onClose}>{t('credentials.done')}</Button>}>
    <TemporaryPasswordNotice message={t('credentials.reissued', { subject })} login={target.login} password={password} />
  </AppModal>

  return <AppModal open title={t('credentials.reissueTitle')} busy={issue.isPending} onClose={() => { if (!issue.isPending) onClose() }}
    footer={<>
      <Button variant="outline" isDisabled={issue.isPending} onPress={onClose}>{t('form.back')}</Button>
      <Button variant="primary" isPending={issue.isPending} onPress={() => issue.mutate({ kind: target.kind, id: target.id })}>{t('credentials.reissue')}</Button>
    </>}>
    {error && <div className="mb-4"><Alert status="danger"><Alert.Indicator /><Alert.Content><Alert.Description>{error}</Alert.Description></Alert.Content></Alert></div>}
    <p className="text-sm leading-relaxed">{t('credentials.reissueConfirm', { subject })}</p>
  </AppModal>
}
