import * as React from "react"
import { cn } from "cn"

/** Has no focus outline, because it receives focus only from code, never from the Tab key. */
function PageHeading({ className, ...props }: React.ComponentProps<"h2">) {
  return (
    <h2
      data-slot="page-heading"
      className={cn(
        "text-xl font-semibold tracking-tight outline-none",
        className
      )}
      {...props}
    />
  )
}

export { PageHeading }
