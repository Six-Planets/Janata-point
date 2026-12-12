import { useRef, useState } from "react";
import { fileUrl, uploadPhoto } from "./api";
import { useI18n } from "./i18n";

/** Pick and upload several photos (stored URLs in `value`). */
export function PhotoPicker({ value, onChange, max }: { value: string[]; onChange: (v: string[]) => void; max: number }) {
  const { t } = useI18n();
  const input = useRef<HTMLInputElement>(null);
  const [busy, setBusy] = useState(0);
  const [error, setError] = useState<string | null>(null);

  const add = async (files: FileList | null) => {
    if (!files) return;
    setError(null);
    const list = Array.from(files).slice(0, max - value.length);
    setBusy(list.length);
    const urls: string[] = [];
    for (const f of list) {
      try {
        urls.push(await uploadPhoto(f));
      } catch (e: any) {
        setError(e.message);
      }
      setBusy((b) => b - 1);
    }
    onChange([...value, ...urls]);
    if (input.current) input.current.value = "";
  };

  return (
    <div>
      <div className="thumbs">
        {value.map((u, i) => (
          <div key={u} className="thumb">
            <img src={fileUrl(u)} alt="" />
            <button type="button" className="x" aria-label={t("Remove photo", "ছবি সরান")} onClick={() => onChange(value.filter((_, j) => j !== i))}>
              ×
            </button>
          </div>
        ))}
        {Array.from({ length: busy }).map((_, i) => (
          <div key={`b${i}`} className="thumb loading">…</div>
        ))}
        {value.length + busy < max && (
          <button type="button" className="thumb add" onClick={() => input.current?.click()}>
            <span>📷</span>
            <small>{t("Add photo", "ছবি যোগ")}</small>
          </button>
        )}
      </div>
      <small className="muted">
        {value.length}/{max} · {t("JPEG/PNG, up to 5 MB each", "JPEG/PNG, প্রতিটি ৫ MB পর্যন্ত")}
      </small>
      <input ref={input} type="file" accept="image/*" multiple hidden onChange={(e) => add(e.target.files)} />
      {error && <div className="error">{error}</div>}
    </div>
  );
}

/** One photo (profile picture, service image, NID). */
export function SinglePhoto({ value, onChange, round, label }: { value: string | null; onChange: (v: string | null) => void; round?: boolean; label: string }) {
  const { t } = useI18n();
  const input = useRef<HTMLInputElement>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const pick = async (files: FileList | null) => {
    if (!files?.[0]) return;
    setBusy(true);
    setError(null);
    try {
      onChange(await uploadPhoto(files[0]));
    } catch (e: any) {
      setError(e.message);
    } finally {
      setBusy(false);
      if (input.current) input.current.value = "";
    }
  };
  return (
    <div className="single-photo">
      <button type="button" className={`thumb ${round ? "round" : ""} ${value ? "" : "add"}`} onClick={() => input.current?.click()} disabled={busy}>
        {busy ? "…" : value ? <img src={fileUrl(value)} alt="" /> : <span>📷</span>}
      </button>
      <div>
        <b>{label}</b>
        <div className="row gap">
          <button type="button" className="link" onClick={() => input.current?.click()}>
            {value ? t("Change", "বদলান") : t("Add photo", "ছবি যোগ")}
          </button>
          {value && (
            <button type="button" className="link danger" onClick={() => onChange(null)}>
              {t("Remove", "সরান")}
            </button>
          )}
        </div>
        {error && <div className="error">{error}</div>}
      </div>
      <input ref={input} type="file" accept="image/*" hidden onChange={(e) => pick(e.target.files)} />
    </div>
  );
}

/** Photo strip; tap to see full size. */
export function Gallery({ urls, big }: { urls: string[]; big?: boolean }) {
  const [open, setOpen] = useState<number | null>(null);
  if (!urls.length) return null;
  return (
    <>
      <div className={`gallery ${big ? "big" : ""}`}>
        {urls.map((u, i) => (
          <button type="button" key={u} onClick={() => setOpen(i)}>
            <img src={fileUrl(u)} alt="" loading="lazy" />
          </button>
        ))}
      </div>
      {open !== null && (
        <div className="lightbox" onClick={() => setOpen(null)}>
          <img src={fileUrl(urls[open])} alt="" />
          {urls.length > 1 && (
            <div className="lb-nav" onClick={(e) => e.stopPropagation()}>
              <button onClick={() => setOpen((open + urls.length - 1) % urls.length)}>‹</button>
              <span>
                {open + 1} / {urls.length}
              </span>
              <button onClick={() => setOpen((open + 1) % urls.length)}>›</button>
            </div>
          )}
        </div>
      )}
    </>
  );
}

export function Avatar({ url, name, size = 44 }: { url?: string | null; name?: string | null; size?: number }) {
  const initial = (name || "?").trim().charAt(0).toUpperCase();
  return url ? (
    <img className="avatar" src={fileUrl(url)} alt="" style={{ width: size, height: size }} />
  ) : (
    <span className="avatar" style={{ width: size, height: size, fontSize: size * 0.42 }}>
      {initial}
    </span>
  );
}
