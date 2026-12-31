import * as React from "react"
import { cn } from "cn"

/**
 * Has no focus outline, because it receives focus only from code, never from the Tab key.
 * Don't pass a text color: `cn` takes `text-page-title` for a color too and would drop the size.
 */
function PageHeading({ className, ...props }: React.ComponentProps<"h2">) {
  return (
    <h2
      data-slot="page-heading"
      className={cn(
        "text-page-title font-medium tracking-tight wrap-break-word outline-none",
        className
      )}
      {...props}
    />
  )
}

export { PageHeading }
