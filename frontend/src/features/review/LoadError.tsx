import { Button } from '@/components/ui/button'
import { describeError } from '@/lib/api'

interface LoadErrorProps {
  title: string
  error: Error
  onRetry: () => void
}

export function LoadError({ title, error, onRetry }: LoadErrorProps) {
  return (
    <div className="flex flex-col items-start gap-3 text-sm">
      <p role="alert" className="text-destructive">
        {title} {describeError(error)}
      </p>
      <Button variant="outline" onClick={onRetry}>
        Try again
      </Button>
    </div>
  )
}
