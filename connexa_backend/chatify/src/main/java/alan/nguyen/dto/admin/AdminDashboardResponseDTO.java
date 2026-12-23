package alan.nguyen.dto.admin;

import java.util.List;

public record AdminDashboardResponseDTO(
        long totalUsers,
        long totalRooms,
        long totalMessagesToday,
        long totalPosts,
        long totalInteractions,
        long pendingReports,
        GrowthComparison usersGrowth,
        GrowthComparison postsGrowth,
        List<ActivityDataPoint> chartData,
        List<AdminDashboardRecentReportDTO> recentReports,
        boolean isBotEnabled,
        long botTokensUsed
) {
    public record GrowthComparison(long current7Days, long previous7Days) {
    }

    public record ActivityDataPoint(
            String date,
            long messages,
            long posts,
            long interactions
    ) {
    }
}
