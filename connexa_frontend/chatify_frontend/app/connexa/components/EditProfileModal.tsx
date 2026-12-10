
"use client";

import React, { useEffect, useRef, useState } from "react";
import api from "@/app/utils/api";
import toast from "react-hot-toast";
import BirthdayPicker from "./BirthdayPicker";

interface EditProfileModalProps {
    show: boolean;
    profile: {
        avatarUrl?: string | null;
        birthday?: string | null;
        note?: string | null;
    };
    onClose: () => void;
    onUpdated: (data: {
        avatarUrl: string;
        birthday: string;
        note: string;
    }) => void;
}

const DEFAULT_AVATAR =
    "https://mdbcdn.b-cdn.net/img/Photos/new-templates/bootstrap-chat/ava1-bg.webp";

export default function EditProfileModal({
    show,
    profile,
    onClose,
    onUpdated,
}: EditProfileModalProps) {
    const fileInputRef = useRef<HTMLInputElement>(null);

    const [avatarPreview, setAvatarPreview] = useState("");
    const [selectedFile, setSelectedFile] = useState<File | null>(null);
    const [birthday, setBirthday] = useState("");
    const [note, setNote] = useState("");
    const [isSaving, setIsSaving] = useState(false);

    useEffect(() => {
        if (show) {
            setAvatarPreview(profile.avatarUrl || DEFAULT_AVATAR);
            setBirthday(profile.birthday?.slice(0, 10) || "");
            setNote(profile.note || "");
            setSelectedFile(null);
        }
    }, [show, profile]);

    // Giải phóng URL preview để tránh rò rỉ bộ nhớ
    useEffect(() => {
        if (!selectedFile) return;

        const previewUrl = URL.createObjectURL(selectedFile);
        setAvatarPreview(previewUrl);

        return () => URL.revokeObjectURL(previewUrl);
    }, [selectedFile]);

    if (!show) return null;

    const handleSelectAvatar = (
        e: React.ChangeEvent<HTMLInputElement>
    ) => {
        const file = e.target.files?.[0];

        if (!file) return;

        if (!file.type.startsWith("image/")) {
            toast.error("Vui lòng chọn file hình ảnh!");
            e.target.value = "";
            return;
        }

        if (file.size > 5 * 1024 * 1024) {
            toast.error("Ảnh không được vượt quá 5MB!");
            e.target.value = "";
            return;
        }

        setSelectedFile(file);
    };

    const handleSave = async () => {
        if (isSaving) return;

        try {
            setIsSaving(true);

            let avatarUrl = profile.avatarUrl || "";

            // Chỉ upload khi người dùng chọn ảnh mới
            if (selectedFile) {
                const formData = new FormData();
                formData.append("file", selectedFile);

                const uploadResponse = await api.post(
                    "/api/upload",
                    formData,
                    {
                        headers: {
                            "Content-Type": "multipart/form-data",
                        },
                    }
                );

                avatarUrl = uploadResponse.data.url;

                if (!avatarUrl) {
                    throw new Error("Không nhận được URL ảnh từ server");
                }
            }

            // Cập nhật thông tin hồ sơ
            const updateData = {
                avatarUrl,
                birthday: birthday || null,
                note: note.trim(),
            };

            await api.put("/api/users/profile", updateData);

            toast.success("Cập nhật hồ sơ thành công!");

            onUpdated({
                avatarUrl,
                birthday,
                note: note.trim(),
            });

            onClose();
        } catch (error: any) {
            console.error("Lỗi cập nhật hồ sơ:", error);

            toast.error(
                error?.response?.data?.message ||
                "Không thể cập nhật hồ sơ. Vui lòng thử lại!"
            );
        } finally {
            setIsSaving(false);
        }
    };

    return (
        <div
            className="fixed inset-0 z-[100] flex items-center justify-center bg-black/50 px-3 py-5"
            onMouseDown={(e) => {
                if (e.target === e.currentTarget && !isSaving) {
                    onClose();
                }
            }}
        >
            <div
                className="relative max-h-[90vh] w-full max-w-lg overflow-y-auto [scrollbar-width:none] [&::-webkit-scrollbar]:hidden rounded-2xl bg-white p-5 shadow-2xl sm:p-7"
                onMouseDown={(e) => e.stopPropagation()}
            >
                {/* Header */}
                <div className="mb-6 flex items-center justify-between">
                    <h2 className="text-xl font-bold text-gray-800 sm:text-2xl">
                        Chỉnh sửa hồ sơ
                    </h2>

                    <button
                        type="button"
                        onClick={onClose}
                        disabled={isSaving}
                        className="rounded-full p-2 text-gray-500 transition hover:bg-gray-100 hover:text-red-500 disabled:opacity-50"
                        aria-label="Đóng"
                    >
                        <i className="fas fa-times text-lg"></i>
                    </button>
                </div>

                {/* Avatar */}
                <div className="mb-7 flex flex-col items-center">
                    <div className="relative">
                        <img
                            src={avatarPreview || DEFAULT_AVATAR}
                            alt="Ảnh đại diện"
                            className="h-28 w-28 rounded-full border-4 border-gray-100 object-cover shadow-sm"
                        />

                        <button
                            type="button"
                            onClick={() => fileInputRef.current?.click()}
                            disabled={isSaving}
                            className="absolute bottom-0 right-0 flex h-9 w-9 items-center justify-center rounded-full border-2 border-white bg-sky-500 text-white shadow-md transition hover:bg-sky-600"
                            aria-label="Chọn ảnh đại diện"
                        >
                            <i className="fas fa-camera"></i>
                        </button>
                    </div>

                    <p className="mt-3 text-sm font-medium text-gray-600">
                        Ảnh đại diện
                    </p>

                    <p className="mt-1 text-xs text-gray-400">
                        PNG, JPG hoặc WEBP. Tối đa 5MB.
                    </p>

                    <input
                        ref={fileInputRef}
                        type="file"
                        accept="image/*"
                        hidden
                        onChange={handleSelectAvatar}
                    />
                </div>

                {/* Birthday */}
                {/* Birthday */}
                <div className="mb-5">
                    <label className="mb-2 block text-sm font-semibold text-gray-700">
                        <i className="fas fa-calendar-alt mr-2 text-sky-500" />
                        Ngày sinh
                    </label>

                    <BirthdayPicker
                        value={birthday}
                        onChange={setBirthday}
                        disabled={isSaving}
                    />
                </div>

                {/* Note */}
                <div className="mb-7">
                    <label
                        htmlFor="profile-note"
                        className="mb-2 block text-sm font-semibold text-gray-700"
                    >
                        <i className="fas fa-pen mr-2 text-sky-500"></i>
                        Giới thiệu bản thân
                    </label>

                    <textarea
                        id="profile-note"
                        rows={4}
                        maxLength={500}
                        value={note}
                        onChange={(e) => setNote(e.target.value)}
                        disabled={isSaving}
                        placeholder="Viết một chút về bản thân bạn..."
                        className="w-full resize-none rounded-xl border border-gray-200 px-4 py-3 text-sm outline-none transition focus:border-sky-400 focus:ring-2 focus:ring-sky-100 disabled:bg-gray-100"
                    />

                    <p className="mt-1 text-right text-xs text-gray-400">
                        {note.length}/500 ký tự
                    </p>
                </div>

                {/* Buttons */}
                <div className="flex gap-3">
                    <button
                        type="button"
                        onClick={onClose}
                        disabled={isSaving}
                        className="flex-1 rounded-xl border border-gray-200 px-4 py-3 text-sm font-semibold text-gray-600 transition hover:bg-gray-50 disabled:opacity-50"
                    >
                        Hủy
                    </button>

                    <button
                        type="button"
                        onClick={handleSave}
                        disabled={isSaving}
                        className="flex flex-1 items-center justify-center gap-2 rounded-xl bg-gradient-to-r from-[#3BBDF7] to-[#64CFF5] px-4 py-3 text-sm font-semibold text-white shadow-md transition hover:brightness-95 disabled:cursor-not-allowed disabled:opacity-60"
                    >
                        {isSaving ? (
                            <>
                                <i className="fas fa-spinner fa-spin"></i>
                                Đang lưu...
                            </>
                        ) : (
                            <>
                                <i className="fas fa-save"></i>
                                Lưu thay đổi
                            </>
                        )}
                    </button>
                </div>
            </div>
        </div>
    );
}
