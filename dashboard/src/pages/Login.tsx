import { useEffect, useMemo, useRef, useState } from "react";
import { useForm } from "react-hook-form";
import { zodResolver } from "@hookform/resolvers/zod";
import { z } from "zod";
import { Navigate, useLocation, useNavigate } from "react-router-dom";
import { useMutation } from "@tanstack/react-query";
import {
  AlertCircle,
  ArrowLeft,
  ArrowRight,
  KeyRound,
  Landmark,
  Loader2,
  MapPin,
  MessageSquareText,
  Phone,
  ShieldCheck,
  CircleCheckBig,
} from "lucide-react";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { getErrorMessage, isApiError, type ApiErrorDetail } from "@/lib/api";
import { authApi } from "@/lib/api";
import { useAuth } from "@/lib/auth";
import { normalisePhoneInput } from "@/lib/format";
import { cn } from "@/lib/utils";

const phoneSchema = z.object({
  phone: z
    .string()
    .regex(/^[6-9]\d{9}$/, "Enter a valid 10-digit Indian mobile number starting with 6–9."),
});
type PhoneForm = z.infer<typeof phoneSchema>;

const otpSchema = z.object({
  otp: z.string().regex(/^\d{6}$/, "Enter the 6-digit code sent to your phone."),
});
type OtpForm = z.infer<typeof otpSchema>;

interface ChallengeState {
  challengeId: string;
  phone: string;
  devOtp: string | null;
  expiresAt: number;
  resendAt: number;
  resendAfter: number;
}

function useRemaining(target: number | null): number {
  const [now, setNow] = useState(() => Date.now());
  useEffect(() => {
    if (target === null) return;
    const id = window.setInterval(() => setNow(Date.now()), 500);
    return () => window.clearInterval(id);
  }, [target]);
  if (target === null) return 0;
  return Math.max(0, Math.ceil((target - now) / 1000));
}

function formatClock(totalSeconds: number): string {
  const m = Math.floor(totalSeconds / 60);
  const s = totalSeconds % 60;
  return `${m}:${String(s).padStart(2, "0")}`;
}

function applyFieldErrors(
  details: ApiErrorDetail[],
  setError: (field: string, error: { type: string; message: string }) => void,
  allowed: string[],
) {
  for (const detail of details) {
    if (detail.field && allowed.includes(detail.field) && detail.reason) {
      setError(detail.field, { type: "server", message: String(detail.reason).replace(/_/g, " ") });
    }
  }
}

function ApiErrorBox({ error }: { error: unknown }) {
  if (!error) return null;
  const code = isApiError(error) ? error.code : null;
  const requestId = isApiError(error) ? error.requestId : null;
  return (
    <div
      role="alert"
      className="flex items-start gap-3 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-800"
    >
      <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
      <div className="min-w-0 space-y-0.5">
        <p className="font-medium">{getErrorMessage(error)}</p>
        {code || requestId ? (
          <p className="text-xs text-red-700/80">
            {code ? <span className="font-mono">{code}</span> : null}
            {code && requestId ? " · " : null}
            {requestId ? <span>Request {requestId}</span> : null}
          </p>
        ) : null}
      </div>
    </div>
  );
}

export default function LoginPage() {
  const { isAuthenticated, signIn, sessionExpired } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const fromState = (location.state as { from?: string } | null)?.from;
  const redirectTo = fromState && fromState.startsWith("/") && !fromState.startsWith("/login") ? fromState : "/queue";

  const [step, setStep] = useState<"phone" | "otp">("phone");
  const [challenge, setChallenge] = useState<ChallengeState | null>(null);
  const [apiError, setApiError] = useState<unknown>(null);
  const otpInputRef = useRef<HTMLInputElement | null>(null);

  const phoneForm = useForm<PhoneForm>({
    resolver: zodResolver(phoneSchema),
    defaultValues: { phone: "" },
    mode: "onSubmit",
  });
  const otpForm = useForm<OtpForm>({
    resolver: zodResolver(otpSchema),
    defaultValues: { otp: "" },
    mode: "onSubmit",
  });

  const resendRemaining = useRemaining(challenge ? challenge.resendAt : null);
  const expiryRemaining = useRemaining(challenge ? challenge.expiresAt : null);

  const requestOtp = useMutation({
    mutationFn: (phone: string) => authApi.requestOtp(phone),
    onSuccess: (data, phone) => {
      const now = Date.now();
      const resendAfter = Math.max(0, data.resend_after_seconds ?? 30);
      setChallenge({
        challengeId: data.challenge_id,
        phone,
        devOtp: data.dev_otp ?? null,
        expiresAt: now + Math.max(0, data.expires_in_seconds ?? 300) * 1000,
        resendAt: now + resendAfter * 1000,
        resendAfter,
      });
      setApiError(null);
      setStep("otp");
      otpForm.reset({ otp: "" });
      window.setTimeout(() => otpInputRef.current?.focus(), 50);
    },
    onError: (error) => {
      setApiError(error);
      if (isApiError(error)) {
        applyFieldErrors(error.details, (field, fieldError) => phoneForm.setError(field as keyof PhoneForm, fieldError), ["phone"]);
      }
    },
  });

  const verifyOtp = useMutation({
    mutationFn: (vars: { challengeId: string; otp: string }) => authApi.verifyOtp(vars.challengeId, vars.otp),
    onSuccess: (tokens) => {
      setApiError(null);
      signIn(tokens);
      navigate(redirectTo, { replace: true });
    },
    onError: (error) => {
      setApiError(error);
      if (isApiError(error)) {
        if (error.code === "INVALID_OTP") {
          otpForm.setValue("otp", "");
          otpForm.setError("otp", { type: "server", message: error.message });
          otpInputRef.current?.focus();
        } else if (error.code === "OTP_EXPIRED" || error.code === "CHALLENGE_NOT_FOUND") {
          otpForm.setError("otp", { type: "server", message: error.message });
        }
      }
    },
  });

  const onPhoneSubmit = phoneForm.handleSubmit((values) => {
    setApiError(null);
    requestOtp.mutate(normalisePhoneInput(values.phone));
  });

  const onOtpSubmit = otpForm.handleSubmit((values) => {
    if (!challenge) return;
    setApiError(null);
    verifyOtp.mutate({ challengeId: challenge.challengeId, otp: values.otp });
  });

  const onResend = () => {
    if (!challenge || resendRemaining > 0 || requestOtp.isPending) return;
    setApiError(null);
    requestOtp.mutate(challenge.phone, {
      onError: (error) => {
        if (isApiError(error) && error.code === "RATE_LIMITED" && error.retryAfter) {
          setChallenge((prev) => (prev ? { ...prev, resendAt: Date.now() + (error.retryAfter ?? 30) * 1000 } : prev));
        }
      },
    });
  };

  const backToPhone = () => {
    setApiError(null);
    setChallenge(null);
    verifyOtp.reset();
    otpForm.reset({ otp: "" });
    setStep("phone");
  };

  const otpValue = otpForm.watch("otp");
  const otpError = otpForm.formState.errors.otp?.message;
  const phoneError = phoneForm.formState.errors.phone?.message;
  const maskedPhone = useMemo(() => (challenge ? `+91 ${challenge.phone.slice(0, 5)} ${challenge.phone.slice(5)}` : ""), [challenge]);

  if (isAuthenticated) return <Navigate to={redirectTo} replace />;

  return (
    <div className="grid min-h-screen lg:grid-cols-[minmax(0,1.05fr)_minmax(0,1fr)]">
      {/* Left identity panel */}
      <section className="relative hidden overflow-hidden bg-gradient-to-br from-navy-950 via-navy-900 to-indigo-900 text-white lg:flex lg:flex-col lg:justify-between lg:p-12">
        <div
          aria-hidden="true"
          className="pointer-events-none absolute inset-0 opacity-70"
          style={{
            backgroundImage:
              "radial-gradient(600px 380px at 85% 10%, rgba(129,140,248,0.35) 0%, transparent 60%), radial-gradient(520px 420px at 5% 95%, rgba(251,146,60,0.28) 0%, transparent 60%)",
          }}
        />
        <div
          aria-hidden="true"
          className="pointer-events-none absolute inset-0 opacity-[0.07]"
          style={{
            backgroundImage: "linear-gradient(rgba(255,255,255,.9) 1px, transparent 1px), linear-gradient(90deg, rgba(255,255,255,.9) 1px, transparent 1px)",
            backgroundSize: "44px 44px",
          }}
        />

        <div className="relative flex items-center gap-3">
          <div className="flex h-11 w-11 items-center justify-center rounded-2xl bg-gradient-to-br from-orange-400 to-orange-600 shadow-lg shadow-orange-950/40">
            <Landmark className="h-5 w-5" aria-hidden="true" />
          </div>
          <div className="leading-tight">
            <p className="text-lg font-bold tracking-tight">JanDrishti</p>
            <p className="text-[11px] font-semibold uppercase tracking-[0.18em] text-navy-300">Operator Console</p>
          </div>
        </div>

        <div className="relative max-w-lg space-y-6">
          <span className="inline-flex items-center gap-2 rounded-full bg-white/10 px-3 py-1.5 text-xs font-semibold text-navy-100 ring-1 ring-white/15">
            <ShieldCheck className="h-3.5 w-3.5" aria-hidden="true" />
            Municipal staff access
          </span>
          <h1 className="text-4xl font-bold leading-[1.12] tracking-tight xl:text-[2.75rem]">
            Turn citizen reports into
            <span className="bg-gradient-to-r from-orange-300 to-amber-200 bg-clip-text text-transparent"> resolved wards.</span>
          </h1>
          <p className="text-base leading-relaxed text-navy-200">
            One queue for every civic issue your ward receives — triage, assign field teams, and close the loop with
            photo proof and citizen verification.
          </p>

          <ul className="space-y-4 pt-2">
            {[
              { icon: MapPin, title: "Triage with location context", text: "Ward, landmark and map coordinates on every report." },
              { icon: MessageSquareText, title: "Assign and track field teams", text: "Move reports from review to scheduled to work in progress." },
              { icon: CircleCheckBig, title: "Close with photo proof", text: "Resolution photo and note go back to the citizen for verification." },
            ].map((item) => (
              <li key={item.title} className="flex items-start gap-3.5">
                <span className="mt-0.5 flex h-9 w-9 shrink-0 items-center justify-center rounded-xl bg-white/10 ring-1 ring-white/15">
                  <item.icon className="h-4 w-4 text-orange-300" aria-hidden="true" />
                </span>
                <div>
                  <p className="text-sm font-semibold text-white">{item.title}</p>
                  <p className="text-sm text-navy-300">{item.text}</p>
                </div>
              </li>
            ))}
          </ul>
        </div>

        <p className="relative text-xs text-navy-300/80">
          Access is restricted to authorised operator accounts. Every action is recorded on the report timeline.
        </p>
      </section>

      {/* Right sign-in card */}
      <section className="flex items-center justify-center px-4 py-10 sm:px-8">
        <div className="w-full max-w-md">
          <div className="mb-8 flex items-center gap-3 lg:hidden">
            <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-navy-900 text-white">
              <Landmark className="h-5 w-5" aria-hidden="true" />
            </div>
            <div className="leading-tight">
              <p className="text-base font-bold text-navy-900">JanDrishti</p>
              <p className="text-[11px] font-semibold uppercase tracking-[0.14em] text-muted-foreground">Operator Console</p>
            </div>
          </div>

          <Card className="p-6 shadow-xl shadow-navy-900/[0.06] sm:p-8">
            {sessionExpired && step === "phone" ? (
              <div
                role="status"
                className="mb-5 rounded-xl border border-amber-200 bg-amber-50 px-4 py-3 text-sm text-amber-900"
              >
                Your session expired or was revoked. Sign in again to continue.
              </div>
            ) : null}

            {step === "phone" ? (
              <div>
                <div className="mb-6 space-y-1.5">
                  <p className="text-xs font-semibold uppercase tracking-[0.14em] text-orange-600">Operator sign in</p>
                  <h2 className="text-2xl font-bold tracking-tight text-navy-900">Welcome back</h2>
                  <p className="text-sm text-muted-foreground">
                    Enter your registered mobile number. We will send a 6-digit one-time code to verify it is you.
                  </p>
                </div>

                <form onSubmit={onPhoneSubmit} noValidate className="space-y-5">
                  <div className="space-y-2">
                    <Label htmlFor="phone">Mobile number</Label>
                    <div
                      className={cn(
                        "flex h-11 items-stretch overflow-hidden rounded-xl border border-input bg-white shadow-sm transition-shadow focus-within:ring-2 focus-within:ring-ring focus-within:ring-offset-1 focus-within:ring-offset-background",
                        phoneError && "border-red-500 focus-within:ring-red-500/40",
                      )}
                    >
                      <span className="flex select-none items-center gap-1.5 border-r border-border bg-navy-50 px-3.5 text-sm font-semibold text-navy-800">
                        <Phone className="h-3.5 w-3.5" aria-hidden="true" />
                        +91
                      </span>
                      <input
                        id="phone"
                        type="tel"
                        inputMode="numeric"
                        autoComplete="tel-national"
                        autoFocus
                        placeholder="98765 43210"
                        aria-invalid={phoneError ? true : undefined}
                        aria-describedby={phoneError ? "phone-error" : "phone-hint"}
                        className="h-full w-full bg-transparent px-3.5 text-base tracking-wide outline-none placeholder:text-muted-foreground/60 focus-visible:ring-0 focus-visible:ring-offset-0"
                        {...phoneForm.register("phone", {
                          onChange: (event) => {
                            const digits = normalisePhoneInput(event.target.value);
                            phoneForm.setValue("phone", digits, { shouldValidate: phoneForm.formState.isSubmitted });
                          },
                        })}
                      />
                    </div>
                    {phoneError ? (
                      <p id="phone-error" role="alert" className="text-sm font-medium text-red-600">
                        {phoneError}
                      </p>
                    ) : (
                      <p id="phone-hint" className="text-xs text-muted-foreground">
                        10 digits, starting with 6, 7, 8 or 9. Standard SMS rates may apply.
                      </p>
                    )}
                  </div>

                  <ApiErrorBox error={apiError} />

                  <Button type="submit" size="lg" className="w-full" loading={requestOtp.isPending}>
                    {requestOtp.isPending ? "Sending code…" : "Send OTP"}
                    {!requestOtp.isPending ? <ArrowRight aria-hidden="true" /> : null}
                  </Button>
                </form>
              </div>
            ) : challenge ? (
              <div>
                <button
                  type="button"
                  onClick={backToPhone}
                  className="mb-5 inline-flex min-h-[44px] items-center gap-1.5 rounded-lg px-2 -ml-2 text-sm font-medium text-muted-foreground transition-colors hover:text-navy-900"
                >
                  <ArrowLeft className="h-4 w-4" aria-hidden="true" />
                  Change number
                </button>

                <div className="mb-6 space-y-1.5">
                  <div className="mb-3 flex h-11 w-11 items-center justify-center rounded-xl bg-navy-50 text-navy-800">
                    <KeyRound className="h-5 w-5" aria-hidden="true" />
                  </div>
                  <h2 className="text-2xl font-bold tracking-tight text-navy-900">Enter verification code</h2>
                  <p className="text-sm text-muted-foreground">
                    We sent a 6-digit code to <span className="font-semibold text-navy-900">{maskedPhone}</span>. It
                    expires in{" "}
                    <span className={cn("font-semibold tabular-nums", expiryRemaining <= 30 ? "text-red-600" : "text-navy-900")}>
                      {formatClock(expiryRemaining)}
                    </span>
                    .
                  </p>
                </div>

                {challenge.devOtp ? (
                  <div className="mb-5 flex items-start justify-between gap-3 rounded-xl border border-dashed border-indigo-300 bg-indigo-50/70 px-4 py-3">
                    <div>
                      <p className="text-xs font-semibold uppercase tracking-wide text-indigo-700">Dev mode OTP</p>
                      <p className="mt-0.5 text-xs text-indigo-800/80">
                        Shown only because the backend runs with OTP dev mode enabled.
                      </p>
                    </div>
                    <button
                      type="button"
                      onClick={() => {
                        otpForm.setValue("otp", challenge.devOtp ?? "", { shouldValidate: true });
                        otpForm.clearErrors("otp");
                        otpInputRef.current?.focus();
                      }}
                      className="shrink-0 rounded-lg bg-white px-3 py-2 font-mono text-base font-bold tracking-[0.2em] text-indigo-800 shadow-sm ring-1 ring-indigo-200 transition-colors hover:bg-indigo-100"
                      aria-label={`Fill dev OTP ${challenge.devOtp}`}
                    >
                      {challenge.devOtp}
                    </button>
                  </div>
                ) : null}

                <form onSubmit={onOtpSubmit} noValidate className="space-y-5">
                  <div className="space-y-2">
                    <Label htmlFor="otp">6-digit OTP</Label>
                    <Input
                      id="otp"
                      inputMode="numeric"
                      autoComplete="one-time-code"
                      maxLength={6}
                      placeholder="••••••"
                      ref={(el) => {
                        otpInputRef.current = el;
                        const { ref } = otpForm.register("otp", {
                          onChange: (event) => {
                            const digits = event.target.value.replace(/\D/g, "").slice(0, 6);
                            otpForm.setValue("otp", digits, { shouldValidate: otpForm.formState.isSubmitted });
                          },
                        });
                        if (typeof ref === "function") ref(el);
                      }}
                      aria-invalid={otpError ? true : undefined}
                      aria-describedby={otpError ? "otp-error" : undefined}
                      className="h-14 text-center font-mono text-2xl font-semibold tracking-[0.5em] placeholder:tracking-[0.3em] placeholder:text-muted-foreground/40"
                    />
                    {otpError ? (
                      <p id="otp-error" role="alert" className="text-sm font-medium text-red-600">
                        {otpError}
                      </p>
                    ) : null}
                  </div>

                  <ApiErrorBox error={apiError} />

                  <Button
                    type="submit"
                    size="lg"
                    className="w-full"
                    loading={verifyOtp.isPending}
                    disabled={otpValue.length !== 6}
                  >
                    {verifyOtp.isPending ? "Verifying…" : "Verify and sign in"}
                    {!verifyOtp.isPending ? <ArrowRight aria-hidden="true" /> : null}
                  </Button>

                  <div className="flex items-center justify-between gap-3 rounded-xl bg-navy-50/70 px-4 py-3 text-sm">
                    <span className="text-muted-foreground">Didn&apos;t receive the code?</span>
                    <button
                      type="button"
                      onClick={onResend}
                      disabled={resendRemaining > 0 || requestOtp.isPending}
                      className="inline-flex min-h-[36px] items-center gap-1.5 rounded-lg px-2 font-semibold text-navy-800 transition-colors hover:text-navy-950 disabled:cursor-not-allowed disabled:text-muted-foreground"
                    >
                      {requestOtp.isPending ? (
                        <>
                          <Loader2 className="h-3.5 w-3.5 animate-spin" aria-hidden="true" />
                          Sending…
                        </>
                      ) : resendRemaining > 0 ? (
                        <span className="tabular-nums">Resend in {resendRemaining}s</span>
                      ) : (
                        "Resend code"
                      )}
                    </button>
                  </div>
                </form>
              </div>
            ) : null}
          </Card>

          <p className="mt-6 text-center text-xs text-muted-foreground">
            JanDrishti civic issue reporting · Operator access is audited
          </p>
        </div>
      </section>
    </div>
  );
}

