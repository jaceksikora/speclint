import * as React from "react"
import { cn } from "cn"
import { Slot } from "radix-ui"

function Card({
  className,
  asChild = false,
  ...props
}: React.ComponentProps<"div"> & { asChild?: boolean }) {
  const Comp = asChild ? Slot.Root : "div"

  return (
    <Comp
      data-slot="card"
      className={cn(
        "rounded-2xl border border-highlight/60 bg-card p-4 text-card-foreground shadow-lg shadow-black/20",
        className
      )}
      {...props}
    />
  )
}

export { Card }
