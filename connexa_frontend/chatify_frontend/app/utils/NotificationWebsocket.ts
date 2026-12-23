
export interface NotificationMessage {
  id: string;
  receiver_id: string;
  actor_id: string;
  type: "NEW_POST" | "POST_REACTION" | "POST_COMMENT" | "SYSTEM_WARNING";
  message?: string | null;
  post_id: string | null;
  comment_id: string | null;
  is_read: boolean;
  created_at: string;
}

interface NotificationSocketOptions {
  onNotification: (notification: NotificationMessage) => void;
  onConnect?: () => void;
  onDisconnect?: () => void;
}

export class NotificationWebSocket {
  private socket: WebSocket | null = null;
  private reconnectTimer: ReturnType<typeof setTimeout> | null = null;
  private shouldReconnect = true;

  constructor(
    private token: string,
    private options: NotificationSocketOptions
  ) {}

  connect() {
    if (this.socket?.readyState === WebSocket.OPEN) return;

    const wsUrl = process.env.NEXT_PUBLIC_WS_URL;

    if (!wsUrl) {
      console.error("Missing NEXT_PUBLIC_WS_URL");
      return;
    }

    this.socket = new WebSocket(
      `${wsUrl}/ws/notifications?token=${encodeURIComponent(this.token)}`
    );

    this.socket.onopen = () => {
      console.log("Notification WebSocket connected");
      this.options.onConnect?.();
    };

    this.socket.onmessage = (event) => {
      try {
        const data: NotificationMessage = JSON.parse(event.data);

        if (data.id && data.type) {
          this.options.onNotification(data);
        }
      } catch (error) {
        console.error("Invalid notification:", error);
      }
    };

    this.socket.onclose = () => {
      this.options.onDisconnect?.();

      if (this.shouldReconnect) {
        this.reconnectTimer = setTimeout(() => {
          this.connect();
        }, 3000);
      }
    };

    this.socket.onerror = (error) => {
      console.error("Notification WebSocket error:", error);
      this.socket?.close();
    };
  }

  disconnect() {
    this.shouldReconnect = false;

    if (this.reconnectTimer) {
      clearTimeout(this.reconnectTimer);
      this.reconnectTimer = null;
    }

    this.socket?.close();
    this.socket = null;
  }
}
