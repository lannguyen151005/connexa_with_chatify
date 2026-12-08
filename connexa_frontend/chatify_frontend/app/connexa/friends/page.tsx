
"use client";

import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import Header from "../components/Header";
import api from "../../utils/api";

import FriendList from "./components/FriendList";
import FriendPagination from "./components/FriendPagination";


import { useFriends } from "./services/useFriends";


import FriendsHeader from "./components/FriendHeader";
import { useFriendRequests } from "../hooks/useFriendRequests";
import FriendRequestList from "../components/FriendRequestList";

type ActiveTab = "friends" | "requests";

export default function FriendsPage() {
    const router = useRouter();

    const [currentUser, setCurrentUser] = useState<any>(null);
    const [userId, setUserId] = useState<string | null>(null);
    const [authLoading, setAuthLoading] = useState(true);

    const [search, setSearch] = useState("");
    const [onlineOnly, setOnlineOnly] = useState(false);

    const [activeTab, setActiveTab] =
        useState<ActiveTab>("friends");

    // Hook danh sách bạn bè
    const {
        friends,
        loading,
        error,
        page,
        totalPages,
        totalElements,
        fetchFriends,
    } = useFriends(userId);

    // Hook danh sách lời mời kết bạn
    const friendRequests = useFriendRequests(userId);

    // Xác thực và lấy thông tin người dùng
    useEffect(() => {
        const token = localStorage.getItem("jwt_token");
        const storedUserId = localStorage.getItem("user_id");

        if (!token) {
            router.replace("/login");
            return;
        }

        if (!storedUserId) {
            setAuthLoading(false);
            return;
        }

        setUserId(storedUserId);

        let cancelled = false;

        async function loadUser() {
            try {
                const response = await api.get(
                    `/api/users/profile/${storedUserId}`
                );

                if (cancelled) return;

                const user = response.data?.data;

                if (user) {
                    setCurrentUser({
                        ...user,
                        avatarUrl:
                            user.avatarUrl ||
                            user.avatar_url ||
                            "https://cdn-icons-png.flaticon.com/512/149/149071.png",
                    });
                }
            } catch (err) {
                console.error(
                    "Lỗi lấy thông tin tài khoản:",
                    err
                );
            } finally {
                if (!cancelled) {
                    setAuthLoading(false);
                }
            }
        }

        void loadUser();

        return () => {
            cancelled = true;
        };
    }, [router]);

    // Lọc danh sách bạn bè
    const filteredFriends = friends.filter((friend) => {
        const matchesSearch = friend.username
            .toLowerCase()
            .includes(search.trim().toLowerCase());

        return matchesSearch &&
            (!onlineOnly || friend._online);
    });

    const onlineCount = friends.filter(
        (friend) => friend._online
    ).length;

    return (
        <div className="min-h-screen bg-[#f4f6f8] text-gray-800">

            <Header currentUser={currentUser} />

            <main className="mx-auto flex max-w-7xl justify-center px-4 py-6">
                <div className="grid w-full grid-cols-1 gap-6 md:max-w-5xl">

                    <section className="min-w-0 space-y-5">

                        {/* Tabs */}
                        <div className="overflow-hidden rounded-2xl border border-gray-200 bg-white shadow-sm">
                            <div className="flex border-b border-gray-100">

                                <button
                                    type="button"
                                    onClick={() => setActiveTab("friends")}
                                    className={`flex-1 px-4 py-4 text-sm font-semibold transition sm:text-base ${
                                        activeTab === "friends"
                                            ? "border-b-2 border-[#35baf0] text-[#20aee8]"
                                            : "text-gray-500 hover:bg-gray-50"
                                    }`}
                                >
                                    Tất cả bạn bè
                                    <span className="ml-2 rounded-full bg-gray-100 px-2 py-1 text-xs text-gray-600">
                                        {totalElements}
                                    </span>
                                </button>

                                <button
                                    type="button"
                                    onClick={() => setActiveTab("requests")}
                                    className={`flex-1 px-4 py-4 text-sm font-semibold transition sm:text-base ${
                                        activeTab === "requests"
                                            ? "border-b-2 border-[#35baf0] text-[#20aee8]"
                                            : "text-gray-500 hover:bg-gray-50"
                                    }`}
                                >
                                    Lời mời kết bạn

                                    {friendRequests.totalElements > 0 && (
                                        <span className="ml-2 rounded-full bg-red-500 px-2 py-1 text-xs text-white">
                                            {friendRequests.totalElements}
                                        </span>
                                    )}
                                </button>

                            </div>
                        </div>

                        {/* Tab bạn bè */}
                        {activeTab === "friends" && (
                            <>
                                <FriendsHeader
                                    totalElements={totalElements}
                                    onlineCount={onlineCount}
                                    search={search}
                                    onSearchChange={setSearch}
                                    onlineOnly={onlineOnly}
                                    onOnlineOnlyChange={setOnlineOnly}
                                />

                                <FriendList
                                    friends={filteredFriends}
                                    loading={authLoading || loading}
                                    error={
                                        !authLoading && !userId
                                            ? "Không tìm thấy thông tin người dùng."
                                            : error
                                    }
                                    search={search}
                                    onlineOnly={onlineOnly}
                                    onRetry={() => fetchFriends(page)}
                                    onClearFilters={() => {
                                        setSearch("");
                                        setOnlineOnly(false);
                                    }}
                                />

                                {!authLoading &&
                                    !loading &&
                                    !error &&
                                    totalPages > 1 && (
                                        <div className="overflow-hidden rounded-2xl border border-gray-200 bg-white shadow-sm">
                                            <FriendPagination
                                                page={page}
                                                totalPages={totalPages}
                                                totalElements={totalElements}
                                                onPageChange={fetchFriends}
                                            />
                                        </div>
                                    )}
                            </>
                        )}

                        {/* Tab lời mời kết bạn */}
                        {activeTab === "requests" && (
                            <>
                                <FriendRequestList
                                    requests={friendRequests.requests}
                                    loading={
                                        authLoading ||
                                        friendRequests.loading
                                    }
                                    error={friendRequests.error}
                                    onAccept={friendRequests.acceptRequest}
                                    onReject={friendRequests.rejectRequest}
                                    onRetry={() =>
                                        friendRequests.fetchRequests(
                                            friendRequests.page
                                        )
                                    }
                                />

                                {!authLoading &&
                                    !friendRequests.loading &&
                                    !friendRequests.error &&
                                    friendRequests.totalPages > 1 && (
                                        <div className="overflow-hidden rounded-2xl border border-gray-200 bg-white shadow-sm">
                                            <FriendPagination
                                                page={friendRequests.page}
                                                totalPages={friendRequests.totalPages}
                                                totalElements={friendRequests.totalElements}
                                                onPageChange={
                                                    friendRequests.fetchRequests
                                                }
                                            />
                                        </div>
                                    )}
                            </>
                        )}

                    </section>

                </div>
            </main>
        </div>
    );
}
