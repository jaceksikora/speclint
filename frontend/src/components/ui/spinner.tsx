import * as React from "react"
import { cn } from "cn"
import { LoaderCircle } from "lucide-react"

/** Decorative. The text beside it says what is happening. */
function Spinner({
  className,
  ...props
}: React.ComponentProps<typeof LoaderCircle>) {
  return (
    <LoaderCircle
      data-slot="spinner"
      className={cn("size-4 shrink-0 motion-safe:animate-spin", className)}
      {...props}
      aria-hidden="true"
    />
  )
}

export { Spinner }
