# GIAI ĐOẠN 1.2: TÍCH HỢP KEYWORD MODERATION VÀO LUỒNG TẠO / CHỈNH SỬA BÀI VIẾT

## 1. Bối cảnh dự án

Dự án Connexa sử dụng:

- Java 17, Quarkus 3.x.
- Hibernate ORM + Panache.
- PostgreSQL, Flyway.
- RESTEasy Reactive.
- SmallRye JWT.
- LangChain4j và Groq cho AI Moderation.

Backend:
`D:\Project\connexa_with_chatify\connexa_backend\chatify`

Giai đoạn 1.1 đã xây dựng hệ thống Keyword Moderation hoàn chỉnh về mặt kiến trúc:

- Entity `ModerationKeyword`.
- Repository `ModerationKeywordRepo`.
- Service `ModerationKeywordService`.
- Filter `ModerationKeywordFilter`.
- CRUD API quản lý keyword.
- Keyword lưu trong PostgreSQL.
- Cache sử dụng immutable snapshot.
- Cache refresh sau transaction commit.
- Hỗ trợ:
  - `ACCENT_INSENSITIVE`
  - `ACCENT_SENSITIVE`
  - `REVIEW_ONLY`
- Category sử dụng mã chuẩn như `HARASSMENT`, `SCAM`, `SPAM`, `GAMBLING`, `OTHER`.
- Soft deactivate.
- Duplicate trả HTTP 409.
- Keyword cụ thể được quản lý bằng Database, không còn hard-code.

Các thành phần Post và Moderation hiện có:

- `PostController`
- `PostServiceImpl`
- `PostRepo`
- `PostModerationService`
- `PostSubmittedForModerationEvent`
- `ModerationKeywordFilter`
- `NotificationService`
- `NotificationWebSocketService`
- `Notification` với loại `SYSTEM_WARNING`.

## 2. Mục tiêu

Tích hợp Keyword Filter vào hai nghiệp vụ:

1. Tạo bài viết: `createPost()`.
2. Chỉnh sửa bài viết: `updatePost()`.

Yêu cầu quan trọng nhất:

**Nếu nội dung vi phạm chứa keyword có hành động BLOCK, Backend phải từ chối trước khi lưu nội dung vào Database.**

Đồng thời thông báo cho người dùng biết bài viết không được chấp nhận do vi phạm chính sách Connexa.

## 3. Bước 1: Khảo sát luồng hiện tại

Trước khi sửa, đọc đầy đủ:

- `PostController.java`
- `PostServiceImpl.java`
- `PostService.java`
- `ModerationKeywordFilter.java`
- `ModerationKeywordService.java`
- `PostModerationService.java`
- `NotificationService.java`
- `NotificationWebSocketService.java`
- `Notification.java`
- Các ExceptionMapper và ApiResponse hiện tại.
- Các test tạo/sửa bài viết.

Xác định chính xác:

- Vị trí kiểm tra nội dung trong `createPost()`.
- Vị trí kiểm tra nội dung trong `updatePost()`.
- Transaction boundary của hai method.
- Cách phát `PostSubmittedForModerationEvent`.
- Cách xử lý Hashtag và PostMedia.
- Cấu trúc kết quả trả về của `ModerationKeywordFilter`.
- Cách gửi `SYSTEM_WARNING` hiện tại.

Tận dụng code hiện có, không tạo một hệ thống Keyword Filter mới.

## 4. Bước 2: Tích hợp vào createPost()

Tích hợp `ModerationKeywordFilter` trước khi thực hiện các thao tác persist dữ liệu bài viết.

Luồng mong muốn:

1. Xác thực request và quyền người dùng.
2. Kiểm tra posting restriction nếu hệ thống hiện có cơ chế phù hợp.
3. Kiểm tra nội dung bằng `ModerationKeywordFilter`.
4. Phân loại kết quả.
5. Nếu BLOCK: từ chối request.
6. Nếu PASS hoặc REVIEW_ONLY: tiếp tục luồng tạo bài hiện có.
7. Nếu tạo bài thành công: giữ nguyên việc phát `PostSubmittedForModerationEvent` cho AI hậu kiểm hiện tại.

### Khi phát hiện BLOCK

Bắt buộc:

- Không tạo Post.
- Không persist Hashtag hoặc quan hệ Hashtag-Post.
- Không persist PostMedia hoặc dữ liệu phụ thuộc Post.
- Không phát `PostSubmittedForModerationEvent`.
- Không tạo dữ liệu bài viết một phần.
- Không gọi AI classifier cho nội dung đã bị BLOCK.
- Trả về lỗi chính sách rõ ràng.
- Gửi Notification SYSTEM_WARNING cho tác giả.

Không cập nhật hoặc thay đổi dữ liệu khác của người dùng.

## 5. Bước 3: Tích hợp vào updatePost()

Tại `PostServiceImpl.updatePost()`:

- Kiểm tra nội dung mới bằng cùng Keyword Filter.
- Không viết lại thuật toán matching.
- Không bỏ qua kiểm tra chỉ vì bài viết đã tồn tại.

Nếu nội dung mới vi phạm BLOCK:

- Từ chối cập nhật.
- Giữ nguyên nội dung cũ.
- Giữ nguyên media, hashtag và các dữ liệu hiện có.
- Không thay đổi `updatedAt`.
- Không phát `PostSubmittedForModerationEvent`.
- Gửi SYSTEM_WARNING cho tác giả.

Hãy kiểm tra DTO update thực tế để xác định trường hợp người dùng chỉ thay đổi metadata mà không thay đổi nội dung. Không tự ý làm hỏng những thao tác cập nhật không liên quan đến nội dung bài viết.

Nếu nội dung hợp lệ:

- Giữ nguyên nghiệp vụ update hiện tại.
- Giữ nguyên quyền chỉ tác giả mới được chỉnh sửa.
- Tiếp tục phát sự kiện AI moderation khi cần theo logic hiện có.

## 6. Bước 4: Xử lý MatchMode đúng nghiệp vụ

Đây là yêu cầu bắt buộc.

### ACCENT_INSENSITIVE

- Phát hiện keyword không phân biệt dấu.
- Nếu matching và action là BLOCK: từ chối tạo/sửa bài.

### ACCENT_SENSITIVE

- Phân biệt chính xác nội dung có dấu.
- Không bỏ dấu khi matching.
- Không gây false positive như trường hợp `cờ bạc` và `có bác`.

### REVIEW_ONLY

- Chỉ đánh dấu kết quả cần xem xét.
- Tuyệt đối không BLOCK.
- Không được tự động từ chối request.
- Không được tự động xóa bài.
- Không được áp dụng kỷ luật người dùng.

Nếu REVIEW_ONLY không có cơ chế xử lý tiếp theo trong Giai đoạn 1.2, hãy giữ đúng hành vi không chặn và báo cáo rõ giới hạn.

Không sử dụng Severity để giả lập AI Confidence.

Không thay đổi category code chuẩn hiện tại.

## 7. Bước 5: Chuẩn hóa lỗi trả về cho Frontend

Khi nội dung bị BLOCK, trả về HTTP 422 Unprocessable Entity hoặc cơ chế lỗi nghiệp vụ tương đương đang được dự án sử dụng.

Đề xuất response:

```json
{
  "success": false,
  "code": "CONTENT_POLICY_VIOLATION",
  "message": "Bài viết không thể đăng vì chứa nội dung vi phạm Chính sách cộng đồng.",
  "data": {
    "category": "HARASSMENT"
  }
}
```

Điều chỉnh theo ExceptionMapper và API response convention thực tế của Connexa.

Yêu cầu:

- Có error code ổn định `CONTENT_POLICY_VIOLATION`.
- Có category code nếu xác định được.
- Không trả về toàn bộ danh sách từ khóa cấm.
- Không tiết lộ thuật toán nhận diện hoặc các quy tắc né bộ lọc.
- Frontend có thể nhận diện lỗi để hiển thị thông báo riêng.

## 8. Bước 6: Notification SYSTEM_WARNING

Tận dụng Notification hiện có.

Khi bài viết bị BLOCK:

- Tạo Notification cho chính tác giả.
- Sử dụng loại `SYSTEM_WARNING`.
- Message giải thích bài viết không được chấp nhận.
- Có thể cung cấp category vi phạm.
- Không bắt buộc phải có postId vì bài viết chưa được tạo.

Bắt buộc sử dụng `NotificationService` và cơ chế WebSocket hiện có.

Không persist Notification trực tiếp trong `PostServiceImpl`.

### Yêu cầu về Transaction

Đây là phần đặc biệt quan trọng:

`createPost()` hoặc `updatePost()` có thể đang chạy trong transaction. Nếu Notification được persist trong cùng transaction rồi request ném exception, Notification có thể bị rollback.

Hãy đảm bảo:

- Notification được persist trong transaction độc lập nếu cần.
- Có thể sử dụng một service riêng với `REQUIRES_NEW` nếu phù hợp với kiến trúc hiện tại.
- Không dùng self-invocation khiến transaction propagation không hoạt động.
- WebSocket broadcast chỉ thực hiện sau khi Notification commit thành công.
- Lỗi WebSocket không làm rollback kết quả kiểm duyệt.
- Lỗi gửi Notification không được khiến bài viết vi phạm được lưu thành công.

Không tạo thêm Outbox hoặc bảng mới nếu cơ chế Notification hiện tại đã đáp ứng được yêu cầu này.

Tránh tạo nhiều Notification trùng lặp cho cùng một lần xử lý request. Không triển khai Strike System hoặc UserViolation trong giai đoạn này.

## 9. Những giới hạn quan trọng

Giai đoạn 1.2 chỉ tích hợp Keyword Filter vào createPost/updatePost.

KHÔNG triển khai:

- AI tự động từ chối bài viết.
- AI tự động gỡ bài đã đăng.
- ModerationStatus trên Post.
- UserViolation.
- Strike System.
- Posting Restriction.
- Tự động khóa toàn bộ User.
- OCR hình ảnh.
- Moderation Comment.
- Chức năng Admin Review mới.

Không thay đổi:

- Luồng Report hiện tại.
- Nghiệp vụ khóa tài khoản hiện tại.
- Quyền riêng tư PUBLIC, PRIVATE, FRIENDS_ONLY.
- Hashtag và PostMedia.
- Like/comment.
- Pin/unpin.
- AI moderation hậu kiểm hiện tại đối với bài hợp lệ.

Không refactor các module không liên quan.

## 10. Kiểm thử bắt buộc

### A. Create Post

1. Bài viết hợp lệ được tạo thành công.
2. Bài chứa keyword BLOCK bị từ chối.
3. Bài bị chặn không tồn tại trong Database.
4. Không tạo Hashtag quan hệ với bài bị chặn.
5. Không phát AI moderation event cho bài bị chặn.
6. Notification được lưu dù request tạo bài bị từ chối.
7. User nhận được thông báo realtime nếu WebSocket hoạt động.
8. Keyword bị disable không còn chặn bài.
9. Keyword mới thêm có hiệu lực mà không restart Backend.

### B. Update Post

1. Bài hợp lệ chỉnh sửa thành công.
2. Bài chỉnh sửa chứa keyword BLOCK bị từ chối.
3. Nội dung cũ vẫn được giữ nguyên.
4. Hashtag và media không bị thay đổi khi update thất bại.
5. Không phát AI moderation event cho nội dung bị chặn.
6. Chỉ chủ sở hữu bài viết mới được chỉnh sửa.
7. Các trường hợp thay đổi metadata không gây lỗi ngoài ý muốn.

### C. MatchMode

1. ACCENT_INSENSITIVE phát hiện cả có dấu và không dấu.
2. ACCENT_SENSITIVE phân biệt đúng nội dung có dấu.
3. REVIEW_ONLY không chặn request.
4. Whole-word matching hoạt động đúng.
5. Không có false positive phổ biến.
6. Category trả về đúng mã nghiệp vụ.

### D. Regression

Đảm bảo các chức năng sau vẫn hoạt động:

- Tạo bài viết.
- Chỉnh sửa bài viết.
- Xóa bài viết.
- Hashtag.
- Media.
- Privacy.
- AI moderation hậu kiểm.
- Notification.
- News Feed.

## 11. Kiểm thử và môi trường

Trước khi triển khai, chạy các test hiện có để xác định baseline.

Ưu tiên:

- PostAiModerationTest.
- ModerationKeywordTest.
- Post create/update integration tests.
- Notification tests.

Nếu môi trường không tải được Maven dependencies hoặc không kết nối được PostgreSQL:

- Báo cáo chính xác lệnh đã chạy.
- Ghi rõ lỗi môi trường.
- Không tự nhận test PASS.
- Không bỏ qua lỗi compile hoặc test.

Không thay đổi dependency hoặc cấu hình hệ thống chỉ để che giấu lỗi môi trường.

## 12. Báo cáo bàn giao

Sau khi triển khai, cung cấp:

1. Danh sách file đã tạo/sửa.
2. Vị trí tích hợp Keyword Filter trong createPost/updatePost.
3. Luồng xử lý BLOCK, REVIEW_ONLY và PASS.
4. Response thực tế khi bị chặn.
5. Cách Notification được persist và gửi WebSocket.
6. Cách bảo đảm transaction không rollback Notification.
7. Kết quả từng nhóm test.
8. Các vấn đề còn tồn tại.

# **Tiêu chí hoàn thành:** Người dùng không thể tạo hoặc cập nhật bài viết chứa keyword có action BLOCK; bài viết và dữ liệu liên quan không bị lưu một phần; người dùng nhận được thông báo phù hợp; các bài hợp lệ và AI Moderation hậu kiểm hiện tại vẫn hoạt động bình thường.

# GIAI ĐOẠN 1.3: FRONTEND INTEGRATION – KEYWORD MODERATION

## 1. Bối cảnh dự án

Dự án Connexa là mạng xã hội sử dụng:

**Backend:**

- Java 17, Quarkus 3.x.
- PostgreSQL, Hibernate ORM, Panache.
- JWT Authentication.
- Notification + WebSocket.

**Frontend:**

- Next.js App Router.
- React.
- TypeScript.
- Axios.
- Tailwind CSS.

Frontend nằm tại:

`D:\Project\connexa_with_chatify\connexa_frontend\chatify_frontend`

### Các giai đoạn Backend đã hoàn thành

**Giai đoạn 1.1 – Keyword Management:**

- Quản lý từ khóa trong PostgreSQL.
- Admin có thể thêm, sửa, bật/tắt và vô hiệu hóa từ khóa.
- Hỗ trợ `ACCENT_INSENSITIVE`, `ACCENT_SENSITIVE`, `REVIEW_ONLY`.
- Category sử dụng mã chuẩn: `HARASSMENT`, `SCAM`, `SPAM`, `GAMBLING`, `OTHER`.
- Có cơ chế soft deactivate.
- API được bảo vệ bằng `@RolesAllowed("ADMIN")`.

**Giai đoạn 1.2 – Backend Enforcement:**

- `createPost()` và `updatePost()` đã tích hợp Keyword Filter.
- Keyword BLOCK trả HTTP 422.
- Error code: `CONTENT_POLICY_VIOLATION`.
- Bài vi phạm không được lưu.
- Không tạo Media/Hashtag.
- Không phát AI moderation event.
- Notification `SYSTEM_WARNING` được persist bằng `REQUIRES_NEW`.
- WebSocket broadcast sau khi Notification commit.
- Notification vẫn tồn tại khi transaction Post rollback.

Các kiểm thử Backend đã đạt:

- `ModerationKeywordTest`: 18/18.
- `ContentPolicyIntegrationTest` + `ContentPolicyNotificationFailureTest`: 6/6.
- `PostAiModerationTest`: 5/5.
- `AdminTier2ReportsTest`: 18/18.

**Nhiệm vụ hiện tại chỉ là hoàn thiện Frontend. Không xây dựng lại Backend.**

---

## 2. Mục tiêu Giai đoạn 1.3

Hoàn thiện ba nhóm chức năng:

1. Admin quản lý từ khóa cấm bằng giao diện thực tế.
2. User nhận phản hồi chính xác khi đăng hoặc chỉnh sửa bài viết vi phạm.
3. Notification `SYSTEM_WARNING` được hiển thị đúng và đồng bộ realtime.

Ưu tiên tái sử dụng component, service, hook và UI hiện có. Không thiết kế lại toàn bộ giao diện.

---

## 3. Phần 1 – Admin: Quản lý Keyword Moderation

### 3.1. Khảo sát

Kiểm tra:

- `app/admin/components/ai-settings/aiSettingsService.ts`
- `app/admin/components/ai-settings/BadWordsSection.tsx`
- Các type liên quan đến BadWords.
- Các component AI Settings khác.
- API Axios và response interceptor.

Đọc Backend API contract hiện có để xác định chính xác request/response.

### 3.2. Các chức năng cần hoàn thiện

Admin phải có khả năng:

**A. Xem danh sách từ khóa**

- Lấy dữ liệu thật từ `GET /api/admin/system/bad-words`.
- Không sử dụng Mock Data khi đang kết nối Backend thật.
- Hiển thị keyword, category, severity, matchMode và trạng thái enabled.

**B. Thêm từ khóa**

- Nhập từ khóa.
- Chọn category.
- Chọn severity: HIGH, MEDIUM, LOW.
- Chọn matchMode:
  - ACCENT_INSENSITIVE.
  - ACCENT_SENSITIVE.
  - REVIEW_ONLY.
- Validate dữ liệu trước khi gửi.
- Sau khi thành công, cập nhật danh sách.

**C. Chỉnh sửa từ khóa**

- Cho phép cập nhật các thuộc tính được Backend hỗ trợ.
- Không làm mất dữ liệu hiện có khi chỉ sửa một trường.
- Hiển thị lỗi nếu keyword trùng sau chuẩn hóa.

**D. Bật/tắt từ khóa**

- Sử dụng `PATCH /api/admin/system/bad-words/{id}/status`.
- Hiển thị trạng thái enabled.
- Cập nhật giao diện sau khi API thành công.
- Không chỉ thay đổi local state khi Backend thất bại.

**E. Vô hiệu hóa từ khóa**

- Tận dụng DELETE endpoint hiện có nếu Backend đã triển khai theo soft deactivate.
- Có xác nhận trước khi thực hiện.
- Không nhầm lẫn giữa vô hiệu hóa và xóa vật lý.

### 3.3. Xử lý lỗi

Đặc biệt xử lý:

- HTTP 409: Từ khóa đã tồn tại sau chuẩn hóa.
- HTTP 400/422: Dữ liệu không hợp lệ.
- HTTP 401/403: Không đủ quyền.
- HTTP 404: Không tìm thấy keyword.
- HTTP 500: Lỗi Server.
- Lỗi mạng.

Không hiển thị thông báo thành công khi API thất bại.

### 3.4. MatchMode

Giao diện cần giải thích ngắn gọn:

| MatchMode          | Giải thích                               |
| ------------------ | ---------------------------------------- |
| ACCENT_INSENSITIVE | Không phân biệt dấu tiếng Việt           |
| ACCENT_SENSITIVE   | Phân biệt dấu                            |
| REVIEW_ONLY        | Phát hiện để xem xét, không tự động chặn |

Không để Admin nhầm REVIEW_ONLY với BLOCK.

### 3.5. Action configuration

Backend hiện có endpoint `PATCH /api/admin/system/bad-words/action`.

Theo trạng thái hiện tại:

- `FLAG_FOR_REVIEW` được hỗ trợ.
- `AUTO_HIDE` trả HTTP 501 NOT_IMPLEMENTED.

Yêu cầu:

- Kiểm tra response và contract thực tế.
- Chỉ cho phép cấu hình hành động Backend thực sự hỗ trợ.
- Không hiển thị AUTO_HIDE như tính năng đang hoạt động.
- Xử lý HTTP 501 rõ ràng nếu Frontend vẫn còn thành phần gọi tới option này.

Không tự ý tạo thêm API hoặc giả lập chức năng AUTO_HIDE.

---

## 4. Phần 2 – User: Xử lý lỗi CONTENT_POLICY_VIOLATION

### 4.1. Khảo sát

Kiểm tra toàn bộ luồng tạo và chỉnh sửa bài viết:

- `app/connexa/services/PostService.ts`
- Các component tạo bài viết.
- Các component chỉnh sửa bài viết.
- Modal hoặc form đăng bài.
- Axios interceptor.
- Các lớp xử lý lỗi hiện có.

Xác định chính xác các component đang sử dụng API create/update.

Không chỉ sửa một form nếu dự án có nhiều điểm tạo bài viết.

### 4.2. Nhận diện lỗi chính sách

Khi Backend trả:

```json
{
  "success": false,
  "code": "CONTENT_POLICY_VIOLATION",
  "message": "Bài viết chứa nội dung vi phạm chính sách.",
  "data": {
    "category": "HARASSMENT"
  }
}
```

Frontend phải nhận diện được `CONTENT_POLICY_VIOLATION`.

Lưu ý: Kiểm tra cấu trúc lỗi thực tế qua ExceptionMapper và Axios interceptor. Không mặc định response luôn có cùng cấu trúc ví dụ.

### 4.3. Hiển thị lỗi cho User

Khi bị chặn, hiển thị thông báo:

Tiêu đề: **Không thể đăng bài viết**

Nội dung: "Bài viết của bạn chứa nội dung có dấu hiệu vi phạm Chính sách cộng đồng của Connexa. Vui lòng chỉnh sửa nội dung và thử lại."

Có thể hiển thị category nếu Backend cung cấp.

Không hiển thị:

- Danh sách từ khóa cấm nội bộ.
- Quy tắc phát hiện từ khóa.
- Các pattern né bộ lọc.
- Thông tin kỹ thuật của AI.

### 4.4. Bảo toàn nội dung người dùng đang soạn

Đây là yêu cầu bắt buộc.

Khi nhận lỗi CONTENT_POLICY_VIOLATION:

- Không reset textarea.
- Không xóa nội dung đang soạn.
- Không đóng modal.
- Không điều hướng sang trang khác.
- Không thêm Post vào News Feed.
- Không xóa media preview hoặc dữ liệu hợp lệ đang chờ gửi.
- Cho phép người dùng chỉnh sửa và gửi lại.

Áp dụng cho cả:

- Tạo bài viết.
- Chỉnh sửa bài viết.

Đặc biệt, không để lỗi chính sách bị xử lý chung như lỗi HTTP 500 hoặc lỗi mạng.

### 4.5. Phân biệt các loại lỗi

| Loại lỗi                 | Hành vi                       |
| ------------------------ | ----------------------------- |
| CONTENT_POLICY_VIOLATION | Hiển thị thông báo chính sách |
| 400/422 khác             | Hiển thị lỗi validation       |
| 401/403                  | Xử lý xác thực/quyền          |
| 500                      | Thông báo lỗi Server          |
| Network Error            | Thông báo kết nối             |

Không làm thay đổi cách xử lý lỗi hiện tại của những API khác.

---

## 5. Phần 3 – Notification SYSTEM_WARNING

### 5.1. Khảo sát

Kiểm tra:

- `app/connexa/types/notification.ts`
- `app/connexa/hooks/useNotifications.ts`
- `app/connexa/components/NotificationDropdown.tsx`
- Notification service.
- WebSocket connection và event handler.
- Các component hiển thị notification khác.

### 5.2. Bổ sung SYSTEM_WARNING

Backend đã có loại notification:

`SYSTEM_WARNING`

Frontend cần hỗ trợ loại này trong notification type.

Giao diện phải phân biệt thông báo hệ thống với:

- Like.
- Comment.
- Follow.
- Share.
- Các notification tương tác khác.

### 5.3. Hiển thị message

Báo cáo Backend cho biết Notification có thể có:

- `type`
- `message`
- `receiverId`
- `postId` (có thể null).

Yêu cầu:

- Đọc và hiển thị đúng trường `message`.
- Không dùng fallback kiểu "đã tương tác với bạn".
- Hỗ trợ notification không có `postId`.
- Nếu có `postId`, xử lý điều hướng theo logic hiện tại.
- Nếu không có `postId`, không tạo link đến bài viết không tồn tại.

### 5.4. Realtime WebSocket

Đảm bảo:

- Notification lấy từ Database được hiển thị đúng.
- Notification nhận qua WebSocket được hiển thị đúng.
- Không thêm trùng một Notification khi vừa nhận WebSocket vừa tải lại danh sách.
- Badge số thông báo chưa đọc được cập nhật.
- Khi đánh dấu đã đọc, trạng thái được đồng bộ.
- WebSocket reconnect không tạo Notification trùng.

Không thay đổi Backend WebSocket nếu Frontend chỉ cần điều chỉnh mapping.

---

## 6. Đồng bộ Mock và Backend thật

Kiểm tra các biến môi trường Mock hiện tại.

Yêu cầu:

- Chế độ Backend thật phải sử dụng API thật.
- Không hiển thị dữ liệu Mock như dữ liệu Database.
- Mock phải có hành vi tương thích nếu vẫn được duy trì.
- Không để Mock fallback âm thầm khi API thật thất bại.
- Không làm thay đổi các chức năng AI Settings khác.

---

## 7. Những giới hạn quan trọng

Đây chỉ là Giai
