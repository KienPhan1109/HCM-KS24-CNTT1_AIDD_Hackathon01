# Kế Hoạch 03 – Trả Sách, Điểm Thưởng, Sách Hỏng Nhẹ và Báo Cáo Thành Viên (Mục 4.3)

Nguồn đặc tả: [spec.md](./spec.md)

---

## Task 3.1 – Backend trả sách, điểm thưởng & quy tắc `MINOR_DAMAGE`
- **Phạm vi tệp**:
  - `booknest-library/backend/src/main/java/com/booknest/controller/LoanController.java`
  - `booknest-library/backend/src/main/java/com/booknest/service/LoanService.java`
- **Công việc**:
  - Tạo endpoint `POST /api/loans/{id}/return` đọc optional `condition` từ `JsonNode` (mặc định `"GOOD"`, từ chối giá trị/kiểu sai với `400`).
  - Trong `@Transactional`, kiểm tra tồn tại (`404`), trạng thái `BORROWED` (`409`), tính `lateFine` (có trần), tính `damageFee = book.price / 5` khi `MINOR_DAMAGE`, tính `pointsChange` có chặn sàn `0`, lưu `Member` và `Loan`.
- **Cách kiểm chứng**:
  - Nạp lại `init.sql`, chạy `curl.exe`: trả `#5` (`{}` → `+10`), `#6` (trễ 3 ngày → `15000`, `0`), `#7` (trễ 7 ngày → `33000`, điểm `8 -> 0`, `pointsChange = -8`), `#8` (chạm trần `79000`, `-10`), `#10` (`MINOR_DAMAGE` → `damageFee = 30000`, `pointsChange = 0`), chặn `/renew` & `/pickup` sau `RETURNED` (`409`), `condition=BROKEN` (`400`), `#1` (`409`), `#999` (`404`).
  - Chạy unit test `LoanServiceTest#returnLoan_handlesPointsFloorPriceCapAndMinorDamageRule`.

## Task 3.2 – Backend báo cáo theo thành viên
- **Phạm vi tệp**:
  - `booknest-library/backend/src/main/java/com/booknest/dto/MemberReportItem.java`
  - `booknest-library/backend/src/main/java/com/booknest/controller/ReportController.java`
  - `booknest-library/backend/src/main/java/com/booknest/repository/LoanRepository.java`
  - `booknest-library/backend/src/main/java/com/booknest/service/LoanService.java`
- **Công việc**:
  - Tạo DTO `MemberReportItem` và `ReportController` với `GET /api/reports/members?from=&to=`.
  - Validate nghiêm ngặt `from`, `to` bằng `parseStrictDate` và kiểm tra `!from.isAfter(to)` (`400`).
  - Truy vấn phiếu `RETURNED` có `returnedDate` trong `[from, to]`, gom theo `memberId` tăng dần bằng `TreeMap`, tính `returnedCount`, `lateCount`, `totalFine = sum(renewalFine + lateFine)` (không cộng `damageFee`).
- **Cách kiểm chứng**:
  - Chạy `curl.exe`: `from=2026-12-01&to=2026-12-21` (khớp TV 3: `1` phiếu, `1` trễ, `56000`), `from=2026-12-22&to=2026-12-22` (xác nhận `damageFee` không cộng vào `totalFine`), các ca lỗi `2026-02-30`, `from > to`, thiếu `to` (`400`).
  - Chạy unit test `LoanServiceTest#memberReport_excludesDamageFeeAndValidatesDateRange`.

## Task 3.3 – Frontend trả sách, bảng báo cáo & nghiệm thu tổng thể
- **Phạm vi tệp**:
  - `booknest-library/frontend/src/api/loansApi.js`
  - `booknest-library/frontend/src/App.jsx`
  - `booknest-library/backend/src/test/java/com/booknest/service/LoanServiceTest.java`
- **Công việc**:
  - Thêm `returnLoan(loanId, condition)` và `fetchMemberReport(from, to)`.
  - Thêm nút **Trả sách** (chọn `GOOD` / `MINOR_DAMAGE`), hiển thị phụ chú phí hỏng nhẹ nếu `> 0`, và thêm card **Báo cáo theo thành viên** (chọn `from`/`to`, hiển thị bảng kết quả).
  - Hoàn thiện bộ JUnit test bao phủ toàn bộ 4.1–4.3.
- **Cách kiểm chứng**:
  - Chạy `.\gradlew.bat test --rerun-tasks` đạt `BUILD SUCCESSFUL` (8/8 test PASS).
  - Chạy `npm run build` tại `booknest-library/frontend/` đạt 0 lỗi.
- **Commit mục tiêu**: `feat(loans): implement book return, loyalty points, and member report`
