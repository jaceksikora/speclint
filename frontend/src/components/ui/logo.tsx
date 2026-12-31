import * as React from "react"
import { cn } from "cn"

/** Decorative. The name "SpecLint" always stands beside it. Keep public/favicon.svg the same shape. */
function Logo({ className, ...props }: React.ComponentProps<"svg">) {
  return (
    <svg
      data-slot="logo"
      viewBox="0 0 96 110"
      className={cn("h-10 w-auto shrink-0", className)}
      {...props}
      aria-hidden="true"
    >
      <path fill="#8447fb" d="M0 45h96v61a4 4 0 0 1-4 4H4a4 4 0 0 1-4-4Z" />
      <path fill="#9559fc" d="M48 0q2 0 4 2L94 41q2 2 2 4H48Z" />
      <path fill="#b789f7" d="M48 0q-2 0-4 2L2 41q-2 2-2 4h48Z" />
      <path
        fill="none"
        stroke="#100a2e"
        strokeWidth="8.5"
        d="m28 71 15 14 26-25"
      />
    </svg>
  )
}

/** The logo with the product name. The text size of `className` also sizes the logo. */
function Brand({ className, ...props }: React.ComponentProps<"span">) {
  return (
    <span
      data-slot="brand"
      className={cn(
        "inline-flex items-center gap-[0.6em] text-2xl font-semibold tracking-tight",
        className
      )}
      {...props}
    >
      <Logo className="h-[1.25em]" />
      SpecLint
    </span>
  )
}

export { Brand, Logo }
