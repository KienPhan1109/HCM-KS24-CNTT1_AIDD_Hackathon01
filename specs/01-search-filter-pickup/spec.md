# Đặc Tả 01 – Tìm Sách, Lọc Theo Thành Viên và Nhận Sách (Mục 4.1)

## 1. Bối Cảnh & Mục Tiêu
Thủ thư báo lỗi chức năng tìm kiếm theo tên sách đang phân biệt chữ hoa/thường và không bỏ khoảng trắng thừa hai đầu (gõ `harry` hoặc `  Clean Code` không ra kết quả). Đồng thời hệ thống cần bổ sung lọc phiếu theo thành viên và thao tác nhận sách (chuyển phiếu đặt giữ sang đang mượn).

---

## 2. Yêu Cầu Nghiệp Vụ & Hợp Đồng API

### 2.1. Sửa lỗi tìm sách & bổ sung lọc theo thành viên
- **Endpoint**: `GET /api/loans?status=&keyword=&memberId=`
- **Quy tắc**:
  - `status` *(tùy chọn)*: nếu có và không rỗng, phải thuộc `{RESERVED, BORROWED, RETURNED, CANCELLED}`; sai → `400 Bad Request`.
  - `keyword` *(tùy chọn)*:
    - Cắt bỏ khoảng trắng ở hai đầu (`trim()`).
    - Nếu sau khi `trim()` là chuỗi rỗng (ví dụ `"   "`) → coi như không lọc theo từ khóa.
    - So khớp chuỗi con trên `book.title` **không phân biệt chữ hoa, chữ thường** (`Locale.ROOT`).
  - `memberId` *(tùy chọn)*:
    - Nếu có và không rỗng, phải là **số nguyên dương** (khớp regex `^[1-9]\d{0,17}$`); sai (VD `abc`, `0`, `-1`, `1.5`) → `400 Bad Request`.
    - Kiểm tra thành viên tồn tại trong bảng `members`; không tồn tại → `404 Not Found`.
  - Kết hợp đồng thời cả 3 điều kiện (`status` AND `keyword` AND `memberId`), kết quả sắp xếp tăng dần theo `loan.id`.
- **Phản hồi `200 OK`**: `{ "loans": [ ... ] }`.

### 2.2. Nhận sách (Pickup)
- **Endpoint**: `POST /api/loans/{id}/pickup`
- **Quy tắc**:
  - `{id}` không phải số nguyên hợp lệ → `400 Bad Request`; phiếu không tồn tại → `404 Not Found`.
  - Chỉ nhận được phiếu ở trạng thái `RESERVED`; các trạng thái khác (`BORROWED`, `RETURNED`, `CANCELLED`) → `409 Conflict`.
  - Quy tắc giữ sách **3 ngày**: chỉ cho phép nhận khi `borrowDate <= TODAY <= borrowDate + 2`.
    - Ví dụ `borrowDate = 2026-12-20` → nhận được vào `2026-12-20`, `2026-12-21`, `2026-12-22`.
    - Ngoài khoảng (`TODAY < borrowDate` hoặc `TODAY > borrowDate + 2`) → `409 Conflict`.
  - Khi thành công: đổi `status = BORROWED`, **giữ nguyên** `borrowDate` và `dueDate`.
- **Phản hồi `200 OK`**: `{ "loan": { ... } }`.

### 2.3. Yêu cầu giao diện React
- Thêm ô chọn thành viên (`Tất cả thành viên` + danh sách thành viên) hoạt động kết hợp cùng ô lọc trạng thái và ô tìm tên sách.
- Thêm nút **Nhận sách** trên các dòng phiếu `RESERVED`; hiển thị thông báo thành công/lỗi rõ ràng và tự làm mới danh sách.

---

## 3. Bảng Trường Hợp Biên (Edge Cases)

| Trường hợp biên | Đầu vào minh họa | Kết quả bắt buộc |
|---|---|---|
| Tìm không phân biệt hoa/thường | `keyword=harry` | `200 OK`, trả đủ các phiếu Harry Potter |
| Khoảng trắng đầu/cuối từ khóa | `keyword=%20%20Clean%20Code%20` | `200 OK`, khớp sách `Clean Code` |
| Từ khóa toàn khoảng trắng | `keyword=%20%20%20` | `200 OK`, coi như không tìm (trả đủ danh sách) |
| `memberId` sai kiểu / âm / bằng 0 | `memberId=abc`, `0`, `-2`, `1.5` | `400 Bad Request` (`{"error": "..."}`) |
| `memberId` không tồn tại | `memberId=999` | `404 Not Found` (`{"error": "..."}`) |
| Nhận sách đúng ngày đầu giữ sách | `TODAY == borrowDate` (VD `#1`: `12-22`) | `200 OK`, `status=BORROWED`, giữ nguyên ngày |
| Nhận sách đúng ngày thứ 3 giữ sách | `TODAY == borrowDate + 2` (VD `#4`: `12-20`) | `200 OK`, `status=BORROWED`, giữ nguyên ngày |
| Nhận sách chưa tới ngày hẹn | `TODAY < borrowDate` (VD `#2`: `12-24`) | `409 Conflict` |
| Nhận sách quá hạn giữ sách | `TODAY > borrowDate + 2` (VD `#3`: `12-18`) | `409 Conflict` |
| Nhận sách sai trạng thái | Phiếu `BORROWED`/`RETURNED`/`CANCELLED` | `409 Conflict` |
| Nhận sách phiếu không tồn tại | `POST /api/loans/999/pickup` | `404 Not Found` |

---

## 4. Phạm Vi Không Làm (Out of Scope)
- Không tự động chuyển phiếu quá hạn giữ sách sang `CANCELLED` bằng batch job (chỉ từ chối nhận sách với `409`).
- Không cho phép thay đổi `borrowDate` hoặc tính lại `dueDate` khi nhận sách.
- Không thêm phân trang hay tìm kiếm theo tên tác giả.
