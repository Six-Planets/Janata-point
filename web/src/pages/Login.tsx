import { FormEvent, useEffect, useState } from "react";
import { api, getServer, IS_APP, patch, setServer } from "../api";
import { useAuth } from "../auth";
import { useI18n } from "../i18n";
import { ErrorBox, useAction } from "../ui";

/** Android app only: which server the app talks to. */
function ServerSetting({ onChanged }: { onChanged: () => void }) {
  const { t } = useI18n();
  const [editing, setEditing] = useState(false);
  const [value, setValue] = useState(getServer());
  if (!IS_APP) return null;
  if (!editing)
    return (
      <div className="server muted small">
        {t("Server", "সার্ভার")}: {getServer() || "—"}{" "}
        <button type="button" className="link" onClick={() => setEditing(true)}>
          {t("change", "বদলান")}
        </button>
      </div>
    );
  return (
    <form
      className="row gap server"
      onSubmit={(e) => {
        e.preventDefault();
        setServer(value);
        setEditing(false);
        onChanged();
      }}
    >
      <input value={value} onChange={(e) => setValue(e.target.value)} placeholder="http://192.168.0.10:3000" inputMode="url" />
      <button className="btn ghost small">{t("Save", "সংরক্ষণ")}</button>
    </form>
  );
}

/** Test builds (VITE_DEV_LOGIN=true, e.g. the debug APK) always show these buttons;
 *  otherwise they appear when the server reports DEV_LOGIN=true. */
const BUILD_DEV_LOGIN = import.meta.env.VITE_DEV_LOGIN === "true";

function DevLogin({ enabled }: { enabled: boolean }) {
  const { t } = useI18n();
  const { signIn } = useAuth();
  const a = useAction();
  if (!enabled && !BUILD_DEV_LOGIN) return null;
  const go = (role: string) =>
    a.run(async () => {
      try {
        const r = await api("POST", "/auth/dev-login", { role });
        await signIn({ access_token: r.access_token, refresh_token: r.refresh_token });
      } catch (e: any) {
        if (e.status === 404 || e.status === 405)
          throw new Error(t("Developer login is off on the server. Set DEV_LOGIN=true in backend/.env and restart it.", "সার্ভারে ডেভেলপার লগইন বন্ধ। backend/.env এ DEV_LOGIN=true দিয়ে সার্ভার আবার চালু করুন।"));
        throw e;
      }
    });
  return (
    <div className="devlogin stack">
      <div className="muted small">🛠 {t("Developer login (test only)", "ডেভেলপার লগইন (শুধু পরীক্ষার জন্য)")}</div>
      <div className="row gap">
        <button className="btn ghost small" disabled={a.busy} onClick={() => go("admin")}>
          {t("Admin", "অ্যাডমিন")}
        </button>
        <button className="btn ghost small" disabled={a.busy} onClick={() => go("worker")}>
          {t("Worker", "কর্মী")}
        </button>
        <button className="btn ghost small" disabled={a.busy} onClick={() => go("customer")}>
          {t("Customer", "গ্রাহক")}
        </button>
      </div>
      <ErrorBox error={a.error} />
    </div>
  );
}

export function Login() {
  const { t, lang, setLang } = useI18n();
  const { signIn } = useAuth();
  const [step, setStep] = useState<"phone" | "code">("phone");
  const [phone, setPhone] = useState("");
  const [code, setCode] = useState("");
  const [devCode, setDevCode] = useState<string | null>(null);
  const [meta, setMeta] = useState<{ dev_login: boolean } | null>(null);
  const [serverError, setServerError] = useState<string | null>(null);
  const a = useAction();

  const loadMeta = () => {
    setServerError(null);
    api("GET", "/meta")
      .then(setMeta)
      .catch((e) => setServerError(e.message));
  };
  useEffect(loadMeta, []);

  const requestCode = (e: FormEvent) => {
    e.preventDefault();
    a.run(async () => {
      const r = await api<{ dev_code?: string } | null>("POST", "/auth/otp/request", { phone });
      setDevCode(r?.dev_code ?? null);
      if (r?.dev_code) setCode(r.dev_code);
      setStep("code");
    });
  };

  const verify = (e: FormEvent) => {
    e.preventDefault();
    a.run(async () => {
      const r = await api("POST", "/auth/otp/verify", { phone, code });
      await signIn({ access_token: r.access_token, refresh_token: r.refresh_token });
    });
  };

  return (
    <div className="login">
      <div className="login-card">
        <div className="row between">
          <span className="logo big">জ</span>
          <button className="btn ghost small" onClick={() => setLang(lang === "bn" ? "en" : "bn")}>
            {lang === "bn" ? "English" : "বাংলা"}
          </button>
        </div>
        <h1>{t("Janata Service Point", "জনতা সার্ভিস পয়েন্ট")}</h1>
        <p className="muted">{t("Trusted local services at your door.", "বিশ্বস্ত স্থানীয় সেবা আপনার দোরগোড়ায়।")}</p>
        <ErrorBox error={serverError} />

        {step === "phone" ? (
          <form onSubmit={requestCode} className="stack">
            <label>
              {t("Mobile number", "মোবাইল নম্বর")}
              <input inputMode="tel" placeholder="01XXXXXXXXX" value={phone} onChange={(e) => setPhone(e.target.value)} autoFocus required />
            </label>
            <ErrorBox error={a.error} />
            <button className="btn primary" disabled={a.busy}>
              {t("Send code", "কোড পাঠান")}
            </button>
          </form>
        ) : (
          <form onSubmit={verify} className="stack">
            <p>
              {t("Enter the 6-digit code sent to", "যে নম্বরে কোড পাঠানো হয়েছে")} <b>{phone}</b>
            </p>
            {devCode && (
              <div className="notice">
                {t("Test mode (no SMS sent). Your code:", "টেস্ট মোড (SMS যায়নি)। আপনার কোড:")} <b>{devCode}</b>
              </div>
            )}
            <label>
              {t("Code", "কোড")}
              <input inputMode="numeric" maxLength={6} value={code} onChange={(e) => setCode(e.target.value)} autoFocus required />
            </label>
            <ErrorBox error={a.error} />
            <button className="btn primary" disabled={a.busy}>
              {t("Log in", "লগ ইন")}
            </button>
            <button type="button" className="btn ghost" onClick={() => setStep("phone")}>
              {t("Change number", "নম্বর বদলান")}
            </button>
          </form>
        )}
        <DevLogin enabled={!!meta?.dev_login} />
        <ServerSetting onChanged={loadMeta} />
      </div>
    </div>
  );
}

export function ProfileSetup() {
  const { t, lang } = useI18n();
  const { reloadMe } = useAuth();
  const [name, setName] = useState("");
  const a = useAction();
  const save = (e: FormEvent) => {
    e.preventDefault();
    a.run(async () => {
      await patch("/me", { name, language: lang });
      await reloadMe();
    });
  };
  return (
    <div className="login">
      <form className="login-card stack" onSubmit={save}>
        <h1>{t("Welcome!", "স্বাগতম!")}</h1>
        <label>
          {t("Your name", "আপনার নাম")}
          <input value={name} onChange={(e) => setName(e.target.value)} autoFocus required />
        </label>
        <ErrorBox error={a.error} />
        <button className="btn primary" disabled={a.busy}>
          {t("Continue", "এগিয়ে যান")}
        </button>
      </form>
    </div>
  );
}
