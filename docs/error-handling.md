# Xử lý lỗi và mã lỗi (backend)

Tài liệu này mô tả cách backend trả lỗi cho FE và các bước thêm một mã lỗi mới.
Đọc trước khi viết service có `throw`.

## 1. Nguyên tắc

1. **Message chỉ nằm trong `messages.properties`.** Không viết câu thông báo trong code Java
   (không `new AppException(code, "Some text")`, không `throw new RuntimeException("...")` để báo lỗi nghiệp vụ).
2. **Mỗi lỗi là một hằng trong `ErrorCode`.** Hằng gồm HTTP status và `code`, trong đó `code` là key trong `messages.properties`.
3. **Key là mã MSG trong SRS** (`MSG-CM-05`...). Lỗi kỹ thuật không có trong SRS thì dùng key `ERR-...`.
4. **Service chỉ `throw`**, không `try/catch` để tự dựng `ResponseEntity` lỗi.
   `GlobalExceptionHandler` lo việc chuyển exception thành JSON.

## 2. Các thành phần

| File | Vai trò |
| --- | --- |
| `backend/src/main/resources/messages.properties` | Nội dung message, key là mã MSG |
| `exception/ErrorCode.java` | Danh sách lỗi: `HttpStatus` + `code` (key properties) |
| `exception/AppException.java` | Exception gốc, mang `ErrorCode` + `args` (giá trị điền vào placeholder) |
| `exception/ResourceNotFoundException.java` | Lối tắt cho `RESOURCE_NOT_FOUND` (MSG-CM-24) |
| `exception/DuplicateResourceException.java` | Lối tắt cho `DUPLICATE_RESOURCE` (MSG-CM-16), nhận `field`, `value` |
| `exception/GlobalExceptionHandler.java` | Bắt exception, lấy message qua `MessageSource`, trả `ErrorResponse` |
| `security/RestAuthenticationEntryPoint.java` | Trả 401/403 sinh ra ở tầng Spring Security, cùng định dạng |

Luồng xử lý:

```
service: throw new AppException(ErrorCode.X, args...)
   → GlobalExceptionHandler
   → messageSource.getMessage(X.code, args)    // đọc messages.properties
   → HTTP X.status + ErrorResponse JSON
```

Spring Boot tự nạp `messages.properties` (UTF-8), không cần cấu hình gì thêm.

## 3. Định dạng response lỗi

```json
{
  "success": false,
  "timestamp": "2026-11-14T06:30:00Z",
  "status": 409,
  "code": "DUPLICATE_RESOURCE",
  "message": "Username “admin” already exists.",
  "path": "/api/v1/users",
  "errors": [ { "field": "username", "message": "..." } ]
}
```

- `code` là **tên enum** (`DUPLICATE_RESOURCE`), không phải mã MSG. FE dùng `code` để rẽ nhánh xử lý, dùng `message` để hiển thị.
- `errors` chỉ xuất hiện khi lỗi validate từng field (`@Valid`).

## 4. Cách ném lỗi

```java
// Lỗi không có placeholder
throw new AppException(ErrorCode.DEALER_TAX_CODE_REQUIRED);

// Lỗi có placeholder: args điền vào {0}, {1}... theo đúng thứ tự
throw new AppException(ErrorCode.DISCOUNT_APPROVAL_REASON_REQUIRED, maxDiscountPercent);

// Bọc lỗi kỹ thuật, giữ cause để log (handler tự log lỗi 5xx kèm stack trace)
throw new AppException(ErrorCode.FILE_STORAGE_ERROR, e);

// Lối tắt
throw new ResourceNotFoundException();
throw new DuplicateResourceException("Username", request.getUsername());
```

Không tìm thấy bản ghi **và** bản ghi nằm ngoài phạm vi dữ liệu (data scope) đều dùng `ResourceNotFoundException`,
để không lộ việc bản ghi có tồn tại.

## 5. Thêm một mã lỗi mới

Ví dụ: cần lỗi MSG-CM-13 "The current password is incorrect." khi đổi mật khẩu.

**Bước 1. Kiểm tra đã có chưa.** Tìm mã MSG trong `messages.properties` và trong `ErrorCode`.
Nếu đã có hằng `ErrorCode` cho đúng tình huống thì dùng lại, không tạo hằng thứ hai cùng key.

**Bước 2. Thêm (hoặc kiểm tra) dòng trong `messages.properties`**, đặt vào đúng nhóm `# ----------`:

```properties
MSG-CM-13=The current password is incorrect.
```

**Bước 3. Thêm hằng vào `ErrorCode`.** Đặt tên theo nghĩa nghiệp vụ, không đặt theo mã MSG.
Nếu message có placeholder thì ghi chú thứ tự args ngay phía trên:

```java
WRONG_CURRENT_PASSWORD(HttpStatus.UNPROCESSABLE_ENTITY, "MSG-CM-13"),
// args: {0} minutes
ACCOUNT_LOCKED(HttpStatus.UNAUTHORIZED, "MSG-CM-10"),
```

**Bước 4. Ném lỗi trong service:**

```java
throw new AppException(ErrorCode.WRONG_CURRENT_PASSWORD);
```

**Bước 5. Cập nhật `docs/api-catalog.md`**: ghi tên enum vào cột ghi chú của endpoint (ví dụ `422: WRONG_CURRENT_PASSWORD`).

**Bước 6. Chạy `./mvnw test`.** Test `everyErrorCodeHasMessageInProperties` sẽ fail nếu có hằng `ErrorCode` mà thiếu key trong properties.

### Chọn HTTP status

| Status | Khi nào |
| --- | --- |
| 400 `BAD_REQUEST` | Request sai định dạng, sai kiểu, lỗi validate field |
| 401 `UNAUTHORIZED` | Chưa đăng nhập, sai thông tin đăng nhập, token hết hạn |
| 403 `FORBIDDEN` | Đã đăng nhập nhưng không có quyền làm hành động này |
| 404 `NOT_FOUND` | Bản ghi không tồn tại hoặc ngoài phạm vi dữ liệu |
| 409 `CONFLICT` | Trùng giá trị unique |
| 422 `UNPROCESSABLE_ENTITY` | Dữ liệu đúng định dạng nhưng vi phạm luật nghiệp vụ (sai trạng thái, vượt hạn mức, thiếu mã số thuế...) |
| 500 `INTERNAL_SERVER_ERROR` | Lỗi hệ thống (file, Excel, lỗi không lường trước) |

## 6. Quy tắc viết `messages.properties`

- Mỗi dòng có dạng `MÃ=Nội dung`. Key là mã MSG trong SRS, khớp với `ErrorCode.code`.
- Lỗi kỹ thuật không có trong SRS dùng key `ERR-...`, đặt trong nhóm `# ---------- Technical (not in SRS) ----------`.
- Placeholder đánh số từ `{0}`, theo đúng thứ tự tham số truyền vào khi throw:
  - `{max}` → `{0}`
  - `{order code}` → `{0}`, `{amount}` → `{1}` (câu có nhiều placeholder thì đánh số theo thứ tự xuất hiện)
- Câu **có placeholder** mà chứa dấu nháy đơn thì phải viết hai lần: `dealer''s`.
  Viết một lần sẽ làm mất chữ và hỏng placeholder. Câu **không có placeholder** thì viết một lần như bình thường.
  Nếu thêm placeholder vào một câu cũ, nhớ đổi `'` thành `''`.
- Dòng bắt đầu bằng `#` là chú thích, dùng để chia nhóm.
- Câu quá dài thì xuống dòng bằng `\` ở cuối dòng. Nhớ để một dấu cách **trước** `\`,
  vì khoảng trắng đầu dòng tiếp theo bị bỏ đi:

  ```properties
  MSG-CM-22=The discount exceeds {0}%. Please enter a reason; \
    the order will be sent to the Director for approval.
  ```

- Ký tự đặc biệt (ngoặc kép cong, ký hiệu) nên viết dạng `\uXXXX`, ví dụ `“{1}”`.
- Tham số kiểu số được định dạng theo locale: `1000` hiển thị thành `1,000`. Với số tiền hoặc mã số không muốn có
  dấu phẩy, truyền chuỗi đã định dạng sẵn hoặc viết `{0,number,#}`.

## 7. Lỗi validate field (`@Valid`)

Lỗi từ annotation (`@NotBlank`, `@Size`...) trả về `VALIDATION_FAILED` (400) kèm mảng `errors`.
Message của từng field hiện vẫn lấy từ thuộc tính `message` của annotation.

## 8. Không làm

- Không viết message trong code Java hoặc trả `ex.getMessage()` của thư viện cho FE (lộ chi tiết nội bộ).
- Không tạo exception class riêng cho từng lỗi. Dùng `AppException` + hằng `ErrorCode`.
  Chỉ tạo lối tắt như `ResourceNotFoundException` khi lỗi đó được dùng ở rất nhiều nơi.
- Không thêm hằng `ErrorCode` "dự phòng" chưa dùng. Hằng nào không còn được dùng và không gắn mã SRS thì xoá.
- Không tạo hai hằng `ErrorCode` trỏ cùng một key.
- Không `catch` exception để nuốt lỗi rồi trả về `null` hoặc response "thành công".
