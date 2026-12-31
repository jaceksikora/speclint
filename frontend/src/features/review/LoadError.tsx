import { Alert } from '@/components/ui/alert'
import { Button } from '@/components/ui/button'
import { describeError } from '@/lib/api'

interface LoadErrorProps {
  title: string
  error: Error
  onRetry: () => void
}

export function LoadError({ title, error, onRetry }: LoadErrorProps) {
  return (
    <div className="flex w-full flex-col items-start gap-4">
      <Alert variant="destructive" role="alert" className="lg:text-base">
        {title} {describeError(error)}
      </Alert>
      <Button variant="outline" onClick={onRetry}>
        Try again
      </Button>
    </div>
  )
}
