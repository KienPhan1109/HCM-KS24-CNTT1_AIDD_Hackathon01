import { useEffect, useRef, useState } from "react";
import {
  createLoan,
  fetchBooks,
  fetchHealth,
  fetchLoanDetail,
  fetchLoans,
  fetchMemberReport,
  fetchMembers,
  pickupLoan,
  renewLoan,
  returnLoan,
} from "./api/loansApi";

const STATUS_LABELS = {
  RESERVED: "Đã đặt",
  BORROWED: "Đang mượn",
  RETURNED: "Đã trả",
  CANCELLED: "Đã huỷ",
};

const CONDITION_LABELS = {
  GOOD: "Bình thường (GOOD)",
  MINOR_DAMAGE: "Hỏng nhẹ (MINOR_DAMAGE – phí 20% giá sách)",
};

const money = (value) => `${Number(value || 0).toLocaleString("vi-VN")} VND`;

function firstDayOfMonth(isoDate) {
  if (!isoDate || !/^\d{4}-\d{2}-\d{2}$/.test(isoDate)) return "";
  return `${isoDate.slice(0, 8)}01`;
}

export default function App() {
  const [today, setToday] = useState("...");
  const [books, setBooks] = useState([]);
  const [members, setMembers] = useState([]);
  const [loans, setLoans] = useState([]);
  const [form, setForm] = useState({ memberId: "", bookId: "", borrowDate: "" });
  const [filters, setFilters] = useState({ status: "", keyword: "", memberId: "" });
  const [banner, setBanner] = useState(null);
  const [renewTarget, setRenewTarget] = useState(null);
  const [renewDays, setRenewDays] = useState("3");
  const [returnTarget, setReturnTarget] = useState(null);
  const [returnCondition, setReturnCondition] = useState("GOOD");
  const [historyDetail, setHistoryDetail] = useState(null);
  const [reportRange, setReportRange] = useState({ from: "", to: "" });
  const [reportData, setReportData] = useState(null);
  const latestRequestIdRef = useRef(0);

  async function refreshList(nextFilters = filters) {
    const requestId = ++latestRequestIdRef.current;
    try {
      const [healthData, loansData, membersData] = await Promise.all([
        fetchHealth(),
        fetchLoans(nextFilters),
        fetchMembers(),
      ]);
      if (requestId !== latestRequestIdRef.current) return;
      setToday(healthData.today);
      setLoans(loansData.loans);
      setMembers(membersData.members);
      setForm((prev) => ({
        memberId: prev.memberId || (membersData.members[0] ? String(membersData.members[0].id) : ""),
        bookId: prev.bookId,
        borrowDate: prev.borrowDate || healthData.today,
      }));
      setReportRange((prev) => ({
        from: prev.from || firstDayOfMonth(healthData.today),
        to: prev.to || healthData.today,
      }));
    } catch (err) {
      if (requestId !== latestRequestIdRef.current) return;
      setBanner({ type: "err", text: err.message });
    }
  }

  useEffect(() => {
    refreshList();
    fetchBooks()
      .then((data) => {
        setBooks(data.books);
        setForm((prev) => ({
          ...prev,
          bookId: prev.bookId || (data.books[0] ? String(data.books[0].id) : ""),
        }));
      })
      .catch((err) => setBanner({ type: "err", text: err.message }));
  }, []);

  async function handleCreate(event) {
    event.preventDefault();
    try {
      const data = await createLoan({ ...form, memberId: Number(form.memberId), bookId: Number(form.bookId) });
      setBanner({ type: "ok", text: `Đã tạo phiếu mượn #${data.loan.id}, hạn trả ${data.loan.dueDate}` });
      setForm((prev) => ({
        memberId: members[0] ? String(members[0].id) : prev.memberId,
        bookId: books[0] ? String(books[0].id) : prev.bookId,
        borrowDate: today !== "..." ? today : prev.borrowDate,
      }));
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handlePickup(loanId) {
    try {
      const data = await pickupLoan(loanId);
      setBanner({ type: "ok", text: `Đã nhận sách cho phiếu #${data.loan.id} (hạn trả ${data.loan.dueDate})` });
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleRenewSubmit(event) {
    event.preventDefault();
    if (!renewTarget) return;
    const parsedDays = Number(renewDays);
    try {
      const data = await renewLoan(renewTarget.id, parsedDays);
      setBanner({
        type: "ok",
        text: `Đã gia hạn phiếu #${data.loan.id}: hạn mới ${data.loan.dueDate}, phạt lần này ${money(data.fine)}`,
      });
      setRenewTarget(null);
      setHistoryDetail({ loan: data.loan, history: data.history });
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleReturnSubmit(event) {
    event.preventDefault();
    if (!returnTarget) return;
    try {
      const data = await returnLoan(returnTarget.id, returnCondition);
      const loan = data.loan;
      const pointSign = loan.pointsChange > 0 ? `+${loan.pointsChange}` : `${loan.pointsChange}`;
      setBanner({
        type: "ok",
        text: `Đã trả phiếu #${loan.id} (${loan.returnCondition}): phạt trễ ${money(loan.lateFine)}, phí hỏng ${money(loan.damageFee)}, điểm ${pointSign} (còn ${loan.member?.points} điểm)`,
      });
      setReturnTarget(null);
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleViewHistory(loanId) {
    try {
      const data = await fetchLoanDetail(loanId);
      setHistoryDetail(data);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleLoadReport(event) {
    event.preventDefault();
    try {
      const data = await fetchMemberReport(reportRange.from, reportRange.to);
      setReportData(data);
      setBanner(null);
    } catch (err) {
      setReportData(null);
      setBanner({ type: "err", text: err.message });
    }
  }

  function changeFilter(field, value) {
    const next = { ...filters, [field]: value };
    setFilters(next);
    refreshList(next);
  }

  return (
    <div>
      <h1>BookNest</h1>
      <div className="meta">Quản lý mượn sách thư viện · Ngày hệ thống: {today}</div>

      {banner && <div className={`banner ${banner.type}`}>{banner.text}</div>}

      <div className="card">
        <h3>Tạo phiếu mượn (đặt giữ sách)</h3>
        <form className="form-grid" onSubmit={handleCreate}>
          <select value={form.memberId} onChange={(e) => setForm({ ...form, memberId: e.target.value })}>
            {members.map((member) => (
              <option key={member.id} value={member.id}>
                {member.fullName} ({member.points} điểm)
              </option>
            ))}
          </select>
          <select value={form.bookId} onChange={(e) => setForm({ ...form, bookId: e.target.value })}>
            {books.map((book) => (
              <option key={book.id} value={book.id}>
                {book.title}
              </option>
            ))}
          </select>
          <label>
            Ngày hẹn lấy <input type="date" value={form.borrowDate} onChange={(e) => setForm({ ...form, borrowDate: e.target.value })} />
          </label>
          <button type="submit">Tạo phiếu</button>
        </form>
      </div>

      <div className="card">
        <div className="filter-row">
          <select value={filters.status} onChange={(e) => changeFilter("status", e.target.value)}>
            <option value="">Tất cả trạng thái</option>
            {Object.entries(STATUS_LABELS).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
          <select value={filters.memberId} onChange={(e) => changeFilter("memberId", e.target.value)}>
            <option value="">Tất cả thành viên</option>
            {members.map((member) => (
              <option key={member.id} value={member.id}>
                #{member.id} - {member.fullName}
              </option>
            ))}
          </select>
          <input
            placeholder="Tìm theo tên sách"
            value={filters.keyword}
            onChange={(e) => changeFilter("keyword", e.target.value)}
          />
        </div>
        <table>
          <thead>
            <tr>
              <th>ID</th><th>Sách</th><th>Thành viên</th><th>Ngày mượn</th><th>Hạn trả</th><th>Gia hạn</th><th>Phạt</th><th>Trạng thái</th><th>Thao tác</th>
            </tr>
          </thead>
          <tbody>
            {loans.map((loan) => (
              <tr key={loan.id}>
                <td>{loan.id}</td>
                <td>{loan.book?.title}</td>
                <td>{loan.member?.fullName}</td>
                <td>{loan.borrowDate}</td>
                <td>{loan.dueDate}</td>
                <td>{loan.renewalCount} lần ({loan.renewedDays} ngày)</td>
                <td>
                  {money(loan.renewalFine + loan.lateFine)}
                  {loan.damageFee > 0 && <div className="muted">Phí hỏng: {money(loan.damageFee)}</div>}
                </td>
                <td>{STATUS_LABELS[loan.status] || loan.status}</td>
                <td className="actions-cell">
                  {loan.status === "RESERVED" && (
                    <button type="button" className="small" onClick={() => handlePickup(loan.id)}>Nhận sách</button>
                  )}
                  {loan.status === "BORROWED" && (
                    <>
                      <button
                        type="button"
                        className="small"
                        onClick={() => {
                          setReturnTarget(null);
                          setRenewTarget(loan);
                          setRenewDays("3");
                        }}
                      >
                        Gia hạn
                      </button>
                      <button
                        type="button"
                        className="small warn"
                        onClick={() => {
                          setRenewTarget(null);
                          setReturnTarget(loan);
                          setReturnCondition("GOOD");
                        }}
                      >
                        Trả sách
                      </button>
                    </>
                  )}
                  <button
                    type="button"
                    className="small secondary"
                    onClick={() => handleViewHistory(loan.id)}
                  >
                    Lịch sử
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>

        {renewTarget && (
          <div className="inline-panel">
            <h4>Gia hạn phiếu #{renewTarget.id} – {renewTarget.book?.title} (hạn hiện tại: {renewTarget.dueDate})</h4>
            <form className="inline-row" onSubmit={handleRenewSubmit}>
              <label>
                Số ngày thêm (1–7):{" "}
                <input
                  type="number"
                  min="1"
                  max="7"
                  value={renewDays}
                  onChange={(e) => setRenewDays(e.target.value)}
                />
              </label>
              <button type="submit" className="small">Xác nhận gia hạn</button>
              <button type="button" className="small secondary" onClick={() => setRenewTarget(null)}>Đóng</button>
            </form>
          </div>
        )}

        {returnTarget && (
          <div className="inline-panel">
            <h4>Trả sách phiếu #{returnTarget.id} – {returnTarget.book?.title} (hạn trả: {returnTarget.dueDate})</h4>
            <form className="inline-row" onSubmit={handleReturnSubmit}>
              <label>
                Tình trạng sách:{" "}
                <select value={returnCondition} onChange={(e) => setReturnCondition(e.target.value)}>
                  {Object.entries(CONDITION_LABELS).map(([value, label]) => (
                    <option key={value} value={value}>{label}</option>
                  ))}
                </select>
              </label>
              <button type="submit" className="small warn">Xác nhận trả sách</button>
              <button type="button" className="small secondary" onClick={() => setReturnTarget(null)}>Đóng</button>
            </form>
          </div>
        )}

        {historyDetail && (
          <div className="inline-panel">
            <div className="inline-row" style={{ justifyContent: "space-between", marginBottom: 8 }}>
              <h4 style={{ margin: 0 }}>
                Lịch sử gia hạn phiếu #{historyDetail.loan.id} – {historyDetail.loan.book?.title}
              </h4>
              <button type="button" className="small secondary" onClick={() => setHistoryDetail(null)}>Đóng</button>
            </div>
            {historyDetail.history.length === 0 ? (
              <div className="muted">Chưa có bản ghi lịch sử gia hạn nào trong hệ thống cho phiếu này.</div>
            ) : (
              <table>
                <thead>
                  <tr>
                    <th>Lần</th><th>Hạn trả cũ</th><th>Hạn trả mới</th><th>Số ngày thêm</th><th>Phạt trễ</th><th>Ngày thực hiện</th>
                  </tr>
                </thead>
                <tbody>
                  {historyDetail.history.map((item, idx) => (
                    <tr key={item.id}>
                      <td>{idx + 1}</td>
                      <td>{item.oldDueDate}</td>
                      <td>{item.newDueDate}</td>
                      <td>{item.extraDays}</td>
                      <td>{money(item.fine)}</td>
                      <td>{item.createdAt}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </div>
        )}
      </div>

      <div className="card">
        <h3>Báo cáo theo thành viên</h3>
        <form className="inline-row" style={{ marginBottom: 12 }} onSubmit={handleLoadReport}>
          <label>
            Từ ngày{" "}
            <input
              type="date"
              value={reportRange.from}
              onChange={(e) => setReportRange({ ...reportRange, from: e.target.value })}
            />
          </label>
          <label>
            Đến ngày{" "}
            <input
              type="date"
              value={reportRange.to}
              onChange={(e) => setReportRange({ ...reportRange, to: e.target.value })}
            />
          </label>
          <button type="submit">Xem báo cáo</button>
        </form>
        {reportData && (
          reportData.items.length === 0 ? (
            <div className="muted">Không có phiếu đã trả trong khoảng {reportData.from} đến {reportData.to}.</div>
          ) : (
            <table>
              <thead>
                <tr>
                  <th>Mã TV</th><th>Thành viên</th><th>Số phiếu đã trả</th><th>Số phiếu trả trễ</th><th>Tổng phạt</th>
                </tr>
              </thead>
              <tbody>
                {reportData.items.map((row) => (
                  <tr key={row.memberId}>
                    <td>{row.memberId}</td>
                    <td>{row.memberName}</td>
                    <td>{row.returnedCount}</td>
                    <td>{row.lateCount}</td>
                    <td>{money(row.totalFine)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )
        )}
      </div>
    </div>
  );
}
