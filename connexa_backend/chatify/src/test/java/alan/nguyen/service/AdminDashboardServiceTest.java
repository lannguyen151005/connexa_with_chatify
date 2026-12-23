package alan.nguyen.service;

import alan.nguyen.dto.admin.AdminDashboardResponseDTO.ActivityDataPoint;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AdminDashboardServiceTest {

    @Test
    void fillsSevenDaySeriesWithZerosWhenNoActivityExists() {
        LocalDate today = LocalDate.of(2026, 12, 8);

        List<ActivityDataPoint> result = AdminDashboardService.buildActivityData(
                today.minusDays(6),
                today,
                List.of());

        assertEquals(7, result.size());
        assertEquals("02/12", result.get(0).date());
        assertEquals("08/12", result.get(6).date());
        assertEquals(0, result.stream().mapToLong(ActivityDataPoint::messages).sum());
        assertEquals(0, result.stream().mapToLong(ActivityDataPoint::posts).sum());
        assertEquals(0, result.stream().mapToLong(ActivityDataPoint::interactions).sum());
    }
}
