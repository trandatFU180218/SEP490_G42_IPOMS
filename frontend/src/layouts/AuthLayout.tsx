import { Glasses } from 'lucide-react'
import { Outlet } from 'react-router'

/** Centered card for login / forgot password pages. */
export function AuthLayout() {
  return (
    <div className="flex min-h-svh flex-col items-center justify-center bg-muted/40 px-4 py-10">
      <div className="mb-6 flex items-center gap-2 text-2xl font-semibold text-primary">
        <Glasses className="size-8" />
        IPOMS
      </div>
      <div className="w-full max-w-sm">
        <Outlet />
      </div>
      <p className="mt-8 text-center text-xs text-muted-foreground">
        Hệ thống quản lý sản xuất và vận hành nhà máy tròng kính
      </p>
    </div>
  )
}
