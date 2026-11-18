const KEY = 'ipoms.auth.loginMode'
let employeePreferred: boolean | undefined

/** UI preference only; contains no credentials or session tokens. */
export function isEmployeeLoginPreferred(): boolean {
  if (employeePreferred !== undefined) return employeePreferred
  try { employeePreferred = sessionStorage.getItem(KEY) === 'employee' } catch { employeePreferred = false }
  return employeePreferred
}

export function rememberLoginMode(employee: boolean) {
  employeePreferred = employee
  try { sessionStorage.setItem(KEY, employee ? 'employee' : 'dealer') } catch { /* Keep the preference in memory when storage is unavailable. */ }
}
