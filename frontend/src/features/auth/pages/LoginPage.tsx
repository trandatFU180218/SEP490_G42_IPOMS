import { Navigate, useLocation, useNavigate } from 'react-router'
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card'
import { ROUTES } from '@/constants/routes'
import { useAuth } from '@/hooks/useAuth'
import { LoginForm } from '../components/LoginForm'

export function LoginPage() {
  const { isAuthenticated } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  // ProtectedRoute stores the page the user tried to open, so we can return there after login.
  const from = (location.state as { from?: string } | null)?.from ?? ROUTES.HOME

  if (isAuthenticated) {
    return <Navigate to={from} replace />
  }

  return (
    <Card>
      <CardHeader>
        <CardTitle>Đăng nhập</CardTitle>
        <CardDescription>Sử dụng tài khoản được cấp bởi quản trị viên</CardDescription>
      </CardHeader>
      <CardContent>
        <LoginForm onSuccess={() => navigate(from, { replace: true })} />
      </CardContent>
    </Card>
  )
}
