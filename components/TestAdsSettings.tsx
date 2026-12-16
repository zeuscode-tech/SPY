"use client";

import { useEffect, useState } from "react";
import { isDebugAdsAvailable, testAds, type TestAdsStatus } from "../lib/testAds";

export default function TestAdsSettings(): JSX.Element | null {
  const [available, setAvailable] = useState(false);
  const [status, setStatus] = useState<TestAdsStatus>();
  const [busy, setBusy] = useState(false);
  useEffect(() => {
    if (!isDebugAdsAvailable()) return;
    setAvailable(true);
    let active = true;
    void testAds.status().then((value) => { if (active) setStatus(value); }).catch(() => undefined);
    return () => { active = false; };
  }, []);
  if (!available) return null;

  const action = async (method: "prepare" | "privacyOptions") => {
    setBusy(true);
    try {
      setStatus(await testAds[method]());
    } catch {
      setStatus(undefined);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="mt-4 space-y-3 text-sm">
      <p>В этой отладочной сборке есть SDK Google. Тестовые объявления не приносят доход.</p>
      <button type="button" className="min-h-11 font-semibold underline" disabled={busy}
        onClick={() => void action("prepare")}>
        {status?.canRequestAds ? "Обновить настройки тестовой рекламы" : "Включить тестовую рекламу"}
      </button>
      {status?.privacyRequired && (
        <button type="button" className="block min-h-11 font-semibold underline" disabled={busy}
          onClick={() => void action("privacyOptions")}>Настройки конфиденциальности рекламы</button>
      )}
      <p role="status">
        {busy ? "Проверяем настройки Google…" : status?.canRequestAds
          ? "Тестовая реклама разрешена в этой сессии."
          : "Без сети или разрешения Google объявлений не будет."}
      </p>
    </div>
  );
}
