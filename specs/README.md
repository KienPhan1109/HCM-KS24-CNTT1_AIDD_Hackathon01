# BookNest Library – Mục Lục Đặc Tả & Kế Hoạch (`specs/`)

Thư mục này tổ chức tài liệu theo chuẩn **Spec-Driven Development (SDD)**: mỗi nhóm chức năng nghiệp vụ có một thư mục riêng gồm:
- `spec.md`: Đặc tả chi tiết nghiệp vụ, hợp đồng API, lược đồ dữ liệu, bảng trường hợp biên (Edge Cases) và phạm vi không làm (Out of Scope).
- `plan.md`: Kế hoạch triển khai chia thành các task vừa tầm (review được và kiểm chứng được trực tiếp bằng lệnh/test/UI).

---

## 1. Quy Ước Nền Chung Toàn Hệ Thống

- **Ngày hệ thống (`TODAY`)**: Đọc từ `BOOKNEST_TODAY` trong `booknest-library/.env` (`2026-12-22`, không chỉnh sửa).
- **Trạng thái phiếu mượn (`LoanStatus`)**: `RESERVED`, `BORROWED`, `RETURNED`, `CANCELLED`. Phiếu đang giữ (`RESERVED` hoặc `BORROWED`) tối đa **3 phiếu/thành viên**.
- **Hạn trả mặc định**: `dueDate = borrowDate + 14` ngày. Không quản lý số lượng bản sách tồn kho.
- **Số ngày trễ**: `max(TODAY - dueDate, 0)` (đúng ngày hạn là `0` ngày).
- **Công thức phạt trễ dùng chung (Mục 4.2 & 4.3)**:
  - Ngày trễ 1–3: `1 × dailyFine` mỗi ngày.
  - Từ ngày trễ thứ 4: `2 × dailyFine` mỗi ngày.
  - Trần phạt mỗi lần tính: **không vượt quá giá sách** (`min(rawFine, book.price)`).
- **Tiền & điểm thưởng**: Tiền là số nguyên VND (`>= 0`); điểm thưởng là số nguyên không âm (`>= 0`).
- **Định dạng lỗi API thống nhất**: `{ "error": "<message>" }` với mã HTTP `400` (dữ liệu sai), `404` (không tìm thấy), `409` (vi phạm trạng thái/quy tắc).
- **Quy ước kỹ thuật cho agent**: Xem tại [AGENTS.md](../AGENTS.md).

---

## 2. Danh Mục Các Nhóm Việc (Features)

| STT | Thư mục | Mục đề bài | Đặc tả (`spec.md`) | Kế hoạch (`plan.md`) |
|---|---|---|---|---|
| 01 | `01-search-filter-pickup/` | Mục 4.1 – Sửa lỗi tìm sách, lọc theo thành viên & nhận sách | [spec.md](./01-search-filter-pickup/spec.md) | [plan.md](./01-search-filter-pickup/plan.md) |
| 02 | `02-loan-renewal-history/` | Mục 4.2 – Gia hạn phiếu mượn có phạt trễ & lưu lịch sử | [spec.md](./02-loan-renewal-history/spec.md) | [plan.md](./02-loan-renewal-history/plan.md) |
| 03 | `03-book-return-member-report/` | Mục 4.3 – Trả sách, điểm thưởng, quy tắc sách hỏng nhẹ (`MINOR_DAMAGE`) & báo cáo thành viên | [spec.md](./03-book-return-member-report/spec.md) | [plan.md](./03-book-return-member-report/plan.md) |

---

## 3. Phạm Vi Không Làm Chung (Project Out of Scope)

- Không quản lý tồn kho bản sách (nhập/xuất kho).
- Không xây dựng đăng nhập, xác thực hay phân quyền (AuthN/AuthZ).
- Không thêm chức năng huỷ phiếu (`CANCELLED`) hay CRUD thêm/sửa/xóa sách và thành viên.
- Không xếp hạng thành viên và không cộng phí sách hỏng (`damageFee`) vào tổng phạt trong báo cáo.
- Tuyệt đối không sửa `booknest-library/database/init.sql` và `sample-agent.diff`.
