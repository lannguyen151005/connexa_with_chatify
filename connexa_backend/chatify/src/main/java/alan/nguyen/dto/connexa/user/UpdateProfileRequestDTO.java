package alan.nguyen.dto.connexa.user;

import lombok.Data;

import java.time.LocalDate;

@Data
public class UpdateProfileRequestDTO {
    public String avatarUrl;
    public LocalDate birthday;
    public String note;
}
