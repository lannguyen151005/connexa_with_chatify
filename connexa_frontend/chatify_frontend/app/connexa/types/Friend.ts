
export interface FriendRequest {
    id: string;
    senderId: string;
    username: string;
    avatarUrl: string | null;
    createdAt: string;
}


export interface FriendRequestApiResponse {
    items: FriendRequest[];
    page: number;
    size: number;
    total_elements: number;
    total_pages: number;
}