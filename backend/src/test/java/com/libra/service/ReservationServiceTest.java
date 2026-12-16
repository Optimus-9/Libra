package com.libra.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.libra.dto.IssueLoanRequest;
import com.libra.dto.LoanResponse;
import com.libra.dto.ReservationResponse;
import com.libra.exception.ConflictException;
import com.libra.exception.ForbiddenException;
import com.libra.model.Book;
import com.libra.model.Loan;
import com.libra.model.LoanStatus;
import com.libra.model.Reservation;
import com.libra.model.ReservationStatus;
import com.libra.model.Role;
import com.libra.model.ShelfLocation;
import com.libra.model.User;
import com.libra.repository.BookRepository;
import com.libra.repository.LoanRepository;
import com.libra.repository.ReservationRepository;
import com.libra.repository.UserRepository;
import com.mongodb.client.result.UpdateResult;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

class ReservationServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-16T10:00:00Z");
    private static final ZoneId KOLKATA = ZoneId.of("Asia/Kolkata");

    private BookRepository bookRepository;
    private UserRepository userRepository;
    private LoanRepository loanRepository;
    private ReservationRepository reservationRepository;
    private MongoTemplate mongoTemplate;
    private ReservationAllocationSupport allocationSupport;
    private LoanTransactionService loanTxService;
    private ReservationTransactionService resTxService;
    private ReservationQueryService queryService;
    private CirculationCoordinator coordinator;

    private User librarian;
    private User student1;
    private User student2;
    private User inactiveStudent;

    @BeforeEach
    void setUp() {
        bookRepository = mock(BookRepository.class);
        userRepository = mock(UserRepository.class);
        loanRepository = mock(LoanRepository.class);
        reservationRepository = mock(ReservationRepository.class);
        mongoTemplate = mock(MongoTemplate.class);
        Clock fixedClock = Clock.fixed(NOW, KOLKATA);
        FineCalculator fineCalculator = new FineCalculator(fixedClock);

        allocationSupport = new ReservationAllocationSupport(
                bookRepository,
                userRepository,
                loanRepository,
                reservationRepository,
                mongoTemplate,
                fixedClock);
        ReservationMapper mapper = new ReservationMapper(reservationRepository);
        loanTxService = new LoanTransactionService(
                bookRepository,
                userRepository,
                loanRepository,
                reservationRepository,
                allocationSupport,
                mongoTemplate,
                fineCalculator,
                new LoanMapper(fineCalculator),
                fixedClock);
        resTxService = new ReservationTransactionService(
                reservationRepository,
                bookRepository,
                userRepository,
                loanRepository,
                allocationSupport,
                mapper,
                fixedClock);
        coordinator = new CirculationCoordinator(loanTxService, resTxService, allocationSupport);
        queryService = new ReservationQueryService(
                reservationRepository, bookRepository, userRepository, mapper, coordinator);

        librarian = User.createLibrarian("lib-1", "lib@example.test", "Meera", "hash", "Central", NOW);
        student1 = User.createStudent("stu-1", "s1@example.test", "Ananya", "hash", "CS", "STU-01", List.of(), NOW);
        student2 = User.createStudent("stu-2", "s2@example.test", "Aarav", "hash", "CS", "STU-02", List.of(), NOW);
        inactiveStudent = new User(
                "stu-off", "off@example.test", "Off", "hash", Role.STUDENT, false, "CS", "STU-99", List.of(), 12, NOW);

        when(userRepository.findById("lib-1")).thenReturn(Optional.of(librarian));
        when(userRepository.findById("stu-1")).thenReturn(Optional.of(student1));
        when(userRepository.findById("stu-2")).thenReturn(Optional.of(student2));
        when(userRepository.findById("stu-off")).thenReturn(Optional.of(inactiveStudent));
    }

    @Test
    void enforcesEligibilityRulesAndComputesFifoWaitingPositions() {
        Book available = book("b-avail", 2, 1, false);
        Book unavailable = book("b-out", 1, 0, false);
        Book archived = book("b-arch", 1, 0, true);

        when(bookRepository.findById("b-avail")).thenReturn(Optional.of(available));
        when(bookRepository.findById("b-out")).thenReturn(Optional.of(unavailable));
        when(bookRepository.findById("b-arch")).thenReturn(Optional.of(archived));
        when(loanRepository.countByBookIdAndStatus("b-out", LoanStatus.ACTIVE)).thenReturn(1L);

        // Cannot reserve book with free copy
        ConflictException availErr = assertThrows(
                ConflictException.class, () -> coordinator.createReservation("stu-1", "b-avail"));
        assertEquals("RESERVATION_CONFLICT", availErr.getCode());

        // Cannot reserve archived book
        assertThrows(ConflictException.class, () -> coordinator.createReservation("stu-1", "b-arch"));

        // Cannot reserve if student already borrows that book
        when(loanRepository.existsByStudentIdAndBookIdAndStatus("stu-1", "b-out", LoanStatus.ACTIVE))
                .thenReturn(true);
        ConflictException borrowedErr = assertThrows(
                ConflictException.class, () -> coordinator.createReservation("stu-1", "b-out"));
        assertEquals("RESERVATION_CONFLICT", borrowedErr.getCode());

        // Cannot reserve duplicate active reservation
        when(loanRepository.existsByStudentIdAndBookIdAndStatus("stu-1", "b-out", LoanStatus.ACTIVE))
                .thenReturn(false);
        when(reservationRepository.existsByStudentIdAndBookIdAndStatusIn(
                eq("stu-1"), eq("b-out"), any())).thenReturn(true);
        ConflictException dupResErr = assertThrows(
                ConflictException.class, () -> coordinator.createReservation("stu-1", "b-out"));
        assertEquals("RESERVATION_CONFLICT", dupResErr.getCode());

        // Create FIFO entry successfully
        when(reservationRepository.existsByStudentIdAndBookIdAndStatusIn(
                eq("stu-1"), eq("b-out"), any())).thenReturn(false);
        Reservation existingFirst = new Reservation(
                "res-1", "stu-2", "b-out", ReservationStatus.WAITING, NOW.minusSeconds(120), null, NOW.minusSeconds(120));
        when(reservationRepository.save(any(Reservation.class))).thenAnswer(inv -> {
            Reservation created = inv.getArgument(0);
            when(reservationRepository.findByBookIdAndStatusOrderByCreatedAtAscIdAsc(
                    "b-out", ReservationStatus.WAITING))
                    .thenReturn(List.of(existingFirst, created));
            return created;
        });

        ReservationResponse response = coordinator.createReservation("stu-1", "b-out");
        assertEquals(ReservationStatus.WAITING, response.status());
        assertEquals(2, response.waitingPosition());
        assertNull(response.readyUntil());
    }

    @Test
    void allocatesReturnedCopyToFirstEligibleWaitingAndRestrictsHoldConsumptionToOwner() {
        Book checkedOutBook = book("b-1", 1, 0, false);
        Loan activeLoan = Loan.issue(
                "loan-1",
                "stu-2",
                "b-1",
                LocalDate.of(2026, 12, 10),
                LocalDate.of(2026, 12, 24),
                "lib-1",
                NOW.minusSeconds(86400 * 6));
        // Inactive user is ahead of student1 in FIFO -> must be skipped cleanly!
        Reservation inactiveWaiting = Reservation.createWaiting("res-off", "stu-off", "b-1", NOW.minusSeconds(300));
        Reservation student1Waiting = Reservation.createWaiting("res-stu1", "stu-1", "b-1", NOW.minusSeconds(200));

        when(loanRepository.findById("loan-1")).thenReturn(Optional.of(activeLoan));
        when(bookRepository.findById("b-1")).thenReturn(Optional.of(checkedOutBook));
        when(mongoTemplate.updateFirst(any(Query.class), any(Update.class), eq(Loan.class)))
                .thenReturn(UpdateResult.acknowledged(1L, 1L, null));
        when(mongoTemplate.updateFirst(any(Query.class), any(Update.class), eq(Reservation.class)))
                .thenReturn(UpdateResult.acknowledged(1L, 1L, null));
        when(reservationRepository.findByBookIdAndStatusOrderByCreatedAtAscIdAsc(
                "b-1", ReservationStatus.WAITING))
                .thenReturn(List.of(inactiveWaiting, student1Waiting));
        when(loanRepository.countByBookIdAndStatus("b-1", LoanStatus.ACTIVE)).thenReturn(0L);
        when(reservationRepository.countByBookIdAndStatus("b-1", ReservationStatus.READY))
                .thenReturn(1L);

        coordinator.returnBook("lib-1", "loan-1");

        // Returned copy went directly to student1Waiting -> READY for 48h, availableCopies stayed 0
        assertEquals(ReservationStatus.WAITING, inactiveWaiting.getStatus());
        assertEquals(ReservationStatus.READY, student1Waiting.getStatus());
        assertEquals(NOW.plus(Reservation.PICKUP_WINDOW), student1Waiting.getReadyUntil());
        verify(mongoTemplate, never()).updateFirst(any(Query.class), any(Update.class), eq(Book.class));

        // Non-owner student2 cannot take the held copy
        when(reservationRepository.findByStudentIdAndBookIdAndStatus("stu-2", "b-1", ReservationStatus.READY))
                .thenReturn(Optional.empty());
        ConflictException blockedOther = assertThrows(
                ConflictException.class,
                () -> coordinator.issueBook("lib-1", new IssueLoanRequest("stu-2", "b-1")));
        assertEquals("BOOK_UNAVAILABLE", blockedOther.getCode());

        // Ready owner student1 at loan limit 3 fails issuance WITHOUT consuming hold
        when(reservationRepository.findByStudentIdAndBookIdAndStatus("stu-1", "b-1", ReservationStatus.READY))
                .thenReturn(Optional.of(student1Waiting));
        when(loanRepository.countByStudentIdAndStatus("stu-1", LoanStatus.ACTIVE)).thenReturn(3L);
        ConflictException limitErr = assertThrows(
                ConflictException.class,
                () -> coordinator.issueBook("lib-1", new IssueLoanRequest("stu-1", "b-1")));
        assertEquals("LOAN_LIMIT_REACHED", limitErr.getCode());
        assertEquals(ReservationStatus.READY, student1Waiting.getStatus());

        // Eligible owner student1 issues book -> fulfills hold without touching free stock
        when(loanRepository.countByStudentIdAndStatus("stu-1", LoanStatus.ACTIVE)).thenReturn(0L);
        when(loanRepository.save(any(Loan.class))).thenAnswer(inv -> inv.getArgument(0));
        when(loanRepository.countByBookIdAndStatus("b-1", LoanStatus.ACTIVE)).thenReturn(1L);
        when(reservationRepository.countByBookIdAndStatus("b-1", ReservationStatus.READY)).thenReturn(0L);

        LoanResponse issued = coordinator.issueBook("lib-1", new IssueLoanRequest("stu-1", "b-1"));
        assertEquals(LoanStatus.ACTIVE, issued.status());
        assertEquals(ReservationStatus.FULFILLED, student1Waiting.getStatus());
    }

    @Test
    void handlesCancellationOwnershipExpiryAndReallocationToNextWaitingStudent() {
        Book book = book("b-1", 1, 0, false);
        Reservation expiredHold = new Reservation(
                "res-exp",
                "stu-1",
                "b-1",
                ReservationStatus.READY,
                NOW.minusSeconds(Reservation.PICKUP_WINDOW_HOURS * 3600 + 600),
                NOW.minusSeconds(60),
                NOW.minusSeconds(1000));
        Reservation nextWaiting = Reservation.createWaiting("res-2", "stu-2", "b-1", NOW.minusSeconds(300));

        // Non-owner cannot cancel
        when(reservationRepository.findById("res-exp")).thenReturn(Optional.of(expiredHold));
        assertThrows(
                ForbiddenException.class,
                () -> coordinator.cancelReservation("stu-2", "res-exp"));

        // Expiry cleanup transitions expiredHold -> EXPIRED and reallocates to nextWaiting -> READY (net stock delta 0)
        when(reservationRepository.findByStatus(ReservationStatus.READY))
                .thenReturn(List.of(expiredHold));
        when(bookRepository.findById("b-1")).thenReturn(Optional.of(book));
        when(reservationRepository.findByBookIdAndStatusOrderByCreatedAtAscIdAsc(
                "b-1", ReservationStatus.READY)).thenReturn(List.of(expiredHold));
        when(reservationRepository.findByBookIdAndStatusOrderByCreatedAtAscIdAsc(
                "b-1", ReservationStatus.WAITING)).thenReturn(List.of(nextWaiting));
        when(mongoTemplate.updateFirst(any(Query.class), any(Update.class), eq(Reservation.class)))
                .thenReturn(UpdateResult.acknowledged(1L, 1L, null));
        when(loanRepository.countByBookIdAndStatus("b-1", LoanStatus.ACTIVE)).thenReturn(0L);
        when(reservationRepository.countByBookIdAndStatus("b-1", ReservationStatus.READY)).thenReturn(1L);

        coordinator.reconcileExpiredReservationsIfAny();

        assertEquals(ReservationStatus.EXPIRED, expiredHold.getStatus());
        assertEquals(ReservationStatus.READY, nextWaiting.getStatus());
        assertEquals(NOW.plus(Reservation.PICKUP_WINDOW), nextWaiting.getReadyUntil());

        // Owner cancels READY when no other waiting student exists -> restores 1 free copy
        when(reservationRepository.findById("res-2")).thenReturn(Optional.of(nextWaiting));
        when(reservationRepository.findByStatus(ReservationStatus.READY)).thenReturn(List.of(nextWaiting));
        when(reservationRepository.findByBookIdAndStatusOrderByCreatedAtAscIdAsc(
                "b-1", ReservationStatus.WAITING)).thenReturn(List.of());
        when(reservationRepository.findByBookIdAndStatusOrderByCreatedAtAscIdAsc(
                "b-1", ReservationStatus.READY)).thenReturn(List.of());
        when(mongoTemplate.updateFirst(any(Query.class), any(Update.class), eq(Book.class)))
                .thenReturn(UpdateResult.acknowledged(1L, 1L, null));
        when(reservationRepository.countByBookIdAndStatus("b-1", ReservationStatus.READY)).thenReturn(0L);
        when(bookRepository.findById("b-1"))
                .thenReturn(Optional.of(book), Optional.of(book("b-1", 1, 1, false)));

        coordinator.cancelReservation("stu-2", "res-2");
        assertEquals(ReservationStatus.CANCELLED, nextWaiting.getStatus());
        verify(mongoTemplate).updateFirst(any(Query.class), any(Update.class), eq(Book.class));

        // Archiving rejected when active reservation remains
        Book cleanBook = book("b-clean", 1, 1, false);
        when(bookRepository.findById("b-clean")).thenReturn(Optional.of(cleanBook));
        when(loanRepository.countByBookIdAndStatus("b-clean", LoanStatus.ACTIVE)).thenReturn(0L);
        when(reservationRepository.countByBookIdAndStatusIn(eq("b-clean"), any())).thenReturn(1L);
        assertThrows(ConflictException.class, () -> coordinator.archiveBook("b-clean"));
    }

    @Test
    void serializesConcurrentReservationRequestsThroughCoordinatorLock() throws Exception {
        Book unavailable = book("b-conc", 1, 0, false);
        AtomicInteger activeFlag = new AtomicInteger(0);
        when(bookRepository.findById("b-conc")).thenReturn(Optional.of(unavailable));
        when(loanRepository.countByBookIdAndStatus("b-conc", LoanStatus.ACTIVE)).thenReturn(1L);
        when(reservationRepository.existsByStudentIdAndBookIdAndStatusIn(
                eq("stu-1"), eq("b-conc"), any()))
                .thenAnswer(inv -> activeFlag.get() > 0);
        when(reservationRepository.save(any(Reservation.class))).thenAnswer(inv -> {
            activeFlag.incrementAndGet();
            return inv.getArgument(0);
        });

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<String>> results = new ArrayList<>();

        for (int i = 0; i < 2; i++) {
            results.add(pool.submit(() -> {
                ready.countDown();
                start.await();
                try {
                    coordinator.createReservation("stu-1", "b-conc");
                    return "CREATED";
                } catch (ConflictException ex) {
                    return ex.getCode();
                }
            }));
        }

        ready.await();
        start.countDown();

        List<String> outcomes = new ArrayList<>();
        for (Future<String> future : results) {
            outcomes.add(future.get());
        }
        pool.shutdownNow();

        assertTrue(outcomes.contains("CREATED"));
        assertTrue(outcomes.contains("RESERVATION_CONFLICT"));
        assertEquals(1, activeFlag.get());
    }

    private static Book book(String id, int total, int available, boolean archived) {
        return new Book(
                id,
                "Test Title",
                "Test Author",
                null,
                "Computer Science",
                List.of("systems"),
                "Description for " + id,
                null,
                new ShelfLocation("1", "CS-01", "A"),
                total,
                available,
                archived,
                NOW,
                NOW);
    }
}
