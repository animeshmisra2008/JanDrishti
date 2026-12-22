import { useEffect, useMemo, useRef, useState } from "react";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { z } from "zod";
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { AlertCircle, Check, ImagePlus, Trash2, Upload } from "lucide-react";
import { Button } from "@/components/ui/button";
import {
  Dialog,
  DialogContent,
  DialogDescription,
  DialogFooter,
  DialogHeader,
  DialogTitle,
} from "@/components/ui/dialog";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { Textarea } from "@/components/ui/textarea";
import { toast } from "@/components/ui/sonner";
import { getErrorMessage, isApiError, operatorApi } from "@/lib/api";
import { formatBytes } from "@/lib/format";
import {
  TEAM_SUGGESTIONS,
  type ActionKind,
  type OperatorActionStatus,
  type ReportDetail,
  type WorkflowAction,
} from "@/lib/types";
import { cn } from "@/lib/utils";

const ACCEPTED_TYPES = ["image/jpeg", "image/png", "image/webp"];
const MAX_BYTES = 5 * 1024 * 1024;

const optionalNote = z
  .string()
  .trim()
  .max(500, "Note must be 500 characters or fewer.")
  .refine((value) => value.length === 0 || value.length >= 2, "Note must be at least 2 characters.");

interface ActionFormValues {
  note: string;
  team: string;
}

function buildSchema(kind: ActionKind) {
  if (kind === "assigned" || kind === "reassign") {
    return z.object({
      team: z
        .string()
        .trim()
        .min(2, "Team name must be at least 2 characters.")
        .max(80, "Team name must be 80 characters or fewer."),
      note: optionalNote,
    });
  }
  if (kind === "rejected") {
    return z.object({
      team: z.string(),
      note: z
        .string()
        .trim()
        .min(2, "Give a short reason (at least 2 characters).")
        .max(500, "Reason must be 500 characters or fewer."),
    });
  }
  if (kind === "update") {
    return z.object({
      team: z.string(),
      note: z
        .string()
        .trim()
        .min(2, "Update must be at least 2 characters.")
        .max(1000, "Update must be 1000 characters or fewer."),
    });
  }
  return z.object({ team: z.string(), note: optionalNote });
}

const COPY: Record<ActionKind, { title: string; description: string; submit: string; noteLabel: string; notePlaceholder: string }> = {
  in_review: {
    title: "Mark report in review",
    description: "Let the citizen know an operator is checking the report. You can add an optional note.",
    submit: "Move to review",
    noteLabel: "Note to citizen (optional)",
    notePlaceholder: "We are checking the details and will assign a team shortly.",
  },
  assigned: {
    title: "Assign a field team",
    description: "Choose or type the team that will handle this issue. The report moves to Scheduled.",
    submit: "Assign team",
    noteLabel: "Note to citizen (optional)",
    notePlaceholder: "Sanitation team scheduled to visit tomorrow morning.",
  },
  reassign: {
    title: "Reassign field team",
    description: "Change the team responsible for this report. The report stays Scheduled.",
    submit: "Reassign team",
    noteLabel: "Note to citizen (optional)",
    notePlaceholder: "Reassigned to the drainage crew for specialised equipment.",
  },
  in_progress: {
    title: "Start work",
    description: "Mark that the assigned team has started working on site. The report moves to In progress.",
    submit: "Mark in progress",
    noteLabel: "Note to citizen (optional)",
    notePlaceholder: "Crew is on site and clearing the drain.",
  },
  rejected: {
    title: "Reject report",
    description: "Rejecting closes the report. The citizen will see your reason, so be specific and factual.",
    submit: "Reject report",
    noteLabel: "Reason for rejection (required)",
    notePlaceholder: "This location is outside municipal limits or the issue is not a civic service request.",
  },
  resolve: {
    title: "Resolve with photo",
    description:
      "Upload a photo showing the completed work. The report moves to Awaiting verification and the citizen decides whether to accept the fix.",
    submit: "Submit resolution",
    noteLabel: "Resolution note (optional)",
    notePlaceholder: "Area cleared and disinfected.",
  },
  update: {
    title: "Add progress update",
    description: "Post a timeline note for the citizen without changing the report status.",
    submit: "Add update",
    noteLabel: "Update note",
    notePlaceholder: "Material and crew dispatched.",
  },
};

function applyServerErrors(error: unknown, setError: (field: keyof ActionFormValues, message: string) => void) {
  if (!isApiError(error)) return;
  for (const detail of error.details) {
    if (!detail.field || !detail.reason) continue;
    if (detail.field === "note" || detail.field === "team") {
      setError(detail.field, String(detail.reason).replace(/_/g, " "));
    }
  }
}

export function ActionDialog({
  report,
  action,
  onClose,
}: {
  report: ReportDetail;
  action: WorkflowAction | null;
  onClose: () => void;
}) {
  const open = action !== null;
  return (
    <Dialog
      open={open}
      onOpenChange={(next) => {
        if (!next) onClose();
      }}
    >
      {action ? <ActionDialogBody key={action.kind} report={report} action={action} onClose={onClose} /> : null}
    </Dialog>
  );
}

function ActionDialogBody({
  report,
  action,
  onClose,
}: {
  report: ReportDetail;
  action: WorkflowAction;
  onClose: () => void;
}) {
  const kind = action.kind;
  const copy = COPY[kind];
  const queryClient = useQueryClient();
  const [apiError, setApiError] = useState<unknown>(null);

  const [file, setFile] = useState<File | null>(null);
  const [fileError, setFileError] = useState<string | null>(null);
  const [isDragging, setIsDragging] = useState(false);
  const fileInputRef = useRef<HTMLInputElement | null>(null);
  const uploadedRef = useRef<{ file: File; id: string } | null>(null);

  const schema = useMemo(() => buildSchema(kind), [kind]);
  const {
    register,
    handleSubmit,
    setValue,
    watch,
    setError,
    formState: { errors },
  } = useForm<ActionFormValues>({
    resolver: zodResolver(schema),
    defaultValues: {
      note: "",
      team: kind === "reassign" ? (report.assigned_team ?? "") : "",
    },
    mode: "onSubmit",
  });

  const teamValue = watch("team");
  const noteValue = watch("note");

  const previewUrl = useMemo(() => (file ? URL.createObjectURL(file) : null), [file]);
  useEffect(() => {
    return () => {
      if (previewUrl) URL.revokeObjectURL(previewUrl);
    };
  }, [previewUrl]);

  const finish = (data: ReportDetail, message: string) => {
    queryClient.setQueryData(["operator", "report", report.id], data);
    void queryClient.invalidateQueries({ queryKey: ["operator", "report", report.id] });
    void queryClient.invalidateQueries({ queryKey: ["operator", "reports"] });
    void queryClient.invalidateQueries({ queryKey: ["operator", "summary"] });
    toast.success(message);
    onClose();
  };

  const onMutationError = (error: unknown) => {
    setApiError(error);
    applyServerErrors(error, (field, message) => setError(field, { type: "server", message }));
    if (isApiError(error) && (error.status === 409 || error.status === 404)) {
      void queryClient.invalidateQueries({ queryKey: ["operator", "report", report.id] });
    }
  };

  const statusMutation = useMutation({
    mutationFn: (vars: { status: OperatorActionStatus; note?: string; team?: string }) =>
      operatorApi.updateStatus(report.id, vars),
    onSuccess: (data) => {
      const message =
        kind === "assigned" || kind === "reassign"
          ? `Team assigned: ${data.assigned_team ?? ""}`.trim()
          : kind === "in_review"
            ? "Report moved to review."
            : kind === "in_progress"
              ? "Report marked in progress."
              : "Report rejected.";
      finish(data, message);
    },
    onError: onMutationError,
  });

  const updateMutation = useMutation({
    mutationFn: (note: string) => operatorApi.addUpdate(report.id, note),
    onSuccess: (data) => finish(data, "Progress update added to the timeline."),
    onError: onMutationError,
  });

  const resolveMutation = useMutation({
    mutationFn: async (vars: { file: File; note: string }) => {
      let mediaId = uploadedRef.current?.file === vars.file ? uploadedRef.current.id : null;
      if (!mediaId) {
        const media = await operatorApi.uploadResolution(vars.file);
        mediaId = media.id;
        uploadedRef.current = { file: vars.file, id: mediaId };
      }
      return operatorApi.resolve(report.id, {
        resolution_media_id: mediaId,
        ...(vars.note ? { note: vars.note } : {}),
      });
    },
    onSuccess: (data) => finish(data, "Resolution submitted. Awaiting citizen verification."),
    onError: (error) => {
      if (isApiError(error) && error.code === "INVALID_MEDIA") uploadedRef.current = null;
      onMutationError(error);
    },
  });

  const busy = statusMutation.isPending || updateMutation.isPending || resolveMutation.isPending;

  const pickFile = (candidate: File | null | undefined) => {
    setFileError(null);
    if (!candidate) return;
    if (!ACCEPTED_TYPES.includes(candidate.type)) {
      setFileError("Only JPEG, PNG or WebP images are accepted.");
      return;
    }
    if (candidate.size > MAX_BYTES) {
      setFileError(`Image is ${formatBytes(candidate.size)}. Maximum size is 5 MB.`);
      return;
    }
    setApiError(null);
    setFile(candidate);
  };

  const onSubmit = handleSubmit((values) => {
    setApiError(null);
    const note = values.note.trim();
    if (kind === "assigned" || kind === "reassign") {
      statusMutation.mutate({ status: "assigned", team: values.team.trim(), ...(note ? { note } : {}) });
    } else if (kind === "in_review") {
      statusMutation.mutate({ status: "in_review", ...(note ? { note } : {}) });
    } else if (kind === "in_progress") {
      statusMutation.mutate({ status: "in_progress", ...(note ? { note } : {}) });
    } else if (kind === "rejected") {
      statusMutation.mutate({ status: "rejected", note });
    } else if (kind === "update") {
      updateMutation.mutate(note);
    } else if (kind === "resolve") {
      if (!file) {
        setFileError("Attach a resolution photo before submitting.");
        return;
      }
      resolveMutation.mutate({ file, note });
    }
  });

  const noteMax = kind === "update" ? 1000 : 500;

  return (
    <DialogContent
      onEscapeKeyDown={(event) => {
        if (busy) event.preventDefault();
      }}
      onPointerDownOutside={(event) => {
        if (busy) event.preventDefault();
      }}
      className={cn(kind === "resolve" && "max-w-xl")}
    >
      <DialogHeader>
        <DialogTitle>{copy.title}</DialogTitle>
        <DialogDescription>{copy.description}</DialogDescription>
      </DialogHeader>

      <div className="flex items-center gap-2 rounded-xl bg-navy-50/80 px-3.5 py-2.5 text-xs text-navy-800">
        <span className="font-mono font-semibold">{report.tracking_code}</span>
        <span aria-hidden="true">·</span>
        <span className="truncate font-medium">{report.title}</span>
      </div>

      <form onSubmit={onSubmit} noValidate className="space-y-4">
        {kind === "resolve" ? (
          <div className="space-y-2">
            <Label htmlFor="resolution-photo">Resolution photo</Label>
            <input
              ref={fileInputRef}
              id="resolution-photo"
              type="file"
              accept={ACCEPTED_TYPES.join(",")}
              className="sr-only"
              onChange={(event) => {
                pickFile(event.target.files?.[0]);
                event.target.value = "";
              }}
            />
            {file && previewUrl ? (
              <div className="relative overflow-hidden rounded-xl border border-border bg-navy-50">
                <img src={previewUrl} alt="Selected resolution photo preview" className="max-h-60 w-full object-contain" />
                <div className="flex items-center justify-between gap-2 border-t border-border bg-white px-3 py-2">
                  <div className="min-w-0 text-xs">
                    <p className="truncate font-medium text-navy-900">{file.name}</p>
                    <p className="text-muted-foreground">{formatBytes(file.size)} · {file.type.replace("image/", "").toUpperCase()}</p>
                  </div>
                  <Button
                    type="button"
                    variant="ghost"
                    size="sm"
                    disabled={busy}
                    onClick={() => {
                      setFile(null);
                      uploadedRef.current = null;
                    }}
                  >
                    <Trash2 aria-hidden="true" />
                    Remove
                  </Button>
                </div>
              </div>
            ) : (
              <button
                type="button"
                onClick={() => fileInputRef.current?.click()}
                onDragOver={(event) => {
                  event.preventDefault();
                  setIsDragging(true);
                }}
                onDragLeave={() => setIsDragging(false)}
                onDrop={(event) => {
                  event.preventDefault();
                  setIsDragging(false);
                  pickFile(event.dataTransfer.files?.[0]);
                }}
                className={cn(
                  "flex w-full flex-col items-center justify-center gap-2 rounded-xl border-2 border-dashed px-4 py-8 text-center transition-colors",
                  isDragging ? "border-navy-500 bg-navy-50" : "border-border bg-navy-50/40 hover:border-navy-300 hover:bg-navy-50",
                  fileError && "border-red-400 bg-red-50/40",
                )}
              >
                <span className="flex h-11 w-11 items-center justify-center rounded-xl bg-white text-navy-800 shadow-sm ring-1 ring-border">
                  <ImagePlus className="h-5 w-5" aria-hidden="true" />
                </span>
                <span className="text-sm font-semibold text-navy-900">Click to upload or drag and drop</span>
                <span className="text-xs text-muted-foreground">JPEG, PNG or WebP · up to 5 MB</span>
              </button>
            )}
            {fileError ? (
              <p role="alert" className="text-sm font-medium text-red-600">
                {fileError}
              </p>
            ) : (
              <p className="text-xs text-muted-foreground">
                The photo is uploaded first, then attached to the report. It is shown to the citizen as proof of work.
              </p>
            )}
          </div>
        ) : null}

        {kind === "assigned" || kind === "reassign" ? (
          <div className="space-y-2">
            <Label htmlFor="team">Field team</Label>
            <Input
              id="team"
              autoComplete="off"
              placeholder="e.g. Ward 80 Sanitation Team"
              aria-invalid={errors.team ? true : undefined}
              aria-describedby={errors.team ? "team-error" : "team-hint"}
              {...register("team")}
            />
            {errors.team ? (
              <p id="team-error" role="alert" className="text-sm font-medium text-red-600">
                {errors.team.message}
              </p>
            ) : (
              <p id="team-hint" className="text-xs text-muted-foreground">
                Pick a suggested team or type a custom name (2–80 characters).
              </p>
            )}
            <div className="flex flex-wrap gap-2 pt-1">
              {TEAM_SUGGESTIONS.map((suggestion) => {
                const selected = teamValue.trim() === suggestion;
                return (
                  <button
                    key={suggestion}
                    type="button"
                    onClick={() => setValue("team", suggestion, { shouldValidate: true, shouldDirty: true })}
                    aria-pressed={selected}
                    className={cn(
                      "inline-flex min-h-[36px] items-center gap-1.5 rounded-full border px-3 py-1 text-xs font-medium transition-colors",
                      selected
                        ? "border-navy-900 bg-navy-900 text-white"
                        : "border-border bg-white text-navy-800 hover:border-navy-300 hover:bg-navy-50",
                    )}
                  >
                    {selected ? <Check className="h-3 w-3" aria-hidden="true" /> : null}
                    {suggestion}
                  </button>
                );
              })}
            </div>
          </div>
        ) : null}

        <div className="space-y-2">
          <div className="flex items-center justify-between gap-2">
            <Label htmlFor="note">{copy.noteLabel}</Label>
            <span className="text-xs tabular-nums text-muted-foreground">
              {noteValue.length}/{noteMax}
            </span>
          </div>
          <Textarea
            id="note"
            rows={3}
            placeholder={copy.notePlaceholder}
            maxLength={noteMax}
            aria-invalid={errors.note ? true : undefined}
            aria-describedby={errors.note ? "note-error" : undefined}
            {...register("note")}
          />
          {errors.note ? (
            <p id="note-error" role="alert" className="text-sm font-medium text-red-600">
              {errors.note.message}
            </p>
          ) : null}
        </div>

        {apiError ? (
          <div role="alert" className="flex items-start gap-2.5 rounded-xl border border-red-200 bg-red-50 px-3.5 py-3 text-sm text-red-800">
            <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
            <div className="min-w-0 space-y-0.5">
              <p className="font-medium">{getErrorMessage(apiError)}</p>
              {isApiError(apiError) ? (
                <p className="text-xs text-red-700/80">
                  <span className="font-mono">{apiError.code}</span>
                  {apiError.requestId ? <span> · Request {apiError.requestId}</span> : null}
                </p>
              ) : null}
            </div>
          </div>
        ) : null}

        <DialogFooter className="pt-1">
          <Button type="button" variant="outline" onClick={onClose} disabled={busy}>
            Cancel
          </Button>
          <Button
            type="submit"
            variant={kind === "rejected" ? "destructive" : kind === "resolve" ? "success" : "default"}
            loading={busy}
          >
            {!busy && kind === "resolve" ? <Upload aria-hidden="true" /> : null}
            {busy ? (kind === "resolve" ? "Uploading and resolving…" : "Saving…") : copy.submit}
          </Button>
        </DialogFooter>
      </form>
    </DialogContent>
  );
}
