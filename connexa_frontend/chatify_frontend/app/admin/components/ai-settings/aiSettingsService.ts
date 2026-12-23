import api from '../../../utils/api';
import {
  BadWordItem,
  BadWordSettings,
  CharlesAiConfig,
  SystemAnnouncement,
} from './types';
import {
  addMockBadWord,
  deleteMockAnnouncement,
  getMockAiConfig,
  getMockAnnouncements,
  getMockBadWords,
  removeMockBadWord,
  saveMockAnnouncement,
  updateMockAiConfig,
  updateMockBadWordAction,
} from './mockAiSettings';

export const isAiSettingsMockEnabled = (): boolean => {
  return process.env.NEXT_PUBLIC_ADMIN_AI_SETTINGS_MOCK === 'true';
};

// Một số endpoint admin trả ApiResponse<T>, trong khi các endpoint cũ trả trực tiếp T.
// Chuẩn hóa ở service để component không phải biết chi tiết envelope của backend.
const unwrapApiResponse = <T>(payload: unknown): T => {
  const value = payload as { data?: T; success?: boolean } | null;
  if (value && 'data' in value && 'success' in value) {
    return value.data as T;
  }
  return payload as T;
};

const normalizeBadWordSettings = (payload: unknown): BadWordSettings => {
  const value = unwrapApiResponse<Partial<BadWordSettings>>(payload) || {};
  return {
    words: Array.isArray(value.words) ? value.words.map((rawWord) => {
      const word = rawWord as unknown as Record<string, unknown>;
      return { ...(word as object), createdAt: word.createdAt ?? word.created_at, matchMode: word.matchMode ?? word.match_mode, enabled: word.enabled } as BadWordItem;
    }) : [],
    action: 'FLAG_FOR_REVIEW',
    scope: Array.isArray(value.scope) ? value.scope : ['POST', 'COMMENT'],
  };
};

// ==========================================
// 1. CHARLES AI API & SERVICE
// ==========================================

export const fetchAiConfig = async (): Promise<CharlesAiConfig> => {
  if (isAiSettingsMockEnabled()) {
    await new Promise((resolve) => setTimeout(resolve, 200));
    return getMockAiConfig();
  }

  // Live Backend: Gọi Quarkus Backend
  const res = await api.get('/api/admin/ai/config');
  return res.data;
};

export const toggleBotStateApi = async (newState: boolean): Promise<boolean> => {
  if (isAiSettingsMockEnabled()) {
    await new Promise((resolve) => setTimeout(resolve, 200));
    updateMockAiConfig({ isBotEnabled: newState });
    return newState;
  }

  // Tái sử dụng chính xác endpoint /api/admin/bot/toggle đã đồng bộ ở Dashboard
  await api.post('/api/admin/bot/toggle', { enabled: newState });
  return newState;
};

export const saveAiConfigApi = async (updates: Partial<CharlesAiConfig>): Promise<CharlesAiConfig> => {
  if (isAiSettingsMockEnabled()) {
    await new Promise((resolve) => setTimeout(resolve, 300));
    return updateMockAiConfig(updates);
  }

  const res = await api.put('/api/admin/ai/config', updates);
  return res.data;
};

// ==========================================
// 2. BAD WORDS BLACKLIST SERVICE
// ==========================================

export const fetchBadWords = async (): Promise<BadWordSettings> => {
  if (isAiSettingsMockEnabled()) {
    await new Promise((resolve) => setTimeout(resolve, 200));
    return getMockBadWords();
  }

  const res = await api.get('/api/admin/system/bad-words');
  return normalizeBadWordSettings(res.data);
};

export const addBadWordApi = async (item: Omit<BadWordItem, 'id' | 'createdAt'>): Promise<BadWordItem> => {
  if (isAiSettingsMockEnabled()) {
    await new Promise((resolve) => setTimeout(resolve, 200));
    return addMockBadWord(item);
  }

  const res = await api.post('/api/admin/system/bad-words', item);
  return unwrapApiResponse<BadWordItem>(res.data);
};

export const updateBadWordApi = async (
  id: string,
  updates: Partial<Pick<BadWordItem, 'keyword' | 'category' | 'severity' | 'matchMode'>>,
): Promise<BadWordItem> => {
  const res = await api.put(`/api/admin/system/bad-words/${id}`, updates);
  return unwrapApiResponse<BadWordItem>(res.data);
};

export const toggleBadWordApi = async (id: string, enabled: boolean): Promise<void> => {
  await api.patch(`/api/admin/system/bad-words/${id}/status`, { enabled });
};

export const removeBadWordApi = async (id: string): Promise<boolean> => {
  if (isAiSettingsMockEnabled()) {
    await new Promise((resolve) => setTimeout(resolve, 200));
    return removeMockBadWord(id);
  }

  await api.delete(`/api/admin/system/bad-words/${id}`);
  return true;
};

export const updateBadWordActionApi = async (action: BadWordSettings['action']): Promise<boolean> => {
  if (isAiSettingsMockEnabled()) {
    await new Promise((resolve) => setTimeout(resolve, 200));
    return updateMockBadWordAction(action);
  }

  await api.patch('/api/admin/system/bad-words/action', { action });
  return true;
};

// ==========================================
// 3. SYSTEM ANNOUNCEMENTS SERVICE
// ==========================================

export const fetchAnnouncements = async (): Promise<SystemAnnouncement[]> => {
  if (isAiSettingsMockEnabled()) {
    await new Promise((resolve) => setTimeout(resolve, 200));
    return getMockAnnouncements();
  }

  const res = await api.get('/api/admin/system/announcements');
  return res.data;
};

export const saveAnnouncementApi = async (
  announcement: Omit<SystemAnnouncement, 'id' | 'createdAt' | 'updatedAt'> & { id?: string }
): Promise<SystemAnnouncement> => {
  if (isAiSettingsMockEnabled()) {
    await new Promise((resolve) => setTimeout(resolve, 250));
    return saveMockAnnouncement(announcement);
  }

  if (announcement.id) {
    const res = await api.put(`/api/admin/system/announcements/${announcement.id}`, announcement);
    return res.data;
  }
  const res = await api.post('/api/admin/system/announcements', announcement);
  return res.data;
};

export const deleteAnnouncementApi = async (id: string): Promise<boolean> => {
  if (isAiSettingsMockEnabled()) {
    await new Promise((resolve) => setTimeout(resolve, 200));
    return deleteMockAnnouncement(id);
  }

  await api.delete(`/api/admin/system/announcements/${id}`);
  return true;
};
