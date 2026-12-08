package alan.nguyen.repository;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;

import java.time.LocalDateTime;
import java.util.List;

@ApplicationScoped
public class AdminDashboardAnalyticsRepo {

    @Inject
    EntityManager entityManager;

    @SuppressWarnings("unchecked")
    public List<Object[]> findDailyActivity(LocalDateTime start, LocalDateTime end) {
        return entityManager.createNativeQuery("""
                select activity_date,
                       sum(message_count),
                       sum(post_count),
                       sum(interaction_count)
                from (
                    select cast(m.created_at as date) as activity_date,
                           count(*) as message_count,
                           0 as post_count,
                           0 as interaction_count
                    from messages m
                    where m.created_at >= ?1 and m.created_at < ?2
                    group by cast(m.created_at as date)

                    union all

                    select cast(p.created_at as date) as activity_date,
                           0 as message_count,
                           count(*) as post_count,
                           0 as interaction_count
                    from posts p
                    where p.created_at >= ?1 and p.created_at < ?2
                      and p.is_deleted = false
                    group by cast(p.created_at as date)

                    union all

                    select cast(r.created_at as date) as activity_date,
                           0 as message_count,
                           0 as post_count,
                           count(*) as interaction_count
                    from post_reactions r
                    join posts p on p.id = r.post_id
                    where r.created_at >= ?1 and r.created_at < ?2
                      and p.is_deleted = false
                    group by cast(r.created_at as date)

                    union all

                    select cast(c.created_at as date) as activity_date,
                           0 as message_count,
                           0 as post_count,
                           count(*) as interaction_count
                    from post_comments c
                    join posts p on p.id = c.post_id
                    where c.created_at >= ?1 and c.created_at < ?2
                      and c.is_deleted = false
                      and p.is_deleted = false
                    group by cast(c.created_at as date)
                ) daily_activity
                group by activity_date
                """)
                .setParameter(1, start)
                .setParameter(2, end)
                .getResultList();
    }

    public long countUsersCreatedBetween(LocalDateTime start, LocalDateTime end) {
        return count("""
                select count(*)
                from users
                where created_at >= ?1 and created_at < ?2
                """, start, end);
    }

    public long countActivePostsCreatedBetween(LocalDateTime start, LocalDateTime end) {
        return count("""
                select count(*)
                from posts
                where created_at >= ?1 and created_at < ?2
                  and is_deleted = false
                """, start, end);
    }

    private long count(String query, LocalDateTime start, LocalDateTime end) {
        Number result = (Number) entityManager.createNativeQuery(query)
                .setParameter(1, start)
                .setParameter(2, end)
                .getSingleResult();
        return result.longValue();
    }
}
