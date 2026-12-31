import * as React from "react"
import { cn } from "cn"

import googleG from "@/assets/google-g.png"

/**
 * Google's light "Sign in with Google" button at 1.4 times its base size, or twice on wide screens. The colors, border, font,
 * spacing and logo follow https://developers.google.com/identity/branding-guidelines, so they are
 * fixed here instead of using the app's tokens.
 */
function GoogleButton({ className, ...props }: React.ComponentProps<"a">) {
  return (
    <a
      data-slot="google-button"
      className={cn(
        "flex min-h-14 w-full items-center justify-center gap-3.5 rounded-lg border border-[#747775] bg-white px-4 font-google text-xl leading-7 font-medium text-[#1f1f1f] xl:min-h-20 xl:gap-5 xl:text-[1.75rem] xl:leading-10 focus-visible:rounded-lg focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ring",
        className
      )}
      {...props}
    >
      <img src={googleG} alt="" className="size-7 shrink-0 xl:size-10" />
      Sign in with Google
    </a>
  )
}

export { GoogleButton }
