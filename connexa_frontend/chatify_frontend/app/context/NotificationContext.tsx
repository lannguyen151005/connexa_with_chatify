
"use client";

import React, {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useRef,
  useState,
} from "react";

import api from "@/app/utils/api";
import { Notification } from "@/app/connexa/types/notification";
import toast from "react-hot-toast";

interface Actor {
  id: string;
  username: string;
  avatar_url?: string;
}

interface NotificationContextType {
  notifications: Notification[];
  actors: Record<string, Actor>;
  unreadCount: number;
  loading: boolean;
  connected: boolean;
  fetchNotifications: () => Promise<void>;
  markAsRead: (id: string) => Promise<void>;
  deleteNotification: (id: string) => Promise<void>;
}

const NotificationContext =
  createContext<NotificationContextType | undefined>(undefined);

export function NotificationProvider({
  children,
}: {
  children: React.ReactNode;
}) {
  const [notifications, setNotifications] = useState<Notification[]>([]);
  const [actors, setActors] = useState<Record<string, Actor>>({});
  const [loading, setLoading] = useState(false);
  const [connected, setConnected] = useState(false);

  const socketRef = useRef<WebSocket | null>(null);

  const unreadCount = useMemo(
    () => notifications.filter((item) => !item.is_read).length,
    [notifications]
  );

  // Chuẩn hóa dữ liệu notification từ backend
  const normalizeNotification = (raw: any): Notification => ({
    id: raw.id,
    receiver_id: raw.receiver_id ?? raw.receiverId,
    actor_id: raw.actor_id ?? raw.actorId,
    type: raw.type,
    post_id: raw.post_id ?? raw.postId ?? null,
    comment_id: raw.comment_id ?? raw.commentId ?? null,
    message: raw.message ?? null,
    is_read: raw.is_read ?? raw.isRead ?? raw.read ?? false,
    created_at: raw.created_at ?? raw.createdAt,
  });

  // Lấy thông tin người thực hiện hành động
  const fetchActor = async (actorId: string): Promise<Actor | null> => {
    try {
      const response = await api.get(
        `/api/users/profile/${actorId}`
      );

      const user = response.data?.data ?? response.data;

      if (!user) return null;

      return {
        id: actorId,
        username: user.username ?? "Người dùng",
        avatar_url:
          user.avatar_url ??
          user.avatarUrl ??
          undefined,
      };
    } catch (error) {
      console.error(`Không thể lấy thông tin actor ${actorId}:`, error);
      return null;
    }
  };

  // Lấy danh sách notification từ database
  const fetchNotifications = useCallback(async () => {
    try {
      setLoading(true);

      const response = await api.get(
        "/api/v1/nortifications",
        {
          params: {
            page: 0,
            size: 20,
          },
        }
      );

      const rawItems = response.data?.data?.items;

      if (!Array.isArray(rawItems)) {
        setNotifications([]);
        return;
      }

      const items: Notification[] = rawItems.map(
        normalizeNotification
      );

      setNotifications((previous) => {
        const merged = new Map(items.map((item) => [item.id, item]));
        previous.forEach((item) => merged.set(item.id, item));
        return Array.from(merged.values())
          .sort((a, b) => new Date(b.created_at).getTime() - new Date(a.created_at).getTime())
          .slice(0, 20);
      });

      // Lấy danh sách actor không trùng nhau
      const actorIds = [
        ...new Set(
          items
            .map((item) => item.actor_id)
            .filter(Boolean)
        ),
      ];

      // Lấy thông tin actor song song
      const actorResults = await Promise.all(
        actorIds.map((id) => fetchActor(id))
      );

      const actorMap: Record<string, Actor> = {};

      actorResults.forEach((actor) => {
        if (actor) {
          actorMap[actor.id] = actor;
        }
      });

      setActors((prev) => ({
        ...prev,
        ...actorMap,
      }));

    } catch (error) {
      console.error("Lỗi lấy notification:", error);
    } finally {
      setLoading(false);
    }
  }, []);

  // Đánh dấu đã đọc
  const markAsRead = useCallback(async (id: string) => {
    const current = notifications.find(
      (item) => item.id === id
    );

    if (!current || current.is_read) return;

    try {
      await api.put("/api/v1/nortifications", {
        nortificationId: id,
        isRead: true,
      });

      setNotifications((prev) =>
        prev.map((item) =>
          item.id === id
            ? { ...item, is_read: true }
            : item
        )
      );

    } catch (error) {
      console.error("Lỗi đánh dấu notification:", error);
    }
  }, [notifications]);

  // Xóa notification
  const deleteNotification = useCallback(async (id: string) => {
    try {
      await api.delete("/api/v1/nortifications", {
        data: {
          target: [id],
        },
      });
      toast.success("Xóa thông báo thành công!");
      setNotifications((prev) =>
        prev.filter((item) => item.id !== id)
      );

    } catch (error) {
      console.error("Lỗi xóa notification:", error);
    }
  }, []);

  // Kết nối WebSocket
  useEffect(() => {
    const token = localStorage.getItem("jwt_token");

    if (!token) return;

    let disposed = false;
    let reconnectTimer: ReturnType<typeof setTimeout> | null = null;
    let reconnectDelay = 1000;

    const connect = () => {
      if (disposed) return;

      const wsBase =
        process.env.NEXT_PUBLIC_WS_URL ||
        "ws://localhost:8080";

      const socket = new WebSocket(
        `${wsBase}/ws/notifications?token=${encodeURIComponent(token)}`
      );

      socketRef.current = socket;

      socket.onopen = () => {
        if (disposed) return;

        console.log("Notification WebSocket connected");

        setConnected(true);
        reconnectDelay = 1000;
      };

      socket.onmessage = async (event) => {
        try {
          const message = JSON.parse(event.data);

          console.log("Notification received:", message);

          if (
            message.type !== "NOTIFICATION" ||
            !message.data?.id
          ) {
            return;
          }

          const raw = message.data;

          const notification = normalizeNotification(raw);

          // Cập nhật notification, tránh trùng ID
          setNotifications((prev) => {
            if (
              prev.some((item) => item.id === notification.id)
            ) {
              return prev;
            }

            return [notification, ...prev].slice(0, 20);
          });

          // Realtime DTO đã có sẵn thông tin actor
          const actorId = raw.actorId ?? raw.actor_id;

          if (actorId) {
            const actor: Actor = {
              id: actorId,
              username:
                raw.actorName ??
                raw.username ??
                "Người dùng",
              avatar_url:
                raw.actorAvatar ??
                raw.avatar_url ??
                raw.avatarUrl ??
                undefined,
            };

            // Nếu realtime DTO chưa có username,
            // gọi API lấy thông tin người dùng
            if (
              !raw.actorName &&
              !raw.username
            ) {
              const fetchedActor = await fetchActor(actorId);

              if (fetchedActor) {
                setActors((prev) => ({
                  ...prev,
                  [actorId]: fetchedActor,
                }));
              }
            } else {
              setActors((prev) => ({
                ...prev,
                [actorId]: actor,
              }));
            }
          }

        } catch (error) {
          console.error(
            "Invalid notification message:",
            error
          );
        }
      };

      socket.onclose = () => {
        if (disposed) return;

        setConnected(false);

        console.log("Notification WebSocket disconnected");

        reconnectTimer = setTimeout(() => {
          reconnectDelay = Math.min(
            reconnectDelay * 2,
            30000
          );

          connect();
        }, reconnectDelay);
      };

      socket.onerror = (error) => {
        console.error("Notification WebSocket error:", error);
        socket.close();
      };
    };

    fetchNotifications();
    connect();

    return () => {
      disposed = true;

      if (reconnectTimer) {
        clearTimeout(reconnectTimer);
      }

      setConnected(false);

      socketRef.current?.close();
      socketRef.current = null;
    };
  }, [fetchNotifications]);

  return (
    <NotificationContext.Provider
      value={{
        notifications,
        actors,
        unreadCount,
        loading,
        connected,
        fetchNotifications,
        markAsRead,
        deleteNotification,
      }}
    >
      {children}
    </NotificationContext.Provider>
  );
}

export function useNotifications() {
  const context = useContext(NotificationContext);

  if (!context) {
    throw new Error(
      "useNotifications phải được sử dụng bên trong NotificationProvider"
    );
  }

  return context;
}
