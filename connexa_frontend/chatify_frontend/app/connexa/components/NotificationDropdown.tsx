
"use client";

import { useRouter } from "next/navigation";
import { useNotifications } from "@/app/context/NotificationContext";
import { Notification } from "@/app/connexa/types/notification";

interface Props {
  onClose: () => void;
}

export default function NotificationDropdown({
  onClose,
}: Props) {
  const router = useRouter();

  const {
    notifications,
    actors,
    loading,
    markAsRead,
    deleteNotification,
  } = useNotifications();

  const getMessage = (type: string) => {
    switch (type) {
      case "NEW_POST":
        return "đã đăng một bài viết mới";

      case "POST_REACTION":
        return "đã bày tỏ cảm xúc về bài viết của bạn";

      case "POST_COMMENT":
        return "đã bình luận bài viết của bạn";

      case "SYSTEM_WARNING":
        return "";

      default:
        return "đã tương tác với bạn";
    }
  };

  const getIcon = (type: string) => {
    switch (type) {
      case "NEW_POST":
        return "fas fa-file-alt";

      case "POST_REACTION":
        return "fas fa-heart";

      case "POST_COMMENT":
        return "fas fa-comment";

      case "SYSTEM_WARNING":
        return "fas fa-shield-halved";

      default:
        return "fas fa-bell";
    }
  };

  const handleClick = async (notification: Notification) => {
    if (!notification.is_read) {
      await markAsRead(notification.id);
    }

    onClose();

    if (notification.post_id) {
      router.push(
        `/connexa/post-detail/${notification.post_id}`
      );
    }
  };

  const formatDate = (date: string) => {
    const parsedDate = new Date(date);

    if (Number.isNaN(parsedDate.getTime())) {
      return "";
    }

    return parsedDate.toLocaleString("vi-VN");
  };

  return (
    <div className="absolute right-0 top-12 z-50 w-[380px] max-w-[90vw] overflow-hidden rounded-2xl border border-gray-100 bg-white shadow-xl">

      {/* Header */}
      <div className="flex items-center justify-between border-b p-4">
        <div className="flex items-center gap-2">
          <h3 className="text-lg font-bold text-black">
            Thông báo
          </h3>
        </div>

        <button
          type="button"
          onClick={onClose}
          className="text-gray-400 transition hover:text-gray-700"
          aria-label="Đóng thông báo"
        >
          <i className="fas fa-times" />
        </button>
      </div>

      {/* Notification list */}
      <div className="max-h-[450px] overflow-y-auto">

        {loading ? (
          <div className="p-6 text-center text-sm text-gray-400">
            Đang tải thông báo...
          </div>
        ) : notifications.length === 0 ? (
          <div className="p-8 text-center">
            <i className="far fa-bell mb-3 text-3xl text-gray-300" />

            <p className="text-sm text-gray-500">
              Bạn chưa có thông báo nào.
            </p>
          </div>
        ) : (
          notifications.map((item) => {
            // Lấy thông tin actor an toàn
            const actor = actors?.[item.actor_id];

            return (
              <div
                key={item.id}
                className={`flex items-start gap-2 border-b border-gray-100 p-3 transition hover:bg-gray-50 ${
                  !item.is_read ? "bg-sky-50" : "bg-white"
                }`}
              >

                {/* Click notification */}
                <button
                  type="button"
                  onClick={() => handleClick(item)}
                  className="flex min-w-0 flex-1 items-start gap-3 text-left"
                >

                  {/* Avatar */}
                  <div className="relative flex h-11 w-11 shrink-0 items-center justify-center overflow-hidden rounded-full bg-sky-100">

                    {actor?.avatar_url ? (
                      <img
                        src={actor.avatar_url}
                        alt={actor.username || "Người dùng"}
                        className="h-full w-full object-cover"
                        onError={(event) => {
                          event.currentTarget.style.display = "none";
                        }}
                      />
                    ) : (
                      <i className="fas fa-user text-sky-600" />
                    )}

                    <span className="absolute bottom-0 right-0 flex h-5 w-5 items-center justify-center rounded-full border-2 border-white bg-sky-500 text-white">
                      <i className={`${getIcon(item.type)} text-[9px]`} />
                    </span>

                  </div>

                  {/* Content */}
                  <div className="min-w-0 flex-1">

                    <p className="break-words text-sm text-gray-700">
                      {item.type === "SYSTEM_WARNING" ? (
                        <>
                          <span className="font-bold text-gray-900">Cảnh báo hệ thống</span>{" "}
                          {item.message || "Bạn có một thông báo từ Connexa."}
                        </>
                      ) : (
                        <>
                          <span className="font-bold text-gray-900">{actor?.username ?? "Người dùng"}</span>{" "}
                          {getMessage(item.type)}
                        </>
                      )}
                    </p>

                    <p className="mt-1 text-xs text-gray-400">
                      {formatDate(item.created_at)}
                    </p>

                  </div>

                  {/* Unread indicator */}
                  {!item.is_read && (
                    <span className="mt-2 h-2.5 w-2.5 shrink-0 rounded-full bg-sky-500" />
                  )}

                </button>

                {/* Delete */}
                <button
                  type="button"
                  onClick={() => deleteNotification(item.id)}
                  className="rounded-lg p-2 text-gray-400 transition hover:bg-red-50 hover:text-red-500"
                  title="Xóa thông báo"
                  aria-label="Xóa thông báo"
                >
                  <i className="fas fa-trash-alt text-xs" />
                </button>

              </div>
            );
          })
        )}

      </div>
    </div>
  );
}
