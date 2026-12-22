import { useMemo, useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { useQuery } from "@tanstack/react-query";
import {
  ArrowLeft,
  CalendarClock,
  CheckCircle2,
  Clock,
  ExternalLink,
  Eye,
  FileQuestion,
  History,
  Image as ImageIcon,
  MapPin,
  MessageSquarePlus,
  Play,
  RefreshCw,
  ShieldCheck,
  ThumbsUp,
  UserPlus,
  Users,
  XCircle,
} from "lucide-react";
import { Button } from "@/components/ui/button";
import { Card, CardContent, CardHeader, CardTitle } from "@/components/ui/card";
import { Dialog, DialogContent, DialogTitle } from "@/components/ui/dialog";
import { Skeleton } from "@/components/ui/skeleton";
import { MediaImage } from "@/components/MediaImage";
import { StatusBadge } from "@/components/StatusBadge";
import { ErrorState } from "@/components/States";
import { ActionDialog } from "@/components/report/ActionDialog";
import { isApiError, operatorApi } from "@/lib/api";
import { formatDateTime, formatFullDateTime, formatRelative, titleCase } from "@/lib/format";
import {
  STATUS_LABELS,
  getWorkflowActions,
  isTerminalStatus,
  type ActionKind,
  type ReportDetail,
  type ReportPhoto,
  type TimelineEvent,
  type WorkflowAction,
} from "@/lib/types";
import { cn } from "@/lib/utils";

const ACTION_ICON: Record<ActionKind, typeof Eye> = {
  in_review: Eye,
  assigned: UserPlus,
  reassign: RefreshCw,
  in_progress: Play,
  rejected: XCircle,
  resolve: CheckCircle2,
  update: MessageSquarePlus,
};

function BackLink() {
  return (
    <Link
      to="/queue"
      className="inline-flex min-h-[44px] items-center gap-1.5 rounded-lg px-2 -ml-2 text-sm font-medium text-muted-foreground transition-colors hover:text-navy-900"
    >
      <ArrowLeft className="h-4 w-4" aria-hidden="true" />
      Back to queue
    </Link>
  );
}

function DetailSkeleton() {
  return (
    <div className="space-y-5" aria-busy="true" aria-label="Loading report">
      <Skeleton className="h-5 w-28" />
      <div className="space-y-2">
        <Skeleton className="h-8 w-2/3" />
        <Skeleton className="h-4 w-48" />
      </div>
      <div className="grid gap-6 lg:grid-cols-[minmax(0,1fr)_380px]">
        <div className="space-y-6">
          <Skeleton className="aspect-[16/9] w-full rounded-2xl" />
          <Card className="space-y-3 p-6">
            <Skeleton className="h-4 w-24" />
            <Skeleton className="h-4 w-full" />
            <Skeleton className="h-4 w-5/6" />
            <Skeleton className="h-4 w-2/3" />
          </Card>
        </div>
        <div className="space-y-4">
          <Skeleton className="h-64 w-full rounded-2xl" />
          <Skeleton className="h-40 w-full rounded-2xl" />
        </div>
      </div>
    </div>
  );
}

function SectionCard({
  title,
  icon,
  children,
  className,
  aside,
}: {
  title: string;
  icon?: React.ReactNode;
  children: React.ReactNode;
  className?: string;
  aside?: React.ReactNode;
}) {
  return (
    <Card className={className}>
      <CardHeader className="flex-row items-center justify-between space-y-0 pb-4">
        <CardTitle className="flex items-center gap-2">
          {icon}
          {title}
        </CardTitle>
        {aside}
      </CardHeader>
      <CardContent>{children}</CardContent>
    </Card>
  );
}

function PhotoGallery({ photos, onOpen }: { photos: ReportPhoto[]; onOpen: (photo: ReportPhoto) => void }) {
  if (photos.length === 0) {
    return (
      <div className="flex flex-col items-center justify-center gap-2 rounded-xl border border-dashed border-border bg-navy-50/50 px-6 py-12 text-center text-muted-foreground">
        <ImageIcon className="h-7 w-7" aria-hidden="true" />
        <p className="text-sm font-medium text-navy-900">No photos attached</p>
        <p className="text-xs">The citizen did not include photos with this report.</p>
      </div>
    );
  }

  const [first, ...rest] = photos;
  if (!first) return null;

  return (
    <div className="space-y-3">
      <button
        type="button"
        onClick={() => onOpen(first)}
        className="group relative block w-full overflow-hidden rounded-xl ring-1 ring-border focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
        aria-label="Open photo in full size"
      >
        <MediaImage
          src={first.url}
          alt="Citizen photo of the reported issue"
          loading="eager"
          wrapperClassName="aspect-[16/10] max-h-[440px] w-full"
          className="transition-transform duration-300 group-hover:scale-[1.015]"
        />
        <span className="absolute bottom-3 right-3 inline-flex items-center gap-1.5 rounded-full bg-navy-950/70 px-3 py-1.5 text-xs font-medium text-white backdrop-blur">
          <Eye className="h-3.5 w-3.5" aria-hidden="true" />
          View full size
        </span>
      </button>

      {rest.length > 0 ? (
        <div className="flex flex-wrap gap-3">
          {rest.map((photo) => (
            <button
              key={photo.id}
              type="button"
              onClick={() => onOpen(photo)}
              className="overflow-hidden rounded-xl ring-1 ring-border transition-shadow hover:ring-2 hover:ring-navy-400 focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
              aria-label="Open photo in full size"
            >
              <MediaImage
                src={photo.url}
                alt="Citizen photo of the reported issue"
                wrapperClassName="h-20 w-24"
              />
            </button>
          ))}
        </div>
      ) : null}
    </div>
  );
}

function TimelineList({ timeline }: { timeline: TimelineEvent[] }) {
  const events = useMemo(() => [...timeline].reverse(), [timeline]);
  if (events.length === 0) {
    return <p className="text-sm text-muted-foreground">No timeline events recorded yet.</p>;
  }
  return (
    <ol className="relative space-y-5 before:absolute before:bottom-2 before:left-[7px] before:top-2 before:w-px before:bg-border">
      {events.map((event, index) => {
        const fromLabel = event.from_status ? (STATUS_LABELS[event.from_status] ?? event.from_status) : null;
        const changed = event.from_status && event.from_status !== event.to_status;
        return (
          <li key={event.id} className="relative pl-7">
            <span
              className={cn(
                "absolute left-0 top-1.5 h-[15px] w-[15px] rounded-full border-[3px] border-white shadow-sm ring-1 ring-border",
                index === 0 ? "bg-navy-700" : "bg-navy-200",
              )}
              aria-hidden="true"
            />
            <div className="flex flex-wrap items-center gap-2">
              <StatusBadge status={event.to_status} />
              {changed && fromLabel ? (
                <span className="text-xs text-muted-foreground">
                  moved from <span className="font-medium text-navy-800">{fromLabel}</span>
                </span>
              ) : null}
              {index === 0 ? (
                <span className="rounded-full bg-navy-900 px-2 py-0.5 text-[10px] font-bold uppercase tracking-wider text-white">
                  Latest
                </span>
              ) : null}
            </div>
            <p className="mt-1.5 text-xs text-muted-foreground">
              <span className="font-semibold text-navy-800">{titleCase(event.actor_role)}</span>
              {" · "}
              <time dateTime={event.created_at} title={formatFullDateTime(event.created_at)}>
                {formatDateTime(event.created_at)}
              </time>
            </p>
            {event.note ? (
              <p className="mt-2 rounded-xl rounded-tl-sm border border-border/80 bg-navy-50/60 px-3.5 py-2.5 text-sm leading-relaxed text-navy-900">
                {event.note}
              </p>
            ) : null}
          </li>
        );
      })}
    </ol>
  );
}

function ActionPanel({
  report,
  onAction,
}: {
  report: ReportDetail;
  onAction: (action: WorkflowAction) => void;
}) {
  const status = report.status;
  const actions = getWorkflowActions(status, report.assigned_team);
  const terminal = isTerminalStatus(status);
  const updateAction: WorkflowAction = {
    kind: "update",
    label: "Add progress update",
    description: "Post a timeline note for the citizen without changing the status.",
    tone: "neutral",
  };

  return (
    <>
      <Card className="overflow-hidden">
        <div className="border-b border-border/70 bg-gradient-to-br from-navy-900 to-indigo-900 px-5 py-5 text-white">
          <p className="text-[11px] font-semibold uppercase tracking-[0.14em] text-navy-200">Current status</p>
          <div className="mt-2">
            <StatusBadge status={status} className="border-white/20 bg-white/95 text-xs shadow-sm" />
          </div>
          <p className="mt-2.5 text-xs leading-relaxed text-navy-100">
            {status === "submitted" && "New report waiting for triage. Review it, assign a team, or reject with a reason."}
            {status === "in_review" && "You are checking this report. Assign a field team or reject it with a reason."}
            {status === "assigned" && "A field team is scheduled. Start work when the crew is on site, reassign, or reject."}
            {status === "in_progress" && "Work is underway. Upload a resolution photo once the issue is fixed on site."}
            {status === "resolved" && "Resolution submitted. The citizen must accept or reopen it."}
            {status === "verified" && "The citizen accepted the resolution. This report is closed."}
            {status === "rejected" && "This report was rejected and is closed."}
            {status === "reopened" && "The citizen reopened this report. Review it again or assign a team."}
          </p>
        </div>

        <div className="space-y-3 p-5">
          {status === "resolved" ? (
            <div className="flex items-start gap-2.5 rounded-xl border border-amber-200 bg-amber-50 px-3.5 py-3 text-sm text-amber-900">
              <Clock className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
              <div>
                <p className="font-semibold">Awaiting citizen verification</p>
                <p className="mt-0.5 text-xs text-amber-800/90">
                  Operators cannot change a resolved report. The citizen will accept the fix or reopen it.
                </p>
              </div>
            </div>
          ) : null}

          {status === "verified" ? (
            <div className="flex items-start gap-2.5 rounded-xl border border-emerald-200 bg-emerald-50 px-3.5 py-3 text-sm text-emerald-900">
              <ShieldCheck className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
              <div>
                <p className="font-semibold">Closed · verified by citizen</p>
                <p className="mt-0.5 text-xs text-emerald-800/90">No further status changes are possible.</p>
              </div>
            </div>
          ) : null}

          {status === "rejected" ? (
            <div className="flex items-start gap-2.5 rounded-xl border border-slate-200 bg-slate-50 px-3.5 py-3 text-sm text-slate-800">
              <XCircle className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
              <div>
                <p className="font-semibold">Closed · rejected</p>
                <p className="mt-0.5 text-xs text-slate-600">This report is terminal. No further status changes are possible.</p>
              </div>
            </div>
          ) : null}

          {status === "reopened" && report.verification?.decision === "reopened" && report.verification.note ? (
            <div className="rounded-xl border border-rose-200 bg-rose-50 px-3.5 py-3 text-sm text-rose-900">
              <p className="text-xs font-semibold uppercase tracking-wide text-rose-700">Citizen&apos;s reason for reopening</p>
              <p className="mt-1 leading-relaxed">{report.verification.note}</p>
            </div>
          ) : null}

          {actions.length > 0 ? (
            <div className="space-y-2.5">
              {actions.map((action) => {
                const Icon = ACTION_ICON[action.kind];
                return (
                  <div key={action.kind}>
                    <Button
                      className={cn(
                        "w-full justify-start",
                        action.tone === "danger" && "border-red-200 bg-white text-red-700 shadow-sm hover:bg-red-50 hover:text-red-800",
                      )}
                      variant={action.tone === "success" ? "success" : action.tone === "danger" ? "outline" : "default"}
                      onClick={() => onAction(action)}
                    >
                      <Icon aria-hidden="true" />
                      {action.label}
                    </Button>
                    <p className="mt-1 px-1 text-xs text-muted-foreground">{action.description}</p>
                  </div>
                );
              })}
            </div>
          ) : null}

          <div className={cn(actions.length > 0 && "border-t border-border/70 pt-3")}>
            <Button variant="outline" className="w-full justify-start" onClick={() => onAction(updateAction)}>
              <MessageSquarePlus aria-hidden="true" />
              {updateAction.label}
            </Button>
            <p className="mt-1 px-1 text-xs text-muted-foreground">
              Adds a note to the timeline. {terminal ? "Available even though the report is closed." : "Status stays unchanged."}
            </p>
          </div>
        </div>
      </Card>

      <SectionCard title="Report meta" icon={<CalendarClock className="h-4 w-4 text-navy-600" aria-hidden="true" />}>
        <dl className="space-y-3 text-sm">
          <div className="flex items-start justify-between gap-3">
            <dt className="text-muted-foreground">Assigned team</dt>
            <dd className="text-right font-medium text-navy-900">
              {report.assigned_team ?? <span className="font-normal text-muted-foreground">Not assigned</span>}
            </dd>
          </div>
          <div className="flex items-start justify-between gap-3">
            <dt className="text-muted-foreground">Created</dt>
            <dd className="text-right font-medium text-navy-900">{formatDateTime(report.created_at)}</dd>
          </div>
          <div className="flex items-start justify-between gap-3">
            <dt className="text-muted-foreground">Last updated</dt>
            <dd className="text-right font-medium text-navy-900">{formatDateTime(report.updated_at)}</dd>
          </div>
          {report.resolved_at ? (
            <div className="flex items-start justify-between gap-3">
              <dt className="text-muted-foreground">Resolved</dt>
              <dd className="text-right font-medium text-navy-900">{formatDateTime(report.resolved_at)}</dd>
            </div>
          ) : null}
          {report.verified_at ? (
            <div className="flex items-start justify-between gap-3">
              <dt className="text-muted-foreground">Verified</dt>
              <dd className="text-right font-medium text-navy-900">{formatDateTime(report.verified_at)}</dd>
            </div>
          ) : null}
        </dl>
      </SectionCard>
    </>
  );
}

export default function ReportDetailPage() {
  const { id = "" } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const [action, setAction] = useState<WorkflowAction | null>(null);
  const [lightbox, setLightbox] = useState<ReportPhoto | null>(null);

  const reportQuery = useQuery({
    queryKey: ["operator", "report", id],
    queryFn: ({ signal }) => operatorApi.getReport(id, signal),
    enabled: Boolean(id),
    retry: (failureCount, error) => {
      if (isApiError(error) && error.status >= 400 && error.status < 500) return false;
      return failureCount < 2;
    },
  });

  if (reportQuery.isPending) {
    return (
      <div className="space-y-5">
        <BackLink />
        <DetailSkeleton />
      </div>
    );
  }

  if (reportQuery.isError) {
    const error = reportQuery.error;
    const notFound = isApiError(error) && error.status === 404;
    const forbidden = isApiError(error) && error.status === 403;
    return (
      <div className="space-y-5">
        <BackLink />
        {notFound || forbidden ? (
          <Card className="mx-auto max-w-lg p-8 text-center">
            <div className="mx-auto mb-4 flex h-14 w-14 items-center justify-center rounded-2xl bg-navy-50 text-navy-700">
              <FileQuestion className="h-7 w-7" aria-hidden="true" />
            </div>
            <h1 className="text-xl font-bold text-navy-900">{notFound ? "Report not found" : "Access denied"}</h1>
            <p className="mt-2 text-sm text-muted-foreground">
              {notFound
                ? "This report may have been removed, or the link is incorrect."
                : "Your account does not have permission to view this report."}
            </p>
            <Button className="mt-6" onClick={() => navigate("/queue")}>
              <ArrowLeft aria-hidden="true" />
              Back to queue
            </Button>
          </Card>
        ) : (
          <ErrorState
            error={error}
            title="Could not load this report"
            onRetry={() => void reportQuery.refetch()}
          />
        )}
      </div>
    );
  }

  const report: ReportDetail = reportQuery.data;
  const issuePhotos = (report.photos ?? []).filter((photo) => photo.kind !== "resolution");
  const resolution = report.resolution_photo ?? (report.photos ?? []).find((p) => p.kind === "resolution") ?? null;
  const osmUrl = `https://www.openstreetmap.org/?mlat=${report.latitude}&mlon=${report.longitude}#map=17/${report.latitude}/${report.longitude}`;
  const hasLocationText = Boolean(report.address_text || report.landmark || report.ward);

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <BackLink />
        <Button variant="ghost" size="sm" onClick={() => void reportQuery.refetch()} loading={reportQuery.isFetching}>
          {!reportQuery.isFetching ? <RefreshCw aria-hidden="true" /> : null}
          Refresh
        </Button>
      </div>

      {/* Header */}
      <div className="flex flex-col gap-4 lg:flex-row lg:items-start lg:justify-between">
        <div className="min-w-0 space-y-2">
          <div className="flex flex-wrap items-center gap-2">
            <StatusBadge status={report.status} />
            <span className="rounded-full bg-white px-2.5 py-1 font-mono text-xs font-semibold text-navy-800 ring-1 ring-border">
              {report.tracking_code}
            </span>
            <span className="rounded-full bg-indigo-50 px-2.5 py-1 text-xs font-semibold text-indigo-800 ring-1 ring-indigo-100">
              {report.category_label}
            </span>
          </div>
          <h1 className="text-2xl font-bold leading-tight tracking-tight text-navy-900 sm:text-[1.75rem]">
            {report.title}
          </h1>
          <p className="flex flex-wrap items-center gap-x-3 gap-y-1 text-sm text-muted-foreground">
            <span className="inline-flex items-center gap-1.5">
              <Clock className="h-3.5 w-3.5" aria-hidden="true" />
              Reported {formatDateTime(report.created_at)}
            </span>
            <span className="inline-flex items-center gap-1.5">
              <ThumbsUp className="h-3.5 w-3.5" aria-hidden="true" />
              <span className="font-semibold text-navy-900">{report.support_count}</span> supporters
            </span>
          </p>
        </div>
      </div>

      <div className="grid items-start gap-6 lg:grid-cols-[minmax(0,1fr)_380px]">
        {/* Left column */}
        <div className="min-w-0 space-y-6">
          <SectionCard
            title="Citizen photos"
            icon={<ImageIcon className="h-4 w-4 text-navy-600" aria-hidden="true" />}
            aside={<span className="text-xs text-muted-foreground">{issuePhotos.length} attached</span>}
          >
            <PhotoGallery photos={issuePhotos} onOpen={setLightbox} />
          </SectionCard>

          <SectionCard title="Report description" icon={<FileQuestion className="h-4 w-4 text-navy-600" aria-hidden="true" />}>
            <p className="whitespace-pre-line text-[15px] leading-relaxed text-navy-900">{report.description}</p>
          </SectionCard>

          <SectionCard title="Location" icon={<MapPin className="h-4 w-4 text-navy-600" aria-hidden="true" />}>
            <div className="grid gap-5 sm:grid-cols-[minmax(0,1fr)_auto] sm:items-start">
              <dl className="space-y-3.5 text-sm">
                <div>
                  <dt className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">Address</dt>
                  <dd className="mt-0.5 text-navy-900">{report.address_text || "No address recorded"}</dd>
                </div>
                <div className="grid gap-3.5 sm:grid-cols-2">
                  <div>
                    <dt className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">Landmark</dt>
                    <dd className="mt-0.5 text-navy-900">{report.landmark || "—"}</dd>
                  </div>
                  <div>
                    <dt className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">Ward</dt>
                    <dd className="mt-0.5 text-navy-900">{report.ward || "—"}</dd>
                  </div>
                </div>
                <div>
                  <dt className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">Coordinates</dt>
                  <dd className="mt-0.5 font-mono text-[13px] text-navy-900">
                    {Number(report.latitude).toFixed(6)}, {Number(report.longitude).toFixed(6)}
                  </dd>
                </div>
                {!hasLocationText ? (
                  <p className="text-xs text-muted-foreground">No address details were provided by the citizen.</p>
                ) : null}
              </dl>
              <Button asChild variant="outline" className="sm:shrink-0">
                <a href={osmUrl} target="_blank" rel="noopener noreferrer">
                  Open in OpenStreetMap
                  <ExternalLink aria-hidden="true" />
                </a>
              </Button>
            </div>
          </SectionCard>

          {resolution || report.resolution_note || report.status === "resolved" || report.status === "verified" || report.status === "reopened" ? (
            <SectionCard
              title="Resolution"
              icon={<CheckCircle2 className="h-4 w-4 text-emerald-600" aria-hidden="true" />}
              className="border-emerald-200/70"
            >
              {resolution || report.resolution_note ? (
                <div className="grid gap-5 sm:grid-cols-[240px_minmax(0,1fr)]">
                  {resolution ? (
                    <button
                      type="button"
                      onClick={() => setLightbox(resolution)}
                      className="overflow-hidden rounded-xl ring-1 ring-border focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-ring"
                      aria-label="Open resolution photo in full size"
                    >
                      <MediaImage
                        src={resolution.url}
                        alt="Resolution photo showing completed work"
                        wrapperClassName="aspect-[4/3] w-full"
                      />
                    </button>
                  ) : (
                    <div className="flex aspect-[4/3] items-center justify-center rounded-xl border border-dashed border-border bg-navy-50/50 text-xs text-muted-foreground">
                      No resolution photo
                    </div>
                  )}
                  <div className="space-y-3">
                    <div>
                      <p className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">Resolution note</p>
                      <p className="mt-1 whitespace-pre-line text-sm leading-relaxed text-navy-900">
                        {report.resolution_note || "No note was added."}
                      </p>
                    </div>
                    {resolution ? (
                      <p className="text-xs text-muted-foreground">
                        Photo uploaded {formatDateTime(resolution.created_at)}
                      </p>
                    ) : null}
                    {report.resolved_at ? (
                      <p className="text-xs text-muted-foreground">Resolved {formatDateTime(report.resolved_at)}</p>
                    ) : null}
                  </div>
                </div>
              ) : (
                <p className="text-sm text-muted-foreground">No resolution has been submitted yet.</p>
              )}
            </SectionCard>
          ) : null}

          {report.verification ? (
            <SectionCard
              title="Citizen verification"
              icon={<ShieldCheck className="h-4 w-4 text-navy-600" aria-hidden="true" />}
            >
              <div className="flex flex-wrap items-center gap-2">
                <span
                  className={cn(
                    "inline-flex items-center gap-1.5 rounded-full px-2.5 py-1 text-xs font-semibold ring-1",
                    report.verification.decision === "accepted"
                      ? "bg-emerald-50 text-emerald-800 ring-emerald-200"
                      : "bg-rose-50 text-rose-800 ring-rose-200",
                  )}
                >
                  {report.verification.decision === "accepted" ? (
                    <CheckCircle2 className="h-3.5 w-3.5" aria-hidden="true" />
                  ) : (
                    <RefreshCw className="h-3.5 w-3.5" aria-hidden="true" />
                  )}
                  {report.verification.decision === "accepted" ? "Accepted by citizen" : "Reopened by citizen"}
                </span>
                <span className="text-xs text-muted-foreground">{formatDateTime(report.verification.created_at)}</span>
              </div>
              {report.verification.note ? (
                <p className="mt-3 rounded-xl bg-navy-50/70 px-3.5 py-2.5 text-sm leading-relaxed text-navy-900">
                  {report.verification.note}
                </p>
              ) : (
                <p className="mt-2 text-sm text-muted-foreground">No note was left with this decision.</p>
              )}
            </SectionCard>
          ) : null}

          <SectionCard
            title="Timeline"
            icon={<History className="h-4 w-4 text-navy-600" aria-hidden="true" />}
            aside={<span className="text-xs text-muted-foreground">{report.timeline?.length ?? 0} events</span>}
          >
            <TimelineList timeline={report.timeline ?? []} />
          </SectionCard>
        </div>

        {/* Right column */}
        <aside className="space-y-4 lg:sticky lg:top-24">
          <ActionPanel report={report} onAction={setAction} />

          <Card className="p-5">
            <div className="flex items-start gap-3">
              <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-navy-50 text-navy-700">
                <Users className="h-4 w-4" aria-hidden="true" />
              </div>
              <div className="min-w-0 text-sm">
                <p className="font-semibold text-navy-900">Citizen support</p>
                <p className="mt-0.5 text-muted-foreground">
                  <span className="font-semibold text-navy-900">{report.support_count}</span>{" "}
                  {report.support_count === 1 ? "citizen has" : "citizens have"} supported this report.
                </p>
                <p className="mt-1 text-xs text-muted-foreground">Last updated {formatRelative(report.updated_at)}</p>
              </div>
            </div>
          </Card>
        </aside>
      </div>

      <ActionDialog report={report} action={action} onClose={() => setAction(null)} />

      {/* Lightbox */}
      <Dialog open={lightbox !== null} onOpenChange={(open) => (open ? undefined : setLightbox(null))}>
        <DialogContent className="max-w-4xl p-3 sm:p-4">
          <DialogTitle className="sr-only">
            {lightbox?.kind === "resolution" ? "Resolution photo" : "Citizen photo"}
          </DialogTitle>
          {lightbox ? (
            <div className="space-y-3">
              <div className="overflow-hidden rounded-xl bg-navy-50">
                <MediaImage
                  src={lightbox.url}
                  alt={lightbox.kind === "resolution" ? "Resolution photo" : "Citizen photo of the reported issue"}
                  wrapperClassName="max-h-[75vh] w-full bg-navy-950/5"
                  className="object-contain"
                  loading="eager"
                />
              </div>
              <div className="flex flex-wrap items-center justify-between gap-2 px-1 pb-1 text-xs text-muted-foreground">
                <span>
                  {lightbox.kind === "resolution" ? "Resolution photo" : "Citizen photo"} · {lightbox.width}×{lightbox.height}
                </span>
                <span>Uploaded {formatDateTime(lightbox.created_at)}</span>
              </div>
            </div>
          ) : null}
        </DialogContent>
      </Dialog>
    </div>
  );
}
