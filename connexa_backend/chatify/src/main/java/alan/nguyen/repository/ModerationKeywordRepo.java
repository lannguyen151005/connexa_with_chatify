package alan.nguyen.repository;

import alan.nguyen.entity.ModerationKeyword;
import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Repository cho bảng moderation_keywords.
 */
@ApplicationScoped
public class ModerationKeywordRepo implements PanacheRepositoryBase<ModerationKeyword, UUID> {

    public Optional<ModerationKeyword> findByNormalizedKeyword(String normalizedKeyword) {
        return find("normalizedKeyword = ?1", normalizedKeyword).firstResultOptional();
    }

    public List<ModerationKeyword> findByEnabled(boolean enabled) {
        return list("enabled = ?1 order by category asc, keyword asc", enabled);
    }

    public List<ModerationKeyword> findAllOrdered() {
        return list("order by category asc, keyword asc");
    }

    public boolean existsByNormalizedKeyword(String normalizedKeyword) {
        return count("normalizedKeyword = ?1", normalizedKeyword) > 0;
    }

    public boolean existsByNormalizedKeywordAndNotId(String normalizedKeyword, UUID excludeId) {
        return count("normalizedKeyword = ?1 and id <> ?2", normalizedKeyword, excludeId) > 0;
    }

    public boolean existsEnabledByNormalizedKeywordAndNotId(String normalizedKeyword, UUID excludeId) {
        return count("normalizedKeyword = ?1 and enabled = true and id <> ?2", normalizedKeyword, excludeId) > 0;
    }

    public boolean existsByNormalizedKeywordAndEnabled(String normalizedKeyword, boolean enabled) {
        return count("normalizedKeyword = ?1 and enabled = ?2", normalizedKeyword, enabled) > 0;
    }
}