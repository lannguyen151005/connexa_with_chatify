"use client";

import React, { useEffect, useMemo, useState } from "react";
import toast from "react-hot-toast";
import Swal from "sweetalert2";
import { BadWordItem, BadWordMatchMode, BadWordSeverity, BadWordSettings } from "./types";
import { addBadWordApi, removeBadWordApi, toggleBadWordApi, updateBadWordApi, updateBadWordActionApi } from "./aiSettingsService";

interface Props { initialSettings: BadWordSettings; onRefresh: () => void; }
const CATEGORIES = [["HARASSMENT", "Xúc phạm & Quấy rối"], ["SCAM", "Gian lận & Lừa đảo"], ["SPAM", "Spam"], ["GAMBLING", "Tệ nạn xã hội"], ["OTHER", "Khác"]] as const;
const MATCH_MODES: Array<[BadWordMatchMode, string]> = [["ACCENT_INSENSITIVE", "Không phân biệt dấu"], ["ACCENT_SENSITIVE", "Phân biệt dấu"], ["REVIEW_ONLY", "Chỉ xem xét, không chặn"]];

function errorMessage(error: any, fallback: string): string {
  const status = error?.response?.status;
  if (status === 409) return "Từ khóa đã tồn tại sau chuẩn hóa.";
  if (status === 401 || status === 403) return "Bạn không có quyền thực hiện thao tác này.";
  if (status === 404) return "Không tìm thấy từ khóa.";
  if (status === 400 || status === 422) return error?.response?.data?.message || "Dữ liệu từ khóa không hợp lệ.";
  return error?.response?.data?.message || error?.message || fallback;
}

export default function BadWordsSection({ initialSettings, onRefresh }: Props) {
  const [settings, setSettings] = useState<BadWordSettings>({ ...initialSettings, words: initialSettings?.words ?? [] });
  const [keyword, setKeyword] = useState("");
  const [category, setCategory] = useState("SCAM");
  const [severity, setSeverity] = useState<BadWordSeverity>("HIGH");
  const [matchMode, setMatchMode] = useState<BadWordMatchMode>("ACCENT_INSENSITIVE");
  const [editing, setEditing] = useState<BadWordItem | null>(null);
  const [search, setSearch] = useState("");
  const [busy, setBusy] = useState(false);

  useEffect(() => setSettings({ ...initialSettings, words: Array.isArray(initialSettings?.words) ? initialSettings.words : [] }), [initialSettings]);
  const words = useMemo(() => settings.words.filter((item) => { const q = search.trim().toLowerCase(); return !q || item.keyword.toLowerCase().includes(q) || item.category.toLowerCase().includes(q); }), [settings.words, search]);

  const addWord = async (event: React.FormEvent) => {
    event.preventDefault(); const value = keyword.trim(); if (!value) return; setBusy(true);
    try { const added = await addBadWordApi({ keyword: value, category, severity, matchMode }); setSettings((s) => ({ ...s, words: [added, ...s.words] })); setKeyword(""); toast.success("Đã thêm từ khóa."); onRefresh(); }
    catch (error) { toast.error(errorMessage(error, "Không thể thêm từ khóa.")); } finally { setBusy(false); }
  };

  const saveEdit = async () => {
    if (!editing || !editing.keyword.trim()) return; setBusy(true);
    try { const updated = await updateBadWordApi(editing.id, { keyword: editing.keyword.trim(), category: editing.category, severity: editing.severity, matchMode: editing.matchMode ?? "ACCENT_INSENSITIVE" }); setSettings((s) => ({ ...s, words: s.words.map((w) => w.id === updated.id ? { ...w, ...updated } : w) })); setEditing(null); toast.success("Đã cập nhật từ khóa."); onRefresh(); }
    catch (error) { toast.error(errorMessage(error, "Không thể cập nhật từ khóa.")); } finally { setBusy(false); }
  };

  const toggle = async (item: BadWordItem) => {
    const enabled = item.enabled === false;
    try { await toggleBadWordApi(item.id, enabled); setSettings((s) => ({ ...s, words: s.words.map((w) => w.id === item.id ? { ...w, enabled } : w) })); toast.success(enabled ? "Đã bật từ khóa." : "Đã tắt từ khóa."); onRefresh(); }
    catch (error) { toast.error(errorMessage(error, "Không thể thay đổi trạng thái từ khóa.")); }
  };

  const disable = async (item: BadWordItem) => {
    const result = await Swal.fire({ title: "Vô hiệu hóa từ khóa?", text: `Từ khóa “${item.keyword}” sẽ được soft deactivate.`, icon: "warning", showCancelButton: true, confirmButtonText: "Vô hiệu hóa", cancelButtonText: "Hủy" });
    if (!result.isConfirmed) return;
    try { await removeBadWordApi(item.id); setSettings((s) => ({ ...s, words: s.words.map((w) => w.id === item.id ? { ...w, enabled: false } : w) })); toast.success("Đã vô hiệu hóa từ khóa."); onRefresh(); }
    catch (error) { toast.error(errorMessage(error, "Không thể vô hiệu hóa từ khóa.")); }
  };

  return <div className="space-y-6">
    <section className="rounded-2xl border border-slate-200/80 bg-white p-5 shadow-xs md:p-6">
      <h3 className="text-base font-bold text-slate-800">Bộ lọc từ khóa</h3>
      <p className="mt-1 text-xs text-slate-500">REVIEW_ONLY chỉ phát hiện để xem xét; các match mode còn lại có thể chặn nội dung.</p>
      <div className="mt-4 rounded-xl border border-blue-100 bg-blue-50 p-3 text-xs text-blue-800">Hành động hiện được hỗ trợ: <strong>FLAG_FOR_REVIEW</strong>. AUTO_HIDE chưa được triển khai và không khả dụng.</div>
      <button type="button" disabled={settings.action === "FLAG_FOR_REVIEW" || busy} onClick={async () => { try { await updateBadWordActionApi("FLAG_FOR_REVIEW"); setSettings((s) => ({ ...s, action: "FLAG_FOR_REVIEW" })); toast.success("Đã cập nhật hành động."); onRefresh(); } catch (e) { toast.error(errorMessage(e, "Không thể cập nhật hành động.")); } }} className="mt-3 rounded-full bg-blue-600 px-4 py-2 text-xs font-semibold text-white disabled:cursor-not-allowed disabled:opacity-50">Đặt FLAG_FOR_REVIEW</button>
    </section>

    <section className="space-y-4 rounded-2xl border border-slate-200/80 bg-white p-5 shadow-xs md:p-6">
      <h4 className="text-xs font-bold uppercase tracking-wider text-slate-700">Thêm từ khóa</h4>
      <form onSubmit={addWord} className="grid grid-cols-1 gap-3 md:grid-cols-5">
        <input value={keyword} onChange={(e) => setKeyword(e.target.value)} placeholder="Từ hoặc cụm từ" className="rounded-full border border-slate-200 bg-slate-50 px-4 py-2.5 text-xs" required />
        <select value={category} onChange={(e) => setCategory(e.target.value)} className="rounded-full border border-slate-200 bg-slate-50 px-3 text-xs">{CATEGORIES.map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select>
        <select value={severity} onChange={(e) => setSeverity(e.target.value as BadWordSeverity)} className="rounded-full border border-slate-200 bg-slate-50 px-3 text-xs"><option value="HIGH">Cao</option><option value="MEDIUM">Vừa</option><option value="LOW">Thấp</option></select>
        <select value={matchMode} onChange={(e) => setMatchMode(e.target.value as BadWordMatchMode)} className="rounded-full border border-slate-200 bg-slate-50 px-3 text-xs">{MATCH_MODES.map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select>
        <button disabled={busy || !keyword.trim()} className="rounded-full bg-blue-600 px-4 py-2.5 text-xs font-semibold text-white disabled:opacity-50">Thêm từ khóa</button>
      </form>
    </section>

    <section className="space-y-4 rounded-2xl border border-slate-200/80 bg-white p-5 shadow-xs md:p-6">
      <div className="flex items-center justify-between gap-3"><h4 className="text-xs font-bold uppercase tracking-wider text-slate-700">Danh sách ({settings.words.length})</h4><input value={search} onChange={(e) => setSearch(e.target.value)} placeholder="Tìm kiếm" className="rounded-full border border-slate-200 bg-slate-50 px-3 py-1.5 text-xs" /></div>
      <div className="space-y-2">{words.map((item) => { const enabled = item.enabled !== false; return <div key={item.id} className="flex flex-wrap items-center gap-2 rounded-xl border border-slate-100 p-3 text-xs"><span className={`h-2 w-2 rounded-full ${enabled ? "bg-emerald-500" : "bg-slate-300"}`} /><strong className="min-w-32 text-slate-800">{item.keyword}</strong><span className="rounded-full bg-slate-100 px-2 py-1">{item.category}</span><span className="rounded-full bg-slate-100 px-2 py-1">{item.severity}</span><span className="rounded-full bg-slate-100 px-2 py-1">{item.matchMode ?? "ACCENT_INSENSITIVE"}</span><span className="ml-auto text-slate-400">{enabled ? "Đang bật" : "Đã tắt"}</span><button type="button" onClick={() => setEditing({ ...item })} className="rounded-full px-2 py-1 text-blue-600 hover:bg-blue-50">Sửa</button><button type="button" onClick={() => toggle(item)} className="rounded-full px-2 py-1 text-slate-600 hover:bg-slate-100">{enabled ? "Tắt" : "Bật"}</button><button type="button" onClick={() => disable(item)} disabled={!enabled} className="rounded-full px-2 py-1 text-rose-600 hover:bg-rose-50 disabled:opacity-40">Vô hiệu hóa</button></div>; })}{words.length === 0 && <p className="py-8 text-center text-xs text-slate-400">Không tìm thấy từ khóa.</p>}</div>
    </section>

    {editing && <div className="fixed inset-0 z-[120] flex items-center justify-center bg-black/40 p-4"><div className="w-full max-w-lg space-y-4 rounded-2xl bg-white p-5 shadow-xl"><h3 className="font-bold text-slate-800">Chỉnh sửa từ khóa</h3><input value={editing.keyword} onChange={(e) => setEditing({ ...editing, keyword: e.target.value })} className="w-full rounded-xl border border-slate-200 px-3 py-2 text-sm" /><div className="grid grid-cols-3 gap-2"><select value={editing.category} onChange={(e) => setEditing({ ...editing, category: e.target.value })} className="rounded-xl border border-slate-200 px-2 py-2 text-xs">{CATEGORIES.map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select><select value={editing.severity} onChange={(e) => setEditing({ ...editing, severity: e.target.value as BadWordSeverity })} className="rounded-xl border border-slate-200 px-2 py-2 text-xs"><option>HIGH</option><option>MEDIUM</option><option>LOW</option></select><select value={editing.matchMode ?? "ACCENT_INSENSITIVE"} onChange={(e) => setEditing({ ...editing, matchMode: e.target.value as BadWordMatchMode })} className="rounded-xl border border-slate-200 px-2 py-2 text-xs">{MATCH_MODES.map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></div><div className="flex justify-end gap-2"><button type="button" onClick={() => setEditing(null)} className="rounded-full border px-4 py-2 text-xs">Hủy</button><button type="button" onClick={saveEdit} disabled={busy} className="rounded-full bg-blue-600 px-4 py-2 text-xs font-semibold text-white disabled:opacity-50">Lưu</button></div></div></div>}
  </div>;
}
