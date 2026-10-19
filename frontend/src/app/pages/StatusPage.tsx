import { Link } from 'react-router'
import { Button } from '@/components/ui/button'
import { ROUTES } from '@/constants/routes'

interface StatusPageProps {
  code: string
  title: string
  description: string
}

/** Full-page message for 403 / 404 / unexpected errors. */
export function StatusPage({ code, title, description }: StatusPageProps) {
  return (
    <div className="flex min-h-svh flex-col items-center justify-center gap-3 px-4 text-center">
      <p className="text-5xl font-bold text-primary">{code}</p>
      <h1 className="text-xl font-semibold">{title}</h1>
      <p className="max-w-md text-muted-foreground">{description}</p>
      <Button asChild className="mt-4">
        <Link to={ROUTES.HOME}>Về trang chủ</Link>
      </Button>
    </div>
  )
}

export function ForbiddenPage() {
  return <StatusPage code="403" title="Không có quyền truy cập" description="Tài khoản của bạn không được phép xem trang này." />
}

export function NotFoundPage() {
  return <StatusPage code="404" title="Không tìm thấy trang" description="Đường dẫn không tồn tại hoặc đã bị thay đổi." />
}

export function RouteErrorPage() {
  return <StatusPage code="Lỗi" title="Đã xảy ra lỗi" description="Vui lòng tải lại trang hoặc liên hệ quản trị viên." />
}
