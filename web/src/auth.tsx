import { createContext, ReactNode, useCallback, useContext, useEffect, useState } from "react";
import { api, getRefreshToken, hasTokens, onSessionEnded, setTokens, Tokens } from "./api";

export type Me = {
  id: string;
  phone: string;
  name: string | null;
  role: "customer" | "worker" | "admin";
  language: "bn" | "en";
  photo_url: string | null;
  worker?: { is_available: boolean; is_active: boolean; avg_rating: string; rating_count: number; completed_jobs: number };
};

type Auth = {
  me: Me | null;
  loading: boolean;
  reloadMe: () => Promise<void>;
  signIn: (t: Tokens) => Promise<void>;
  signOut: () => Promise<void>;
};

const Ctx = createContext<Auth>(null as unknown as Auth);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [me, setMe] = useState<Me | null>(null);
  const [loading, setLoading] = useState(true);

  const reloadMe = useCallback(async () => {
    if (!hasTokens()) {
      setMe(null);
      return;
    }
    try {
      setMe(await api<Me>("GET", "/me"));
    } catch {
      setMe(null);
    }
  }, []);

  useEffect(() => {
    onSessionEnded(() => setMe(null));
    reloadMe().finally(() => setLoading(false));
  }, [reloadMe]);

  const signIn = async (t: Tokens) => {
    setTokens(t);
    await reloadMe();
  };

  const signOut = async () => {
    const rt = getRefreshToken();
    if (rt) await api("POST", "/auth/logout", { refresh_token: rt }).catch(() => {});
    setTokens(null);
    setMe(null);
  };

  return <Ctx.Provider value={{ me, loading, reloadMe, signIn, signOut }}>{children}</Ctx.Provider>;
}

export const useAuth = () => useContext(Ctx);
