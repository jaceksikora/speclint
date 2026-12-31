import * as React from "react"
import { cn } from "cn"

/** Decorative. The name "SpecLint" always stands beside it. Keep public/favicon.svg the same shape. */
function Logo({ className, ...props }: React.ComponentProps<"svg">) {
  return (
    <svg
      data-slot="logo"
      viewBox="0 0 96 88"
      className={cn("h-10 w-auto shrink-0", className)}
      {...props}
      aria-hidden="true"
    >
      <path fill="#8447fb" d="M0 36h96v48a4 4 0 0 1-4 4H4a4 4 0 0 1-4-4Z" />
      <path fill="#9559fc" d="M48 0q2 0 4 1.5L94 33q2 1.5 2 3H48Z" />
      <path fill="#b789f7" d="M48 0q-2 0-4 1.5L2 33q-2 1.5-2 3h48Z" />
      <path
        fill="none"
        stroke="#100a2e"
        strokeWidth="7.5"
        d="m27.5 55.5 15.5 11.5 25.5-20"
      />
    </svg>
  )
}

export { Logo }
