
"use client";

import { useState } from "react";
import type {
  PostInfo,
  ReactionType,
} from "../types/post";
import ReactionPicker from "./ReactionPicker";

interface Props {
  post: PostInfo;
  myReaction: ReactionType | null;
  reactionCount: number;
  onReact: (type: ReactionType | null) => void;
  onToggleComments: () => void;
  commentCount: number;

  isOwner: boolean;
  onEdit: () => void;
  onDelete: () => void;
}

export default function PostContent({
  post,
  myReaction,
  reactionCount,
  onReact,
  onToggleComments,
  commentCount,
  isOwner,
  onEdit,
  onDelete,
}: Props) {
  const [showMenu, setShowMenu] = useState(false);

  return (
    <article className="rounded-2xl border border-gray-100 bg-white p-4 shadow-sm sm:p-6">
      {/* HEADER */}
      <div className="flex items-center gap-3">
        <img
          src={post.author?.avatar_url || "/default-avatar.png"}
          alt={post.author?.username || "Người dùng"}
          className="h-11 w-11 shrink-0 rounded-full bg-gray-100 object-cover"
        />

        <div className="flex min-w-0 flex-1 flex-col gap-1 overflow-hidden text-left">
          <span className="truncate font-bold text-gray-500">
            {post.author?.username || "Người dùng"}
          </span>

          <span className="text-xs text-gray-400">
            {post.created_at
              ? new Date(post.created_at).toLocaleString("vi-VN")
              : ""}
          </span>
        </div>

        {/* MENU CHỈ HIỆN VỚI CHỦ BÀI VIẾT */}
        {isOwner && (
          <div className="relative shrink-0">
            <button
              type="button"
              aria-label="Tùy chọn bài viết"
              aria-expanded={showMenu}
              onClick={(event) => {
                event.stopPropagation();
                setShowMenu((prev) => !prev);
              }}
              className="flex h-9 w-9 items-center justify-center rounded-full text-gray-500 transition hover:bg-gray-100 hover:text-gray-800"
            >
              <i className="fas fa-ellipsis-v text-lg" />
            </button>

            {showMenu && (
              <div
                className="absolute right-0 top-11 z-50 w-52 overflow-hidden rounded-xl border border-gray-100 bg-white py-1 shadow-xl"
                onClick={(event) => event.stopPropagation()}
              >
                <button
                  type="button"
                  onClick={() => {
                    setShowMenu(false);
                    onEdit();
                  }}
                  className="flex w-full items-center gap-3 px-4 py-3 text-left text-sm font-medium text-gray-700 transition hover:bg-gray-50"
                >
                  <i className="fas fa-pen w-4 text-blue-500" />
                  <span className="text-gray-700 text-sm">Chỉnh sửa bài viết</span>
                </button>

                <button
                  type="button"
                  onClick={() => {
                    setShowMenu(false);
                    onDelete();
                  }}
                  className="flex w-full items-center gap-3 px-4 py-3 text-left text-sm font-medium text-red-600 transition hover:bg-red-50"
                >
                  <i className="fas fa-trash-alt w-4" />
                  <span className="text-red-600 text-sm">Xóa bài viết</span>
                </button>
              </div>
            )}
          </div>
        )}
      </div>

      {/* CONTENT */}
      <p className="mt-4 whitespace-pre-wrap break-words text-left leading-relaxed text-gray-700">
        {post.content}
      </p>

      {/* MEDIA */}
      {!!post.media_list?.length && (
        <div
          className={`mt-4 grid gap-2 ${
            post.media_list.length === 1
              ? "grid-cols-1"
              : "grid-cols-2"
          }`}
        >
          {post.media_list.map((media) => {
            const mediaType = media.media_type?.toUpperCase();

            return (
              <div
                key={media.id}
                className="overflow-hidden rounded-xl bg-gray-100"
              >
                {mediaType === "VIDEO" ? (
                  <video
                    src={media.media_url}
                    controls
                    playsInline
                    preload="metadata"
                    className="max-h-[500px] min-h-32 w-full rounded-xl bg-black object-contain"
                  >
                    Trình duyệt không hỗ trợ phát video.
                  </video>
                ) : (
                  <img
                    src={media.media_url}
                    alt="Ảnh bài viết"
                    loading="lazy"
                    className="max-h-[450px] min-h-32 w-full object-cover"
                  />
                )}
              </div>
            );
          })}
        </div>
      )}

      {/* COUNTS */}
      <div className="mt-4 flex flex-wrap items-center justify-between gap-2 border-t border-gray-100 pt-3">
        <span className="text-sm text-gray-500">
          {reactionCount} cảm xúc
        </span>

        <span className="text-sm text-gray-500">
          {commentCount} bình luận
        </span>
      </div>

      {/* ACTIONS */}
      <div className="mt-2 flex items-center gap-2 border-t border-gray-100 pt-2">
        <div className="flex flex-1 justify-center">
          <ReactionPicker
            value={myReaction}
            onChange={onReact}
          />
        </div>

        <button
          type="button"
          onClick={(event) => {
            event.stopPropagation();
            onToggleComments();
          }}
          className="flex flex-1 items-center justify-center gap-2 rounded-lg py-3 text-sm font-semibold text-gray-500 transition hover:bg-gray-50 hover:text-blue-600"
        >
          <i className="far fa-comment-alt" />
          <span>Bình luận ({commentCount})</span>
        </button>
      </div>
    </article>
  );
}
