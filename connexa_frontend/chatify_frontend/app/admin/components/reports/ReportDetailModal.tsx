"use client";

import React, { useState } from 'react';
import { AdminReport } from './types';

import { ReportActionTaken } from './types';

interface ReportDetailModalProps {
  report: AdminReport | null;
  onClose: () => void;
  onResolve: (report: AdminReport, actions: ReportActionTaken[], note: string, lockDurationDays?: number) => void;
  onDismiss: (report: AdminReport, note: string) => void;
}

export default function ReportDetailModal({
  report,
  onClose,
  onResolve,
  onDismiss,
}: ReportDetailModalProps) {
  const [resolutionNote, setResolutionNote] = useState('');
  const [lockDurationDays, setLockDurationDays] = useState<number | null>(7);
  const [selectedActions, setSelectedActions] = useState<ReportActionTaken[]>([]);
  const [isSubmitting, setIsSubmitting] = useState(false);

  if (!report) return null;

  const targetBadge = (type: AdminReport['targetType']) => {
    switch (type) {
      case 'POST':
        return (
          <span className="text-xs font-bold px-2.5 py-1 rounded-full bg-blue-50 text-blue-700 border border-blue-200 inline-flex items-center gap-1.5">
            <i className="fas fa-newspaper"></i> Bài viết
          </span>
        );
      case 'COMMENT':
        return (
          <span className="text-xs font-bold px-2.5 py-1 rounded-full bg-purple-50 text-purple-700 border border-purple-200 inline-flex items-center gap-1.5">
            <i className="fas fa-comment"></i> Bình luận
          </span>
        );
      case 'USER':
        return (
          <span className="text-xs font-bold px-2.5 py-1 rounded-full bg-rose-50 text-rose-700 border border-rose-200 inline-flex items-center gap-1.5">
            <i className="fas fa-user"></i> Tài khoản
          </span>
        );
    }
  };

  const toggleAction = (action: ReportActionTaken) => {
    setSelectedActions((prev) =>
      prev.includes(action) ? prev.filter((a) => a !== action) : [...prev, action]
    );
  };

  const isActionSelected = (action: ReportActionTaken) => selectedActions.includes(action);

  const handleResolveAction = async () => {
    if (selectedActions.length === 0) return;
    setIsSubmitting(true);
    const hasLock = selectedActions.includes('LOCK_USER');
    await onResolve(report, selectedActions, resolutionNote, hasLock ? lockDurationDays : undefined);
    setIsSubmitting(false);
  };

  const handleDismissAction = async () => {
    setIsSubmitting(true);
    await onDismiss(report, resolutionNote);
    setIsSubmitting(false);
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-slate-900/50 backdrop-blur-xs animate-fadeIn">
      <div className="fixed inset-0" onClick={onClose} aria-hidden="true" />

      <div className="relative bg-white rounded-3xl shadow-2xl max-w-2xl w-full max-h-[90vh] flex flex-col overflow-hidden z-10 border border-slate-200">
        {/* Header */}
        <div className="px-6 py-4 border-b border-slate-100 flex items-center justify-between bg-slate-50/50">
          <div className="flex items-center gap-3">
            <span className="text-xs font-mono font-bold bg-slate-200/80 text-slate-700 px-2.5 py-1 rounded-lg">
              #{report.id}
            </span>
            {targetBadge(report.targetType)}
            <h3 className="text-sm font-bold text-slate-800">
              Kiểm tra Báo cáo Vi phạm
            </h3>
          </div>

          <button
            onClick={onClose}
            className="w-8 h-8 rounded-full flex items-center justify-center text-slate-400 hover:text-slate-600 hover:bg-slate-100 transition-colors cursor-pointer"
          >
            <i className="fas fa-xmark text-sm"></i>
          </button>
        </div>

        {/* Body */}
        <div className="p-6 overflow-y-auto space-y-5 flex-1">
          {/* Reporter & Violator Summary */}
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-3.5">
            {/* Người báo cáo / AI */}
            <div className="p-3.5 bg-slate-50 rounded-2xl border border-slate-100">
              <span className="text-[10px] font-bold uppercase tracking-wider text-slate-400 block mb-2">
                {report.source === 'AI_MODERATION' || !report.reporter
                  ? 'Nguồn phát hiện tự động:'
                  : 'Người gửi khiếu nại:'}
              </span>
              {report.source === 'AI_MODERATION' || !report.reporter ? (
                <div className="flex items-center gap-2.5">
                  <div className="w-9 h-9 rounded-full bg-indigo-100 text-indigo-600 flex items-center justify-center ring-1 ring-indigo-200 shrink-0">
                    <i className="fas fa-robot text-sm"></i>
                  </div>
                  <div>
                    <div className="flex items-center gap-1.5">
                      <h4 className="text-xs font-bold text-indigo-700">
                        AI Kiểm duyệt
                      </h4>
                      {typeof report.aiConfidence === 'number' && (
                        <span className="text-[10px] font-bold px-2 py-0.5 rounded-full bg-indigo-100 text-indigo-700">
                          Độ tin cậy {Math.round(report.aiConfidence * 100)}%
                        </span>
                      )}
                    </div>
                    <span className="text-[10px] text-slate-400">
                      Quét lúc: {new Date(report.createdAt).toLocaleString('vi-VN')}
                    </span>
                  </div>
                </div>
              ) : (
                <div className="flex items-center gap-2.5">
                  <img
                    src={
                      report.reporter.avatarUrl ||
                      "https://mdbcdn.b-cdn.net/img/Photos/new-templates/bootstrap-chat/ava2-bg.webp"
                    }
                    alt={report.reporter.username}
                    className="w-9 h-9 rounded-full object-cover ring-1 ring-slate-200"
                  />
                  <div>
                    <h4 className="text-xs font-bold text-slate-800">
                      @{report.reporter.username}
                    </h4>
                    <span className="text-[10px] text-slate-400">
                      Gửi: {new Date(report.createdAt).toLocaleString('vi-VN')}
                    </span>
                  </div>
                </div>
              )}
            </div>

            {/* Đối tượng bị tố cáo */}
            <div className="p-3.5 bg-slate-50 rounded-2xl border border-slate-100">
              <span className="text-[10px] font-bold uppercase tracking-wider text-rose-500 block mb-2">
                Tác giả bị tố cáo:
              </span>
              <div className="flex items-center gap-2.5">
                <img
                  src={
                    report.targetAuthor?.avatarUrl ||
                    "https://mdbcdn.b-cdn.net/img/Photos/new-templates/bootstrap-chat/ava1-bg.webp"
                  }
                  alt={report.targetAuthor?.username || 'Unknown'}
                  className="w-9 h-9 rounded-full object-cover ring-1 ring-rose-200"
                />
                <div>
                  <h4 className="text-xs font-bold text-slate-800">
                    @{report.targetAuthor?.username || 'Tài khoản ẩn danh'}
                  </h4>
                  <span className="text-[10px] text-rose-600 font-semibold">
                    Lý do: {report.reasonText}
                  </span>
                </div>
              </div>
            </div>
          </div>

          {/* Violated Content Evidence */}
          <div className="p-4 bg-white rounded-2xl border border-slate-200 space-y-3">
            <span className="text-xs font-bold text-slate-700 flex items-center gap-2">
              <i className="fas fa-quote-left text-blue-500"></i>
              Bằng chứng nội dung bị tố cáo:
            </span>
            <div className="p-3.5 bg-slate-50 rounded-xl border border-slate-100 text-xs text-slate-800 italic leading-relaxed whitespace-pre-wrap break-words">
              "{report.targetSummary}"
            </div>
            {report.targetMedia && report.targetMedia.length > 0 && (
              <div className="grid grid-cols-2 sm:grid-cols-3 gap-2 pt-1">
                {report.targetMedia.map((media, index) => (
                  <div
                    key={media.id || index}
                    className="rounded-xl overflow-hidden border border-slate-200 bg-slate-100 aspect-video"
                  >
                    {String(media.media_type).toUpperCase() === 'VIDEO' ? (
                      <video
                        src={media.media_url}
                        controls
                        className="w-full h-full object-cover bg-black"
                      />
                    ) : (
                      <img
                        src={media.media_url}
                        alt={`Media ${index + 1}`}
                        className="w-full h-full object-cover"
                      />
                    )}
                  </div>
                ))}
              </div>
            )}
            {report.details && (
              <p className="text-xs text-slate-600 pt-1 whitespace-pre-wrap">
                <strong>
                  {report.source === 'AI_MODERATION' ? 'Phân tích của AI:' : 'Ghi chú của người gửi:'}
                </strong>{' '}
                {report.details}
              </p>
            )}
          </div>

          {/* Historical Resolution (if already solved) */}
          {report.status !== 'PENDING' && (
            <div className={`p-4 rounded-2xl border text-xs space-y-1.5 ${
              report.status === 'RESOLVED'
                ? 'bg-emerald-50 border-emerald-200 text-emerald-900'
                : 'bg-slate-50 border-slate-200 text-slate-700'
            }`}>
              <div className="flex items-center justify-between font-bold">
                <span className="flex items-center gap-1.5">
                  <i className={`fas ${report.status === 'RESOLVED' ? 'fa-circle-check text-emerald-600' : 'fa-circle-xmark text-slate-400'}`}></i>
                  {report.status === 'RESOLVED' ? 'Đã giải quyết vi phạm' : 'Đã bác bỏ khiếu nại'}
                </span>
                <span className="text-[11px] font-normal text-slate-500">
                  {report.resolvedAt && new Date(report.resolvedAt).toLocaleString('vi-VN')}
                </span>
              </div>
              <p className="text-xs">
                <strong>Biện pháp:</strong>{' '}
                {(report.actionTaken || []).length === 0
                  ? 'Chưa có biện pháp'
                  : (report.actionTaken || []).map((a, i) =>
                      a === 'REMOVE_CONTENT' ? 'Gỡ bỏ nội dung vi phạm (Xóa mềm)'
                        : a === 'WARN_USER' ? 'Gửi cảnh cáo trực tiếp đến tài khoản'
                        : a === 'LOCK_USER' ? 'Khóa tài khoản vi phạm'
                        : a
                    ).join('; ')}
              </p>
              {report.resolutionNote && (
                <p className="text-[11px] text-slate-600 italic">
                  "{report.resolutionNote}"
                </p>
              )}
            </div>
          )}

          {/* Resolution Decision Tools (Only when PENDING) */}
          {report.status === 'PENDING' && (
            <div className="space-y-3 pt-2">
              <label className="text-xs font-bold text-slate-700 block">
                Ghi chú xử lý của Quản trị viên (tùy chọn):
              </label>
              <textarea
                value={resolutionNote}
                onChange={(e) => setResolutionNote(e.target.value)}
                placeholder="Nhập lý do xử lý hoặc ghi chú nghiệp vụ..."
                rows={2}
                className="w-full text-xs p-3 rounded-2xl border border-slate-200 bg-slate-50 focus:bg-white focus:outline-hidden focus:border-blue-500 transition-all placeholder:text-slate-400"
              />
            </div>
          )}
        </div>

        {/* Footer Actions */}
        <div className="px-6 py-4 border-t border-slate-100 bg-slate-50/70">
          {report.status === 'PENDING' ? (
            <div className="space-y-3">
              <label className="text-xs font-bold text-slate-700 block">
                Chọn biện pháp xử lý (có thể chọn nhiều):
              </label>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <label
                  className={`flex items-center gap-3 cursor-pointer p-3.5 rounded-2xl border transition-all
                    ${isActionSelected('REMOVE_CONTENT') ? 'bg-rose-50 border-rose-200 text-rose-700' : 'bg-slate-50 border-slate-200 text-slate-600 hover:border-slate-300'}`}
                  onClick={() => toggleAction('REMOVE_CONTENT')}
                >
                  <input
                    type="checkbox"
                    checked={isActionSelected('REMOVE_CONTENT')}
                    onChange={() => toggleAction('REMOVE_CONTENT')}
                    className="w-4 h-4 text-rose-600 rounded border-slate-300 shrink-0"
                  />
                  <div>
                    <div className="text-xs font-semibold text-slate-700">Gỡ nội dung vi phạm</div>
                    <div className="text-[10px] text-slate-500">Xóa mềm bài viết hoặc bình luận</div>
                  </div>
                </label>

                <label
                  className={`flex items-center gap-3 cursor-pointer p-3.5 rounded-2xl border transition-all
                    ${isActionSelected('WARN_USER') ? 'bg-amber-50 border-amber-200 text-amber-700' : 'bg-slate-50 border-slate-200 text-slate-600 hover:border-slate-300'}`}
                  onClick={() => toggleAction('WARN_USER')}
                >
                  <input
                    type="checkbox"
                    checked={isActionSelected('WARN_USER')}
                    onChange={() => toggleAction('WARN_USER')}
                    className="w-4 h-4 text-amber-600 rounded border-slate-300 shrink-0"
                  />
                  <div>
                    <div className="text-xs font-semibold text-slate-700">Cảnh cáo tài khoản</div>
                    <div className="text-[10px] text-slate-500">Gửi thông báo cảnh cáo</div>
                  </div>
                </label>
              </div>

              <div className="space-y-2">
                <label
                  className={`flex items-center gap-3 cursor-pointer p-3.5 rounded-2xl border transition-all
                    ${isActionSelected('LOCK_USER') ? 'bg-slate-100 border-slate-200 text-slate-800' : 'bg-slate-50 border-slate-200 text-slate-600 hover:border-slate-300'}`}
                  onClick={() => toggleAction('LOCK_USER')}
                >
                  <input
                    type="checkbox"
                    checked={isActionSelected('LOCK_USER')}
                    onChange={() => toggleAction('LOCK_USER')}
                    className="w-4 h-4 text-slate-700 rounded border-slate-300 shrink-0"
                  />
                  <span className="text-xs font-semibold text-slate-700">Khóa tài khoản</span>
                </label>

                {isActionSelected('LOCK_USER') && (
                  <div className="pl-10 space-y-1.5">
                    <label className="text-[10px] font-semibold text-slate-500 uppercase tracking-wider block">
                      Thời hạn khóa
                    </label>
                    <select
                      value={lockDurationDays ?? ''}
                      onChange={(e) =>
                        setLockDurationDays(e.target.value ? Number(e.target.value) : null)
                      }
                      className="w-full max-w-xs p-2 text-xs rounded-xl border border-slate-300 bg-white focus:ring-2 focus:ring-blue-500 focus:border-blue-500 outline-none transition-all disabled:opacity-50 disabled:cursor-not-allowed"
                      disabled={isSubmitting}
                    >
                      <option value="3">3 ngày</option>
                      <option value="7">7 ngày</option>
                      <option value="30">30 ngày</option>
                      <option value="">Vĩnh viễn</option>
                    </select>
                  </div>
                )}
              </div>

              <button
                disabled={isSubmitting}
                onClick={handleDismissAction}
                className="w-full px-4 py-2.5 rounded-2xl text-xs font-bold text-emerald-700 bg-emerald-50 border border-emerald-100 hover:bg-emerald-100 hover:border-emerald-200 transition-all flex items-center justify-center gap-2 shadow-xs disabled:opacity-50"
              >
                <i className="fas fa-ban text-[11px] text-emerald-600"></i>
                <span>Bác bỏ khiếu nại</span>
              </button>

              <button
                disabled={isSubmitting || selectedActions.length === 0}
                onClick={handleResolveAction}
                className="w-full px-4 py-2.5 rounded-2xl text-xs font-bold bg-blue-600 hover:bg-blue-700 text-white transition-all flex items-center justify-center gap-2 shadow-sm disabled:opacity-50 disabled:cursor-not-allowed"
              >
                <i className="fas fa-check text-[11px]"></i>
                <span>Xử lý báo cáo</span>
              </button>
            </div>
          ) : (
            <span className="text-xs text-slate-400 font-medium italic">
              Vụ việc đã được xử lý xong và lưu vết trong hệ thống.
            </span>
          )}

          <button
            onClick={onClose}
            className="mt-3 px-4 py-1.5 rounded-full text-xs font-bold text-slate-600 hover:bg-slate-200 bg-slate-100 transition-all cursor-pointer"
          >
            Đóng
          </button>
        </div>
      </div>
    </div>
  );
}
