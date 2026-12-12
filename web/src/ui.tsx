import { DependencyList, ReactNode, useCallback, useEffect, useState } from "react";
import { useI18n, useStatusLabel } from "./i18n";

/** Load data on mount / when deps change. */
export function useLoad<T = any>(fn: () => Promise<T>, deps: DependencyList = []) {
  const [data, setData] = useState<T | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  // eslint-disable-next-line react-hooks/exhaustive-deps
  const reload = useCallback(async () => {
    try {
      setError(null);
      setData(await fn());
    } catch (e: any) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }, deps);
  useEffect(() => {
    setLoading(true);
    reload();
  }, [reload]);
  return { data, error, loading, reload, setData };
}

/** Run an action with busy + error state. */
export function useAction() {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const run = async (fn: () => Promise<unknown>) => {
    setBusy(true);
    setError(null);
    try {
      await fn();
      return true;
    } catch (e: any) {
      setError(e.message);
      return false;
    } finally {
      setBusy(false);
    }
  };
  return { busy, error, run, setError };
}

export function useInterval(fn: () => void, ms: number, active: boolean) {
  useEffect(() => {
    if (!active) return;
    const id = setInterval(fn, ms);
    return () => clearInterval(id);
  }, [active, ms, fn]);
}

export const Spinner = () => {
  const { t } = useI18n();
  return <div className="muted center pad">{t("Loading…", "লোড হচ্ছে…")}</div>;
};

export const ErrorBox = ({ error }: { error: string | null }) => (error ? <div className="error">{error}</div> : null);

export function Loaded<T>({ state, children }: { state: { data: T | null; error: string | null; loading: boolean }; children: (d: T) => ReactNode }) {
  if (state.error) return <ErrorBox error={state.error} />;
  if (state.loading && !state.data) return <Spinner />;
  if (!state.data) return null;
  return <>{children(state.data)}</>;
}

export const money = (v: string | number | null | undefined) =>
  v === null || v === undefined ? "—" : `৳${Number(v).toLocaleString("en-IN", { minimumFractionDigits: 0, maximumFractionDigits: 2 })}`;

export function priceText(p: { type?: string; price_type?: string; min?: string; max?: string | null; price_min?: string; price_max?: string | null }, t: (en: string, bn: string) => string) {
  const type = p.type || p.price_type;
  const min = p.min ?? p.price_min;
  const max = p.max ?? p.price_max;
  if (type === "fixed") return money(min);
  if (type === "range") return `${money(min)} – ${money(max)}`;
  return t(`Visit ${money(min)}, final after inspection`, `ভিজিট ${money(min)}, পরীক্ষার পর চূড়ান্ত দাম`);
}

export const when = (iso: string | null | undefined) =>
  iso ? new Date(iso).toLocaleString(undefined, { dateStyle: "medium", timeStyle: "short" }) : "—";

export function Badge({ status }: { status: string }) {
  const label = useStatusLabel();
  return <span className={`badge s-${status}`}>{label(status)}</span>;
}

export function Stars({ value }: { value: number | string }) {
  const n = Math.round(Number(value));
  return (
    <span className="stars" title={String(value)}>
      {"★".repeat(n)}
      <span className="muted">{"★".repeat(5 - n)}</span>
    </span>
  );
}

export function Empty({ children }: { children: ReactNode }) {
  return <div className="empty">{children}</div>;
}

export function Pager({ page, perPage, total, onPage }: { page: number; perPage: number; total: number; onPage: (p: number) => void }) {
  const { t } = useI18n();
  const pages = Math.max(1, Math.ceil(total / perPage));
  if (pages <= 1) return null;
  return (
    <div className="row gap center pad">
      <button className="btn ghost" disabled={page <= 1} onClick={() => onPage(page - 1)}>
        ‹ {t("Prev", "আগে")}
      </button>
      <span className="muted">
        {page} / {pages}
      </span>
      <button className="btn ghost" disabled={page >= pages} onClick={() => onPage(page + 1)}>
        {t("Next", "পরে")} ›
      </button>
    </div>
  );
}
