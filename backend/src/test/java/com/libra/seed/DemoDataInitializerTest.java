package com.libra.seed;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.libra.exception.ValidationException;
import com.libra.model.Book;
import com.libra.model.User;
import com.libra.repository.BookRepository;
import com.libra.repository.LoanRepository;
import com.libra.repository.ReservationRepository;
import com.libra.repository.UserRepository;
import com.libra.service.FineCalculator;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

class DemoDataInitializerTest {

    private static final Instant NOW = Instant.parse("2026-12-15T12:00:00Z");

    @Test
    void doesNothingWhenSeedDisabled() {
        UserRepository userRepo = mock(UserRepository.class);
        BookRepository bookRepo = mock(BookRepository.class);
        LoanRepository loanRepo = mock(LoanRepository.class);
        ReservationRepository reservationRepo = mock(ReservationRepository.class);
        Clock fixedClock = Clock.fixed(NOW, ZoneOffset.UTC);
        DemoDataInitializer initializer1 = new DemoDataInitializer(
                userRepo,
                bookRepo,
                loanRepo,
                reservationRepo,
                new BCryptPasswordEncoder(),
                new FineCalculator(fixedClock),
                fixedClock,
                false,
                "mongodb://unconfigured.invalid:27017/libra_db",
                "librarian@example.test",
                "",
                "student@example.test",
                "");

        initializer1.run(new DefaultApplicationArguments());

        verifyNoInteractions(userRepo, bookRepo, loanRepo);
    }

    @Test
    void failsVisiblyWhenSeedEnabledWithoutValidPasswordsOrUri() {
        UserRepository userRepo = mock(UserRepository.class);
        BookRepository bookRepo = mock(BookRepository.class);
        LoanRepository loanRepo = mock(LoanRepository.class);
        ReservationRepository reservationRepo = mock(ReservationRepository.class);
        Clock fixedClock = Clock.fixed(NOW, ZoneOffset.UTC);
        FineCalculator fineCalculator = new FineCalculator(fixedClock);

        DemoDataInitializer missingUri = new DemoDataInitializer(
                userRepo,
                bookRepo,
                loanRepo,
                reservationRepo,
                new BCryptPasswordEncoder(),
                fineCalculator,
                fixedClock,
                true,
                "mongodb://unconfigured.invalid:27017/libra_db",
                "librarian@example.test",
                "LibPass#2026",
                "student@example.test",
                "StuPass#2026");

        assertThrows(IllegalStateException.class, () -> missingUri.run(new DefaultApplicationArguments()));

        DemoDataInitializer weakPass = new DemoDataInitializer(
                userRepo,
                bookRepo,
                loanRepo,
                reservationRepo,
                new BCryptPasswordEncoder(),
                fineCalculator,
                fixedClock,
                true,
                "mongodb+srv://user:pass@libracluster.example.mongodb.net/libra_db",
                "librarian@example.test",
                "short",
                "student@example.test",
                "StuPass#2026");

        assertThrows(ValidationException.class, () -> weakPass.run(new DefaultApplicationArguments()));
    }

    @Test
    void insertsExpectedRecordsWhenAbsentAndSkipsExistingIdempotently() {
        UserRepository userRepo = mock(UserRepository.class);
        BookRepository bookRepo = mock(BookRepository.class);
        LoanRepository loanRepo = mock(LoanRepository.class);
        when(userRepo.existsById(any())).thenReturn(false);
        when(userRepo.existsByEmail(any())).thenReturn(false);
        when(userRepo.existsByStudentCode(any())).thenReturn(false);
        when(bookRepo.existsById(any())).thenReturn(false);
        when(bookRepo.existsByIsbn(any())).thenReturn(false);
        when(bookRepo.findAll()).thenReturn(List.of());
        when(loanRepo.existsById(any())).thenReturn(false);

        ReservationRepository reservationRepo = mock(ReservationRepository.class);
        Clock fixedClock = Clock.fixed(NOW, ZoneOffset.UTC);
        DemoDataInitializer initializer = new DemoDataInitializer(
                userRepo,
                bookRepo,
                loanRepo,
                reservationRepo,
                new BCryptPasswordEncoder(),
                new FineCalculator(fixedClock),
                fixedClock,
                true,
                "mongodb+srv://user:pass@libracluster.example.mongodb.net/libra_db",
                "librarian@example.test",
                "LibPass#2026",
                "student@example.test",
                "StuPass#2026");

        initializer.run(new DefaultApplicationArguments());

        // 1 librarian + 12 students = 13 users; 45 books
        verify(userRepo, times(13)).save(any(User.class));
        verify(bookRepo, times(45)).save(any(Book.class));
    }
}
