import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from "react";
import { apiRequest, authApi, isApiError } from "./api";
import { getSession, sessionFromTokens, setSession, subscribeSession, updateSessionUser, type Session } from "./session";
import type { TokenResponse, User } from "./types";

interface AuthContextValue {
  session: Session | null;
  user: User | null;
  isAuthenticated: boolean;
  isOperator: boolean;
  /** True while the initial `/users/me` check runs for a persisted session. */
  initializing: boolean;
  /** Set when the stored session was rejected (e.g. expired/revoked); cleared on next sign-in. */
  sessionExpired: boolean;
  signIn: (tokens: TokenResponse) => void;
  signOut: () => Promise<void>;
  refreshUser: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [session, setSessionState] = useState<Session | null>(() => getSession());
  const [initializing, setInitializing] = useState<boolean>(() => getSession() !== null);
  const [sessionExpired, setSessionExpired] = useState(false);

  useEffect(() => {
    return subscribeSession((next) => {
      setSessionState((prev) => {
        if (prev === null && next === null) return prev;
        return next;
      });
    });
  }, []);

  // Validate a persisted session against `/users/me` on first load so the shell never
  // shows stale role/profile data, and an expired session is cleared immediately.
  useEffect(() => {
    const existing = getSession();
    if (!existing) {
      setInitializing(false);
      return;
    }
    let cancelled = false;
    (async () => {
      try {
        const user = await apiRequest<User>("/users/me");
        if (!cancelled) updateSessionUser(user);
      } catch (error) {
        if (!cancelled && isApiError(error) && (error.status === 401 || error.status === 403)) {
          setSession(null);
          setSessionExpired(true);
        }
      } finally {
        if (!cancelled) setInitializing(false);
      }
    })();
    return () => {
      cancelled = true;
    };
  }, []);

  const signIn = useCallback((tokens: TokenResponse) => {
    setSessionExpired(false);
    setSession(sessionFromTokens(tokens));
  }, []);

  const signOut = useCallback(async () => {
    const current = getSession();
    if (current?.refreshToken) {
      try {
        await authApi.logout(current.refreshToken);
      } catch {
        // Logout is best-effort: clear local state even if the server call fails.
      }
    }
    setSession(null);
    setSessionExpired(false);
  }, []);

  const refreshUser = useCallback(async () => {
    try {
      const user = await apiRequest<User>("/users/me");
      updateSessionUser(user);
    } catch (error) {
      if (isApiError(error) && error.status === 401) {
        setSessionExpired(true);
      }
      throw error;
    }
  }, []);

  const user = session?.user ?? null;

  const value = useMemo<AuthContextValue>(
    () => ({
      session,
      user,
      isAuthenticated: session !== null,
      isOperator: user?.role === "operator" || user?.role === "admin",
      initializing,
      sessionExpired,
      signIn,
      signOut,
      refreshUser,
    }),
    [session, user, initializing, sessionExpired, signIn, signOut, refreshUser],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error("useAuth must be used inside <AuthProvider>.");
  return ctx;
}
