import { NavLink, Outlet, useLocation } from "react-router-dom";
import { ChevronRight, Landmark, ListChecks, LogOut, ShieldCheck } from "lucide-react";
import { Button } from "@/components/ui/button";
import { useAuth } from "@/lib/auth";
import { cn } from "@/lib/utils";
import { titleCase } from "@/lib/format";

function displayName(name: string | null | undefined, phoneMasked: string | undefined): string {
  if (name && name.trim()) return name.trim();
  return phoneMasked ?? "Operator";
}

export function AppShell() {
  const { user, signOut } = useAuth();
  const location = useLocation();
  const onDetail = /^\/queue\/[^/]+/.test(location.pathname);

  return (
    <div className="min-h-screen lg:grid lg:grid-cols-[264px_minmax(0,1fr)]">
      {/* Sidebar */}
      <aside className="hidden border-r border-navy-900/10 bg-navy-900 text-navy-100 lg:flex lg:h-screen lg:flex-col lg:sticky lg:top-0">
        <div className="flex items-center gap-3 px-5 pb-6 pt-6">
          <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-gradient-to-br from-orange-400 to-orange-600 text-white shadow-md shadow-orange-900/30">
            <Landmark className="h-5 w-5" aria-hidden="true" />
          </div>
          <div className="leading-tight">
            <p className="text-base font-bold tracking-tight text-white">JanDrishti</p>
            <p className="text-[11px] font-medium uppercase tracking-[0.14em] text-navy-300">Operator Console</p>
          </div>
        </div>

        <nav aria-label="Primary" className="flex-1 space-y-1 px-3">
          <p className="px-3 pb-2 text-[11px] font-semibold uppercase tracking-[0.14em] text-navy-300/80">Workspace</p>
          <NavLink
            to="/queue"
            className={({ isActive }) =>
              cn(
                "flex min-h-[44px] items-center gap-3 rounded-xl px-3 py-2.5 text-sm font-medium transition-colors",
                isActive
                  ? "bg-white/12 text-white shadow-inner ring-1 ring-white/10"
                  : "text-navy-200 hover:bg-white/[0.07] hover:text-white",
              )
            }
          >
            <ListChecks className="h-[18px] w-[18px]" aria-hidden="true" />
            Report queue
          </NavLink>
        </nav>

        <div className="m-3 rounded-2xl bg-white/[0.06] p-4 ring-1 ring-white/10">
          <div className="flex items-center gap-3">
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-navy-100 text-sm font-bold text-navy-900">
              {displayName(user?.display_name, user?.phone_masked).replace(/[^A-Za-z0-9]/g, "").slice(0, 2).toUpperCase() || "OP"}
            </div>
            <div className="min-w-0">
              <p className="truncate text-sm font-semibold text-white">{displayName(user?.display_name, user?.phone_masked)}</p>
              <p className="truncate text-xs text-navy-300">{user?.phone_masked ?? ""}</p>
            </div>
          </div>
          <div className="mt-3 inline-flex items-center gap-1.5 rounded-full bg-emerald-400/15 px-2.5 py-1 text-[11px] font-semibold text-emerald-300 ring-1 ring-emerald-400/20">
            <ShieldCheck className="h-3.5 w-3.5" aria-hidden="true" />
            {user ? titleCase(user.role) : "Operator"}
          </div>
        </div>
      </aside>

      <div className="flex min-h-screen min-w-0 flex-col">
        {/* Top bar */}
        <header className="sticky top-0 z-30 border-b border-border/70 bg-white/80 backdrop-blur supports-[backdrop-filter]:bg-white/70">
          <div className="flex h-16 items-center justify-between gap-4 px-4 sm:px-6 lg:px-8">
            <div className="flex min-w-0 items-center gap-3">
              <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-navy-900 text-white lg:hidden">
                <Landmark className="h-4 w-4" aria-hidden="true" />
              </div>
              <nav aria-label="Breadcrumb" className="flex min-w-0 items-center gap-1.5 text-sm">
                <span className="font-semibold text-navy-900 lg:hidden">JanDrishti</span>
                <ChevronRight className="h-4 w-4 text-muted-foreground lg:hidden" aria-hidden="true" />
                <NavLink to="/queue" className="hidden font-medium text-muted-foreground transition-colors hover:text-navy-900 lg:inline">
                  Queue
                </NavLink>
                {onDetail ? (
                  <>
                    <ChevronRight className="hidden h-4 w-4 text-muted-foreground lg:block" aria-hidden="true" />
                    <span className="truncate font-semibold text-navy-900">Report details</span>
                  </>
                ) : (
                  <span className="hidden font-semibold text-navy-900 lg:inline">Report queue</span>
                )}
              </nav>
              <span className="truncate font-semibold text-navy-900 lg:hidden">{onDetail ? "Report details" : "Report queue"}</span>
            </div>

            <div className="flex items-center gap-2 sm:gap-3">
              <div className="hidden text-right sm:block">
                <p className="max-w-[180px] truncate text-sm font-semibold leading-tight text-navy-900">
                  {displayName(user?.display_name, user?.phone_masked)}
                </p>
                <p className="text-xs text-muted-foreground">{user ? titleCase(user.role) : "Operator"}</p>
              </div>
              <Button variant="outline" size="default" onClick={() => void signOut()} aria-label="Sign out">
                <LogOut aria-hidden="true" />
                <span className="hidden sm:inline">Sign out</span>
              </Button>
            </div>
          </div>
        </header>

        <main className="mx-auto w-full max-w-[1440px] flex-1 px-4 py-6 sm:px-6 lg:px-8 lg:py-8">
          <Outlet />
        </main>
      </div>
    </div>
  );
}
