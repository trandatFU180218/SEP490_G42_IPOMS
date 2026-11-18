/** Screens every signed-in user can open, whatever the role (AccountLayout). */
export const commonScreens = {
  account: () => import('./pages/AccountPage').then(m => m.AccountPage),
}
