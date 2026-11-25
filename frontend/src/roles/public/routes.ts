/** Screens for visitors who are not signed in (AuthLayout). */
export const publicScreens = {
  login: () => import('./pages/LoginPage').then(m => m.LoginPage),
}
