package alan.nguyen.repository;

import alan.nguyen.entity.ModerationSetting;
import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class ModerationSettingRepo implements PanacheRepositoryBase<ModerationSetting, String> {
}
