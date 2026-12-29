# PHIẾU NỘP BÀI – HACKATHON 01

- **Mã đề:** 04
- **Họ và tên:** Phan Trung Kiên
- **Lớp:** HCM-KS24-CNTT1
- **Link repository GitHub:** https://github.com/KienPhan1109/HCM-KS24-CNTT1_AIDD_Hackathon01
- **Hệ điều hành:** Windows
- **Phiên bản Java, Node.js:** Java 17 (Gradle toolchain Eclipse Adoptium 17; OpenJDK 21.0.10), Node.js v22.14.0 (npm 11.21.2)

---

## 1. Tài liệu chuẩn bị trước khi giao việc cho agent (mục 4.5)

Ghi đường dẫn các tệp quy ước dự án, đặc tả và kế hoạch trong repository (giảng viên chấm trực tiếp trên các tệp này). Ghi rõ tệp và mục chứa quyết định của bạn về trường hợp trả sách bị hỏng nhẹ (mục 4.3):

```text
1. Quy ước dự án cho agent (cụ thể, kiểm chứng được):
   - Đường dẫn: AGENTS.md
   - Nội dung: Tech stack, ranh giới tệp cấm sửa/cấm commit (sample-agent.diff, database/init.sql, .env, build/, .gradle/, node_modules/), chuẩn đặt tên tiếng Anh, kiến trúc phân lớp Backend, quy tắc không hardcode, hợp đồng lỗi HTTP 400/404/409 và checklist kiểm chứng sau mỗi bước.

2. Bộ đặc tả & kế hoạch theo từng việc chuẩn Spec-Driven Development (mỗi việc có 1 spec.md và 1 plan.md chia task kiểm chứng được):
   - Tổng quan & mục lục: specs/README.md (quy ước nền hệ thống & phạm vi không làm chung)
   - Việc 01 – Tìm sách, lọc theo thành viên & nhận sách (Mục 4.1):
     + Đặc tả (có bảng trường hợp biên & ngoài phạm vi): specs/01-search-filter-pickup/spec.md
     + Kế hoạch chia 3 task có cách kiểm chứng:          specs/01-search-filter-pickup/plan.md
   - Việc 02 – Gia hạn phiếu mượn & lịch sử (Mục 4.2):
     + Đặc tả (schema renewal_logs có FK, biên & loại trừ): specs/02-loan-renewal-history/spec.md
     + Kế hoạch chia 3 task có cách kiểm chứng:             specs/02-loan-renewal-history/plan.md
   - Việc 03 – Trả sách, điểm thưởng & báo cáo (Mục 4.3):
     + Đặc tả (có bảng trường hợp biên & ngoài phạm vi):    specs/03-book-return-member-report/spec.md
     + Kế hoạch chia 3 task có cách kiểm chứng:             specs/03-book-return-member-report/plan.md

3. Vị trí quyết định nghiệp vụ tự chọn cho trường hợp trả sách bị hỏng nhẹ (MINOR_DAMAGE – Mục 4.3):
   - Đường dẫn: specs/03-book-return-member-report/spec.md – Mục 4 ("Quyết Định Nghiệp Vụ Tự Chọn – Trả Sách Bị Hỏng Nhẹ (MINOR_DAMAGE)").
   - Tóm tắt quyết định: thu phí hỏng nhẹ damageFee = 20% giá sách (chia nguyên VND: book.price / 5);
     nếu trả đúng hạn thì không cộng 10 điểm (pointsChange = 0), nếu trả trễ >= 4 ngày vẫn trừ tối đa 10 điểm (điểm mới >= 0);
     tổng phạt trong báo cáo thành viên chỉ gồm renewalFine + lateFine, không cộng damageFee.
```

---

## 2. Bằng chứng chạy thật – mục 4.1 (Tìm sách, lọc theo thành viên, nhận sách)

Ghi đầu vào và kết quả chạy thật: ca thành công và ca lỗi (VD: tìm `harry`, tìm có khoảng trắng ở đầu, lọc thành viên kết hợp trạng thái, `memberId` sai, nhận sách chưa tới ngày, nhận sách hết hạn giữ, phiếu không tồn tại).

```shell
# 0. Kiểm tra /api/health, bảng renewal_logs tự sinh kèm khóa ngoại trên init.sql gốc và chức năng tạo phiếu có sẵn
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" "http://localhost:8080/api/health"
mysql -u root -p -e "USE booknest_db; SHOW CREATE TABLE renewal_logs\G"
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/loans" -H "Content-Type: application/json" -d '{\"memberId\":2,\"bookId\":1,\"borrowDate\":\"2026-12-23\"}'
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/loans" -H "Content-Type: application/json" -d '{\"memberId\":2,\"bookId\":3,\"borrowDate\":\"2026-12-23\"}'

# 1. Tìm kiếm không phân biệt hoa/thường: keyword=harry
(curl.exe -s "http://localhost:8080/api/loans?keyword=harry" | ConvertFrom-Json).loans | Select-Object id, @{n='title';e={$_.book.title}}, status | Format-Table -AutoSize

# 2. Tìm kiếm có khoảng trắng ở đầu: keyword="  Clean Code"
(curl.exe -s "http://localhost:8080/api/loans?keyword=%20%20Clean%20Code" | ConvertFrom-Json).loans | Select-Object id, @{n='title';e={$_.book.title}}, status | Format-Table -AutoSize

# 3. Từ khóa chỉ có khoảng trắng (coi như không tìm -> đủ 20 phiếu gốc)
"count=" + ((curl.exe -s "http://localhost:8080/api/loans?keyword=%20%20%20" | ConvertFrom-Json).loans.Count)

# 4. Lọc theo thành viên kết hợp trạng thái (và kết hợp cả 3 tiêu chí)
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" "http://localhost:8080/api/loans?memberId=1&status=RESERVED"
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" "http://localhost:8080/api/loans?memberId=1&status=BORROWED&keyword=win"

# 5. Lỗi memberId sai định dạng (-> 400) và thành viên không tồn tại (-> 404)
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" "http://localhost:8080/api/loans?memberId=abc"
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" "http://localhost:8080/api/loans?memberId=999"

# 6. Nhận sách thành công trong 3 ngày giữ sách (#1 ngày 12-22; #4 ngày 12-20, ngày thứ 3)
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/loans/1/pickup"
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/loans/4/pickup"

# 7. Lỗi nhận sách: chưa tới ngày (#2: 12-24), hết hạn giữ (#3: 12-18), sai trạng thái (#5: BORROWED), không tồn tại (#999)
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/loans/2/pickup"
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/loans/3/pickup"
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/loans/5/pickup"
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/loans/999/pickup"
```

```text
[0a. HEALTH]
{"ok":true,"today":"2026-12-22"}
HTTP_STATUS:200

[0b. SHOW CREATE TABLE renewal_logs]
CREATE TABLE `renewal_logs` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` date NOT NULL,
  `extra_days` int NOT NULL,
  `fine` int NOT NULL,
  `loan_id` bigint NOT NULL,
  `new_due_date` date NOT NULL,
  `old_due_date` date NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_renewal_logs_loan_id` (`loan_id`),
  CONSTRAINT `fk_renewal_logs_loan` FOREIGN KEY (`loan_id`) REFERENCES `loans` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci

[0c. Tạo phiếu thành công cho TV 2 (đang giữ 2 phiếu) -> 201 Created, sau đó vượt 3 phiếu -> 409 Conflict]
{"loan":{"id":21,"book":{"id":1,"title":"The Alchemist","author":"Paulo Coelho","price":79000,"dailyFine":3000},"member":{"id":2,"fullName":"Le Minh Khoa","points":15},"borrowDate":"2026-12-23","dueDate":"2027-01-06","status":"RESERVED","renewalCount":0,"renewedDays":0,"renewalFine":0,"lateFine":0,"damageFee":0,"pointsChange":0,"returnCondition":null,"returnedDate":null}}
HTTP_STATUS:201
{"error":"A member holds at most 3 loans (RESERVED or BORROWED)"}
HTTP_STATUS:409

[1. keyword=harry]
id title                                    status
-- -----                                    ------
 1 Harry Potter and the Chamber of Secrets  RESERVED
 6 Harry Potter and the Prisoner of Azkaban BORROWED
10 Harry Potter and the Chamber of Secrets  BORROWED
13 Harry Potter and the Chamber of Secrets  RETURNED
14 Harry Potter and the Prisoner of Azkaban RETURNED
20 Harry Potter and the Prisoner of Azkaban BORROWED

[2. keyword=%20%20Clean%20Code]
id title      status
-- -----      ------
 2 Clean Code RESERVED
 9 Clean Code BORROWED
15 Clean Code RETURNED

[3. keyword=%20%20%20]
count=20

[4a. memberId=1&status=RESERVED]
{"loans":[{"id":1,"book":{"id":3,"title":"Harry Potter and the Chamber of Secrets","author":"J.K. Rowling","price":150000,"dailyFine":5000},"member":{"id":1,"fullName":"Nguyen Thu Trang","points":40},"borrowDate":"2026-12-22","dueDate":"2027-01-05","status":"RESERVED","renewalCount":0,"renewedDays":0,"renewalFine":0,"lateFine":0,"damageFee":0,"pointsChange":0,"returnCondition":null,"returnedDate":null},{"id":19,"book":{"id":6,"title":"The Little Prince","author":"Antoine de Saint-Exupery","price":45000,"dailyFine":3000},"member":{"id":1,"fullName":"Nguyen Thu Trang","points":40},"borrowDate":"2026-12-27","dueDate":"2027-01-10","status":"RESERVED","renewalCount":0,"renewedDays":0,"renewalFine":0,"lateFine":0,"damageFee":0,"pointsChange":0,"returnCondition":null,"returnedDate":null}]}
HTTP_STATUS:200

[4b. memberId=1&status=BORROWED&keyword=win]
{"loans":[{"id":5,"book":{"id":2,"title":"How to Win Friends and Influence People","author":"Dale Carnegie","price":86000,"dailyFine":3000},"member":{"id":1,"fullName":"Nguyen Thu Trang","points":40},"borrowDate":"2026-12-10","dueDate":"2026-12-24","status":"BORROWED","renewalCount":0,"renewedDays":0,"renewalFine":0,"lateFine":0,"damageFee":0,"pointsChange":0,"returnCondition":null,"returnedDate":null}]}
HTTP_STATUS:200

[5a. memberId=abc]
{"error":"memberId must be a positive integer"}
HTTP_STATUS:400

[5b. memberId=999]
{"error":"Member not found"}
HTTP_STATUS:404

[6a. POST /api/loans/1/pickup]
{"loan":{"id":1,"book":{"id":3,"title":"Harry Potter and the Chamber of Secrets","author":"J.K. Rowling","price":150000,"dailyFine":5000},"member":{"id":1,"fullName":"Nguyen Thu Trang","points":40},"borrowDate":"2026-12-22","dueDate":"2027-01-05","status":"BORROWED","renewalCount":0,"renewedDays":0,"renewalFine":0,"lateFine":0,"damageFee":0,"pointsChange":0,"returnCondition":null,"returnedDate":null}}
HTTP_STATUS:200

[6b. POST /api/loans/4/pickup]
{"loan":{"id":4,"book":{"id":4,"title":"Sapiens: A Brief History of Humankind","author":"Yuval Noah Harari","price":240000,"dailyFine":8000},"member":{"id":4,"fullName":"Tran Duc Huy","points":25},"borrowDate":"2026-12-20","dueDate":"2027-01-03","status":"BORROWED","renewalCount":0,"renewedDays":0,"renewalFine":0,"lateFine":0,"damageFee":0,"pointsChange":0,"returnCondition":null,"returnedDate":null}}
HTTP_STATUS:200

[7a. POST /api/loans/2/pickup (borrowDate=2026-12-24, chưa tới ngày)]
{"error":"Pick-up is only allowed from borrowDate to borrowDate + 2 days"}
HTTP_STATUS:409

[7b. POST /api/loans/3/pickup (borrowDate=2026-12-18, quá hạn giữ)]
{"error":"Pick-up is only allowed from borrowDate to borrowDate + 2 days"}
HTTP_STATUS:409

[7c. POST /api/loans/5/pickup (đang BORROWED)]
{"error":"Only RESERVED loans can be picked up"}
HTTP_STATUS:409

[7d. POST /api/loans/999/pickup]
{"error":"Loan not found"}
HTTP_STATUS:404
```

---

## 3. Bằng chứng chạy thật – mục 4.2 (Gia hạn và lịch sử)

Ghi các ca: gia hạn phiếu chưa quá hạn, phiếu quá hạn 1–3 ngày, quá hạn 4–5 ngày, quá hạn trên 5 ngày, vượt hạn mức 10 ngày của thành viên, gia hạn lần 3, `extraDays` sai, xem lịch sử.

```shell
# 1. Gia hạn phiếu chưa quá hạn (#5: due=2026-12-24) lần 1 (+3 ngày), lần 2 (+2 ngày), chặn lần 3 (+1 ngày)
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/loans/5/renew" -H "Content-Type: application/json" -d '{\"extraDays\":3}'
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/loans/5/renew" -H "Content-Type: application/json" -d '{\"extraDays\":2}'
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/loans/5/renew" -H "Content-Type: application/json" -d '{\"extraDays\":1}'

# 2. Gia hạn phiếu quá hạn 1-3 ngày (#6: due=2026-12-19, trễ 3 ngày, dailyFine=5000, +7 ngày)
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/loans/6/renew" -H "Content-Type: application/json" -d '{\"extraDays\":7}'

# 3. Quá hạn 4 ngày và 5 ngày (chạy HTTP MockMvc test qua Controller + Service + GlobalExceptionHandler mà không sửa init.sql / .env)
cd booknest-library/backend
.\gradlew.bat test --rerun-tasks

# 4. Quá hạn trên 5 ngày (#7: due=2026-12-15, trễ 7 ngày -> 409) & đã gia hạn 2 lần (#9 -> 409)
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/loans/7/renew" -H "Content-Type: application/json" -d '{\"extraDays\":2}'
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/loans/9/renew" -H "Content-Type: application/json" -d '{\"extraDays\":1}'

# 5. Hạn mức 10 ngày của thành viên 3 (có #9 đang BORROWED đã gia hạn 7 ngày): +4 ngày -> 409; +3 ngày (=10) -> 200
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/loans/10/renew" -H "Content-Type: application/json" -d '{\"extraDays\":4}'
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/loans/10/renew" -H "Content-Type: application/json" -d '{\"extraDays\":3}'

# 6. extraDays sai (2.5, "3", 8 -> 400), sai trạng thái (#2 RESERVED -> 409), không tồn tại (#999 -> 404)
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/loans/11/renew" -H "Content-Type: application/json" -d '{\"extraDays\":2.5}'
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/loans/11/renew" -H "Content-Type: application/json" -d '{\"extraDays\":\"3\"}'
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/loans/11/renew" -H "Content-Type: application/json" -d '{\"extraDays\":8}'
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/loans/2/renew" -H "Content-Type: application/json" -d '{\"extraDays\":2}'
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/loans/999/renew" -H "Content-Type: application/json" -d '{\"extraDays\":2}'

# 7. Xem lịch sử gia hạn qua API và kiểm tra bảng renewal_logs trực tiếp trong MySQL
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" "http://localhost:8080/api/loans/5"
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" "http://localhost:8080/api/loans/6"
mysql -u root -p -e "USE booknest_db; SELECT * FROM renewal_logs;"
```

```text
[1a. Renew #5 lần 1 (+3 ngày, chưa quá hạn)]
{"fine":0,"loan":{"id":5,"book":{"id":2,"title":"How to Win Friends and Influence People","author":"Dale Carnegie","price":86000,"dailyFine":3000},"member":{"id":1,"fullName":"Nguyen Thu Trang","points":40},"borrowDate":"2026-12-10","dueDate":"2026-12-27","status":"BORROWED","renewalCount":1,"renewedDays":3,"renewalFine":0,"lateFine":0,"damageFee":0,"pointsChange":0,"returnCondition":null,"returnedDate":null},"history":[{"id":1,"loanId":5,"oldDueDate":"2026-12-24","newDueDate":"2026-12-27","extraDays":3,"fine":0,"createdAt":"2026-12-22"}]}
HTTP_STATUS:200

[1b. Renew #5 lần 2 (+2 ngày)]
{"fine":0,"loan":{"id":5,"book":{"id":2,"title":"How to Win Friends and Influence People","author":"Dale Carnegie","price":86000,"dailyFine":3000},"member":{"id":1,"fullName":"Nguyen Thu Trang","points":40},"borrowDate":"2026-12-10","dueDate":"2026-12-29","status":"BORROWED","renewalCount":2,"renewedDays":5,"renewalFine":0,"lateFine":0,"damageFee":0,"pointsChange":0,"returnCondition":null,"returnedDate":null},"history":[{"id":1,"loanId":5,"oldDueDate":"2026-12-24","newDueDate":"2026-12-27","extraDays":3,"fine":0,"createdAt":"2026-12-22"},{"id":2,"loanId":5,"oldDueDate":"2026-12-27","newDueDate":"2026-12-29","extraDays":2,"fine":0,"createdAt":"2026-12-22"}]}
HTTP_STATUS:200

[1c. Renew #5 lần 3]
{"error":"Maximum renewal limit (2) reached"}
HTTP_STATUS:409

[2. Renew #6 quá hạn 3 ngày (12-19 -> 12-22, dailyFine=5000, +7 ngày)]
{"fine":15000,"loan":{"id":6,"book":{"id":7,"title":"Harry Potter and the Prisoner of Azkaban","author":"J.K. Rowling","price":160000,"dailyFine":5000},"member":{"id":2,"fullName":"Le Minh Khoa","points":15},"borrowDate":"2026-12-05","dueDate":"2026-12-29","status":"BORROWED","renewalCount":1,"renewedDays":7,"renewalFine":15000,"lateFine":0,"damageFee":0,"pointsChange":0,"returnCondition":null,"returnedDate":null},"history":[{"id":3,"loanId":6,"oldDueDate":"2026-12-19","newDueDate":"2026-12-29","extraDays":7,"fine":15000,"createdAt":"2026-12-22"}]}
HTTP_STATUS:200

[3. Kết quả thật .\gradlew.bat test --rerun-tasks (gồm HTTP MockMvc quá hạn 4 ngày: fine=25000, due=2026-12-27; quá hạn 5 ngày: fine=35000, due=2026-12-28)]
> Task :test
BUILD SUCCESSFUL in 16s

<testsuite name="com.booknest.controller.LoanControllerMockMvcTest" tests="4" skipped="0" failures="0" errors="0">
  <testcase name="renewHttp_rejectsStrictJsonErrorsAndNonObjectBody()" time="2.241"/>
  <testcase name="returnHttp_minorDamageCombinedWithSevereLateAppliesBothFeeAndPointsFloor()" time="0.064"/>
  <testcase name="renewHttp_overdueFourDaysComputesDoubleRateOnDay4()" time="0.034"/>
  <testcase name="renewHttp_overdueFiveDaysComputesDoubleRateOnDays4And5()" time="0.02"/>
</testsuite>
<testsuite name="com.booknest.service.LoanServiceTest" tests="8" skipped="0" failures="0" errors="0">
  <testcase name="renewLoan_allowsExactTenDayQuotaAndBlocksElevenDaysOrNonBorrowed()" time="0.008"/>
  <testcase name="memberReport_excludesDamageFeeAndValidatesDateRange()" time="0.006"/>
  <testcase name="calculateLateFine_appliesSingleDoubleRatesAndPriceCap()" time="0.002"/>
  <testcase name="returnLoan_handlesPointsFloorPriceCapAndMinorDamageRule()" time="0.005"/>
  <testcase name="renewLoan_overdueFourAndFiveDaysComputesDoubleRateAndLogsOriginalOldDueDate()" time="0.007"/>
  <testcase name="listLoans_rejectsInvalidOrUnknownMemberId()" time="0.003"/>
  <testcase name="pickUpLoan_enforcesThreeDayHoldWindowAndPreservesDates()" time="0.004"/>
  <testcase name="listLoans_trimsKeywordCaseInsensitiveAndCombinesMemberAndStatus()" time="0.003"/>
</testsuite>

[4a. Renew #7 quá hạn 7 ngày (>5)]
{"error":"Loan is more than 5 days overdue; return the book instead"}
HTTP_STATUS:409

[4b. Renew #9 đã gia hạn 2 lần]
{"error":"Maximum renewal limit (2) reached"}
HTTP_STATUS:409

[5a. Renew #10 (+4 ngày -> tổng 7+4=11 > 10)]
{"error":"Member renewal quota (10 days on BORROWED loans) exceeded"}
HTTP_STATUS:409

[5b. Renew #10 (+3 ngày -> tổng 7+3=10 hợp lệ)]
{"fine":0,"loan":{"id":10,"book":{"id":3,"title":"Harry Potter and the Chamber of Secrets","author":"J.K. Rowling","price":150000,"dailyFine":5000},"member":{"id":3,"fullName":"Pham Bao Ngoc","points":5},"borrowDate":"2026-12-12","dueDate":"2026-12-29","status":"BORROWED","renewalCount":1,"renewedDays":3,"renewalFine":0,"lateFine":0,"damageFee":0,"pointsChange":0,"returnCondition":null,"returnedDate":null},"history":[{"id":4,"loanId":10,"oldDueDate":"2026-12-26","newDueDate":"2026-12-29","extraDays":3,"fine":0,"createdAt":"2026-12-22"}]}
HTTP_STATUS:200

[6a. extraDays=2.5 / "3" / 8]
{"error":"extraDays must be a whole number from 1 to 7"}
HTTP_STATUS:400
{"error":"extraDays must be a whole number from 1 to 7"}
HTTP_STATUS:400
{"error":"extraDays must be a whole number from 1 to 7"}
HTTP_STATUS:400

[6b. Renew #2 (RESERVED)]
{"error":"Only BORROWED loans can be renewed"}
HTTP_STATUS:409

[6c. Renew #999]
{"error":"Loan not found"}
HTTP_STATUS:404

[7a. GET /api/loans/5]
{"loan":{"id":5,"book":{"id":2,"title":"How to Win Friends and Influence People","author":"Dale Carnegie","price":86000,"dailyFine":3000},"member":{"id":1,"fullName":"Nguyen Thu Trang","points":40},"borrowDate":"2026-12-10","dueDate":"2026-12-29","status":"BORROWED","renewalCount":2,"renewedDays":5,"renewalFine":0,"lateFine":0,"damageFee":0,"pointsChange":0,"returnCondition":null,"returnedDate":null},"history":[{"id":1,"loanId":5,"oldDueDate":"2026-12-24","newDueDate":"2026-12-27","extraDays":3,"fine":0,"createdAt":"2026-12-22"},{"id":2,"loanId":5,"oldDueDate":"2026-12-27","newDueDate":"2026-12-29","extraDays":2,"fine":0,"createdAt":"2026-12-22"}]}
HTTP_STATUS:200

[7b. GET /api/loans/6]
{"loan":{"id":6,"book":{"id":7,"title":"Harry Potter and the Prisoner of Azkaban","author":"J.K. Rowling","price":160000,"dailyFine":5000},"member":{"id":2,"fullName":"Le Minh Khoa","points":15},"borrowDate":"2026-12-05","dueDate":"2026-12-29","status":"BORROWED","renewalCount":1,"renewedDays":7,"renewalFine":15000,"lateFine":0,"damageFee":0,"pointsChange":0,"returnCondition":null,"returnedDate":null},"history":[{"id":3,"loanId":6,"oldDueDate":"2026-12-19","newDueDate":"2026-12-29","extraDays":7,"fine":15000,"createdAt":"2026-12-22"}]}
HTTP_STATUS:200

[7c. SELECT * FROM renewal_logs;]
id	created_at	extra_days	fine	loan_id	new_due_date	old_due_date
1	2026-12-22	3	0	5	2026-12-27	2026-12-24
2	2026-12-22	2	0	5	2026-12-29	2026-12-27
3	2026-12-22	7	15000	6	2026-12-29	2026-12-19
4	2026-12-22	3	0	10	2026-12-29	2026-12-26
```

---

## 4. Bằng chứng chạy thật – mục 4.3 (Trả sách và báo cáo)

Ghi các ca: trả đúng hạn (cộng điểm), trả trễ 1–3 ngày, trả trễ từ 4 ngày, phạt chạm trần giá sách, điểm về 0, `condition` sai, trả phiếu chưa nhận sách, trả sách hỏng nhẹ (theo quyết định của bạn), báo cáo một khoảng ngày, báo cáo sai tham số.

```shell
# Dừng Backend -> nạp lại database/init.sql gốc -> bật lại Backend để kiểm thử sạch mục 4.3

# 0. Kiểm tra chức năng có sẵn: chặn thành viên 1 tạo phiếu khi đang giữ đủ 3 phiếu (#1, #5, #19)
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/loans" -H "Content-Type: application/json" -d '{\"memberId\":1,\"bookId\":2,\"borrowDate\":\"2026-12-23\"}'

# 1. Trả đúng hạn (mặc định GOOD khi body rỗng): #5 (TV 1 có 40 điểm -> 50 điểm)
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/loans/5/return" -H "Content-Type: application/json" -d '{}'

# 2. Trả trễ 1-3 ngày: #6 (due=12-19, trễ 3 ngày, dailyFine=5000 -> phạt 15.000, điểm 0)
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/loans/6/return" -H "Content-Type: application/json" -d '{\"condition\":\"GOOD\"}'

# 3. Trả trễ >= 4 ngày + điểm chặn sàn 0: #7 (due=12-15, trễ 7 ngày -> phạt 33.000; TV 5 có 8 điểm -> 0, pointsChange=-8)
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/loans/7/return" -H "Content-Type: application/json" -d '{\"condition\":\"GOOD\"}'

# 4. Phạt chạm trần giá sách: #8 (due=11-30, trễ 22 ngày -> 123.000 > giá 79.000 -> phạt 79.000, pointsChange=-10)
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/loans/8/return" -H "Content-Type: application/json" -d '{\"condition\":\"GOOD\"}'

# 5. Trả sách hỏng nhẹ MINOR_DAMAGE theo quyết định ở specs/03-book-return-member-report/spec.md mục 4: #10 (giá 150.000, chưa trễ -> damageFee=30.000, pointsChange=0)
# (Ca kết hợp MINOR_DAMAGE + trễ 7 ngày cũng được kiểm chứng trong LoanControllerMockMvcTest: lateFine=33000, damageFee=9000, pointsChange=-8, points=0)
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/loans/10/return" -H "Content-Type: application/json" -d '{\"condition\":\"MINOR_DAMAGE\"}'

# 6. Sau khi RETURNED, chặn gia hạn và nhận sách trên phiếu #10 (-> 409)
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/loans/10/renew" -H "Content-Type: application/json" -d '{\"extraDays\":2}'
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/loans/10/pickup"

# 7. Lỗi condition sai (-> 400), trả phiếu chưa nhận (#1 RESERVED -> 409), không tồn tại (#999 -> 404)
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/loans/11/return" -H "Content-Type: application/json" -d '{\"condition\":\"BROKEN\"}'
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/loans/1/return" -H "Content-Type: application/json" -d '{\"condition\":\"GOOD\"}'
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/loans/999/return" -H "Content-Type: application/json" -d '{\"condition\":\"GOOD\"}'

# 8. Báo cáo theo thành viên: khoảng 2026-12-01..2026-12-21 và khoảng 2026-12-22..2026-12-22 (kiểm chứng không cộng damageFee)
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" "http://localhost:8080/api/reports/members?from=2026-12-01&to=2026-12-21"
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" "http://localhost:8080/api/reports/members?from=2026-12-22&to=2026-12-22"

# 9. Báo cáo sai tham số: ngày không có thật (2026-02-30), from > to, thiếu to (-> 400)
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" "http://localhost:8080/api/reports/members?from=2026-02-30&to=2026-12-21"
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" "http://localhost:8080/api/reports/members?from=2026-12-22&to=2026-12-01"
curl.exe -s -w "\nHTTP_STATUS:%{http_code}\n" "http://localhost:8080/api/reports/members?from=2026-12-01"
```

```text
[0. Giới hạn 3 phiếu đang giữ (TV 1)]
{"error":"A member holds at most 3 loans (RESERVED or BORROWED)"}
HTTP_STATUS:409

[1. Trả #5 đúng hạn (mặc định GOOD)]
{"loan":{"id":5,"book":{"id":2,"title":"How to Win Friends and Influence People","author":"Dale Carnegie","price":86000,"dailyFine":3000},"member":{"id":1,"fullName":"Nguyen Thu Trang","points":50},"borrowDate":"2026-12-10","dueDate":"2026-12-24","status":"RETURNED","renewalCount":0,"renewedDays":0,"renewalFine":0,"lateFine":0,"damageFee":0,"pointsChange":10,"returnCondition":"GOOD","returnedDate":"2026-12-22"}}
HTTP_STATUS:200

[2. Trả #6 trễ 3 ngày (GOOD)]
{"loan":{"id":6,"book":{"id":7,"title":"Harry Potter and the Prisoner of Azkaban","author":"J.K. Rowling","price":160000,"dailyFine":5000},"member":{"id":2,"fullName":"Le Minh Khoa","points":15},"borrowDate":"2026-12-05","dueDate":"2026-12-19","status":"RETURNED","renewalCount":0,"renewedDays":0,"renewalFine":0,"lateFine":15000,"damageFee":0,"pointsChange":0,"returnCondition":"GOOD","returnedDate":"2026-12-22"}}
HTTP_STATUS:200

[3. Trả #7 trễ 7 ngày (GOOD) – điểm TV 5 từ 8 về 0]
{"loan":{"id":7,"book":{"id":6,"title":"The Little Prince","author":"Antoine de Saint-Exupery","price":45000,"dailyFine":3000},"member":{"id":5,"fullName":"Vo Thanh Tam","points":0},"borrowDate":"2026-12-01","dueDate":"2026-12-15","status":"RETURNED","renewalCount":0,"renewedDays":0,"renewalFine":0,"lateFine":33000,"damageFee":0,"pointsChange":-8,"returnCondition":"GOOD","returnedDate":"2026-12-22"}}
HTTP_STATUS:200

[4. Trả #8 trễ 22 ngày (GOOD) – phạt chạm trần giá sách 79.000]
{"loan":{"id":8,"book":{"id":1,"title":"The Alchemist","author":"Paulo Coelho","price":79000,"dailyFine":3000},"member":{"id":4,"fullName":"Tran Duc Huy","points":15},"borrowDate":"2026-11-16","dueDate":"2026-11-30","status":"RETURNED","renewalCount":0,"renewedDays":0,"renewalFine":0,"lateFine":79000,"damageFee":0,"pointsChange":-10,"returnCondition":"GOOD","returnedDate":"2026-12-22"}}
HTTP_STATUS:200

[5. Trả #10 hỏng nhẹ (MINOR_DAMAGE) – phí hỏng 20% = 30.000, không cộng điểm]
{"loan":{"id":10,"book":{"id":3,"title":"Harry Potter and the Chamber of Secrets","author":"J.K. Rowling","price":150000,"dailyFine":5000},"member":{"id":3,"fullName":"Pham Bao Ngoc","points":5},"borrowDate":"2026-12-12","dueDate":"2026-12-26","status":"RETURNED","renewalCount":0,"renewedDays":0,"renewalFine":0,"lateFine":0,"damageFee":30000,"pointsChange":0,"returnCondition":"MINOR_DAMAGE","returnedDate":"2026-12-22"}}
HTTP_STATUS:200

[6a. Gia hạn #10 sau RETURNED]
{"error":"Only BORROWED loans can be renewed"}
HTTP_STATUS:409

[6b. Nhận sách #10 sau RETURNED]
{"error":"Only RESERVED loans can be picked up"}
HTTP_STATUS:409

[7a. condition=BROKEN]
{"error":"condition must be GOOD or MINOR_DAMAGE"}
HTTP_STATUS:400

[7b. Trả #1 (RESERVED)]
{"error":"Only BORROWED loans can be returned"}
HTTP_STATUS:409

[7c. Trả #999]
{"error":"Loan not found"}
HTTP_STATUS:404

[8a. Báo cáo 2026-12-01..2026-12-21]
{"to":"2026-12-21","from":"2026-12-01","items":[{"memberId":1,"memberName":"Nguyen Thu Trang","returnedCount":1,"lateCount":0,"totalFine":0},{"memberId":2,"memberName":"Le Minh Khoa","returnedCount":1,"lateCount":1,"totalFine":70000},{"memberId":3,"memberName":"Pham Bao Ngoc","returnedCount":1,"lateCount":1,"totalFine":56000},{"memberId":4,"memberName":"Tran Duc Huy","returnedCount":1,"lateCount":1,"totalFine":10000}]}
HTTP_STATUS:200

[8b. Báo cáo 2026-12-22..2026-12-22 (TV 3 có damageFee=30000 nhưng totalFine=0)]
{"to":"2026-12-22","from":"2026-12-22","items":[{"memberId":1,"memberName":"Nguyen Thu Trang","returnedCount":1,"lateCount":0,"totalFine":0},{"memberId":2,"memberName":"Le Minh Khoa","returnedCount":1,"lateCount":1,"totalFine":15000},{"memberId":3,"memberName":"Pham Bao Ngoc","returnedCount":1,"lateCount":0,"totalFine":0},{"memberId":4,"memberName":"Tran Duc Huy","returnedCount":1,"lateCount":1,"totalFine":79000},{"memberId":5,"memberName":"Vo Thanh Tam","returnedCount":1,"lateCount":1,"totalFine":33000}]}
HTTP_STATUS:200

[9a. Báo cáo from=2026-02-30]
{"error":"from is not a valid calendar date"}
HTTP_STATUS:400

[9b. Báo cáo from > to]
{"error":"from must be on or before to"}
HTTP_STATUS:400

[9c. Báo cáo thiếu to]
{"error":"to must be a valid YYYY-MM-DD date"}
HTTP_STATUS:400
```

---

## 5. Phản biện mã agent – mục 4.4 (`sample-agent.diff`)

| STT | Đoạn mã lỗi | Hậu quả khi chạy thật (ví dụ bằng dữ liệu mẫu) | Cách sửa đúng |
|---|---|---|---|
| 1 | `sample-agent.diff` dòng 281–287 (`LoanService.java` – hàm `renewLoan`): sau dòng 285 `Loan loan = findLoan(loanId);` đi thẳng sang tính `overdueDays` mà **thiếu hoàn toàn kiểm tra `loan.getStatus() != LoanStatus.BORROWED`**. | Phiếu không ở trạng thái `BORROWED` vẫn gia hạn được `200 OK` thay vì trả `409 Conflict`. Ví dụ trên dữ liệu mẫu (`TODAY = 2026-12-22`): gọi gia hạn `extraDays = 3` cho phiếu `#1` (`RESERVED`, hạn `2027-01-05`) hoặc phiếu `#12` (`CANCELLED`, hạn `2026-12-29`) đều thành công, cập nhật sai hạn trả và ghi bản ghi rác vào `renewal_logs` (trên bộ dữ liệu chấm khác, phiếu `RETURNED` quá hạn `<= 5` ngày cũng bị gia hạn lọt). | Ngay sau `Loan loan = findLoan(loanId);`, bổ sung:<br>`if (loan.getStatus() != LoanStatus.BORROWED) { throw new ApiException(HttpStatus.CONFLICT, "Only BORROWED loans can be renewed"); }` |
| 2 | `sample-agent.diff` dòng 298 (`LoanService.java` – hàm `renewLoan`): `if (usedDays + extraDays >= MEMBER_RENEWAL_DAY_QUOTA)` dùng sai toán tử `>=` thay vì `>`. | Chặn nhầm trường hợp tổng số ngày gia hạn **đúng bằng 10 ngày** (quy tắc mục 4.2 là "tổng không vượt quá 10 ngày"). Ví dụ trên dữ liệu mẫu: thành viên `#3` (*Pham Bao Ngoc*) có phiếu `#9` đang `BORROWED` đã gia hạn `7` ngày; khi gia hạn phiếu `#10` thêm `3` ngày (`7 + 3 = 10` – hợp lệ), hệ thống từ chối sai với `409 Conflict`. | Đổi toán tử `>=` thành `>`:<br>`if (usedDays + extraDays > MEMBER_RENEWAL_DAY_QUOTA) { throw new ApiException(HttpStatus.CONFLICT, "Member renewal quota (10 days on BORROWED loans) exceeded"); }` |
| 3 | `sample-agent.diff` dòng 305 & 313 (`LoanService.java` – hàm `renewLoan`): dòng 305 gọi `loan.setDueDate(newDueDate);` trước rồi dòng 313 mới gọi `log.setOldDueDate(loan.getDueDate());`. | Cột `old_due_date` trong bảng `renewal_logs` và phản hồi `history` bị ghi nhầm bằng chính `newDueDate`, làm mất hạn trả cũ. Ví dụ trên dữ liệu mẫu: gia hạn phiếu `#5` (hạn cũ `2026-12-24`) thêm `3` ngày thành `2026-12-27`, bản ghi lịch sử lưu sai `oldDueDate = "2026-12-27"` trùng với `newDueDate = "2026-12-27"` thay vì `"2026-12-24"`. | Dùng biến `oldDueDate` đã lưu ở dòng 287 trước khi cập nhật `loan`:<br>`log.setOldDueDate(oldDueDate);` |

---

## 6. Git, phạm vi sửa và build (mục 4.5)

Dán kết quả `git log --oneline`, `git diff --stat <commit đầu> HEAD`, `git status` và `npm run build` (trong `frontend/`). Ghi 1–2 câu nhận xét: có tệp nào bị sửa ngoài phạm vi không.

```text
--- git log --oneline (trước commit submission.md) ---
a5f8f3c feat(loans): implement book return, loyalty points, and member report
59f6d27 docs(spec): add spec and plan for book return and member report
4c7de94 feat(loans): implement renewal rules, late fine, and renewal history
1cea930 docs(spec): add spec and plan for loan renewal and history
547110b feat(loans): fix search, add member filter and pickup workflow
6a2d54c docs(spec): add spec and plan for search, filter and pickup
98f51fb docs: add AGENTS.md conventions, .gitignore, and specs index
23e2f22 chore: initialize unmodified starter-kit baseline

--- git diff --stat 23e2f22 HEAD (trước commit submission.md) ---
 .gitignore                                         |  20 ++
 AGENTS.md                                          |  61 ++++
 .../com/booknest/controller/LoanController.java    |  49 +++-
 .../com/booknest/controller/ReportController.java  |  25 ++
 .../java/com/booknest/dto/MemberReportItem.java    |  23 ++
 .../booknest/exception/GlobalExceptionHandler.java |   7 +
 .../main/java/com/booknest/model/RenewalLog.java   |  65 +++++
 .../com/booknest/repository/LoanRepository.java    |   6 +
 .../booknest/repository/RenewalLogRepository.java  |   9 +
 .../java/com/booknest/service/LoanService.java     | 217 ++++++++++++++-
 .../controller/LoanControllerMockMvcTest.java      | 191 +++++++++++++
 .../java/com/booknest/service/LoanServiceTest.java | 253 +++++++++++++++++
 booknest-library/frontend/src/App.jsx              | 309 ++++++++++++++++++++-
 booknest-library/frontend/src/api/loansApi.js      |  42 ++-
 booknest-library/frontend/src/styles.css           |  13 +
 specs/01-search-filter-pickup/plan.md              |  45 +++
 specs/01-search-filter-pickup/spec.md              |  62 +++++
 specs/02-loan-renewal-history/plan.md              |  44 +++
 specs/02-loan-renewal-history/spec.md              |  83 ++++++
 specs/03-book-return-member-report/plan.md         |  44 +++
 specs/03-book-return-member-report/spec.md         |  95 +++++++
 specs/README.md                                    |  41 +++
 22 files changed, 1684 insertions(+), 20 deletions(-)

--- npm run build (trong booknest-library/frontend/) ---
> booknest-frontend@1.0.0 build
> vite build

vite v5.4.21 building for production...
transforming...
✓ 32 modules transformed.
rendering chunks...
computing gzip size...
dist/index.html                   0.42 kB │ gzip:  0.29 kB
dist/assets/index-CzSsngZQ.css    1.37 kB │ gzip:  0.59 kB
dist/assets/index-BW7f9W90.js   153.25 kB │ gzip: 49.08 kB
✓ built in 494ms

--- git status (sau khi commit hoàn tất submission.md) ---
On branch main
nothing to commit, working tree clean

Nhận xét phạm vi sửa:
- Không có tệp nào bị sửa ngoài phạm vi: `sample-agent.diff`, `booknest-library/database/init.sql` và giá trị `BOOKNEST_TODAY=2026-12-22` được giữ nguyên 100%. (Lưu ý: `submission.md` được commit cuối cùng ngay sau lệnh `git diff --stat` ở trên.)
- Kho mã sạch hoàn toàn: không commit `.env`, `backend/build/`, `backend/.gradle/`, `frontend/node_modules/`, `frontend/dist/` hay tệp đề thi PDF.
```
