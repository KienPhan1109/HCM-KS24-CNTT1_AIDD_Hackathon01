# Kế Hoạch 01 – Tìm Sách, Lọc Theo Thành Viên và Nhận Sách (Mục 4.1)

Nguồn đặc tả: [spec.md](./spec.md)

---

## Task 1.1 – Backend sửa tìm kiếm & thêm lọc theo thành viên
- **Phạm vi tệp**:
  - `booknest-library/backend/src/main/java/com/booknest/controller/LoanController.java`
  - `booknest-library/backend/src/main/java/com/booknest/service/LoanService.java`
  - `booknest-library/backend/src/main/java/com/booknest/exception/GlobalExceptionHandler.java`
- **Công việc**:
  - Bổ sung tham số truy vấn `memberId` vào `GET /api/loans` và ủy thác sang `LoanService.listLoans(status, keyword, memberId)`.
  - Chuẩn hóa `keyword` bằng `trim().toLowerCase(Locale.ROOT)`, bỏ qua nếu rỗng sau khi cắt khoảng trắng.
  - Validate `memberId` bằng regex số nguyên dương (`400`) và kiểm tra tồn tại trong `MemberRepository` (`404`).
  - Xử lý `MethodArgumentTypeMismatchException` trả `400` theo format `{"error": "..."}`.
- **Cách kiểm chứng**:
  - Chạy `curl.exe` cho: `keyword=harry`, `keyword=%20%20Clean%20Code`, `keyword=%20%20%20`, `memberId=1&status=RESERVED`, `memberId=abc` (`400`), `memberId=999` (`404`).
  - Chạy unit test `LoanServiceTest` (`listLoans_*`).

## Task 1.2 – Backend nhận sách theo cửa sổ giữ 3 ngày
- **Phạm vi tệp**:
  - `booknest-library/backend/src/main/java/com/booknest/controller/LoanController.java`
  - `booknest-library/backend/src/main/java/com/booknest/service/LoanService.java`
- **Công việc**:
  - Tạo endpoint `POST /api/loans/{id}/pickup`.
  - Kiểm tra tồn tại phiếu (`404`), trạng thái `RESERVED` (`409`), và `borrowDate <= today <= borrowDate + 2` (`409`).
  - Đổi trạng thái sang `BORROWED`, giữ nguyên `borrowDate` và `dueDate`, lưu xuống MySQL.
- **Cách kiểm chứng**:
  - Chạy `curl.exe`: `POST /api/loans/1/pickup` (`200`), `/4/pickup` (`200`), `/2/pickup` (`409`), `/3/pickup` (`409`), `/5/pickup` (`409`), `/999/pickup` (`404`).
  - Chạy unit test `LoanServiceTest#pickUpLoan_enforcesThreeDayHoldWindowAndPreservesDates`.

## Task 1.3 – Frontend lọc theo thành viên & nút Nhận sách
- **Phạm vi tệp**:
  - `booknest-library/frontend/src/api/loansApi.js`
  - `booknest-library/frontend/src/App.jsx`
  - `booknest-library/frontend/src/styles.css`
- **Công việc**:
  - Truyền `memberId` trong `fetchLoans` và thêm hàm `pickupLoan(loanId)`.
  - Thêm dropdown chọn thành viên kết hợp bộ lọc trạng thái và ô tìm sách.
  - Thêm cột **Thao tác** hiển thị nút **Nhận sách** cho phiếu `RESERVED`, hiển thị banner kết quả/lỗi và làm mới bảng.
- **Cách kiểm chứng**:
  - Chạy `npm run build` tại `booknest-library/frontend/` đạt 0 lỗi.
  - Kiểm tra trực tiếp các bộ lọc kết hợp và bấm **Nhận sách** trên giao diện.
- **Commit mục tiêu**: `feat(loans): fix search, add member filter and pickup workflow`
