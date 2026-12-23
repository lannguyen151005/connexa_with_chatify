package alan.nguyen.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "moderation_settings")
@Getter
@Setter
@NoArgsConstructor
public class ModerationSetting {
    @Id
    @Column(name = "setting_key", length = 100)
    private String key;

    @Column(name = "setting_value", nullable = false, length = 100)
    private String value;

    public ModerationSetting(String key, String value) {
        this.key = key;
        this.value = value;
    }
}
