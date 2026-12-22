import { useEffect, useMemo, useState } from "react";
import { Link, useNavigate, useSearchParams } from "react-router-dom";
import { keepPreviousData, useQuery } from "@tanstack/react-query";
import {
  ArrowUpDown,
  ChevronLeft,
  ChevronRight,
  Clock,
  ClipboardList,
  FilterX,
  Inbox,
  MapPin,
  Search,
  ThumbsUp,
  Timer,
  UserCheck,
  Wrench,
  X,
} from "lucide-react";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from "@/components/ui/select";
import { Skeleton } from "@/components/ui/skeleton";
import { Table, TableBody, TableCell, TableHead, TableHeader, TableRow } from "@/components/ui/table";
import { MediaImage } from "@/components/MediaImage";
import { StatusBadge } from "@/components/StatusBadge";
import { EmptyState, ErrorState } from "@/components/States";
import { operatorApi } from "@/lib/api";
import { formatDateTime, formatRelative } from "@/lib/format";
import { CATEGORY_OPTIONS, STATUS_OPTIONS, type OperatorSummary, type ReportStatus } from "@/lib/types";
import { cn } from "@/lib/utils";

const PAGE_SIZE = 20;
const ALL = "all";

function SummaryCards({
  summary,
  loading,
  error,
  onRetry,
  activeStatus,
  onPickStatus,
}: {
  summary: OperatorSummary | undefined;
  loading: boolean;
  error: unknown;
  onRetry: () => void;
  activeStatus: string;
  onPickStatus: (status: string) => void;
}) {
  const cards = [
    {
      key: "total",
      label: "Total reports",
      value: summary?.total,
      hint: "All categories and wards",
      icon: ClipboardList,
      tone: "bg-navy-50 text-navy-800",
      filter: ALL,
    },
    {
      key: "unassigned",
      label: "Unassigned",
      value: summary?.unassigned,
      hint: "Waiting for a field team",
      icon: UserCheck,
      tone: "bg-orange-50 text-orange-700",
      filter: ALL,
    },
    {
      key: "awaiting",
      label: "Awaiting verification",
      value: summary?.awaiting_verification,
      hint: "Resolved, pending citizen check",
      icon: Timer,
      tone: "bg-amber-50 text-amber-700",
      filter: "resolved",
    },
    {
      key: "verified",
      label: "Resolved / Verified",
      value: summary?.resolved,
      hint: `${summary?.by_status.verified ?? 0} verified by citizens · ${summary?.by_status.resolved ?? 0} awaiting`,
      icon: Wrench,
      tone: "bg-emerald-50 text-emerald-700",
      filter: "verified",
    },
  ];

  if (error) {
    return <ErrorState error={error} onRetry={onRetry} title="Could not load queue summary" />;
  }

  return (
    <div className="space-y-4">
      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        {cards.map((card) => {
          const Icon = card.icon;
          const isActive = card.key === "verified" || card.key === "awaiting" ? activeStatus === card.filter : activeStatus === ALL && card.key === "total";
          return (
            <Card
              key={card.key}
              className={cn(
                "relative overflow-hidden p-5 transition-shadow hover:shadow-md",
                isActive && "ring-2 ring-navy-900/15",
              )}
            >
              <div className="flex items-start justify-between gap-3">
                <div className="min-w-0">
                  <p className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">{card.label}</p>
                  {loading ? (
                    <Skeleton className="mt-2.5 h-8 w-16" />
                  ) : (
                    <p className="mt-1.5 text-3xl font-bold tracking-tight text-navy-900 tabular-nums">{card.value ?? 0}</p>
                  )}
                  <p className="mt-1 truncate text-xs text-muted-foreground">{card.hint}</p>
                </div>
                <div className={cn("flex h-10 w-10 shrink-0 items-center justify-center rounded-xl", card.tone)}>
                  <Icon className="h-5 w-5" aria-hidden="true" />
                </div>
              </div>
            </Card>
          );
        })}
      </div>

      {/* Status breakdown */}
      <Card className="p-4 sm:p-5">
        <div className="mb-3 flex items-center justify-between gap-3">
          <h2 className="text-sm font-semibold text-navy-900">Status breakdown</h2>
          <p className="hidden text-xs text-muted-foreground sm:block">Select a status to filter the queue</p>
        </div>
        {loading ? (
          <div className="flex flex-wrap gap-2">
            {STATUS_OPTIONS.map((s) => (
              <Skeleton key={s.id} className="h-10 w-32 rounded-xl" />
            ))}
          </div>
        ) : (
          <div className="flex flex-wrap gap-2" role="group" aria-label="Filter by status">
            {STATUS_OPTIONS.map((s) => {
              const count = summary?.by_status?.[s.id as ReportStatus] ?? 0;
              const active = activeStatus === s.id;
              return (
                <button
                  key={s.id}
                  type="button"
                  aria-pressed={active}
                  onClick={() => onPickStatus(active ? ALL : s.id)}
                  className={cn(
                    "inline-flex min-h-[40px] items-center gap-2 rounded-xl border px-3 py-1.5 text-sm font-medium transition-colors",
                    active
                      ? "border-navy-900 bg-navy-900 text-white shadow-sm"
                      : "border-border bg-white text-navy-900 hover:border-navy-300 hover:bg-navy-50",
                  )}
                >
                  <span>{s.label}</span>
                  <span
                    className={cn(
                      "rounded-md px-1.5 py-0.5 text-xs font-bold tabular-nums",
                      active ? "bg-white/20 text-white" : "bg-navy-50 text-navy-800",
                    )}
                  >
                    {count}
                  </span>
                </button>
              );
            })}
          </div>
        )}
      </Card>
    </div>
  );
}

function TableSkeleton() {
  return (
    <>
      {Array.from({ length: 6 }).map((_, i) => (
        <TableRow key={i} className="hover:bg-transparent">
          <TableCell>
            <div className="flex items-center gap-3">
              <Skeleton className="h-14 w-14 rounded-xl" />
              <div className="space-y-2">
                <Skeleton className="h-4 w-56" />
                <Skeleton className="h-3 w-28" />
              </div>
            </div>
          </TableCell>
          <TableCell><Skeleton className="h-4 w-32" /></TableCell>
          <TableCell><Skeleton className="h-6 w-24 rounded-full" /></TableCell>
          <TableCell><Skeleton className="h-4 w-20" /></TableCell>
          <TableCell><Skeleton className="h-4 w-12" /></TableCell>
          <TableCell><Skeleton className="h-4 w-32" /></TableCell>
        </TableRow>
      ))}
    </>
  );
}

export default function QueuePage() {
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();

  const status = searchParams.get("status") ?? "";
  const category = searchParams.get("category") ?? "";
  const q = searchParams.get("q") ?? "";
  const page = Math.max(1, Number.parseInt(searchParams.get("page") ?? "1", 10) || 1);
  const offset = (page - 1) * PAGE_SIZE;

  const [searchText, setSearchText] = useState(q);

  useEffect(() => {
    setSearchText(q);
  }, [q]);

  const updateParams = (patch: Record<string, string | null>, resetPage = true) => {
    setSearchParams(
      (prev) => {
        const next = new URLSearchParams(prev);
        for (const [key, value] of Object.entries(patch)) {
          if (value) next.set(key, value);
          else next.delete(key);
        }
        if (resetPage) next.delete("page");
        return next;
      },
      { replace: true },
    );
  };

  // Debounced search -> URL.
  useEffect(() => {
    const trimmed = searchText.trim();
    if (trimmed === q) return;
    const timer = window.setTimeout(() => {
      updateParams({ q: trimmed || null });
    }, 350);
    return () => window.clearTimeout(timer);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [searchText, q]);

  const hasFilters = Boolean(status || category || q);
  const summaryQuery = useQuery({
    queryKey: ["operator", "summary"],
    queryFn: ({ signal }) => operatorApi.summary(signal),
    staleTime: 30_000,
  });

  const listQuery = useQuery({
    queryKey: ["operator", "reports", { status, category, q, page }],
    queryFn: ({ signal }) =>
      operatorApi.listReports({ status, category, q, limit: PAGE_SIZE, offset }, signal),
    placeholderData: keepPreviousData,
    staleTime: 10_000,
  });

  const items = listQuery.data?.items ?? [];
  const total = listQuery.data?.total ?? 0;
  const from = total === 0 ? 0 : offset + 1;
  const to = Math.min(offset + items.length, total);
  const totalPages = Math.max(1, Math.ceil(total / PAGE_SIZE));
  const isFetching = listQuery.isFetching;

  const clearFilters = () => {
    setSearchText("");
    setSearchParams((prev) => {
      const next = new URLSearchParams(prev);
      next.delete("status");
      next.delete("category");
      next.delete("q");
      next.delete("page");
      return next;
    });
  };

  const pageNumbers = useMemo(() => {
    const pages: number[] = [];
    const start = Math.max(1, Math.min(page - 2, totalPages - 4));
    const end = Math.min(totalPages, start + 4);
    for (let p = start; p <= end; p += 1) pages.push(p);
    return pages;
  }, [page, totalPages]);

  return (
    <div className="space-y-6">
      <div className="flex flex-col gap-1 sm:flex-row sm:items-end sm:justify-between">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-navy-900 sm:text-[1.75rem]">Report queue</h1>
          <p className="mt-1 text-sm text-muted-foreground">
            Review incoming citizen reports, assign field teams and track resolution.
          </p>
        </div>
        {summaryQuery.dataUpdatedAt ? (
          <p className="inline-flex items-center gap-1.5 text-xs text-muted-foreground">
            <Clock className="h-3.5 w-3.5" aria-hidden="true" />
            Summary updated {formatRelative(new Date(summaryQuery.dataUpdatedAt).toISOString())}
          </p>
        ) : null}
      </div>

      <SummaryCards
        summary={summaryQuery.data}
        loading={summaryQuery.isPending}
        error={summaryQuery.isError ? summaryQuery.error : null}
        onRetry={() => void summaryQuery.refetch()}
        activeStatus={status || ALL}
        onPickStatus={(next) => updateParams({ status: next === ALL ? null : next })}
      />

      <Card className="overflow-hidden">
        {/* Filter bar */}
        <div className="flex flex-col gap-3 border-b border-border/70 p-4 sm:p-5 xl:flex-row xl:items-center">
          <div className="relative flex-1">
            <Search className="pointer-events-none absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-muted-foreground" aria-hidden="true" />
            <Input
              type="search"
              value={searchText}
              onChange={(event) => setSearchText(event.target.value)}
              placeholder="Search tracking code, title, description, landmark or address…"
              aria-label="Search reports"
              className="pl-10 pr-10"
            />
            {searchText ? (
              <button
                type="button"
                onClick={() => setSearchText("")}
                aria-label="Clear search"
                className="absolute right-2 top-1/2 flex h-8 w-8 -translate-y-1/2 items-center justify-center rounded-lg text-muted-foreground transition-colors hover:bg-secondary hover:text-foreground"
              >
                <X className="h-4 w-4" aria-hidden="true" />
              </button>
            ) : null}
          </div>

          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 xl:w-[420px]">
            <Select value={status || ALL} onValueChange={(value) => updateParams({ status: value === ALL ? null : value })}>
              <SelectTrigger aria-label="Filter by status">
                <SelectValue placeholder="All statuses" />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value={ALL}>All statuses</SelectItem>
                {STATUS_OPTIONS.map((s) => (
                  <SelectItem key={s.id} value={s.id}>
                    {s.label}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>

            <Select value={category || ALL} onValueChange={(value) => updateParams({ category: value === ALL ? null : value })}>
              <SelectTrigger aria-label="Filter by category">
                <SelectValue placeholder="All categories" />
              </SelectTrigger>
              <SelectContent>
                <SelectItem value={ALL}>All categories</SelectItem>
                {CATEGORY_OPTIONS.map((c) => (
                  <SelectItem key={c.id} value={c.id}>
                    {c.label}
                  </SelectItem>
                ))}
              </SelectContent>
            </Select>
          </div>

          {hasFilters ? (
            <Button variant="ghost" onClick={clearFilters} className="shrink-0 text-muted-foreground hover:text-navy-900">
              <FilterX aria-hidden="true" />
              Clear filters
            </Button>
          ) : null}
        </div>

        {/* Active filter summary */}
        {hasFilters ? (
          <div className="flex flex-wrap items-center gap-2 border-b border-border/70 bg-navy-50/40 px-4 py-2.5 text-xs text-muted-foreground sm:px-5">
            <span className="font-semibold uppercase tracking-wider">Filtered by</span>
            {status ? (
              <span className="rounded-full bg-white px-2.5 py-1 font-medium text-navy-900 ring-1 ring-border">
                Status: {STATUS_OPTIONS.find((s) => s.id === status)?.label ?? status}
              </span>
            ) : null}
            {category ? (
              <span className="rounded-full bg-white px-2.5 py-1 font-medium text-navy-900 ring-1 ring-border">
                Category: {CATEGORY_OPTIONS.find((c) => c.id === category)?.label ?? category}
              </span>
            ) : null}
            {q ? (
              <span className="rounded-full bg-white px-2.5 py-1 font-medium text-navy-900 ring-1 ring-border">
                Search: “{q}”
              </span>
            ) : null}
          </div>
        ) : null}

        {/* Content */}
        {listQuery.isError ? (
          <div className="p-5 sm:p-6">
            <ErrorState error={listQuery.error} onRetry={() => void listQuery.refetch()} title="Could not load reports" />
          </div>
        ) : listQuery.isPending ? (
          <Table>
            <TableHeader>
              <TableRow className="hover:bg-transparent">
                <TableHead className="w-[40%]">Report</TableHead>
                <TableHead>Category</TableHead>
                <TableHead>Status</TableHead>
                <TableHead>Ward</TableHead>
                <TableHead>Support</TableHead>
                <TableHead>Updated</TableHead>
              </TableRow>
            </TableHeader>
            <TableBody>
              <TableSkeleton />
            </TableBody>
          </Table>
        ) : items.length === 0 ? (
          hasFilters ? (
            <EmptyState
              icon={<Search className="h-7 w-7" aria-hidden="true" />}
              title="No reports match these filters"
              description="Try a different status, category or search term, or clear the filters to see the whole queue."
              action={
                <Button variant="outline" onClick={clearFilters}>
                  <FilterX aria-hidden="true" />
                  Clear filters
                </Button>
              }
            />
          ) : (
            <EmptyState
              icon={<Inbox className="h-7 w-7" aria-hidden="true" />}
              title="The queue is empty"
              description="New citizen reports will appear here as soon as they are submitted."
            />
          )
        ) : (
          <div className={cn("transition-opacity", isFetching && "opacity-60")} aria-busy={isFetching}>
            <Table>
              <TableHeader>
                <TableRow className="hover:bg-transparent">
                  <TableHead className="w-[38%] min-w-[300px]">Report</TableHead>
                  <TableHead>Category</TableHead>
                  <TableHead>Status</TableHead>
                  <TableHead>Ward</TableHead>
                  <TableHead>
                    <span className="inline-flex items-center gap-1">
                      Support
                      <ArrowUpDown className="h-3 w-3" aria-hidden="true" />
                    </span>
                  </TableHead>
                  <TableHead>Updated</TableHead>
                </TableRow>
              </TableHeader>
              <TableBody>
                {items.map((report) => (
                  <TableRow
                    key={report.id}
                    onClick={() => navigate(`/queue/${report.id}`)}
                    className="group cursor-pointer"
                  >
                    <TableCell>
                      <div className="flex items-center gap-3.5">
                        <MediaImage
                          src={report.primary_image_url}
                          alt={`Photo for ${report.title}`}
                          wrapperClassName="h-14 w-14 shrink-0 rounded-xl ring-1 ring-border"
                        />
                        <div className="min-w-0">
                          <Link
                            to={`/queue/${report.id}`}
                            onClick={(event) => event.stopPropagation()}
                            className="line-clamp-2 rounded-sm font-semibold leading-snug text-navy-900 transition-colors group-hover:text-navy-700 group-hover:underline"
                          >
                            {report.title}
                          </Link>
                          <div className="mt-1 flex flex-wrap items-center gap-x-2 gap-y-0.5 text-xs text-muted-foreground">
                            <span className="font-mono font-medium text-navy-700">{report.tracking_code}</span>
                            <span aria-hidden="true">·</span>
                            <span title={formatDateTime(report.created_at)}>Created {formatRelative(report.created_at)}</span>
                          </div>
                        </div>
                      </div>
                    </TableCell>
                    <TableCell>
                      <span className="text-sm text-navy-900">{report.category_label}</span>
                    </TableCell>
                    <TableCell>
                      <StatusBadge status={report.status} />
                    </TableCell>
                    <TableCell>
                      {report.ward ? (
                        <span className="inline-flex items-center gap-1.5 text-sm text-navy-900">
                          <MapPin className="h-3.5 w-3.5 text-muted-foreground" aria-hidden="true" />
                          {report.ward}
                        </span>
                      ) : (
                        <span className="text-sm text-muted-foreground">—</span>
                      )}
                    </TableCell>
                    <TableCell>
                      <span className="inline-flex items-center gap-1.5 text-sm font-medium tabular-nums text-navy-900">
                        <ThumbsUp className="h-3.5 w-3.5 text-muted-foreground" aria-hidden="true" />
                        {report.support_count}
                      </span>
                    </TableCell>
                    <TableCell>
                      <span className="text-sm text-navy-900" title={formatDateTime(report.updated_at)}>
                        {formatRelative(report.updated_at)}
                      </span>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </div>
        )}

        {/* Pagination */}
        {!listQuery.isPending && !listQuery.isError && items.length > 0 ? (
          <div className="flex flex-col gap-3 border-t border-border/70 px-4 py-3.5 sm:flex-row sm:items-center sm:justify-between sm:px-5">
            <p className="text-sm text-muted-foreground" aria-live="polite">
              Showing <span className="font-semibold text-navy-900">{from}–{to}</span> of{" "}
              <span className="font-semibold text-navy-900">{total}</span> reports
            </p>
            <nav aria-label="Pagination" className="flex items-center gap-1.5">
              <Button
                variant="outline"
                size="sm"
                className="h-9 min-w-9 px-2.5"
                disabled={page <= 1}
                onClick={() => updateParams({ page: page - 1 > 1 ? String(page - 1) : null }, false)}
                aria-label="Previous page"
              >
                <ChevronLeft aria-hidden="true" />
                <span className="hidden sm:inline">Previous</span>
              </Button>
              <div className="hidden items-center gap-1 sm:flex">
                {pageNumbers.map((p) => (
                  <button
                    key={p}
                    type="button"
                    aria-current={p === page ? "page" : undefined}
                    onClick={() => updateParams({ page: p > 1 ? String(p) : null }, false)}
                    className={cn(
                      "h-9 min-w-9 rounded-lg px-2 text-sm font-semibold tabular-nums transition-colors",
                      p === page ? "bg-navy-900 text-white" : "text-navy-800 hover:bg-secondary",
                    )}
                  >
                    {p}
                  </button>
                ))}
              </div>
              <span className="px-2 text-sm text-muted-foreground sm:hidden">
                Page {page} of {totalPages}
              </span>
              <Button
                variant="outline"
                size="sm"
                className="h-9 min-w-9 px-2.5"
                disabled={page >= totalPages}
                onClick={() => updateParams({ page: String(page + 1) }, false)}
                aria-label="Next page"
              >
                <span className="hidden sm:inline">Next</span>
                <ChevronRight aria-hidden="true" />
              </Button>
            </nav>
          </div>
        ) : null}
      </Card>
    </div>
  );
}
