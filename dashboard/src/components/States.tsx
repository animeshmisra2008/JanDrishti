import type { ReactNode } from "react";
import { AlertTriangle, Inbox, RefreshCw } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { getErrorMessage, isApiError } from "@/lib/api";
import { cn } from "@/lib/utils";

export function ErrorState({
  error,
  onRetry,
  title = "Could not load data",
  className,
}: {
  error: unknown;
  onRetry?: () => void;
  title?: string;
  className?: string;
}) {
  const requestId = isApiError(error) ? error.requestId : null;
  const code = isApiError(error) ? error.code : null;
  return (
    <Card className={cn("border-red-200 bg-red-50/50", className)} role="alert">
      <div className="flex flex-col items-start gap-4 p-6 sm:flex-row sm:items-center sm:justify-between">
        <div className="flex items-start gap-3">
          <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-red-100 text-red-700">
            <AlertTriangle className="h-5 w-5" aria-hidden="true" />
          </div>
          <div className="space-y-1">
            <p className="font-semibold text-navy-900">{title}</p>
            <p className="text-sm text-red-800">{getErrorMessage(error)}</p>
            {code || requestId ? (
              <p className="text-xs text-muted-foreground">
                {code ? <span className="font-mono">{code}</span> : null}
                {code && requestId ? " · " : null}
                {requestId ? <span>Request {requestId}</span> : null}
              </p>
            ) : null}
          </div>
        </div>
        {onRetry ? (
          <Button variant="outline" onClick={onRetry} className="shrink-0">
            <RefreshCw aria-hidden="true" />
            Retry
          </Button>
        ) : null}
      </div>
    </Card>
  );
}

export function EmptyState({
  title,
  description,
  action,
  icon,
  className,
}: {
  title: string;
  description: string;
  action?: ReactNode;
  icon?: ReactNode;
  className?: string;
}) {
  return (
    <div className={cn("flex flex-col items-center justify-center px-6 py-16 text-center", className)}>
      <div className="mb-4 flex h-14 w-14 items-center justify-center rounded-2xl bg-navy-50 text-navy-500">
        {icon ?? <Inbox className="h-7 w-7" aria-hidden="true" />}
      </div>
      <p className="text-base font-semibold text-navy-900">{title}</p>
      <p className="mt-1 max-w-md text-sm text-muted-foreground">{description}</p>
      {action ? <div className="mt-5">{action}</div> : null}
    </div>
  );
}
