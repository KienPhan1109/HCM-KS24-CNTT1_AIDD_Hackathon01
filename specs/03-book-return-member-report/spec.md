# Đặc Tả 03 – Trả Sách, Điểm Thưởng, Sách Hỏng Nhẹ và Báo Cáo Thành Viên (Mục 4.3)

## 1. Mục Tiêu
Hoàn thiện luồng trả sách có tính phạt trễ (dùng chung công thức Mục 3), cập nhật điểm thưởng thành viên (không âm), áp dụng quy tắc tự quyết cho sách hỏng nhẹ (`MINOR_DAMAGE`), và cung cấp báo cáo tổng hợp theo thành viên trong một khoảng ngày.

---

## 2. Yêu Cầu Nghiệp Vụ & Hợp Đồng API

### 2.1. Trả sách
- **Endpoint**: `POST /api/loans/{id}/return`
- **Request Body** *(tùy chọn)*: `{ "condition": "GOOD" | "MINOR_DAMAGE" }`
- **Quy tắc**:
  1. `condition` không bắt buộc: nếu không gửi body, gửi `{}` hoặc `condition: null` → mặc định `"GOOD"`. Nếu có giá trị khác `"GOOD"` và `"MINOR_DAMAGE"` (hoặc không phải chuỗi, hoặc body không phải JSON object) → `400 Bad Request`.
  2. Phiếu không tồn tại → `404 Not Found`.
  3. Chỉ trả được phiếu ở trạng thái `BORROWED`; các trạng thái khác (`RESERVED`, `RETURNED`, `CANCELLED`) → `409 Conflict`.
  4. **Phạt trễ (`lateFine`)**: tính theo công thức dùng chung ở [specs/README.md](../README.md) với `lateDays = max(TODAY - dueDate, 0)`, có trần bằng `book.price`.
  5. **Điểm thưởng khi trả sách `GOOD`**:
     - `lateDays == 0` (trả đúng hạn hoặc trước hạn): `+10` điểm.
     - `1 <= lateDays <= 3`: `0` điểm (không cộng, không trừ).
     - `lateDays >= 4`: `-10` điểm.
  6. **Chặn sàn điểm thưởng `>= 0`**:
     - `newPoints = max(0, member.points + rawDelta)`
     - `pointsChange = newPoints - member.points` *(VD: điểm đang `8`, bị trừ `10` → còn `0`, `pointsChange = -8`)*.
  7. Lưu trong cùng `@Transactional`: cập nhật `member.points`, cập nhật phiếu (`status = RETURNED`, `lateFine`, `damageFee`, `pointsChange`, `returnCondition`, `returnedDate = TODAY`).
  8. Sau khi phiếu ở trạng thái `RETURNED`: mọi yêu cầu gọi `/renew` hoặc `/pickup` lên phiếu đó phải trả `409 Conflict`.
- **Phản hồi `200 OK`**: `{ "loan": { ... } }` (chứa đầy đủ `status`, `lateFine`, `damageFee`, `pointsChange`, `returnCondition`, `returnedDate` và điểm mới của `member`).

### 2.2. Báo cáo theo thành viên
- **Endpoint**: `GET /api/reports/members?from=YYYY-MM-DD&to=YYYY-MM-DD`
- **Quy tắc**:
  - Bắt buộc đủ cả `from` và `to`; định dạng chặt `YYYY-MM-DD` và phải là ngày lịch có thật (VD `2026-02-30` → `400 Bad Request`).
  - Nếu `from > to` → `400 Bad Request`.
  - Lọc các phiếu có `status == RETURNED` và `from <= returned_date <= to` (tính cả 2 đầu).
  - Gom theo thành viên; chỉ liệt kê thành viên có **ít nhất 1 phiếu đã trả** trong khoảng.
  - Mỗi dòng gồm: `memberId`, `memberName`, `returnedCount`, `lateCount` (`returned_date > due_date`), `totalFine = sum(renewalFine + lateFine)` (**không cộng `damageFee`**).
  - Sắp xếp tăng dần theo `memberId`. Không xếp hạng.
- **Phản hồi `200 OK`**: `{ "from": "...", "to": "...", "items": [ ... ] }`.

### 2.3. Yêu cầu giao diện React
- Thêm nút **Trả sách** trên dòng phiếu `BORROWED` với lựa chọn tình trạng (`GOOD` / `MINOR_DAMAGE`), hiển thị phạt trễ, phí hỏng nhẹ, điểm thay đổi và tự cập nhật lại điểm của thành viên.
- Thêm khu vực **Báo cáo theo thành viên** với 2 ô chọn ngày `from`/`to`, nút **Xem báo cáo** và bảng kết quả.

---

## 3. Bảng Trường Hợp Biên (Edge Cases)

| Trường hợp biên | Đầu vào / Kịch bản | Kết quả bắt buộc |
|---|---|---|
| Trả sách không gửi `condition` | `{}` hoặc bỏ trống body | Mặc định `condition = "GOOD"` |
| `condition` sai giá trị/kiểu | `"BROKEN"`, `"good"`, `""`, `123` | `400 Bad Request` |
| Trả trễ vượt giá sách | `#8` (trễ 22 ngày: `123.000 > 79.000`) | Chặn trần `lateFine = 79000` |
| Trả trễ `>= 4` ngày làm điểm âm | TV 5 có `8` điểm trả `#7` trễ 7 ngày | `member.points = 0`, `pointsChange = -8` |
| Gia hạn hoặc nhận sách sau `RETURNED` | `POST /renew` hoặc `/pickup` trên phiếu đã trả | `409 Conflict` |
| Báo cáo thiếu tham số / sai ngày / `from > to` | Thiếu `to`, `from=2026-02-30`, `from > to` | `400 Bad Request` |
| Biên khoảng ngày báo cáo | `returned_date == from` hoặc `== to` | Được tính vào báo cáo |
| Phí sách hỏng trong báo cáo | Phiếu `MINOR_DAMAGE` có `damageFee = 30000` | `totalFine` không cộng `damageFee` |
| Khoảng ngày không có phiếu trả | `from=2026-01-01&to=2026-01-10` | `200 OK`, `items: []` |

---

## 4. Quyết Định Nghiệp Vụ Tự Chọn – Trả Sách Bị Hỏng Nhẹ (`MINOR_DAMAGE`)

### Câu hỏi đặt ra
Khi thành viên trả sách với tình trạng bị hỏng nhẹ (`condition = "MINOR_DAMAGE"`), đề bài không quy định cụ thể:
1. Có thu phí bồi thường sách hỏng (`damageFee`) không? Nếu có thì mức phí là bao nhiêu?
2. Có ảnh hưởng đến điểm thưởng (`pointsChange`) của thành viên không?
3. Phí hỏng nhẹ có tính vào tổng phạt trong báo cáo thành viên không?

### Quyết định áp dụng
1. **Phí hỏng nhẹ (`damageFee`)**: Thu **20% giá sách** làm tròn xuống số nguyên VND bằng phép chia nguyên `damageFee = book.price / 5`, lưu vào cột `loans.damage_fee`.
2. **Ảnh hưởng điểm thưởng (`pointsChange`)**:
   - Trả **đúng hạn hoặc trước hạn** (`lateDays == 0`): **không được cộng 10 điểm** (`pointsChange = 0`).
   - Trả **trễ 1–3 ngày**: không cộng, không trừ (`pointsChange = 0`).
   - Trả **trễ từ 4 ngày trở lên**: vẫn áp dụng trừ tối đa `10` điểm (chặn sàn `0`: `pointsChange = max(0, oldPoints - 10) - oldPoints`).
3. **Báo cáo theo thành viên**: Tuân thủ đúng quy định mục 4.3 — `totalFine` chỉ gồm tổng `renewalFine + lateFine`, **không cộng `damageFee`**.

### Lý do lựa chọn
- Tận dụng trực tiếp cột `damage_fee INT NOT NULL DEFAULT 0` đã thiết kế sẵn trong bảng `loans`.
- Mức `20%` giá sách (chia nguyên VND) hợp lý cho chi phí phục hồi/đóng bìa sách hỏng nhẹ, đảm bảo luôn là số nguyên VND và không phụ thuộc dữ liệu mẫu.
- Công bằng về điểm thưởng: không thưởng `+10` điểm khi trả sách hư hại, nhưng vẫn giữ chế tài trừ điểm khi trả trễ nặng (`>= 4` ngày).

### Ca kiểm chứng cụ thể (dữ liệu `init.sql`, `TODAY = 2026-12-22`)
- **Đầu vào**: `POST /api/loans/10/return` với body `{"condition": "MINOR_DAMAGE"}` (phiếu `#10` `BORROWED`, sách `#3` giá `150.000` VND, `dueDate = 2026-12-26` chưa trễ, thành viên `#3` *Pham Bao Ngoc* đang có `5` điểm).
- **Kết quả kỳ vọng**:
  - HTTP `200 OK`, `status = "RETURNED"`, `returnCondition = "MINOR_DAMAGE"`, `returnedDate = "2026-12-22"`.
  - `lateFine = 0`, `damageFee = 30000` (`150000 / 5`), `pointsChange = 0`, `member.points = 5`.
  - Gọi `GET /api/reports/members?from=2026-12-22&to=2026-12-22` trả về thành viên `#3` với `returnedCount = 1`, `lateCount = 0`, `totalFine = 0` (không cộng `30000`).

---

## 5. Phạm Vi Không Làm (Out of Scope)
- Không xử lý tình trạng mất sách (`LOST`) hay hỏng nặng (`MAJOR_DAMAGE`).
- Không xuất báo cáo ra tệp CSV/PDF và không xếp hạng thành viên.
- Không hoàn tiền hay cho phép hoàn tác thao tác trả sách sau khi đã `RETURNED`.
