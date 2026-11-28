import { Navigate, createBrowserRouter, RouterProvider } from 'react-router'
import { FORGOT_PASSWORD_ENABLED } from '@/constants/config'
import { LoadingScreen } from '@/components/common/LoadingScreen'
import { ROUTES } from '@/constants/routes'
import { AuthLayout } from '@/layouts/AuthLayout'
import { AccountLayout } from '@/layouts/AccountLayout'
import { MainLayout } from '@/layouts/MainLayout'
import { StationLayout } from '@/layouts/StationLayout'
import { commonScreens, publicScreens } from '@/roles'
import { SessionFrame } from './SessionFrame'
import { HomeRedirect } from './HomeRedirect'
import { ForbiddenPage, NotFoundPage, RouteErrorPage } from './pages/StatusPage'
import { ProtectedRoute } from './ProtectedRoute'
import { buildRoleRoutes, page } from './roleRoutes'

// Screens and their roles are declared in src/roles/<role>/routes.ts; this file only places them in layouts.
const router = createBrowserRouter([
  {
    element: <SessionFrame />,
    hydrateFallbackElement: <LoadingScreen />,
    errorElement: <RouteErrorPage />,
    children: [
      {
        element: <AuthLayout />,
        children: [
          { path: ROUTES.LOGIN, ...page(publicScreens.login) },
          // Forgotten password hidden for now (FORGOT_PASSWORD_ENABLED): its URLs go back to the sign-in.
          { path: ROUTES.FORGOT_PASSWORD, ...(FORGOT_PASSWORD_ENABLED ? page(publicScreens.forgotPassword) : { element: <Navigate to={ROUTES.LOGIN} replace /> }) },
          { path: ROUTES.RESET_PASSWORD, ...(FORGOT_PASSWORD_ENABLED ? page(publicScreens.resetPassword) : { element: <Navigate to={ROUTES.LOGIN} replace /> }) },
          { path: ROUTES.EMPLOYEE_LOGIN, element: <Navigate to={ROUTES.LOGIN} replace state={{ employeeLogin: true }} /> },
        ],
      },
      {
        // Everything below requires login
        element: <ProtectedRoute />,
        children: [
          { element: <AccountLayout />, children: [{ path: ROUTES.ACCOUNT, ...page(commonScreens.account) }] },
          { element: <MainLayout />, children: [{ index: true, element: <HomeRedirect /> }, ...buildRoleRoutes('main')] },
          { element: <StationLayout />, children: buildRoleRoutes('station') },
        ],
      },
      { path: ROUTES.FORBIDDEN, element: <ForbiddenPage /> },
      { path: '*', element: <NotFoundPage /> },
    ],
  },
])

export function AppRouter() {
  return <RouterProvider router={router} />
}
