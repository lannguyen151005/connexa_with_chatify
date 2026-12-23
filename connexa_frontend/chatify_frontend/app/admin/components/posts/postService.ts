import api from '../../../utils/api';
import { isAxiosError } from 'axios';
import { AdminPostFilterParams, AdminPostsApiPage, PaginatedPostsResponse } from './types';
import {
  getMockPaginatedPosts,
  mockTogglePinPost,
  mockSoftDeletePost,
} from './mockPosts';

export const isPostsMockEnabled = (): boolean => {
  return process.env.NEXT_PUBLIC_ADMIN_POSTS_MOCK === 'true';
};

export const fetchAdminPosts = async (
  params: AdminPostFilterParams
): Promise<PaginatedPostsResponse> => {
  // 1. Chế độ Mock Data dành cho Dev/UI
  if (isPostsMockEnabled()) {
    await new Promise((resolve) => setTimeout(resolve, 250));
    return getMockPaginatedPosts(params);
  }

  // 2. Chế độ Production: Gọi Backend Quarkus thật
  const res = await api.get<{ data: AdminPostsApiPage }>('/api/admin/posts', {
    params: {
      page: params.page,
      size: params.size,
      keyword: params.keyword?.trim() || undefined,
      pinnedOnly: params.pinnedOnly ?? false,
    },
  });

  const rawData = res.data.data;

  return {
    items: rawData.items,
    totalElements: rawData.total_elements,
    totalPages: rawData.total_pages,
    page: rawData.page,
    size: rawData.size,
    isMock: false,
  };
};

export const togglePinPostApi = async (
  postId: string,
  isPinned: boolean
): Promise<boolean> => {
  if (isPostsMockEnabled()) {
    await new Promise((resolve) => setTimeout(resolve, 150));
    return mockTogglePinPost(postId, isPinned) !== null;
  }

  await api.patch(`/api/admin/posts/${postId}/pin`, { isPinned });
  return true;
};

export const softDeletePostApi = async (postId: string): Promise<boolean> => {
  if (isPostsMockEnabled()) {
    await new Promise((resolve) => setTimeout(resolve, 200));
    return mockSoftDeletePost(postId);
  }

  try {
    await api.delete(`/api/admin/posts/${postId}`);
  } catch (err: unknown) {
    if (isAxiosError(err) && (err.response?.status === 404 || err.response?.status === 405)) {
      await api.delete(`/api/v1/posts/${postId}`);
    } else {
      throw err;
    }
  }
  return true;
};
