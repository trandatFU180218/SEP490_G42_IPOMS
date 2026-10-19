import { Spinner } from '@/components/ui/spinner'

export function LoadingScreen({ message = 'Đang tải...' }: { message?: string }) {
  return (
    <div className="flex min-h-[50vh] flex-1 items-center justify-center gap-3 text-muted-foreground">
      <Spinner className="size-5" />
      <span>{message}</span>
    </div>
  )
}
