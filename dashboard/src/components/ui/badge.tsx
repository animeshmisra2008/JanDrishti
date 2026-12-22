import * as React from "react";
import { cva, type VariantProps } from "class-variance-authority";
import { cn } from "@/lib/utils";

const badgeVariants = cva(
  "inline-flex items-center gap-1.5 whitespace-nowrap rounded-full border px-2.5 py-1 text-xs font-semibold leading-none transition-colors",
  {
    variants: {
      variant: {
        default: "border-transparent bg-primary text-primary-foreground",
        secondary: "border-transparent bg-secondary text-secondary-foreground",
        outline: "border-border bg-white text-foreground",
        orange: "border-orange-200 bg-orange-50 text-orange-800",
        blue: "border-sky-200 bg-sky-50 text-sky-800",
        indigo: "border-indigo-200 bg-indigo-50 text-indigo-800",
        violet: "border-violet-200 bg-violet-50 text-violet-800",
        amber: "border-amber-200 bg-amber-50 text-amber-900",
        teal: "border-teal-200 bg-teal-50 text-teal-800",
        green: "border-emerald-200 bg-emerald-50 text-emerald-800",
        rose: "border-rose-200 bg-rose-50 text-rose-800",
        red: "border-red-200 bg-red-50 text-red-800",
        slate: "border-slate-200 bg-slate-100 text-slate-700",
      },
    },
    defaultVariants: { variant: "default" },
  },
);

export interface BadgeProps extends React.HTMLAttributes<HTMLSpanElement>, VariantProps<typeof badgeVariants> {}

function Badge({ className, variant, ...props }: BadgeProps) {
  return <span className={cn(badgeVariants({ variant }), className)} {...props} />;
}

export { Badge, badgeVariants };
