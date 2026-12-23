"use client";

import { Suspense, useEffect, useState } from "react";
import Image from "next/image";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { jwtDecode } from "jwt-decode";
import api from "@/app/utils/api";
import Header from "../components/Header";

type SearchType = "users" | "posts";

interface SearchUser {
  id: string;
  username: string;
  avatar_url?: string | null;
  relationship?: string | null;
  mutualFriends?: number;
}

interface SearchPost {
  id: string;
  content: string;
  created_at?: string;
  like_count: number;
  comment_count: number;
  hashtags?: string[];
  author?: {
    id?: string;
    username?: string;
    avatar_url?: string | null;
  };
}

interface SearchPage<T> {
  items: T[];
  total_elements: number;
  total_pages: number;
}

interface ApiEnvelope<T> {
  data: T;
}

interface CurrentUser {
  id?: string;
  username?: string;
  avatar_url?: string | null;
  avatarUrl?: string | null;
  role?: string;
}

interface JwtPayloadWithGroups {
  groups?: string[];
}

function SearchResults() {
  const router = useRouter();
  const searchParams = useSearchParams();
  const keyword = searchParams.get("q")?.trim() ?? "";
  const requestedType = searchParams.get("type");
  const searchType: SearchType =
    requestedType === "posts" ? "posts" : "users";
  const requestedPage = Number(searchParams.get("page") ?? 0);
  const page =
    Number.isInteger(requestedPage) && requestedPage >= 0
      ? requestedPage
      : 0;

  const [currentUser, setCurrentUser] = useState<CurrentUser | null>(null);
  const [authLoading, setAuthLoading] = useState(true);
  const [users, setUsers] = useState<SearchUser[]>([]);
  const [posts, setPosts] = useState<SearchPost[]>([]);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [isSearching, setIsSearching] = useState(false);
  const [searchError, setSearchError] = useState(false);
  const [retryCount, setRetryCount] = useState(0);
  const isAdmin = currentUser?.role === "ADMIN";

  useEffect(() => {
    const token = localStorage.getItem("jwt_token");
    const userId = localStorage.getItem("user_id");

    if (!token) {
      router.replace("/login");
      return;
    }

    let role = "USER";
    try {
      const decoded = jwtDecode<JwtPayloadWithGroups>(token);
      if (decoded.groups?.includes("ADMIN")) {
        role = "ADMIN";
      }
    } catch (error) {
      console.error("Không thể đọc thông tin vai trò từ token:", error);
    }

    let cancelled = false;
    const storedUserId = userId;

    async function loadCurrentUser() {
      if (!storedUserId) {
        setAuthLoading(false);
        return;
      }

      try {
        const response = await api.get(`/api/users/profile/${storedUserId}`);
        if (!cancelled) {
          setCurrentUser({
            ...response.data?.data,
            id: storedUserId,
            role,
          });
        }
      } catch (error) {
        console.error("Không thể tải thông tin người dùng:", error);
        if (!cancelled) {
          setCurrentUser({ id: storedUserId, role });
        }
      } finally {
        if (!cancelled) {
          setAuthLoading(false);
        }
      }
    }

    void loadCurrentUser();

    return () => {
      cancelled = true;
    };
  }, [router]);

  useEffect(() => {
    if (authLoading || !keyword) return;

    let cancelled = false;

    async function search() {
      setIsSearching(true);
      setSearchError(false);

      try {
        if (searchType === "users") {
          const response = await api.get<ApiEnvelope<SearchPage<SearchUser>>>(
            "/api/v1/users/search",
            { params: { keyword, page, size: 20 } }
          );
          const result = response.data?.data;

          if (!Array.isArray(result?.items)) {
            throw new Error("Phản hồi tìm kiếm người dùng không hợp lệ.");
          }

          if (!cancelled) {
            setUsers(result.items);
            setPosts([]);
            setTotalPages(result.total_pages ?? 0);
            setTotalElements(result.total_elements ?? result.items.length);
          }
        } else {
          const response = await api.get<ApiEnvelope<SearchPage<SearchPost>>>(
            "/api/v1/posts/search",
            { params: { keyword, page, size: 20 } }
          );
          const result = response.data?.data;

          if (!Array.isArray(result?.items)) {
            throw new Error("Phản hồi tìm kiếm bài viết không hợp lệ.");
          }

          if (!cancelled) {
            setPosts(result.items);
            setUsers([]);
            setTotalPages(result.total_pages ?? 0);
            setTotalElements(result.total_elements ?? result.items.length);
          }
        }
      } catch (error) {
        if (!cancelled) {
          console.error("Lỗi tìm kiếm:", error);
          setUsers([]);
          setPosts([]);
          setTotalPages(0);
          setTotalElements(0);
          setSearchError(true);
        }
      } finally {
        if (!cancelled) {
          setIsSearching(false);
        }
      }
    }

    void search();

    return () => {
      cancelled = true;
    };
  }, [authLoading, keyword, searchType, page, retryCount]);

  const resultsCount = searchType === "users" ? users.length : posts.length;

  return (
    <div className="min-h-screen bg-[#f4f6f8] text-gray-800">
      <Header
        key={searchType}
        currentUser={currentUser}
        isAdmin={isAdmin}
        initialSearchType={searchType}
      />

      <main className="mx-auto max-w-5xl px-4 py-8 sm:px-6">
        <Link
          href="/"
          className="mb-5 inline-flex items-center gap-2 text-sm font-semibold text-sky-700 hover:text-sky-900"
        >
          <i className="fas fa-arrow-left" aria-hidden="true" />
          Về bảng tin
        </Link>

        <section className="mb-6 rounded-2xl bg-white p-5 shadow-sm sm:p-7">
          <p className="text-sm font-semibold uppercase tracking-wide text-sky-600">
            Kết quả tìm kiếm {searchType === "users" ? "người dùng" : "bài viết"}
          </p>
          <h1 className="mt-2 break-words text-2xl font-bold text-gray-900">
            {keyword ? `“${keyword}”` : "Nhập từ khóa để tìm kiếm"}
          </h1>
          {keyword && !isSearching && !searchError && resultsCount > 0 && (
            <p className="mt-2 text-sm text-gray-500">
              Tìm thấy {totalElements} kết quả
            </p>
          )}
        </section>

        {!keyword ? (
          <div className="rounded-2xl bg-white p-10 text-center text-sm text-gray-500 shadow-sm">
            Sử dụng ô tìm kiếm phía trên để tìm người dùng hoặc bài viết.
          </div>
        ) : authLoading || isSearching ? (
          <div className="rounded-2xl bg-white p-10 text-center shadow-sm">
            <div className="mx-auto h-7 w-7 animate-spin rounded-full border-2 border-sky-500 border-t-transparent" />
            <p className="mt-3 text-sm text-gray-500">Đang tìm kiếm...</p>
          </div>
        ) : searchError ? (
          <div className="rounded-2xl bg-white p-10 text-center shadow-sm">
            <p className="text-sm text-red-600">
              Không thể tải kết quả tìm kiếm. Vui lòng thử lại.
            </p>
            <button
              type="button"
              onClick={() => setRetryCount((count) => count + 1)}
              className="mt-4 rounded-lg bg-sky-600 px-4 py-2 text-sm font-semibold text-white hover:bg-sky-700"
            >
              Thử lại
            </button>
          </div>
        ) : resultsCount === 0 ? (
          <div className="rounded-2xl bg-white p-10 text-center shadow-sm">
            <i
              className="fas fa-magnifying-glass mb-3 text-3xl text-gray-300"
              aria-hidden="true"
            />
            <h2 className="font-semibold text-gray-800">
              Không tìm thấy kết quả phù hợp
            </h2>
            <p className="mt-2 text-sm text-gray-500">
              Thử từ khóa khác hoặc đổi loại tìm kiếm.
            </p>
          </div>
        ) : (
          <div className="space-y-3">
            {searchType === "users" &&
              users.map((user) => (
                <Link
                  key={user.id}
                  href={`/connexa/profile/${user.id}`}
                  className="flex items-center gap-4 rounded-2xl bg-white p-4 shadow-sm transition hover:shadow-md"
                >
                  <Image
                    src={user.avatar_url || "/logo.png"}
                    alt=""
                    width={52}
                    height={52}
                    unoptimized
                    className="h-13 w-13 rounded-full bg-gray-100 object-cover"
                  />
                  <div className="min-w-0 flex-1">
                    <p className="truncate font-semibold text-gray-900">
                      {user.username}
                    </p>
                    {typeof user.mutualFriends === "number" &&
                      user.mutualFriends > 0 && (
                        <p className="mt-1 text-sm text-gray-500">
                          {user.mutualFriends} bạn chung
                        </p>
                      )}
                  </div>
                  <span className="hidden text-sm font-medium text-sky-700 sm:block">
                    Xem trang cá nhân
                  </span>
                  <i
                    className="fas fa-chevron-right text-xs text-gray-400"
                    aria-hidden="true"
                  />
                </Link>
              ))}

            {searchType === "posts" &&
              posts.map((post) => (
                <Link
                  key={post.id}
                  href={`/connexa/post-detail/${post.id}`}
                  className="block rounded-2xl bg-white p-5 shadow-sm transition hover:shadow-md sm:p-6"
                >
                  <div className="flex items-center gap-3">
                    <Image
                      src={
                        post.author?.avatar_url || "/logo.png"
                      }
                      alt=""
                      width={40}
                      height={40}
                      unoptimized
                      className="h-10 w-10 rounded-full bg-gray-100 object-cover"
                    />
                    <div className="min-w-0">
                      <p className="truncate text-sm font-semibold text-gray-900">
                        {post.author?.username || "Người dùng"}
                      </p>
                      {post.created_at && (
                        <time className="text-xs text-gray-500">
                          {new Date(post.created_at).toLocaleString("vi-VN")}
                        </time>
                      )}
                    </div>
                  </div>

                  <p className="mt-4 whitespace-pre-wrap break-words text-sm leading-6 text-gray-700">
                    {post.content}
                  </p>

                  {post.hashtags && post.hashtags.length > 0 && (
                    <p className="mt-3 flex flex-wrap gap-2 text-sm font-medium text-sky-700">
                      {post.hashtags.map((tag) => (
                        <span key={tag}>#{tag}</span>
                      ))}
                    </p>
                  )}

                  <div className="mt-4 flex items-center gap-5 border-t border-gray-100 pt-3 text-xs text-gray-500">
                    <span>
                      <i className="fas fa-heart mr-1 text-rose-500" aria-hidden="true" />
                      {post.like_count} lượt thích
                    </span>
                    <span>
                      <i className="fas fa-comment mr-1 text-sky-600" aria-hidden="true" />
                      {post.comment_count} bình luận
                    </span>
                  </div>
                </Link>
              ))}
          </div>
        )}

        {!isSearching && !searchError && totalPages > 1 && (
          <nav
            aria-label="Phân trang kết quả tìm kiếm"
            className="mt-6 flex items-center justify-center gap-4"
          >
            <button
              type="button"
              disabled={page === 0}
              onClick={() =>
                router.push(
                  `/connexa/search?q=${encodeURIComponent(keyword)}&type=${searchType}&page=${Math.max(0, page - 1)}`
                )
              }
              className="rounded-lg border border-gray-200 bg-white px-4 py-2 text-sm font-medium text-gray-700 disabled:cursor-not-allowed disabled:opacity-50"
            >
              Trước
            </button>
            <span className="text-sm text-gray-600">
              Trang {page + 1} / {totalPages}
            </span>
            <button
              type="button"
              disabled={page + 1 >= totalPages}
              onClick={() =>
                router.push(
                  `/connexa/search?q=${encodeURIComponent(keyword)}&type=${searchType}&page=${page + 1}`
                )
              }
              className="rounded-lg border border-gray-200 bg-white px-4 py-2 text-sm font-medium text-gray-700 disabled:cursor-not-allowed disabled:opacity-50"
            >
              Sau
            </button>
          </nav>
        )}
      </main>
    </div>
  );
}

function SearchPageFallback() {
  return (
    <div className="flex min-h-screen items-center justify-center bg-[#f4f6f8]">
      <p className="text-sm text-gray-500">Đang mở tìm kiếm...</p>
    </div>
  );
}

export default function SearchPage() {
  return (
    <Suspense fallback={<SearchPageFallback />}>
      <SearchResults />
    </Suspense>
  );
}
