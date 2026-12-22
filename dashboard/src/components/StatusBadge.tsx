import { Badge, type BadgeProps } from "@/components/ui/badge";
import { STATUS_LABELS, type ReportStatus } from "@/lib/types";
import { cn } from "@/lib/utils";

const STATUS_VARIANT: Record<ReportStatus, NonNullable<BadgeProps["variant"]>> = {
  submitted: "orange",
  in_review: "blue",
  assigned: "indigo",
  in_progress: "violet",
  resolved: "amber",
  verified: "green",
  reopened: "rose",
  rejected: "slate",
};

const STATUS_DOT: Record<ReportStatus, string> = {
  submitted: "bg-orange-500",
  in_review: "bg-sky-500",
  assigned: "bg-indigo-500",
  in_progress: "bg-violet-500",
  resolved: "bg-amber-500",
  verified: "bg-emerald-500",
  reopened: "bg-rose-500",
  rejected: "bg-slate-500",
};

export function StatusBadge({
  status,
  label,
  className,
}: {
  status: ReportStatus;
  /** Override text (defaults to the operator-facing label for the status). */
  label?: string;
  className?: string;
}) {
  const variant = STATUS_VARIANT[status] ?? "slate";
  const dot = STATUS_DOT[status] ?? "bg-slate-500";
  return (
    <Badge variant={variant} className={cn("py-1", className)}>
      <span className={cn("h-1.5 w-1.5 rounded-full", dot)} aria-hidden="true" />
      {label ?? STATUS_LABELS[status] ?? status}
    </Badge>
  );
}
