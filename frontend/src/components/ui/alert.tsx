import * as React from "react"
import { cva, type VariantProps } from "class-variance-authority"
import { cn } from "cn"
import { CircleAlert, CircleCheck, Info, type LucideIcon, TriangleAlert } from "lucide-react"

const alertVariants = cva(
  "flex w-full items-start gap-3 rounded-lg border p-4 text-sm",
  {
    variants: {
      variant: {
        default: "bg-muted text-foreground",
        destructive:
          "border-destructive/40 bg-destructive-subtle text-destructive",
        warning: "border-warning/30 bg-warning-subtle text-warning",
        success: "border-success/30 bg-success-subtle text-success",
      },
    },
    defaultVariants: {
      variant: "default",
    },
  }
)

const ICONS = {
  default: Info,
  destructive: CircleAlert,
  warning: TriangleAlert,
  success: CircleCheck,
}

/**
 * Sets no role, so each caller decides whether and how its message is announced.
 * `icon` replaces the default icon of the variant.
 */
function Alert({
  className,
  variant,
  icon,
  children,
  ...props
}: React.ComponentProps<"div"> &
  VariantProps<typeof alertVariants> & { icon?: LucideIcon }) {
  const Icon = icon ?? ICONS[variant ?? "default"]

  return (
    <div
      data-slot="alert"
      data-variant={variant ?? "default"}
      className={cn(alertVariants({ variant }), className)}
      {...props}
    >
      <Icon aria-hidden="true" className="mt-0.5 size-4 shrink-0" />
      <div className="min-w-0 flex-1 wrap-break-word">{children}</div>
    </div>
  )
}

export { Alert, alertVariants }
