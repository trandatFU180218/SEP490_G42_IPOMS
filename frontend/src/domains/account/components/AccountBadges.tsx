import { useTranslation } from 'react-i18next'
import { StatusBadge } from '@/components/common/StatusBadge'
import type { AccountStatus, EmployeeStatus, RoleType } from '@/types/account'
import { ACCOUNT_STATUS_TONE, EMPLOYEE_STATUS_TONE } from '../constants/accountPolicy'

export function AccountStatusBadge({ status }: { status: AccountStatus }) {
  const { t } = useTranslation('admin')
  return <StatusBadge tone={ACCOUNT_STATUS_TONE[status]}>{t(`accountStatus.${status}`)}</StatusBadge>
}

export function EmployeeStatusBadge({ status }: { status: EmployeeStatus }) {
  const { t } = useTranslation('admin')
  return <StatusBadge tone={EMPLOYEE_STATUS_TONE[status]}>{t(`employeeStatus.${status}`)}</StatusBadge>
}

export function RoleTypeBadge({ type }: { type: RoleType }) {
  const { t } = useTranslation('admin')
  return <StatusBadge tone={type === 'DEFAULT' ? 'neutral' : 'info'}>{t(`roleType.${type}`)}</StatusBadge>
}
