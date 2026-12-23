
"use client";

import { useState } from "react";
import { useRouter } from "next/navigation";
import { FriendRequest } from "../types/Friend";
import { DEFAULT_AVATAR } from "../friends/types/Friend";


interface Props {
    requests: FriendRequest[];
    loading: boolean;
    error: string;
    onAccept: (id: string) => Promise<void>;
    onReject: (id: string) => Promise<void>;
    onRetry: () => void;
}

export default function FriendRequestList({
    requests,
    loading,
    error,
    onAccept,
    onReject,
    onRetry
}: Props) {
    const router = useRouter();

    const [processingId, setProcessingId] = useState<string | null>(null);
    const [actionError, setActionError] = useState("");

    const handleAction = async (
        id: string,
        action: "accept" | "reject"
    ) => {
        setProcessingId(id);
        setActionError("");

        try {
            if (action === "accept") {
                await onAccept(id);
            } else {
                await onReject(id);
            }
        } catch (err: any) {
            setActionError(
                err.response?.data?.message ||
                "Không thể xử lý lời mời kết bạn."
            );
        } finally {
            setProcessingId(null);
        }
    };

    if (loading) {
        return (
            <div className="rounded-2xl bg-white py-20 text-center">
                <div className="mx-auto h-9 w-9 animate-spin rounded-full border-4 border-sky-400 border-t-transparent" />
                <p className="mt-4 text-sm text-gray-500">
                    Đang tải lời mời kết bạn...
                </p>
            </div>
        );
    }

    if (error) {
        return (
            <div className="rounded-2xl bg-white px-5 py-16 text-center">
                <p className="text-sm text-red-500">{error}</p>
                <button
                    onClick={onRetry}
                    className="mt-4 rounded-lg bg-sky-500 px-5 py-2 text-white"
                >
                    Thử lại
                </button>
            </div>
        );
    }

    return (
        <div className="overflow-hidden rounded-2xl border border-gray-200 bg-white shadow-sm">
            <div className="flex items-center justify-between border-b border-gray-100 px-6 py-5">
                <h2 className="text-lg font-bold text-gray-800">
                    Lời mời kết bạn
                </h2>

                <span className="rounded-full bg-[#e8f7fc] px-3 py-1 text-sm font-semibold text-[#20aee8]">
                    {requests.length} người
                </span>
            </div>

            {actionError && (
                <p className="px-5 py-3 text-sm text-red-500">
                    {actionError}
                </p>
            )}

            {requests.length === 0 ? (
                <div className="py-16 text-center">
                    <div className="text-4xl">👥</div>
                    <h3 className="mt-4 font-semibold text-gray-700">
                        Chưa có lời mời kết bạn
                    </h3>
                    <p className="mt-2 text-sm text-gray-400">
                        Khi có người gửi lời mời, bạn sẽ thấy ở đây.
                    </p>
                </div>
            ) : (
                <div className="divide-y divide-gray-100">
                    {requests.map((request) => {
                        const processing = processingId === request.id;

                        return (
                            <div
                                key={request.id}
                                className="flex flex-col gap-4 px-4 py-4 sm:flex-row sm:items-center sm:px-6"
                            >
                                <button
                                    type="button"
                                    onClick={() =>
                                        router.push(
                                            `/connexa/profile/${request.senderId}`
                                        )
                                    }
                                    className="shrink-0"
                                >
                                    <img
                                        src={request.avatarUrl || DEFAULT_AVATAR}
                                        alt={request.username}
                                        onError={(event) => {
                                            event.currentTarget.onerror = null;
                                            event.currentTarget.src = DEFAULT_AVATAR;
                                        }}
                                        className="h-14 w-14 rounded-full border border-gray-100 object-cover"
                                    />
                                </button>

                                <div className="min-w-0 flex-1">
                                    <button
                                        type="button"
                                        onClick={() =>
                                            router.push(
                                                `/connexa/profile/${request.senderId}`
                                            )
                                        }
                                        className="truncate font-bold text-gray-800 hover:text-sky-500"
                                    >
                                        {request.username}
                                    </button>
                                    <br />

                                    <span className="text-sm text-gray-500">
                                        Muốn kết bạn với bạn
                                    </span>
                                    <br />

                                    <span className="text-xs text-gray-400">
                                        {new Date(request.createdAt).toLocaleString("vi-VN")}
                                    </span>
                                </div>

                                <div className="flex shrink-0 gap-2">
                                    <button
                                        type="button"
                                        disabled={processing}
                                        onClick={() =>
                                            handleAction(request.id, "accept")
                                        }
                                        className="flex-1 whitespace-nowrap rounded-lg bg-[#35baf0] px-4 py-2 text-sm font-semibold text-white transition hover:bg-sky-500 disabled:cursor-not-allowed disabled:opacity-50"
                                    >
                                        {processing ? "Đang xử lý..." : "Đồng ý"}
                                    </button>

                                    <button
                                        type="button"
                                        disabled={processing}
                                        onClick={() =>
                                            handleAction(request.id, "reject")
                                        }
                                        className="flex-1 whitespace-nowrap rounded-lg border border-gray-200 px-4 py-2 text-sm font-semibold text-gray-600 transition hover:bg-gray-100 disabled:cursor-not-allowed disabled:opacity-50"
                                    >
                                        Từ chối
                                    </button>
                                </div>
                            </div>
                        );
                    })}
                </div>
            )}
        </div>
    );
}
