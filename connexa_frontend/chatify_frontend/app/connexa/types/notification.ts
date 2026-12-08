
export type NotificationType =
  | "NEW_POST"
  | "POST_REACTION"
  | "POST_COMMENT"
  | "FRIEND_REQUEST"
  | "FRIEND_ACCEPTED";

export interface Notification {
  id: string;
  receiver_id: string;
  actor_id: string;
  type: NotificationType;
  post_id: string | null;
  comment_id: string | null;
  is_read: boolean;
  created_at: string;
}

export interface NotificationSocketMessage {
  type: "NOTIFICATION";
  data: Notification;
}

export interface NotificationActor {
  id: string;
  username: string;
  avatar_url: string | null;
}
