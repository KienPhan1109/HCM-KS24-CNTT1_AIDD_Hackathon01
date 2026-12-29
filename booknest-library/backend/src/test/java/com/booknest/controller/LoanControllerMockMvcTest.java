package com.booknest.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.booknest.exception.GlobalExceptionHandler;
import com.booknest.model.Book;
import com.booknest.model.Loan;
import com.booknest.model.LoanStatus;
import com.booknest.model.Member;
import com.booknest.model.RenewalLog;
import com.booknest.repository.BookRepository;
import com.booknest.repository.LoanRepository;
import com.booknest.repository.MemberRepository;
import com.booknest.repository.RenewalLogRepository;
import com.booknest.service.LoanService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
class LoanControllerMockMvcTest {
  @Mock private LoanRepository loanRepository;
  @Mock private BookRepository bookRepository;
  @Mock private MemberRepository memberRepository;
  @Mock private RenewalLogRepository renewalLogRepository;

  private MockMvc buildMockMvc(String today) {
    ObjectMapper mapper = new ObjectMapper();
    mapper.registerModule(new JavaTimeModule());
    mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    LoanService service = new LoanService(
        loanRepository, bookRepository, memberRepository, renewalLogRepository, today);
    return MockMvcBuilders.standaloneSetup(new LoanController(service), new ReportController(service))
        .setControllerAdvice(new GlobalExceptionHandler())
        .setMessageConverters(new MappingJackson2HttpMessageConverter(mapper))
        .build();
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

  private static Loan loan(long id, Book b, Member m, String borrowDate, String dueDate, LoanStatus status) {
    Loan l = new Loan();
    l.setId(id);
    l.setBook(b);
    l.setMember(m);
    l.setBorrowDate(LocalDate.parse(borrowDate));
    l.setDueDate(LocalDate.parse(dueDate));
    l.setStatus(status);
    return l;
  }

  @Test
  void renewHttp_overdueFourDaysComputesDoubleRateOnDay4() throws Exception {
    // Loan #6 due 2026-12-19, TODAY=2026-12-23 -> 4 days overdue
    // dailyFine=5000 -> 3*5000 + 1*10000 = 25000; newDueDate = 2026-12-23 + 4 = 2026-12-27
    MockMvc mvc = buildMockMvc("2026-12-23");
    Book hp = book(7, "Harry Potter and the Prisoner of Azkaban", 160000, 5000);
    Member m2 = member(2, "Le Minh Khoa", 15);
    Loan l6 = loan(6, hp, m2, "2026-12-05", "2026-12-19", LoanStatus.BORROWED);
    List<RenewalLog> logs = new ArrayList<>();

    when(loanRepository.findById(6L)).thenReturn(Optional.of(l6));
    when(loanRepository.findByMemberIdAndStatus(2L, LoanStatus.BORROWED)).thenReturn(List.of(l6));
    when(loanRepository.save(any(Loan.class))).thenAnswer(inv -> inv.getArgument(0));
    when(renewalLogRepository.save(any(RenewalLog.class))).thenAnswer(inv -> {
      RenewalLog log = inv.getArgument(0);
      log.setId(1L);
      logs.add(log);
      return log;
    });
    when(renewalLogRepository.findByLoanIdOrderByIdAsc(6L)).thenReturn(logs);

    mvc.perform(post("/api/loans/6/renew")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"extraDays\":4}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.fine").value(25000))
        .andExpect(jsonPath("$.loan.dueDate").value("2026-12-27"))
        .andExpect(jsonPath("$.loan.renewalFine").value(25000))
        .andExpect(jsonPath("$.history[0].oldDueDate").value("2026-12-19"))
        .andExpect(jsonPath("$.history[0].newDueDate").value("2026-12-27"))
        .andExpect(jsonPath("$.history[0].fine").value(25000));
  }

  @Test
  void renewHttp_overdueFiveDaysComputesDoubleRateOnDays4And5() throws Exception {
    // Loan #6 due 2026-12-19, TODAY=2026-12-24 -> 5 days overdue
    // dailyFine=5000 -> 3*5000 + 2*10000 = 35000; newDueDate = 2026-12-24 + 4 = 2026-12-28
    MockMvc mvc = buildMockMvc("2026-12-24");
    Book hp = book(7, "Harry Potter and the Prisoner of Azkaban", 160000, 5000);
    Member m2 = member(2, "Le Minh Khoa", 15);
    Loan l6 = loan(6, hp, m2, "2026-12-05", "2026-12-19", LoanStatus.BORROWED);
    List<RenewalLog> logs = new ArrayList<>();

    when(loanRepository.findById(6L)).thenReturn(Optional.of(l6));
    when(loanRepository.findByMemberIdAndStatus(2L, LoanStatus.BORROWED)).thenReturn(List.of(l6));
    when(loanRepository.save(any(Loan.class))).thenAnswer(inv -> inv.getArgument(0));
    when(renewalLogRepository.save(any(RenewalLog.class))).thenAnswer(inv -> {
      RenewalLog log = inv.getArgument(0);
      log.setId(1L);
      logs.add(log);
      return log;
    });
    when(renewalLogRepository.findByLoanIdOrderByIdAsc(6L)).thenReturn(logs);

    mvc.perform(post("/api/loans/6/renew")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"extraDays\":4}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.fine").value(35000))
        .andExpect(jsonPath("$.loan.dueDate").value("2026-12-28"))
        .andExpect(jsonPath("$.history[0].oldDueDate").value("2026-12-19"))
        .andExpect(jsonPath("$.history[0].newDueDate").value("2026-12-28"));
  }

  @Test
  void renewHttp_rejectsStrictJsonErrorsAndNonObjectBody() throws Exception {
    MockMvc mvc = buildMockMvc("2026-12-22");
    for (String payload : List.of("{\"extraDays\":2.5}", "{\"extraDays\":\"3\"}", "{\"extraDays\":0}", "{\"extraDays\":8}", "[]", "{}")) {
      mvc.perform(post("/api/loans/5/renew")
              .contentType(MediaType.APPLICATION_JSON)
              .content(payload))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.error").exists());
    }
  }

  @Test
  void returnHttp_minorDamageCombinedWithSevereLateAppliesBothFeeAndPointsFloor() throws Exception {
    // Loan #7 due 2026-12-15, TODAY=2026-12-22 -> 7 days late
    // Book price=45000, dailyFine=3000 -> lateFine=33000, damageFee=45000/5=9000
    // Member 5 has 8 points -> 8 - 10 -> floor 0, pointsChange = -8
    MockMvc mvc = buildMockMvc("2026-12-22");
    Book littlePrince = book(6, "The Little Prince", 45000, 3000);
    Member m5 = member(5, "Vo Thanh Tam", 8);
    Loan l7 = loan(7, littlePrince, m5, "2026-12-01", "2026-12-15", LoanStatus.BORROWED);

    when(loanRepository.findById(7L)).thenReturn(Optional.of(l7));
    when(loanRepository.save(any(Loan.class))).thenAnswer(inv -> inv.getArgument(0));
    when(memberRepository.save(any(Member.class))).thenAnswer(inv -> inv.getArgument(0));

    mvc.perform(post("/api/loans/7/return")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"condition\":\"MINOR_DAMAGE\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.loan.status").value("RETURNED"))
        .andExpect(jsonPath("$.loan.lateFine").value(33000))
        .andExpect(jsonPath("$.loan.damageFee").value(9000))
        .andExpect(jsonPath("$.loan.pointsChange").value(-8))
        .andExpect(jsonPath("$.loan.member.points").value(0))
        .andExpect(jsonPath("$.loan.returnCondition").value("MINOR_DAMAGE"));

    mvc.perform(post("/api/loans/7/return")
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"condition\":123}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").exists());
  }
}
