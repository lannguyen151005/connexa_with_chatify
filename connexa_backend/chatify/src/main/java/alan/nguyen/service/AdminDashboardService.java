package alan.nguyen.service;

import alan.nguyen.common.ReportStatus;
import alan.nguyen.dto.admin.AdminDashboardRecentReportDTO;
import alan.nguyen.dto.admin.AdminDashboardResponseDTO;
import alan.nguyen.dto.admin.AdminDashboardResponseDTO.ActivityDataPoint;
import alan.nguyen.dto.admin.AdminDashboardResponseDTO.GrowthComparison;
import alan.nguyen.repository.AdminDashboardAnalyticsRepo;
import alan.nguyen.repository.PostCommentRepo;
import alan.nguyen.repository.PostReactionRepo;
import alan.nguyen.repository.PostRepo;
import alan.nguyen.repository.ReportRepo;
import alan.nguyen.service.chatbot.ChatbotConfigService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@ApplicationScoped
public class AdminDashboardService {

    private static final DateTimeFormatter CHART_DATE_FORMAT = DateTimeFormatter.ofPattern("dd/MM");

    @Inject
    UserService userService;

    @Inject
    ConversationService conversationService;

    @Inject
    MessageService messageService;

    @Inject
    PostRepo postRepo;

    @Inject
    PostCommentRepo postCommentRepo;

    @Inject
    PostReactionRepo postReactionRepo;

    @Inject
    ReportRepo reportRepo;

    @Inject
    ReportService reportService;

    @Inject
    ChatbotConfigService chatbotConfigService;

    @Inject
    AdminDashboardAnalyticsRepo analyticsRepo;

    @Transactional
    public AdminDashboardResponseDTO getDashboardData() {
        ZoneId zone = ZoneId.systemDefault();
        LocalDate today = LocalDate.now(zone);
        LocalDate firstChartDay = today.minusDays(6);
        LocalDateTime chartStart = firstChartDay.atStartOfDay();
        LocalDateTime tomorrow = today.plusDays(1).atStartOfDay();

        List<ActivityDataPoint> chartData = buildActivityData(
                firstChartDay,
                today,
                analyticsRepo.findDailyActivity(chartStart, tomorrow));

        LocalDate currentPeriodStart = firstChartDay;
        LocalDate previousPeriodStart = today.minusDays(13);
        LocalDateTime currentPeriodStartTime = currentPeriodStart.atStartOfDay();
        LocalDateTime previousPeriodStartTime = previousPeriodStart.atStartOfDay();

        GrowthComparison usersGrowth = new GrowthComparison(
                analyticsRepo.countUsersCreatedBetween(currentPeriodStartTime, tomorrow),
                analyticsRepo.countUsersCreatedBetween(previousPeriodStartTime, currentPeriodStartTime));
        GrowthComparison postsGrowth = new GrowthComparison(
                analyticsRepo.countActivePostsCreatedBetween(currentPeriodStartTime, tomorrow),
                analyticsRepo.countActivePostsCreatedBetween(previousPeriodStartTime, currentPeriodStartTime));

        long totalPosts = postRepo.count("isDeleted = false");
        long totalInteractions = postCommentRepo.count("isDeleted = false and post.isDeleted = false")
                + postReactionRepo.count("post.isDeleted = false");
        long pendingReports = reportRepo.count("status = ?1", ReportStatus.PENDING);
        List<AdminDashboardRecentReportDTO> recentReports = reportService.getRecentPendingReports(5);

        return new AdminDashboardResponseDTO(
                userService.countAllUsers(),
                conversationService.countAllConversations(),
                messageService.countMessagesToday(),
                totalPosts,
                totalInteractions,
                pendingReports,
                usersGrowth,
                postsGrowth,
                chartData,
                recentReports,
                chatbotConfigService.isBotActive(),
                chatbotConfigService.getTokensUsed());
    }

    static List<ActivityDataPoint> buildActivityData(
            LocalDate firstDay,
            LocalDate lastDay,
            List<Object[]> rows) {
        Map<LocalDate, ActivityCounts> countsByDay = new HashMap<>();
        for (Object[] row : rows) {
            LocalDate date = toLocalDate(row[0]);
            countsByDay.put(date, new ActivityCounts(
                    ((Number) row[1]).longValue(),
                    ((Number) row[2]).longValue(),
                    ((Number) row[3]).longValue()));
        }

        List<ActivityDataPoint> result = new ArrayList<>();
        for (LocalDate day = firstDay; !day.isAfter(lastDay); day = day.plusDays(1)) {
            ActivityCounts counts = countsByDay.getOrDefault(day, new ActivityCounts(0, 0, 0));
            result.add(new ActivityDataPoint(
                    day.format(CHART_DATE_FORMAT),
                    counts.messages(),
                    counts.posts(),
                    counts.interactions()));
        }
        return result;
    }

    private static LocalDate toLocalDate(Object value) {
        if (value instanceof LocalDate date) {
            return date;
        }
        if (value instanceof Date date) {
            return date.toLocalDate();
        }
        throw new IllegalStateException("Dashboard activity query returned an unsupported date type.");
    }

    private record ActivityCounts(long messages, long posts, long interactions) {
    }
}
