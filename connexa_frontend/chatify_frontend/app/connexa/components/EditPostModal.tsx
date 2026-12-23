
"use client";

import React, { useEffect, useState } from "react";
import type { PostInfo } from "../post-detail/types/post";
import api from "@/app/utils/api";
import toast from "react-hot-toast";
import { getContentPolicyCategory, isContentPolicyViolation } from "../services/PostService";

interface Props {
    post: PostInfo | null;
    onClose: () => void;
    onUpdated: (postId: string, data: {
        content: string;
        privacy: string;
    }) => void;
}

const privacyOptions = [
    {
        value: "PUBLIC",
        label: "Công khai",
        description: "Mọi người đều có thể xem",
        icon: "fa-globe",
    },
    {
        value: "FRIENDS_ONLY",
        label: "Bạn bè",
        description: "Chỉ bạn bè mới có thể xem",
        icon: "fa-user-friends",
    },
    {
        value: "PRIVATE",
        label: "Chỉ mình tôi",
        description: "Chỉ bạn có thể xem",
        icon: "fa-lock",
    },
];

export default function EditPostModal({
    post,
    onClose,
    onUpdated,
}: Props) {
    const [content, setContent] = useState("");
    const [privacy, setPrivacy] = useState("PUBLIC");
    const [saving, setSaving] = useState(false);

    useEffect(() => {
        if (post) {
            setContent(post.content || "");
            setPrivacy(
                (post as any).privacy || "PUBLIC"
            );
        }
    }, [post]);

    if (!post) return null;

    const handleSave = async () => {
        if (!content.trim()) {
            toast.error("Nội dung bài viết không được để trống!");
            return;
        }

        if (content.length > 2000) {
            toast.error("Nội dung không được vượt quá 2000 ký tự!");
            return;
        }

        if (saving) return;

        try {
            setSaving(true);

            const updateData = {
                content: content.trim(),
                privacy,
            };

            await api.put(
                `/api/v1/posts/${post.id}`,
                updateData
            );

            onUpdated(post.id, updateData);

            toast.success("Cập nhật bài viết thành công!");
            onClose();
        } catch (error: any) {
            console.error("Lỗi cập nhật bài viết:", error);
            if (isContentPolicyViolation(error)) {
                const category = getContentPolicyCategory(error);
                toast.error(`Không thể đăng bài viết: Bài viết của bạn chứa nội dung có dấu hiệu vi phạm Chính sách cộng đồng của Connexa.${category ? ` Danh mục: ${category}.` : ""}`);
            } else {
                toast.error(error?.response?.data?.message || "Không thể cập nhật bài viết!");
            }
        } finally {
            setSaving(false);
        }
    };

    return (
        <div
            className="fixed inset-0 z-[110] flex items-center justify-center bg-black/50 px-3 py-5"
            onMouseDown={(e) => {
                if (e.target === e.currentTarget && !saving) {
                    onClose();
                }
            }}
        >
            <div
                className="max-h-[90vh] w-full max-w-lg overflow-y-auto [scrollbar-width:none] [&::-webkit-scrollbar]:hidden rounded-2xl bg-white p-5 shadow-2xl sm:p-7"
                onMouseDown={(e) => e.stopPropagation()}
            >
                {/* HEADER */}
                <div className="mb-6 flex items-center justify-between border-b border-gray-200">
                    <h2 className="text-xl font-bold text-gray-800">
                        Chỉnh sửa bài viết
                    </h2>

                    <button
                        type="button"
                        onClick={onClose}
                        disabled={saving}
                        className="flex h-9 w-9 items-center justify-center rounded-full text-gray-500 hover:bg-gray-100"
                    >
                        <i className="fas fa-times" />
                    </button>
                </div>

                {/* CONTENT */}
                <div className="">
                    <label
                        htmlFor="edit-post-content"
                        className="mb-2 block text-base font-semibold text-gray-700"
                    >
                        Nội dung bài viết
                    </label>

                    <textarea
                        id="edit-post-content"
                        rows={2}
                        maxLength={2000}
                        value={content}
                        onChange={(e) => setContent(e.target.value)}
                        disabled={saving}
                        placeholder="Bạn đang nghĩ gì?"
                        className="w-full resize-none rounded-xl border border-gray-200 p-4 text-sm outline-none transition focus:border-sky-400 focus:ring-2 focus:ring-sky-100 disabled:bg-gray-100"
                    />

                    <p className="mt-1 text-right text-xs text-gray-400">
                        {content.length}/2000 ký tự
                    </p>
                </div>

                {/* PRIVACY */}
                <div className="mb-7">
                    <label className="mb-3 block text-base font-semibold text-gray-700">
                        Quyền riêng tư
                    </label>

                    <div className="space-y-2">
                        {privacyOptions.map((option) => (
                            <button
                                key={option.value}
                                type="button"
                                disabled={saving}
                                onClick={() => setPrivacy(option.value)}
                                className={`flex w-full items-center gap-3 mb-2 rounded-xl border p-3 text-left transition ${privacy === option.value
                                        ? "border-sky-400 bg-sky-50"
                                        : "border-gray-200 hover:bg-gray-50"
                                    }`}
                            >
                                <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-white text-sky-500 shadow-sm">
                                    <i className={`fas ${option.icon}`} />
                                </div>

                                <div className="min-w-0 flex flex-1 flex-col items-start justify-center gap-1">
                                    <span className="text-sm font-semibold text-gray-800">
                                        {option.label}
                                    </span>
                                    <span className="text-xs text-gray-500">
                                        {option.description}
                                    </span>
                                </div>

                                {privacy === option.value && (
                                    <i className="fas fa-check-circle text-sky-500" />
                                )}
                            </button>
                        ))}
                    </div>
                </div>

                {/* BUTTONS */}
                <div className="flex gap-3">
                    <button
                        type="button"
                        disabled={saving}
                        onClick={onClose}
                        className="flex-1 rounded-xl border border-gray-200 px-4 py-3 text-sm font-semibold text-gray-600 hover:bg-gray-50 disabled:opacity-50"
                    >
                        Hủy
                    </button>

                    <button
                        type="button"
                        disabled={saving}
                        onClick={handleSave}
                        className="flex flex-1 items-center justify-center gap-2 rounded-xl bg-gradient-to-r from-[#3BBDF7] to-[#64CFF5] px-4 py-3 text-sm font-semibold text-white shadow-md hover:brightness-95 disabled:opacity-60"
                    >
                        {saving ? (
                            <>
                                <i className="fas fa-spinner fa-spin" />
                                Đang lưu...
                            </>
                        ) : (
                            <>
                                <i className="fas fa-save" />
                                Lưu thay đổi
                            </>
                        )}
                    </button>
                </div>
            </div>
        </div>
    );
}
