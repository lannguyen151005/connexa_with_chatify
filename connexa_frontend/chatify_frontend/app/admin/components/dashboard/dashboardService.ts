import api from '../../../utils/api';
import { DashboardData } from './types';
import { MOCK_DASHBOARD_DATA } from './mockData';

interface AdminDashboardApiResponse {
  success: boolean;
  message: string;
  data: {
    totalUsers: number;
    totalRooms: number;
    totalMessagesToday: number;
    totalPosts: number;
    totalInteractions: number;
    pendingReports: number;
    usersGrowth: DashboardData['stats']['usersGrowth'];
    postsGrowth: DashboardData['stats']['postsGrowth'];
    chartData: DashboardData['chartData'];
    recentReports: DashboardData['recentReports'];
    isBotEnabled: boolean;
    botTokensUsed: number;
  } | null;
}

export const isDashboardMockEnabled = (): boolean => {
  return process.env.NEXT_PUBLIC_ADMIN_DASHBOARD_MOCK === 'true';
};

export const fetchDashboardData = async (): Promise<DashboardData> => {
  // 1. Nếu cờ Dev Mock được BẬT tường minh, dùng Mock Data
  if (isDashboardMockEnabled()) {
    // Giả lập độ trễ mạng nhẹ để tạo cảm giác mượt mà
    await new Promise((resolve) => setTimeout(resolve, 300));
    return MOCK_DASHBOARD_DATA;
  }

  // 2. Chế độ Production / Live Backend: Gọi Quarkus Backend thật
  // Tuyệt đối không âm thầm nuốt lỗi và đổi sang dữ liệu giả nếu cờ mock không bật
  const res = await api.get<AdminDashboardApiResponse>('/api/admin/dashboard');
  const envelope = res.data;
  if (!envelope.success || !envelope.data) {
    throw new Error(envelope.message || 'Backend trả về dữ liệu Dashboard không hợp lệ.');
  }
  const d = envelope.data;

  const numericValues = [
    d.totalUsers,
    d.totalRooms,
    d.totalMessagesToday,
    d.totalPosts,
    d.totalInteractions,
    d.pendingReports,
    d.usersGrowth?.current7Days,
    d.usersGrowth?.previous7Days,
    d.postsGrowth?.current7Days,
    d.postsGrowth?.previous7Days,
    d.botTokensUsed,
  ];
  const hasValidChartData = Array.isArray(d.chartData)
    && d.chartData.length === 7
    && d.chartData.every((point) =>
      typeof point.date === 'string'
      && [point.messages, point.posts, point.interactions]
        .every((value) => typeof value === 'number' && Number.isFinite(value))
    );

  if (
    numericValues.some((value) => typeof value !== 'number' || !Number.isFinite(value))
    || typeof d.isBotEnabled !== 'boolean'
    || !hasValidChartData
    || !Array.isArray(d.recentReports)
  ) {
    throw new Error('Backend trả về dữ liệu Dashboard không đúng cấu trúc.');
  }

  return {
    isMock: false,
    dataSourceText: "Dữ liệu thời gian thực từ Backend Quarkus",
    stats: {
      totalUsers: d.totalUsers,
      totalRooms: d.totalRooms,
      totalMessagesToday: d.totalMessagesToday,
      totalPosts: d.totalPosts,
      totalInteractions: d.totalInteractions,
      pendingReports: d.pendingReports,
      usersGrowth: d.usersGrowth,
      postsGrowth: d.postsGrowth,
    },
    chartData: d.chartData,
    contentDistribution: [],
    recentReports: d.recentReports,
    aiMonitor: {
      isBotEnabled: d.isBotEnabled,
      botTokensUsed: d.botTokensUsed,
    },
  };
};

export const toggleBotStateApi = async (newState: boolean): Promise<boolean> => {
  if (isDashboardMockEnabled()) {
    await new Promise((resolve) => setTimeout(resolve, 200));
    return newState;
  }
  await api.post('/api/admin/bot/toggle', { enabled: newState });
  return newState;
};
