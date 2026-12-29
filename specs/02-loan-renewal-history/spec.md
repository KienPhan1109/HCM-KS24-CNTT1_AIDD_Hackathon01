# Đặc Tả 02 – Gia Hạn Phiếu Mượn Có Phạt Trễ và Lưu Lịch Sử (Mục 4.2)

## 1. Mục Tiêu
Cho phép gia hạn phiếu đang mượn (`BORROWED`) từ `1` đến `7` ngày kèm tính phạt trễ theo bậc 1x/2x (có trần bằng giá sách), kiểm soát giới hạn số lần gia hạn và hạn mức tổng ngày gia hạn của từng thành viên, đồng thời lưu bền vững lịch sử gia hạn vào bảng riêng trong MySQL để xem lại trên giao diện.

---

## 2. Thiết Kế Bảng Lịch Sử Gia Hạn (`renewal_logs`)

Do không sửa `booknest-library/database/init.sql`, bảng mới được khai báo bằng JPA `@Entity` (`com.booknest.model.RenewalLog`) để Hibernate (`spring.jpa.hibernate.ddl-auto=update`) tự động tạo lại sau mỗi lần nạp `init.sql`:

| Cột | Kiểu MySQL | Ràng buộc | Ý nghĩa |
|---|---|---|---|
| `id` | `BIGINT AUTO_INCREMENT` | `PRIMARY KEY` | Mã bản ghi lịch sử |
| `loan_id` | `BIGINT` | `NOT NULL`, `INDEX idx_renewal_logs_loan_id`, `FOREIGN KEY fk_renewal_logs_loan REFERENCES loans(id)` | Mã phiếu mượn được gia hạn |
| `old_due_date` | `DATE` | `NOT NULL` | Hạn trả cũ **trước** khi gia hạn |
| `new_due_date` | `DATE` | `NOT NULL` | Hạn trả mới **sau** khi gia hạn |
| `extra_days` | `INT` | `NOT NULL` | Số ngày thêm (`1..7`) |
| `fine` | `INT` | `NOT NULL` | Phạt trễ của lần gia hạn này (VND) |
| `created_at` | `DATE` | `NOT NULL` | Ngày thực hiện gia hạn (`TODAY`) |

---

## 3. Yêu Cầu Nghiệp Vụ & Hợp Đồng API

### 3.1. Công thức phạt trễ dùng chung
- `overdueDays = max(TODAY - oldDueDate, 0)`
- `overdueDays == 0` → `fine = 0`.
- Ngày trễ 1, 2, 3: mỗi ngày `1 × book.dailyFine`.
- Từ ngày trễ thứ 4 trở đi: mỗi ngày `2 × book.dailyFine`.
- Trần phạt: `fine = min(rawFine, book.price)`.

### 3.2. Gia hạn phiếu mượn
- **Endpoint**: `POST /api/loans/{id}/renew`
- **Request Body**: `{ "extraDays": <số nguyên JSON 1..7> }`
- **Thứ tự kiểm tra & quy tắc**:
  1. `extraDays`: phải là số nguyên JSON trong đoạn `[1, 7]`. Thiếu body/trường, `null`, số thực (`2.5`), chuỗi (`"3"`, `"abc"`), boolean, `< 1`, `> 7` → `400 Bad Request`.
  2. Không tìm thấy phiếu → `404 Not Found`.
  3. Trạng thái phiếu phải là `BORROWED`; các trạng thái khác (`RESERVED`, `RETURNED`, `CANCELLED`) → `409 Conflict`.
  4. Quá hạn: `overdueDays > 5` (từ ngày thứ 6 trở lên) → `409 Conflict` (quá hạn `1..5` ngày vẫn gia hạn được).
  5. Số lần gia hạn: `loan.renewalCount >= 2` → `409 Conflict` (lần 1 và lần 2 hợp lệ).
  6. Hạn mức thành viên: tổng `renewedDays` của mọi phiếu đang `BORROWED` của thành viên đó + `extraDays` **không vượt quá 10 ngày** (`usedDays + extraDays > 10` → `409 Conflict`). Phiếu `RETURNED`, `CANCELLED`, `RESERVED` không tính vào hạn mức.
  7. Hạn trả mới:
     - Chưa quá hạn (`overdueDays == 0`): `newDueDate = oldDueDate + extraDays`.
     - Đang quá hạn (`1 <= overdueDays <= 5`): `newDueDate = TODAY + extraDays`.
  8. Cập nhật trong cùng `@Transactional`:
     - Lưu biến `oldDueDate` trước khi ghi đè `loan.dueDate = newDueDate`.
     - Tăng `renewalCount += 1`, `renewedDays += extraDays`, `renewalFine += fine`.
     - Thêm bản ghi mới vào `renewal_logs` với đúng `oldDueDate`, `newDueDate`, `extraDays`, `fine`, `createdAt = TODAY`.
- **Phản hồi `200 OK`**: `{ "loan": { ... }, "fine": <int>, "history": [ ... ] }`.

### 3.3. Xem chi tiết & lịch sử gia hạn
- **Endpoint**: `GET /api/loans/{id}`
- Phiếu không tồn tại → `404 Not Found`.
- **Phản hồi `200 OK`**: `{ "loan": { ... }, "history": [ ... ] }` (sắp xếp theo `id ASC`).

### 3.4. Yêu cầu giao diện React
- Thêm nút **Gia hạn** trên dòng phiếu `BORROWED` (nhập số ngày `1–7`, hiển thị hạn mới & phạt lần gia hạn).
- Thêm nút **Lịch sử** để tải và xem bảng lịch sử gia hạn của từng phiếu từ MySQL (bền vững khi tải lại trang).

---

## 4. Bảng Trường Hợp Biên (Edge Cases)

| Trường hợp biên | Đầu vào / Kịch bản | Kết quả bắt buộc |
|---|---|---|
| `extraDays` sai kiểu JSON | `2.5`, `"3"`, `"abc"`, `true`, `null`, `{}` | `400 Bad Request` |
| `extraDays` ngoài miền | `0`, `-1`, `8` | `400 Bad Request` |
| Gia hạn đúng ngày hạn trả | `TODAY == oldDueDate` (VD `#20`) | `overdueDays = 0`, `fine = 0`, `newDueDate = oldDueDate + extraDays` |
| Gia hạn quá hạn ngày thứ 3 vs ngày 4–5 | Ngày 3: `3×1x`; Ngày 4: `3×1x + 1×2x`; Ngày 5: `3×1x + 2×2x` | `200 OK`, `newDueDate = TODAY + extraDays`, trần = `book.price` |
| Gia hạn quá hạn ngày thứ 6 trở đi | `overdueDays >= 6` (VD `#7`: 7 ngày) | `409 Conflict` |
| Gia hạn lần 2 vs lần 3 | `renewalCount == 1` vs `renewalCount == 2` | Lần 2: `200 OK`; Lần 3: `409 Conflict` |
| Tổng ngày gia hạn của thành viên = 10 vs 11 | TV 3 có `#9` (`7` ngày): `#10` thêm `3` vs `4` | `+3` (= 10): `200 OK`; `+4` (= 11): `409 Conflict` |
| Phiếu đã trả có `renewedDays > 0` | TV 3 có `#17` (`RETURNED`, `7` ngày) | Không tính vào hạn mức 10 ngày |
| Sai trạng thái | Phiếu `RESERVED`, `RETURNED`, `CANCELLED` | `409 Conflict` |
| Toàn vẹn lịch sử sau reload | `GET /api/loans/{id}` sau khi F5 trình duyệt | Trả đúng `oldDueDate` ban đầu và đầy đủ các lần gia hạn |

---

## 5. Phạm Vi Không Làm (Out of Scope)
- Không cho phép hủy hoặc chỉnh sửa bản ghi lịch sử gia hạn sau khi đã ghi.
- Không sinh lại lịch sử quá khứ cho các phiếu mẫu đã có sẵn `renewal_count > 0` từ `init.sql` (chỉ ghi cho các lần gia hạn mới).
- Không thay đổi điểm thưởng của thành viên khi gia hạn (điểm thưởng chỉ tính khi trả sách ở Mục 4.3).
