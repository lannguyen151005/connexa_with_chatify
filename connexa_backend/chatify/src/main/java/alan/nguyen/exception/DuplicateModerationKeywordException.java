package alan.nguyen.exception;

public class DuplicateModerationKeywordException extends IllegalArgumentException {
    public DuplicateModerationKeywordException(String message) {
        super(message);
    }
}
