export type Role = "citizen" | "operator" | "admin";

export type ReportStatus =
  | "submitted"
  | "in_review"
  | "assigned"
  | "in_progress"
  | "resolved"
  | "verified"
  | "reopened"
  | "rejected";

export type CategoryId =
  | "overflowing_bin"
  | "blocked_drain"
  | "illegal_dumping"
  | "road_damage"
  | "public_toilet"
  | "other";

export type OperatorActionStatus = "in_review" | "assigned" | "in_progress" | "rejected";

export interface User {
  id: string;
  phone_masked: string;
  display_name: string | null;
  email: string | null;
  preferred_language: string;
  home_ward: string | null;
  role: Role;
  reports_count: number;
  created_at: string;
}

export interface TokenResponse {
  access_token: string;
  token_type: string;
  expires_in: number;
  refresh_token: string;
  refresh_expires_in: number;
  user: User;
}

export interface OtpRequestResponse {
  challenge_id: string;
  expires_in_seconds: number;
  resend_after_seconds: number;
  dev_otp?: string | null;
}

export interface ReportSummary {
  id: string;
  tracking_code: string;
  title: string;
  category: CategoryId | string;
  category_label: string;
  description: string;
  status: ReportStatus;
  status_label: string;
  latitude: number;
  longitude: number;
  address_text: string;
  landmark: string | null;
  ward: string | null;
  assigned_team: string | null;
  support_count: number;
  has_supported?: boolean;
  primary_image_url: string | null;
  created_at: string;
  updated_at: string;
  resolved_at: string | null;
}

export interface ReportPhoto {
  id: string;
  url: string;
  width: number;
  height: number;
  kind: string;
  created_at: string;
}

export interface TimelineEvent {
  id: string;
  from_status: ReportStatus | null;
  to_status: ReportStatus;
  status_label: string;
  actor_role: string;
  note: string | null;
  created_at: string;
}

export interface Verification {
  decision: "accepted" | "reopened" | string;
  note: string | null;
  created_at: string;
}

export interface ReportDetail extends ReportSummary {
  verified_at: string | null;
  photos: ReportPhoto[];
  resolution_photo: ReportPhoto | null;
  resolution_note: string | null;
  timeline: TimelineEvent[];
  verification: Verification | null;
  is_reporter: boolean;
  can_verify: boolean;
}

export interface OperatorListResponse {
  items: ReportSummary[];
  total: number;
  limit: number;
  offset: number;
}

export interface OperatorSummary {
  total: number;
  unassigned: number;
  awaiting_verification: number;
  resolved: number;
  by_status: Record<ReportStatus, number>;
}

export interface MediaUploadResponse {
  id: string;
  url: string;
  mime_type: string;
  size_bytes: number;
  width: number;
  height: number;
  kind: string;
}

export interface StatusOption {
  id: ReportStatus;
  label: string;
}

/** Operator-facing status labels (shorter than the citizen-facing API labels). */
export const STATUS_OPTIONS: { id: ReportStatus; label: string }[] = [
  { id: "submitted", label: "Open" },
  { id: "in_review", label: "In review" },
  { id: "assigned", label: "Scheduled" },
  { id: "in_progress", label: "In progress" },
  { id: "resolved", label: "Awaiting verification" },
  { id: "verified", label: "Fixed" },
  { id: "reopened", label: "Reopened" },
  { id: "rejected", label: "Rejected" },
];

export const CATEGORY_OPTIONS: { id: CategoryId; label: string }[] = [
  { id: "overflowing_bin", label: "Overflowing garbage bin" },
  { id: "blocked_drain", label: "Blocked storm drain" },
  { id: "illegal_dumping", label: "Illegal waste dumping" },
  { id: "road_damage", label: "Road damage" },
  { id: "public_toilet", label: "Public toilet issue" },
  { id: "other", label: "Other civic issue" },
];

export const STATUS_LABELS: Record<ReportStatus, string> = STATUS_OPTIONS.reduce(
  (acc, s) => ({ ...acc, [s.id]: s.label }),
  {} as Record<ReportStatus, string>,
);

export const TEAM_SUGGESTIONS = [
  "Ward 80 Sanitation Team",
  "Ward 80 Road Works",
  "Ward 80 Drainage Crew",
  "City Waste Management Cell",
];

/** Mirrors backend OPERATOR_TRANSITIONS exactly. */
export const OPERATOR_TRANSITIONS: Record<ReportStatus, OperatorActionStatus[]> = {
  submitted: ["in_review", "assigned", "rejected"],
  in_review: ["assigned", "rejected"],
  assigned: ["in_progress", "assigned", "rejected"],
  in_progress: [],
  resolved: [],
  verified: [],
  rejected: [],
  reopened: ["in_review", "assigned"],
};

export type ActionKind =
  | "in_review"
  | "assigned"
  | "reassign"
  | "in_progress"
  | "rejected"
  | "resolve"
  | "update";

export interface WorkflowAction {
  kind: ActionKind;
  label: string;
  description: string;
  tone: "primary" | "success" | "danger" | "neutral";
}

export function getWorkflowActions(status: ReportStatus, assignedTeam: string | null): WorkflowAction[] {
  const actions: WorkflowAction[] = [];
  const allowed = OPERATOR_TRANSITIONS[status] ?? [];

  if (allowed.includes("in_review")) {
    actions.push({
      kind: "in_review",
      label: status === "reopened" ? "Move to review" : "Mark in review",
      description: "Start checking the report details.",
      tone: "primary",
    });
  }
  if (allowed.includes("assigned")) {
    if (status === "assigned") {
      actions.push({
        kind: "reassign",
        label: "Reassign team",
        description: assignedTeam ? `Currently assigned to ${assignedTeam}.` : "Change the assigned team.",
        tone: "primary",
      });
    } else {
      actions.push({
        kind: "assigned",
        label: "Assign team",
        description: "Schedule a field team for this issue.",
        tone: "primary",
      });
    }
  }
  if (allowed.includes("in_progress")) {
    actions.push({
      kind: "in_progress",
      label: "Start work",
      description: "Mark that the team has started working on site.",
      tone: "primary",
    });
  }
  if (status === "in_progress") {
    actions.push({
      kind: "resolve",
      label: "Resolve with photo",
      description: "Upload proof of the fix and send it for citizen verification.",
      tone: "success",
    });
  }
  if (allowed.includes("rejected")) {
    actions.push({
      kind: "rejected",
      label: "Reject report",
      description: "Close the report with a reason.",
      tone: "danger",
    });
  }
  return actions;
}

export function isTerminalStatus(status: ReportStatus): boolean {
  return status === "verified" || status === "rejected";
}
