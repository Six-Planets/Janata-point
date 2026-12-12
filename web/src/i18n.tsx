import { createContext, ReactNode, useContext, useState } from "react";
import { setApiLang } from "./api";

export type Lang = "bn" | "en";

type I18n = {
  lang: Lang;
  setLang: (l: Lang) => void;
  /** t("English", "বাংলা") picks the text for the current language. */
  t: (en: string, bn: string) => string;
};

const Ctx = createContext<I18n>(null as unknown as I18n);

export function I18nProvider({ children }: { children: ReactNode }) {
  const [lang, setLangState] = useState<Lang>((localStorage.getItem("jsp_lang") as Lang) || "bn");
  setApiLang(lang);
  const setLang = (l: Lang) => {
    localStorage.setItem("jsp_lang", l);
    setApiLang(l);
    document.documentElement.lang = l;
    setLangState(l);
  };
  const t = (en: string, bn: string) => (lang === "en" ? en : bn);
  return <Ctx.Provider value={{ lang, setLang, t }}>{children}</Ctx.Provider>;
}

export const useI18n = () => useContext(Ctx);

const STATUS: Record<string, [string, string]> = {
  requested: ["Requested", "অনুরোধ করা হয়েছে"],
  assigned: ["Worker assigned", "কর্মী নিয়োগ হয়েছে"],
  on_the_way: ["On the way", "রওনা দিয়েছেন"],
  in_progress: ["Work in progress", "কাজ চলছে"],
  completed: ["Completed", "সম্পন্ন"],
  cancelled: ["Cancelled", "বাতিল"],
  open: ["Open", "খোলা"],
  resolved: ["Resolved", "সমাধান হয়েছে"],
  rejected: ["Rejected", "বাতিল"],
  paid: ["Paid", "পরিশোধিত"],
  unpaid: ["Unpaid", "অপরিশোধিত"],
  active: ["Active", "সক্রিয়"],
  blocked: ["Blocked", "ব্লক করা"],
};

export function useStatusLabel() {
  const { lang } = useI18n();
  return (s: string) => {
    const pair = STATUS[s];
    return pair ? (lang === "en" ? pair[0] : pair[1]) : s;
  };
}
