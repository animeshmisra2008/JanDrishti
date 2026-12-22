import type { ReactNode } from "react";
import { Navigate, Outlet, useLocation } from "react-router-dom";
import { Loader2, ShieldAlert } from "lucide-react";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { useAuth } from "@/lib/auth";
import { titleCase } from "@/lib/format";

function FullPageLoader() {
  return (
    <div className="flex min-h-screen items-center justify-center" role="status" aria-live="polite">
      <div className="flex flex-col items-center gap-3 text-muted-foreground">
        <Loader2 className="h-7 w-7 animate-spin text-navy-700" aria-hidden="true" />
        <p className="text-sm font-medium">Checking your session…</p>
      </div>
    </div>
  );
}

/** Requires any signed-in user; otherwise redirects to `/login`. */
export function RequireAuth() {
  const { isAuthenticated, initializing } = useAuth();
  const location = useLocation();

  if (initializing) return <FullPageLoader />;
  if (!isAuthenticated) {
    return <Navigate to="/login" replace state={{ from: `${location.pathname}${location.search}` }} />;
  }
  return <Outlet />;
}

/** Rendering for signed-in non-operator accounts (operator APIs return 403 for them). */
export function OperatorAccessRequired() {
  const { user, signOut } = useAuth();
  return (
    <div className="flex min-h-screen items-center justify-center px-4 py-10">
      <Card className="w-full max-w-md p-7 text-center">
        <div className="mx-auto mb-4 flex h-14 w-14 items-center justify-center rounded-2xl bg-orange-50 text-orange-600">
          <ShieldAlert className="h-7 w-7" aria-hidden="true" />
        </div>
        <h1 className="text-xl font-bold text-navy-900">Operator access required</h1>
        <p className="mt-2 text-sm text-muted-foreground">
          You are signed in as {user?.phone_masked ?? "a citizen"}
          {user ? ` (${titleCase(user.role)})` : ""}. The operator console is available only to municipal operator and
          admin accounts. Sign in with an operator account to review and resolve citizen reports.
        </p>
        <Button className="mt-6 w-full" onClick={() => void signOut()}>
          Sign out
        </Button>
      </Card>
    </div>
  );
}

/** Requires an operator/admin role in addition to authentication. */
export function RequireOperator() {
  const { isOperator, initializing } = useAuth();
  if (initializing) return <FullPageLoader />;
  if (!isOperator) return <OperatorAccessRequired />;
  return <Outlet />;
}

/** Small inline route guard for use inside an element tree. */
export function OperatorOnly({ children }: { children: ReactNode }) {
  const { isOperator, initializing } = useAuth();
  if (initializing) return <FullPageLoader />;
  if (!isOperator) return <OperatorAccessRequired />;
  return <>{children}</>;
}
