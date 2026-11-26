/** Screens for visitors who are not signed in (AuthLayout). */
export const publicScreens = {
  login: () => import('./pages/LoginPage').then(m => m.LoginPage),
  forgotPassword: () => import('./pages/ForgotPasswordPage').then(m => m.ForgotPasswordPage),
  resetPassword: () => import('./pages/ResetPasswordPage').then(m => m.ResetPasswordPage),
}
