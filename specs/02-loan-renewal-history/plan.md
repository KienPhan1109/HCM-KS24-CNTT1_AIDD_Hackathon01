# Kế Hoạch 02 – Gia Hạn Phiếu Mượn Có Phạt Trễ và Lưu Lịch Sử (Mục 4.2)

Nguồn đặc tả: [spec.md](./spec.md)

---

## Task 2.1 – Bảng lịch sử `renewal_logs` & công thức phạt trễ dùng chung
- **Phạm vi tệp**:
  - `booknest-library/backend/src/main/java/com/booknest/model/RenewalLog.java`
  - `booknest-library/backend/src/main/java/com/booknest/repository/RenewalLogRepository.java`
  - `booknest-library/backend/src/main/java/com/booknest/repository/LoanRepository.java`
  - `booknest-library/backend/src/main/java/com/booknest/service/LoanService.java`
- **Công việc**:
  - Khai báo JPA Entity `RenewalLog` ánh xạ bảng `renewal_logs` (có index trên `loan_id`) để Hibernate tự tạo bảng trên `init.sql` gốc.
  - Bổ sung `RenewalLogRepository.findByLoanIdOrderByIdAsc` và `LoanRepository.findByMemberIdAndStatus`.
  - Viết hàm dùng chung `LoanService.calculateLateFine(dailyFine, bookPrice, lateDays)` (1x cho 3 ngày đầu, 2x từ ngày thứ 4, chặn trần bằng `bookPrice`).
- **Cách kiểm chứng**:
  - Nạp lại `init.sql`, khởi động Backend và chạy `SHOW TABLES;` trên MySQL xác nhận bảng `renewal_logs` tự sinh.
  - Chạy unit test `LoanServiceTest#calculateLateFine_appliesSingleDoubleRatesAndPriceCap` (kiểm các mốc 0, 3, 4, 5, 22 ngày).

## Task 2.2 – Backend API gia hạn & xem chi tiết lịch sử
- **Phạm vi tệp**:
  - `booknest-library/backend/src/main/java/com/booknest/controller/LoanController.java`
  - `booknest-library/backend/src/main/java/com/booknest/service/LoanService.java`
- **Công việc**:
  - Tạo `POST /api/loans/{id}/renew` parse chặt `extraDays` từ `JsonNode` (`isIntegralNumber() && canConvertToInt()`).
  - Thực thi đủ 6 lớp kiểm tra nghiệp vụ trong `@Transactional`, tính phạt, tính `newDueDate`, lưu `oldDueDate` trước khi ghi đè `loan.dueDate`, lưu `RenewalLog` và trả `{loan, fine, history}`.
  - Tạo `GET /api/loans/{id}` trả `{loan, history}` (`404` nếu không tồn tại).
- **Cách kiểm chứng**:
  - Chạy `curl.exe` cho: `#5` lần 1 (`fine=0`), lần 2 (`200`), lần 3 (`409`); `#6` quá hạn 3 ngày (`fine=15000`, `due=2026-12-29`); `#7` quá hạn 7 ngày (`409`); `#10` hạn mức 10 ngày (`+4 -> 409`, `+3 -> 200`); `extraDays` sai (`2.5`, `"3"`, `8` → `400`); `#2` (`409`); `#999` (`404`).
  - Truy vấn MySQL `SELECT * FROM renewal_logs;` xác nhận `old_due_date` và `new_due_date` chính xác.
  - Chạy unit test `LoanServiceTest` cho ca quá hạn 4–5 ngày và hạn mức 10 ngày.

## Task 2.3 – Frontend gia hạn & xem lịch sử bền vững
- **Phạm vi tệp**:
  - `booknest-library/frontend/src/api/loansApi.js`
  - `booknest-library/frontend/src/App.jsx`
- **Công việc**:
  - Thêm `renewLoan(loanId, extraDays)` và `fetchLoanDetail(loanId)`.
  - Hiển thị cột số lần/số ngày gia hạn, nút **Gia hạn** kèm panel nhập `1–7` ngày, nút **Lịch sử** gọi API lấy dữ liệu từ MySQL.
- **Cách kiểm chứng**:
  - Chạy `npm run build` tại `booknest-library/frontend/` đạt 0 lỗi.
  - Gia hạn trên giao diện, tải lại trang (F5) và bấm **Lịch sử** xác nhận dữ liệu không bị mất.
- **Commit mục tiêu**: `feat(loans): implement renewal rules, late fine, and renewal history`
