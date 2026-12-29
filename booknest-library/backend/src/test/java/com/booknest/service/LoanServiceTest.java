package com.booknest.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.booknest.dto.MemberReportItem;
import com.booknest.exception.ApiException;
import com.booknest.model.Book;
import com.booknest.model.Loan;
import com.booknest.model.LoanStatus;
import com.booknest.model.Member;
import com.booknest.model.RenewalLog;
import com.booknest.repository.BookRepository;
import com.booknest.repository.LoanRepository;
import com.booknest.repository.MemberRepository;
import com.booknest.repository.RenewalLogRepository;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class LoanServiceTest {
  @Mock private LoanRepository loanRepository;
  @Mock private BookRepository bookRepository;
  @Mock private MemberRepository memberRepository;
  @Mock private RenewalLogRepository renewalLogRepository;

  private LoanService loanService;

  @BeforeEach
  void setUp() {
    loanService = new LoanService(
        loanRepository, bookRepository, memberRepository, renewalLogRepository, "2026-12-22");
  }

  private static Book book(long id, String title, int price, int dailyFine) {
    Book b = new Book();
    b.setId(id);
    b.setTitle(title);
    b.setAuthor("Author");
    b.setPrice(price);
    b.setDailyFine(dailyFine);
    return b;
  }

  private static Member member(long id, String name, int points) {
    Member m = new Member();
    m.setId(id);
    m.setFullName(name);
    m.setPoints(points);
    return m;
  }

  private static Loan loan(long id, Book book, Member member, String borrowDate, String dueDate, LoanStatus status) {
    Loan l = new Loan();
    l.setId(id);
    l.setBook(book);
    l.setMember(member);
    l.setBorrowDate(LocalDate.parse(borrowDate));
    l.setDueDate(LocalDate.parse(dueDate));
    l.setStatus(status);
    return l;
  }

  @Test
  void calculateLateFine_appliesSingleDoubleRatesAndPriceCap() {
    assertEquals(0, LoanService.calculateLateFine(4000, 100000, 0));
    assertEquals(12000, LoanService.calculateLateFine(4000, 100000, 3));
    assertEquals(20000, LoanService.calculateLateFine(4000, 100000, 4));
    assertEquals(28000, LoanService.calculateLateFine(4000, 100000, 5));
    // 22 days late on dailyFine=3000 -> 3*3000 + 19*6000 = 123000, capped at 79000
    assertEquals(79000, LoanService.calculateLateFine(3000, 79000, 22));
  }

  @Test
  void listLoans_trimsKeywordCaseInsensitiveAndCombinesMemberAndStatus() {
    Book hp = book(3, "Harry Potter and the Chamber of Secrets", 150000, 5000);
    Book cc = book(5, "Clean Code", 320000, 10000);
    Member m1 = member(1, "Nguyen Thu Trang", 40);
    Member m2 = member(2, "Le Minh Khoa", 15);
    Loan l1 = loan(1, hp, m1, "2026-12-22", "2027-01-05", LoanStatus.RESERVED);
    Loan l2 = loan(2, cc, m2, "2026-12-24", "2027-01-07", LoanStatus.RESERVED);
    when(loanRepository.findAllByOrderByIdAsc()).thenReturn(List.of(l1, l2));
    when(memberRepository.existsById(1L)).thenReturn(true);

    assertEquals(1, loanService.listLoans("RESERVED", "  harry  ", "1").size());
    assertEquals(2, loanService.listLoans(null, "   ", null).size());
  }

  @Test
  void listLoans_rejectsInvalidOrUnknownMemberId() {
    ApiException bad = assertThrows(ApiException.class, () -> loanService.listLoans(null, null, "abc"));
    assertEquals(HttpStatus.BAD_REQUEST, bad.getStatus());

    when(memberRepository.existsById(999L)).thenReturn(false);
    ApiException missing = assertThrows(ApiException.class, () -> loanService.listLoans(null, null, "999"));
    assertEquals(HttpStatus.NOT_FOUND, missing.getStatus());
  }

  @Test
  void pickUpLoan_enforcesThreeDayHoldWindowAndPreservesDates() {
    Book b = book(1, "The Alchemist", 79000, 3000);
    Member m = member(1, "Member", 10);
    Loan okOnDay3 = loan(4, b, m, "2026-12-20", "2027-01-03", LoanStatus.RESERVED);
    when(loanRepository.findById(4L)).thenReturn(Optional.of(okOnDay3));
    when(loanRepository.save(any(Loan.class))).thenAnswer(inv -> inv.getArgument(0));

    Loan picked = loanService.pickUpLoan(4L);
    assertEquals(LoanStatus.BORROWED, picked.getStatus());
    assertEquals(LocalDate.parse("2026-12-20"), picked.getBorrowDate());
    assertEquals(LocalDate.parse("2027-01-03"), picked.getDueDate());

    Loan tooEarly = loan(2, b, m, "2026-12-24", "2027-01-07", LoanStatus.RESERVED);
    when(loanRepository.findById(2L)).thenReturn(Optional.of(tooEarly));
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> loanService.pickUpLoan(2L)).getStatus());

    Loan expired = loan(3, b, m, "2026-12-18", "2027-01-01", LoanStatus.RESERVED);
    when(loanRepository.findById(3L)).thenReturn(Optional.of(expired));
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> loanService.pickUpLoan(3L)).getStatus());
  }

  @Test
  void renewLoan_overdueFourAndFiveDaysComputesDoubleRateAndLogsOriginalOldDueDate() {
    Book b = book(4, "Sapiens", 240000, 8000);
    Member m = member(3, "Pham Bao Ngoc", 5);
    // Overdue 5 days on TODAY=2026-12-22 -> dueDate=2026-12-17
    Loan overdue5 = loan(30, b, m, "2026-12-03", "2026-12-17", LoanStatus.BORROWED);
    when(loanRepository.findById(30L)).thenReturn(Optional.of(overdue5));
    when(loanRepository.findByMemberIdAndStatus(3L, LoanStatus.BORROWED)).thenReturn(List.of(overdue5));
    when(loanRepository.save(any(Loan.class))).thenAnswer(inv -> inv.getArgument(0));
    List<RenewalLog> savedLogs = new ArrayList<>();
    when(renewalLogRepository.save(any(RenewalLog.class))).thenAnswer(inv -> {
      RenewalLog log = inv.getArgument(0);
      savedLogs.add(log);
      return log;
    });
    when(renewalLogRepository.findByLoanIdOrderByIdAsc(30L)).thenReturn(savedLogs);

    Map<String, Object> result = loanService.renewLoan(30L, 4);
    // 3*8000 + 2*16000 = 56000
    assertEquals(56000, result.get("fine"));
    Loan updated = (Loan) result.get("loan");
    assertEquals(LocalDate.parse("2026-12-26"), updated.getDueDate());
    assertEquals(1, updated.getRenewalCount());
    assertEquals(4, updated.getRenewedDays());
    assertEquals(56000, updated.getRenewalFine());

    ArgumentCaptor<RenewalLog> captor = ArgumentCaptor.forClass(RenewalLog.class);
    verify(renewalLogRepository).save(captor.capture());
    assertEquals(LocalDate.parse("2026-12-17"), captor.getValue().getOldDueDate());
    assertEquals(LocalDate.parse("2026-12-26"), captor.getValue().getNewDueDate());
    assertEquals(56000, captor.getValue().getFine());
  }

  @Test
  void renewLoan_allowsExactTenDayQuotaAndBlocksElevenDaysOrNonBorrowed() {
    Book b = book(3, "Harry Potter", 150000, 5000);
    Member m3 = member(3, "Pham Bao Ngoc", 5);
    Loan l9 = loan(9, b, m3, "2026-12-08", "2026-12-29", LoanStatus.BORROWED);
    l9.setRenewalCount(2);
    l9.setRenewedDays(7);
    Loan l10 = loan(10, b, m3, "2026-12-12", "2026-12-26", LoanStatus.BORROWED);

    when(loanRepository.findById(10L)).thenReturn(Optional.of(l10));
    when(loanRepository.findByMemberIdAndStatus(3L, LoanStatus.BORROWED)).thenReturn(List.of(l9, l10));
    when(loanRepository.save(any(Loan.class))).thenAnswer(inv -> inv.getArgument(0));
    when(renewalLogRepository.findByLoanIdOrderByIdAsc(10L)).thenReturn(List.of());

    // 7 + 4 = 11 > 10 -> 409
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> loanService.renewLoan(10L, 4)).getStatus());

    // 7 + 3 = 10 -> allowed
    Map<String, Object> ok = loanService.renewLoan(10L, 3);
    assertEquals(0, ok.get("fine"));
    assertEquals(LocalDate.parse("2026-12-29"), ((Loan) ok.get("loan")).getDueDate());

    // Non-BORROWED -> 409
    Loan reserved = loan(1, b, m3, "2026-12-22", "2027-01-05", LoanStatus.RESERVED);
    when(loanRepository.findById(1L)).thenReturn(Optional.of(reserved));
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> loanService.renewLoan(1L, 2)).getStatus());
  }

  @Test
  void returnLoan_handlesPointsFloorPriceCapAndMinorDamageRule() {
    Book cheap = book(6, "The Little Prince", 45000, 3000);
    Member m5 = member(5, "Vo Thanh Tam", 8);
    // Overdue 7 days -> 3*3000 + 4*6000 = 33000; points 8 - 10 -> floor 0 (pointsChange = -8)
    Loan l7 = loan(7, cheap, m5, "2026-12-01", "2026-12-15", LoanStatus.BORROWED);
    when(loanRepository.findById(7L)).thenReturn(Optional.of(l7));
    when(loanRepository.save(any(Loan.class))).thenAnswer(inv -> inv.getArgument(0));
    when(memberRepository.save(any(Member.class))).thenAnswer(inv -> inv.getArgument(0));

    Loan returned7 = loanService.returnLoan(7L, null);
    assertEquals(LoanStatus.RETURNED, returned7.getStatus());
    assertEquals(33000, returned7.getLateFine());
    assertEquals(0, returned7.getDamageFee());
    assertEquals(-8, returned7.getPointsChange());
    assertEquals(0, m5.getPoints());

    // MINOR_DAMAGE returned on time: damageFee = 150000 / 5 = 30000, pointsChange = 0
    Book hp = book(3, "Harry Potter", 150000, 5000);
    Member m3 = member(3, "Pham Bao Ngoc", 5);
    Loan l10 = loan(10, hp, m3, "2026-12-12", "2026-12-26", LoanStatus.BORROWED);
    when(loanRepository.findById(10L)).thenReturn(Optional.of(l10));

    Loan returned10 = loanService.returnLoan(10L, "MINOR_DAMAGE");
    assertEquals(0, returned10.getLateFine());
    assertEquals(30000, returned10.getDamageFee());
    assertEquals(0, returned10.getPointsChange());
    assertEquals(5, m3.getPoints());

    // Post-RETURNED renew & pickup must return 409
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> loanService.renewLoan(10L, 2)).getStatus());
    assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> loanService.pickUpLoan(10L)).getStatus());
  }

  @Test
  @SuppressWarnings("unchecked")
  void memberReport_excludesDamageFeeAndValidatesDateRange() {
    Book b = book(4, "Sapiens", 240000, 8000);
    Member m3 = member(3, "Pham Bao Ngoc", 5);
    Loan l17 = loan(17, b, m3, "2026-11-10", "2026-12-03", LoanStatus.RETURNED);
    l17.setRenewalFine(16000);
    l17.setLateFine(40000);
    l17.setDamageFee(48000);
    l17.setReturnedDate(LocalDate.parse("2026-12-07"));

    when(loanRepository.findByStatusAndReturnedDateBetweenOrderByIdAsc(
        LoanStatus.RETURNED, LocalDate.parse("2026-12-01"), LocalDate.parse("2026-12-21")))
        .thenReturn(List.of(l17));

    Map<String, Object> report = loanService.getMemberReport("2026-12-01", "2026-12-21");
    List<MemberReportItem> items = (List<MemberReportItem>) report.get("items");
    assertEquals(1, items.size());
    assertEquals(56000, items.get(0).getTotalFine());
    assertEquals(1, items.get(0).getLateCount());

    assertEquals(HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> loanService.getMemberReport("2026-12-22", "2026-12-01")).getStatus());
    assertEquals(HttpStatus.BAD_REQUEST,
        assertThrows(ApiException.class, () -> loanService.getMemberReport("2026-02-30", "2026-12-01")).getStatus());
  }
}
