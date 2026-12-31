import * as React from "react"
import { cn } from "cn"

/** The one centered column that the header, notices and signed-in pages share. */
function PageContainer({ className, ...props }: React.ComponentProps<"div">) {
  return (
    <div
      data-slot="page-container"
      className={cn("mx-auto w-full max-w-page px-4 sm:px-6 lg:px-12", className)}
      {...props}
    />
  )
}

export { PageContainer }
