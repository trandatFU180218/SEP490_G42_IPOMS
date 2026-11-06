import type { ComponentType } from 'react'
import { Navigate, createBrowserRouter, RouterProvider, type RouteObject } from 'react-router'
import { LoadingScreen } from '@/components/common/LoadingScreen'
import type { Permission } from '@/constants/permissions'
import { ROUTES } from '@/constants/routes'
import { AuthLayout } from '@/layouts/AuthLayout'
import { AccountLayout } from '@/layouts/AccountLayout'
import { MainLayout } from '@/layouts/MainLayout'
import { StationLayout } from '@/layouts/StationLayout'
import { NAV_ITEMS } from '@/layouts/navigation'
import { SessionFrame } from './SessionFrame'
import { HomeRedirect } from './HomeRedirect'
import { ForbiddenPage, NotFoundPage, RouteErrorPage } from './pages/StatusPage'
import { ProtectedRoute } from './ProtectedRoute'

/** Lazy-loads a feature page so each feature becomes its own JS chunk. */
function page(load: () => Promise<ComponentType>): Pick<RouteObject, 'lazy'> {
  return { lazy: async () => ({ Component: await load() }) }
}

/** A route that requires `permission`. */
function guarded(path: string, permission: Permission, load: () => Promise<ComponentType>): RouteObject {
  return {
    element: <ProtectedRoute permission={permission} />,
    children: [{ path, ...page(load) }],
  }
}

const existingPaths: readonly string[] = [ROUTES.ORDERS, ROUTES.DEALERS, ROUTES.PRODUCTION, ROUTES.QC, ROUTES.SHIPPING, ROUTES.KPI_REPORTS, ROUTES.USERS, ROUTES.STATION_PRODUCTION, ROUTES.STATION_QC]
const destinationPages: Record<string, () => Promise<ComponentType>> = {
  '/roles': () => import('@/features/access-control').then(m => m.RoleManagementPage),
  '/employees': () => import('@/features/employees').then(m => m.EmployeeListPage),
  '/catalog/products': () => import('@/features/catalog').then(m => m.ProductCatalogPage),
  '/pricing': () => import('@/features/pricing').then(m => m.PriceListPage),
  '/settings': () => import('@/features/settings').then(m => m.SystemSettingsPage),
  '/warranties': () => import('@/features/warranties').then(m => m.WarrantyListPage),
}
const plannedNavigationRoutes: RouteObject[] = NAV_ITEMS.filter(item => !existingPaths.includes(item.path)).map(item => ({
  element: <ProtectedRoute allowedRoles={item.roles} />,
  children: [{ path: item.path, ...page(destinationPages[item.path] ?? (() => import('./pages/NavigationPage').then(m => m.NavigationPage))) }],
}))

const router = createBrowserRouter([
  {
    element: <SessionFrame />,
    hydrateFallbackElement: <LoadingScreen />,
    errorElement: <RouteErrorPage />,
    children: [
      {
        element: <AuthLayout />,
        children: [
          { path: ROUTES.LOGIN, ...page(() => import('@/features/auth').then((m) => m.LoginPage)) },
          { path: ROUTES.FORGOT_PASSWORD, ...page(() => import('@/features/auth').then((m) => m.ForgotPasswordPage)) },
          { path: ROUTES.RESET_PASSWORD, ...page(() => import('@/features/auth').then((m) => m.ResetPasswordPage)) },
          { path: ROUTES.EMPLOYEE_LOGIN, element: <Navigate to={ROUTES.LOGIN} replace state={{ employeeLogin: true }} /> },
        ],
      },
      {
        // Everything below requires login
        element: <ProtectedRoute />,
        children: [
          { element: <AccountLayout />, children: [{ path: ROUTES.ACCOUNT, ...page(() => import('@/features/auth').then(m => m.AccountPage)) }] },
          {
            element: <MainLayout />,
            children: [
              { index: true, element: <HomeRedirect /> },
              ...plannedNavigationRoutes,
              guarded(ROUTES.ORDERS, 'ORDER_VIEW', () => import('@/features/orders').then((m) => m.OrderListPage)),
              guarded(ROUTES.DEALERS, 'DEALER_VIEW', () => import('@/features/dealers').then((m) => m.DealerListPage)),
              guarded(ROUTES.PRODUCTION, 'PRODUCTION_VIEW', () =>
                import('@/features/production').then((m) => m.ProductionBoardPage),
              ),
              guarded(ROUTES.QC, 'QC_VIEW', () => import('@/features/quality').then((m) => m.QcInspectionListPage)),
              guarded(ROUTES.SHIPPING, 'SHIPPING_VIEW', () =>
                import('@/features/delivery').then((m) => m.ShipmentListPage),
              ),
              guarded(ROUTES.KPI_REPORTS, 'REPORT_VIEW', () => import('@/features/reports').then((m) => m.KpiReportPage)),
              guarded(ROUTES.USERS, 'USER_MANAGE', () => import('@/features/accounts').then((m) => m.UserListPage)),
            ],
          },
          {
            element: <StationLayout />,
            children: [
              guarded(ROUTES.STATION_PRODUCTION, 'PRODUCTION_STATION', () =>
                import('@/features/production').then((m) => m.ProductionStationPage),
              ),
              guarded(ROUTES.STATION_QC, 'QC_STATION', () => import('@/features/quality').then((m) => m.QcStationPage)),
            ],
          },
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
