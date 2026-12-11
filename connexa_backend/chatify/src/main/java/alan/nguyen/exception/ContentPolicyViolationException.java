package alan.nguyen.exception;

public class ContentPolicyViolationException extends RuntimeException {
    private final String category;

    public ContentPolicyViolationException(String category) {
        super("Bài viết không thể đăng vì chứa nội dung vi phạm Chính sách cộng đồng.");
        this.category = category == null || category.isBlank() ? "OTHER" : category;
    }

    public String getCategory() {
        return category;
    }
}
