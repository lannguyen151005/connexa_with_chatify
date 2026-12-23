
"use client";

import { useCallback, useEffect, useState } from "react";

import { FriendRequest } from "../types/Friend";
import api from "@/app/utils/api";

export function useFriendRequests(userId: string | null) {
    const [requests, setRequests] = useState<FriendRequest[]>([]);
    const [loading, setLoading] = useState(false);
    const [error, setError] = useState("");
    const [page, setPage] = useState(0);
    const [totalPages, setTotalPages] = useState(0);
    const [totalElements, setTotalElements] = useState(0);

    const fetchRequests = useCallback(async (pageNumber = 0) => {
        if (!userId) return;

        setLoading(true);
        setError("");

        try {
            const response = await api.get(
                "/api/v1/friend-requests/incoming",
                {
                    params: {
                        page: pageNumber,
                        size: 10
                    }
                }
            );

            const result = response.data?.data;

            if (!Array.isArray(result?.items)) {
                throw new Error("Dữ liệu lời mời kết bạn không hợp lệ.");
            }

            setRequests(result.items);
            setPage(result.page ?? pageNumber);
            setTotalPages(result.total_pages ?? 0);
            setTotalElements(result.total_elements ?? 0);

        } catch (err: any) {
            console.error("Lỗi lấy lời mời kết bạn:", err);

            setError(
                err.response?.data?.message ||
                err.message ||
                "Không thể tải danh sách lời mời."
            );
        } finally {
            setLoading(false);
        }
    }, [userId]);

    useEffect(() => {
        if (userId) {
            void fetchRequests(0);
        }
    }, [userId, fetchRequests]);

    const acceptRequest = async (requestId: string) => {
        await api.put(
            `/api/v1/friend-requests/${requestId}/accept`
        );

        const remaining = requests.length - 1;
        const nextPage = remaining === 0 && page > 0
            ? page - 1
            : page;

        await fetchRequests(nextPage);
    };

    const rejectRequest = async (requestId: string) => {
        await api.put(
            `/api/v1/friend-requests/${requestId}/reject`
        );

        const remaining = requests.length - 1;
        const nextPage = remaining === 0 && page > 0
            ? page - 1
            : page;

        await fetchRequests(nextPage);
    };

    return {
        requests,
        loading,
        error,
        page,
        totalPages,
        totalElements,
        fetchRequests,
        acceptRequest,
        rejectRequest
    };
}
