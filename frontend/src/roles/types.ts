import type { ComponentType } from 'react'
import type { LucideIcon } from 'lucide-react'
import type { Role } from '@/constants/permissions'

export type NavigationGroup = 'work' | 'quality' | 'finance' | 'reports' | 'admin' | 'catalog'

/** Which shell renders the screen: MainLayout (sidebar/header) or StationLayout (shop-floor tablets). */
export type ScreenLayout = 'main' | 'station'

export type PageLoader = () => Promise<ComponentType>

export interface ScreenNav {
  /** Key in locales/{vi,en}/navigation.json. */
  labelKey: string
  icon: LucideIcon
  group: NavigationGroup
  /** Use case / Report 3 reference. */
  source: string
}

export interface RoleScreen {
  path: string
  /** Defaults to "main". */
  layout?: ScreenLayout
  /** Omitted while the screen is not built: the shared "planned" page is shown. */
  load?: PageLoader
  /** Restricts this screen to an explicitly identified Dealer Head Office account. */
  headOfficeOnly?: boolean
  /** Navigation translation key for a planned screen without a menu entry. */
  titleKey?: string
  /** Menu entry. Omitted for screens opened from another screen. */
  nav?: ScreenNav
}

/**
 * Everything one role can open. Route access, the sidebar and the start page are all derived from these modules,
 * so `roles/<role>/routes.ts` is the single place that answers "what does this role see?".
 */
export interface RoleModule {
  role: Role
  /** Other roles that open the same module (DB V11: a BRANCH account uses the dealer screens). */
  alsoFor?: readonly Role[]
  /** Start page after login. */
  home: string
  screens: RoleScreen[]
}
