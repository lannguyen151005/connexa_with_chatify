export type PostVisibility = 'PUBLIC' | 'FRIENDS_ONLY' | 'PRIVATE';

export interface PostMediaItem {
  id: string;
  url: string;
  type: 'IMAGE' | 'VIDEO';
  displayOrder: number;
}

export interface PostAuthor {
  id: string;
  username: string;
  avatarUrl: string | null;
  role: 'USER' | 'ADMIN';
}

export interface PostMetrics {
  likes: number;
  comments: number;
  reportsCount: number;
}

export interface AdminPost {
  id: string;
  author: PostAuthor;
  content: string;
  visibility: PostVisibility;
  media: PostMediaItem[];
  hashtags: string[];
  createdAt: string;
  updatedAt: string;
  isPinned: boolean;
  isEdited: boolean;
  metrics: PostMetrics;
}

export interface AdminPostsApiPage {
  items: AdminPost[];
  page: number;
  size: number;
  total_elements: number;
  total_pages: number;
  is_last: boolean;
}

export interface PaginatedPostsResponse {
  items: AdminPost[];
  totalElements: number;
  totalPages: number;
  page: number;
  size: number;
  isMock?: boolean;
}

export interface AdminPostFilterParams {
  page: number;
  size: number;
  keyword?: string;
  pinnedOnly?: boolean;
}
