# BookNest Library – Project Conventions & Agent Rules (`AGENTS.md`)

Tệp quy ước này quy định các ràng buộc kỹ thuật bắt buộc, có thể kiểm chứng trực tiếp bằng lệnh/test trước khi giao bất kỳ thay đổi mã nguồn nào cho coding agent.

---

## 1. Tech Stack & Runtime Boundaries
- **Backend**: Java 17 (Gradle Wrapper `gradlew` / `gradlew.bat`), Spring Boot 3.3.5, Spring Web, Spring Data JPA, MySQL 8 (cổng `8080`).
- **Frontend**: React 18 + Vite 5 (`frontend/`, cổng `5173`, proxy `/api` → `http://localhost:8080`).
- **Cấu hình ngày hệ thống**: Đọc từ biến môi trường `BOOKNEST_TODAY` trong `booknest-library/.env` (mặc định `2026-12-22`). **Không sửa giá trị này**.

## 2. File Scope & Protected Files (Kiểm chứng qua `git diff --stat`)
- **CẤM SỬA**:
  - `sample-agent.diff` (tệp đề bài dùng cho mục 4.4).
  - `booknest-library/database/init.sql` (giảng viên chạy lại `init.sql` gốc khi chấm).
  - Giá trị `BOOKNEST_TODAY=2026-12-22` trong `booknest-library/.env`.
- **CẤM COMMIT**:
  - `booknest-library/.env` (chứa mật khẩu MySQL).
  - `booknest-library/backend/build/`, `booknest-library/backend/.gradle/`.
  - `booknest-library/frontend/node_modules/`, `booknest-library/frontend/dist/`.
  - Kiểm chứng: `git status` sạch và `git ls-files` không chứa bất kỳ đường dẫn nào ở trên.
- **Lược đồ CSDL bổ sung**: Mọi bảng mới (như `renewal_logs`) phải được khai báo bằng JPA `@Entity` để Hibernate (`spring.jpa.hibernate.ddl-auto=update`) tự động tạo lại khi khởi động Backend sau khi nạp `init.sql` gốc.

## 3. Coding, Naming & Architecture Rules
- **Ngôn ngữ định danh**: Mọi tên tệp, lớp, biến, hàm, bảng, cột, endpoint mới phải đặt bằng tiếng Anh có nghĩa (VD: `RenewalLog`, `renewal_logs`, `MemberReportItem`, `pickUpLoan`, `renewLoan`, `returnLoan`, `getMemberReport`).
- **Phân lớp Backend**:
  - `controller/`: Chỉ nhận request, kiểm tra định dạng JSON đầu vào thô (như kiểm tra kiểu số nguyên chặt cho `extraDays`), ủy thác xử lý cho `service/`.
  - `service/`: Chứa toàn bộ quy tắc nghiệp vụ, tính phạt, tính điểm, báo cáo; sử dụng `@Transactional` cho các thao tác ghi đa bảng (`loans` + `renewal_logs`, `loans` + `members`).
  - `repository/`: Truy vấn Spring Data JPA rõ nghĩa, không hardcode dữ liệu.
  - `model/` & `dto/`: Ánh xạ bảng và hợp đồng JSON rõ ràng.
- **Không hardcode dữ liệu mẫu**: Nghiêm cấm viết cứng ID sách, ID thành viên, ngày cụ thể, giá tiền hoặc điểm thưởng của `init.sql` trong logic nghiệp vụ. Mọi tính toán phải dựa trên dữ liệu đọc từ MySQL và `getToday()`.
- **Kiểu dữ liệu & làm tròn**:
  - Tiền là số nguyên VND (`int`), không âm.
  - Điểm thưởng là số nguyên (`int`), không bao giờ âm (`>= 0`).
  - Ngày là `LocalDate`, parse nghiêm ngặt định dạng `YYYY-MM-DD` và từ chối ngày không tồn tại (VD `2026-02-30`).
- **Hợp đồng lỗi HTTP thống nhất**:
  - Mọi lỗi trả về JSON dạng `{ "error": "<message>" }` qua `GlobalExceptionHandler` và `ApiException`.
  - `400 Bad Request`: Dữ liệu đầu vào thiếu, sai định dạng, sai kiểu hoặc ngoài miền hợp lệ.
  - `404 Not Found`: Không tìm thấy phiếu mượn (`loan`) hoặc thành viên (`member`).
  - `409 Conflict`: Vi phạm trạng thái phiếu hoặc quy tắc nghiệp vụ (quá hạn giữ sách, sai trạng thái, quá hạn > 5 ngày, vượt 2 lần gia hạn, vượt hạn mức 10 ngày, vượt 3 phiếu đang giữ).

## 4. Verification Checklist (Bắt buộc chạy sau mỗi bước)
1. **Backend compile & unit/integration tests**:
   ```powershell
   cd booknest-library/backend
   .\gradlew.bat test
   ```
   Yêu cầu: `BUILD SUCCESSFUL`, 0 test thất bại.
2. **Backend runtime với `init.sql` gốc**:
   - Nạp lại `database/init.sql`, khởi động `.\gradlew.bat bootRun`.
   - Gọi `GET http://localhost:8080/api/health` trả `{"ok":true,"today":"2026-12-22"}`.
   - Kiểm chứng cả ca thành công và ca lỗi bằng `curl.exe`.
3. **Frontend build & UI check**:
   ```powershell
   cd booknest-library/frontend
   npm run build
   ```
   Yêu cầu: Build thành công không lỗi; kiểm tra thao tác trực tiếp trên trình duyệt (`http://localhost:5173`), tải lại trang dữ liệu vẫn còn, không có lỗi đỏ trên Browser Console.
4. **Git hygiene**:
   - Commit theo từng bước hoàn chỉnh sau khi kiểm chứng xong.
   - Chạy `git diff --stat` trước khi commit để đảm bảo không sửa lan ra ngoài phạm vi.
