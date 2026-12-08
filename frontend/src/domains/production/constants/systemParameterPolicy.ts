/**
 * Groups of System Parameters (UC-SA-13 step 2, GBR-SA-06). DB V11 system_parameter has no group column: the screen
 * groups the keys here. A key missing from this map shows under OTHER.
 */
export const PARAMETER_GROUPS = ['CREDIT', 'PAYMENT', 'DISCOUNT', 'ORDER', 'SECURITY', 'DASHBOARD', 'OTHER'] as const
export type ParameterGroup = (typeof PARAMETER_GROUPS)[number]

export const PARAMETER_GROUP_OF: Record<string, ParameterGroup> = {
  MIN_CREDIT_LIMIT: 'CREDIT', MAX_CREDIT_LIMIT: 'CREDIT', CREDIT_WARNING_PERCENT: 'CREDIT',
  DEFAULT_PAYMENT_TERM_DAYS: 'PAYMENT', FACTORY_BANK_NAME: 'PAYMENT', FACTORY_BANK_ACCOUNT_NO: 'PAYMENT', FACTORY_BANK_ACCOUNT_NAME: 'PAYMENT',
  DUE_SOON_PAYMENT_DAYS: 'PAYMENT',
  MAX_DISCOUNT_PERCENT: 'DISCOUNT',
  DUE_SOON_DAYS: 'ORDER',
  LOGIN_LOCK_THRESHOLD: 'SECURITY', LOGIN_LOCK_MINUTES: 'SECURITY', STATION_IDLE_MINUTES: 'SECURITY',
  DEFECT_RATE_TARGET_PERCENT: 'DASHBOARD', DASHBOARD_ALERT_PERCENT: 'DASHBOARD', DASHBOARD_ALERT_MIN_LENSES: 'DASHBOARD', DASHBOARD_MIN_SAMPLE: 'DASHBOARD',
}

/** Business rule that reads each key (shown in the "Used by" column). */
export const PARAMETER_RULE: Record<string, string> = {
  MIN_CREDIT_LIMIT: 'GBR-AC-04', MAX_CREDIT_LIMIT: 'GBR-AC-04', CREDIT_WARNING_PERCENT: 'GBR-AC-07, GBR-CM-17', DEFAULT_PAYMENT_TERM_DAYS: 'GBR-AC-06',
  FACTORY_BANK_NAME: 'GBR-SL-14', FACTORY_BANK_ACCOUNT_NO: 'GBR-SL-14', FACTORY_BANK_ACCOUNT_NAME: 'GBR-SL-14', MAX_DISCOUNT_PERCENT: 'GBR-CM-19',
  DUE_SOON_DAYS: 'GBR-CM-27', LOGIN_LOCK_THRESHOLD: 'GBR-AU', LOGIN_LOCK_MINUTES: 'GBR-AU', STATION_IDLE_MINUTES: 'GBR-WK-02',
  DUE_SOON_PAYMENT_DAYS: 'GBR-SL-37',
  DEFECT_RATE_TARGET_PERCENT: 'GBR-DR-04', DASHBOARD_ALERT_PERCENT: 'GBR-DR-04', DASHBOARD_ALERT_MIN_LENSES: 'GBR-DR-04', DASHBOARD_MIN_SAMPLE: 'GBR-DR-04',
}

export const PARAMETER_REASON_MAX = 255
/**
 * 422 of PUT /system-parameters/{key} (BE ErrorCode, AdminSystemParameterServiceImpl.validateAffectedDealers): dealers outside
 * the new credit limit range. The count is only in the message ("{0} existing dealer(s) ..."); send again with the confirmation.
 */
export const AFFECTS_DEALERS = 'PARAMETER_AFFECTED_DEALERS_CONFIRMATION_REQUIRED'
/** Number of affected dealers read from the BE message of AFFECTS_DEALERS. */
export const affectedDealerCount = (message: string) => Number(/\d+/.exec(message)?.[0] ?? 0)
