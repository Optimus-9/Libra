package com.libra.seed;

import com.libra.model.Book;
import com.libra.model.Loan;
import com.libra.model.LoanStatus;
import com.libra.model.ReservationStatus;
import com.libra.model.ShelfLocation;
import com.libra.model.User;
import com.libra.repository.BookRepository;
import com.libra.repository.LoanRepository;
import com.libra.repository.ReservationRepository;
import com.libra.repository.UserRepository;
import com.libra.security.PasswordPolicy;
import com.libra.service.FineCalculator;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Idempotent demonstration data initializer gated by {@code libra.seed.enabled=true}.
 * Never overwrites existing accounts or passwords and never logs credentials.
 */
@Component
@Order(2)
public class DemoDataInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataInitializer.class);
    private static final String UNCONFIGURED_MARKER = "unconfigured.invalid";

    private final UserRepository userRepository;
    private final BookRepository bookRepository;
    private final LoanRepository loanRepository;
    private final ReservationRepository reservationRepository;
    private final PasswordEncoder passwordEncoder;
    private final FineCalculator fineCalculator;
    private final Clock clock;
    private final boolean seedEnabled;
    private final String mongoUri;
    private final String librarianEmail;
    private final String librarianPassword;
    private final String studentEmail;
    private final String studentPassword;
    private final SecureRandom secureRandom = new SecureRandom();

    public DemoDataInitializer(
            UserRepository userRepository,
            BookRepository bookRepository,
            LoanRepository loanRepository,
            ReservationRepository reservationRepository,
            PasswordEncoder passwordEncoder,
            FineCalculator fineCalculator,
            Clock clock,
            @Value("${libra.seed.enabled:false}") boolean seedEnabled,
            @Value("${spring.mongodb.uri:}") String mongoUri,
            @Value("${libra.seed.librarian-email:librarian@example.test}") String librarianEmail,
            @Value("${libra.seed.librarian-password:}") String librarianPassword,
            @Value("${libra.seed.student-email:student@example.test}") String studentEmail,
            @Value("${libra.seed.student-password:}") String studentPassword) {
        this.userRepository = userRepository;
        this.bookRepository = bookRepository;
        this.loanRepository = loanRepository;
        this.reservationRepository = reservationRepository;
        this.passwordEncoder = passwordEncoder;
        this.fineCalculator = fineCalculator;
        this.clock = clock;
        this.seedEnabled = seedEnabled;
        this.mongoUri = mongoUri;
        this.librarianEmail = librarianEmail;
        this.librarianPassword = librarianPassword;
        this.studentEmail = studentEmail;
        this.studentPassword = studentPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!seedEnabled) {
            return;
        }
        if (!StringUtils.hasText(mongoUri) || mongoUri.contains(UNCONFIGURED_MARKER)) {
            throw new IllegalStateException(
                    "Demo seeding requires MONGODB_URI to be configured.");
        }

        PasswordPolicy.validate(librarianPassword, "LIBRA_LIBRARIAN_PASSWORD");
        PasswordPolicy.validate(studentPassword, "LIBRA_STUDENT_PASSWORD");

        Instant now = Instant.now(clock);
        int insertedUsers = seedUsers(now);
        int insertedBooks = seedBooks(now);
        int insertedLoans = seedLoans(now);
        verifyInventoryInvariants();

        log.info(
                "Demo seed complete: inserted {} user(s), {} book(s), and {} loan(s); existing records preserved.",
                insertedUsers,
                insertedBooks,
                insertedLoans);
    }

    private int seedUsers(Instant now) {
        int inserted = 0;
        String normalizedLibEmail = User.normalizeEmail(librarianEmail);
        if (!userRepository.existsById("user-librarian-001")
                && !userRepository.existsByEmail(normalizedLibEmail)) {
            userRepository.save(User.createLibrarian(
                    "user-librarian-001",
                    normalizedLibEmail,
                    "Meera Nair",
                    passwordEncoder.encode(librarianPassword),
                    "Central Library",
                    now));
            inserted++;
        }

        String normalizedStuEmail = User.normalizeEmail(studentEmail);
        if (!userRepository.existsById("user-student-001")
                && !userRepository.existsByEmail(normalizedStuEmail)) {
            userRepository.save(User.createStudent(
                    "user-student-001",
                    normalizedStuEmail,
                    "Ananya Verma",
                    passwordEncoder.encode(studentPassword),
                    "Computer Science",
                    "STU-2026-001",
                    List.of("Programming", "Computer Science"),
                    now));
            inserted++;
        }

        List<StudentSeedSpec> syntheticStudents = List.of(
                new StudentSeedSpec("user-student-002", "aarav.sharma@student.libra.test", "Aarav Sharma", "Computer Science", "STU-2026-002", List.of("Programming", "Mathematics")),
                new StudentSeedSpec("user-student-003", "diya.kulkarni@student.libra.test", "Diya Kulkarni", "Information Technology", "STU-2026-003", List.of("Computer Science", "Science")),
                new StudentSeedSpec("user-student-004", "kabir.mehta@student.libra.test", "Kabir Mehta", "Mathematics", "STU-2026-004", List.of("Mathematics", "Science")),
                new StudentSeedSpec("user-student-005", "ishita.bose@student.libra.test", "Ishita Bose", "Literature", "STU-2026-005", List.of("Literature", "History")),
                new StudentSeedSpec("user-student-006", "rohan.desai@student.libra.test", "Rohan Desai", "Computer Science", "STU-2026-006", List.of("Programming", "Self-development")),
                new StudentSeedSpec("user-student-007", "tara.menon@student.libra.test", "Tara Menon", "Physics", "STU-2026-007", List.of("Science", "Mathematics")),
                new StudentSeedSpec("user-student-008", "vikram.joshi@student.libra.test", "Vikram Joshi", "History", "STU-2026-008", List.of("History", "Literature")),
                new StudentSeedSpec("user-student-009", "neha.patel@student.libra.test", "Neha Patel", "Electronics", "STU-2026-009", List.of("Computer Science", "Programming")),
                new StudentSeedSpec("user-student-010", "siddharth.rao@student.libra.test", "Siddharth Rao", "Computer Science", "STU-2026-010", List.of("Self-development", "Programming")),
                new StudentSeedSpec("user-student-011", "priya.nambiar@student.libra.test", "Priya Nambiar", "Mathematics", "STU-2026-011", List.of("Mathematics", "Computer Science")),
                new StudentSeedSpec("user-student-012", "aditya.kapoor@student.libra.test", "Aditya Kapoor", "Mechanical Engineering", "STU-2026-012", List.of()));

        for (StudentSeedSpec spec : syntheticStudents) {
            if (!userRepository.existsById(spec.id())
                    && !userRepository.existsByEmail(spec.email())
                    && !userRepository.existsByStudentCode(spec.studentCode())) {
                userRepository.save(User.createStudent(
                        spec.id(),
                        spec.email(),
                        spec.name(),
                        passwordEncoder.encode(generateRandomPassword()),
                        spec.department(),
                        spec.studentCode(),
                        spec.preferredCategories(),
                        now));
                inserted++;
            }
        }
        return inserted;
    }

    private int seedBooks(Instant now) {
        int inserted = 0;
        for (BookSeedSpec spec : buildBookCatalogue()) {
            if (bookRepository.existsById(spec.id())) {
                continue;
            }
            if (spec.isbn() != null && bookRepository.existsByIsbn(spec.isbn())) {
                continue;
            }
            Book book = new Book(
                    spec.id(),
                    spec.title(),
                    spec.author(),
                    spec.isbn(),
                    spec.category(),
                    spec.tags(),
                    spec.description(),
                    spec.coverUrl(),
                    new ShelfLocation(spec.floor(), spec.rack(), spec.shelf()),
                    spec.totalCopies(),
                    spec.totalCopies(),
                    spec.archived(),
                    now,
                    now);
            bookRepository.save(book);
            inserted++;
        }
        return inserted;
    }

    private int seedLoans(Instant now) {
        LocalDate today = fineCalculator.today();
        int inserted = 0;
        for (LoanSeedSpec spec : buildDemoLoans(today)) {
            if (loanRepository.existsById(spec.id())) {
                continue;
            }
            if (!userRepository.existsById(spec.studentId())) {
                continue;
            }
            Optional<Book> maybeBook = bookRepository.findById(spec.bookId());
            if (maybeBook.isEmpty()) {
                continue;
            }
            Book book = maybeBook.get();
            LocalDate issueDate = today.minusDays(spec.issuedDaysAgo());
            LocalDate dueDate = issueDate.plusDays(FineCalculator.STANDARD_LOAN_DAYS);
            Instant createdAt = now.minusSeconds(spec.issuedDaysAgo() * 86400L);

            Loan loan;
            if (spec.returnedDaysAfterIssue() == null) {
                if (book.isArchived() || book.getAvailableCopies() <= 0) {
                    continue;
                }
                if (loanRepository.existsByStudentIdAndBookIdAndStatus(
                        spec.studentId(), spec.bookId(), LoanStatus.ACTIVE)) {
                    continue;
                }
                book.checkoutCopy(now);
                bookRepository.save(book);
                loan = Loan.issue(
                        spec.id(),
                        spec.studentId(),
                        spec.bookId(),
                        issueDate,
                        dueDate,
                        "user-librarian-001",
                        createdAt);
            } else {
                LocalDate returnDate = issueDate.plusDays(spec.returnedDaysAfterIssue());
                if (returnDate.isAfter(today)) {
                    returnDate = today;
                }
                long finePaise = fineCalculator.calculateFinePaise(dueDate, returnDate);
                boolean settled = finePaise == 0L || spec.fineSettled();
                loan = new Loan(
                        spec.id(),
                        spec.studentId(),
                        spec.bookId(),
                        issueDate,
                        dueDate,
                        returnDate,
                        LoanStatus.RETURNED,
                        0,
                        finePaise,
                        settled,
                        settled && finePaise > 0 ? now.minusSeconds(3600L) : null,
                        settled && finePaise > 0 ? "user-librarian-001" : null,
                        "user-librarian-001",
                        "user-librarian-001",
                        createdAt);
            }
            loanRepository.save(loan);
            inserted++;
        }
        return inserted;
    }

    private void verifyInventoryInvariants() {
        for (Book book : bookRepository.findAll()) {
            long activeLoans = loanRepository.countByBookIdAndStatus(book.getId(), LoanStatus.ACTIVE);
            long readyHolds = reservationRepository.countByBookIdAndStatus(book.getId(), ReservationStatus.READY);
            if (book.getTotalCopies() < 0
                    || book.getAvailableCopies() < 0
                    || book.getAvailableCopies() > book.getTotalCopies()
                    || book.getAvailableCopies() + activeLoans + readyHolds != book.getTotalCopies()) {
                throw new IllegalStateException(
                        "Inventory invariant violated for book " + book.getId());
            }
        }
    }

    private List<LoanSeedSpec> buildDemoLoans(LocalDate today) {
        List<LoanSeedSpec> specs = new ArrayList<>();
        // Ananya Verma (user-student-001): 1 due-soon (issued 13d ago -> due tomorrow), 1 overdue (issued 18d ago -> 4d late),
        // plus rich Programming history so student still has 1 free slot out of 3.
        specs.add(new LoanSeedSpec("loan-001", "user-student-001", "book-010", 13, null, false));
        specs.add(new LoanSeedSpec("loan-002", "user-student-001", "book-012", 18, null, false));
        specs.add(new LoanSeedSpec("loan-003", "user-student-001", "book-001", 42, 10, false));
        specs.add(new LoanSeedSpec("loan-004", "user-student-001", "book-002", 34, 17, true));
        specs.add(new LoanSeedSpec("loan-005", "user-student-001", "book-003", 28, 12, false));
        specs.add(new LoanSeedSpec("loan-006", "user-student-001", "book-005", 22, 14, false));

        // Exhaust both copies of book-015 (SICP, totalCopies=2) for unavailable title & future P1 tests
        specs.add(new LoanSeedSpec("loan-007", "user-student-002", "book-015", 5, null, false));
        specs.add(new LoanSeedSpec("loan-008", "user-student-003", "book-015", 12, null, false));

        // Additional realistic active loans across students (respecting <= 3 active per student)
        specs.add(new LoanSeedSpec("loan-009", "user-student-002", "book-001", 2, null, false));
        specs.add(new LoanSeedSpec("loan-010", "user-student-003", "book-011", 16, null, false));
        specs.add(new LoanSeedSpec("loan-011", "user-student-004", "book-017", 1, null, false));
        specs.add(new LoanSeedSpec("loan-012", "user-student-004", "book-019", 19, null, false));
        specs.add(new LoanSeedSpec("loan-013", "user-student-005", "book-029", 4, null, false));
        specs.add(new LoanSeedSpec("loan-014", "user-student-006", "book-006", 13, null, false));
        specs.add(new LoanSeedSpec("loan-015", "user-student-007", "book-023", 6, null, false));
        specs.add(new LoanSeedSpec("loan-016", "user-student-008", "book-035", 17, null, false));
        specs.add(new LoanSeedSpec("loan-017", "user-student-009", "book-013", 0, null, false));
        specs.add(new LoanSeedSpec("loan-018", "user-student-010", "book-040", 3, null, false));
        specs.add(new LoanSeedSpec("loan-019", "user-student-011", "book-018", 12, null, false));

        // Returned historical loans (mix of on-time, late settled, and late unsettled fines; spread over last 45 days)
        // Note: user-student-012 intentionally kept with zero loans for cold-start fallback testing.
        int loanSeq = 20;
        String[] activeBooks = {
            "book-001", "book-003", "book-004", "book-007", "book-008", "book-010",
            "book-011", "book-014", "book-017", "book-020", "book-023", "book-024",
            "book-029", "book-030", "book-035", "book-036", "book-040", "book-041"
        };
        int[] returnDurations = {8, 11, 14, 16, 9, 13, 19, 10, 12, 17, 7, 14};
        for (int i = 0; i < 42; i++) {
            String studentId = String.format("user-student-%03d", 2 + (i % 10));
            String bookId = activeBooks[i % activeBooks.length];
            int issuedDaysAgo = 20 + (i % 28);
            int duration = returnDurations[i % returnDurations.length];
            boolean settled = (i % 2) == 0; // leaves both settled and unsettled overdue fines for circulation testing
            specs.add(new LoanSeedSpec(
                    String.format("loan-%03d", loanSeq++),
                    studentId,
                    bookId,
                    issuedDaysAgo,
                    duration,
                    settled));
        }
        return specs;
    }

    private String generateRandomPassword() {
        byte[] bytes = new byte[24];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String olCover(String isbn13) {
        return "https://covers.openlibrary.org/b/isbn/" + isbn13 + "-L.jpg?default=false";
    }

    private static List<BookSeedSpec> buildBookCatalogue() {
        return List.of(
                // Programming
                new BookSeedSpec("book-001", "Effective Java", "Joshua Bloch", "9780134685991", "Programming", List.of("java", "oop", "best practices"), "Essential patterns and idioms for writing robust, maintainable Java code.", olCover("9780134685991"), "1", "PR-01", "A", 5, false),
                new BookSeedSpec("book-002", "Head First Java", "Kathy Sierra & Bert Bates", "9780596009205", "Programming", List.of("java", "oop", "fundamentals"), "Visual, example-driven introduction to object-oriented programming in Java.", olCover("9780596009205"), "1", "PR-01", "B", 4, false),
                new BookSeedSpec("book-003", "Clean Code", "Robert C. Martin", "9780132350884", "Programming", List.of("software engineering", "refactoring", "craft"), "Practical guidelines for naming, structuring, and testing readable software.", olCover("9780132350884"), "1", "PR-02", "A", 5, false),
                new BookSeedSpec("book-004", "Python Programming", "A. N. Kulkarni", null, "Programming", List.of("python", "scripting", "data"), "Structured college guide to Python syntax, collections, and modular scripting.", null, "1", "PR-02", "B", 4, false),
                new BookSeedSpec("book-005", "The Pragmatic Programmer", "David Thomas & Andrew Hunt", "9780135957059", "Programming", List.of("software engineering", "craft", "architecture"), "Timeless habits for pragmatic design, debugging, and adaptable codebases.", olCover("9780135957059"), "1", "PR-02", "C", 3, false),
                new BookSeedSpec("book-006", "Java Concurrency in Practice", "Brian Goetz", "9780321349606", "Programming", List.of("java", "concurrency", "threads"), "Authoritative coverage of thread safety, locks, and concurrent JVM design.", olCover("9780321349606"), "1", "PR-03", "A", 3, false),
                new BookSeedSpec("book-007", "Refactoring", "Martin Fowler", "9780134757599", "Programming", List.of("refactoring", "oop", "design"), "Systematic catalog of safe code transformations that preserve behavior.", olCover("9780134757599"), "1", "PR-03", "B", 3, false),
                new BookSeedSpec("book-008", "Spring Boot in Practice", "Somnath Musib", null, "Programming", List.of("java", "spring boot", "web"), "Hands-on recipes for building production-ready Spring Boot web services.", null, "1", "PR-03", "C", 4, false),
                new BookSeedSpec("book-009", "Modern JavaScript Foundations", "R. K. Deshmukh", null, "Programming", List.of("javascript", "frontend", "web"), "Clear walkthrough of ES modules, async control flow, and browser APIs.", null, "1", "PR-04", "A", 3, false),

                // Computer Science
                new BookSeedSpec("book-010", "Introduction to Algorithms", "Thomas H. Cormen et al.", "9780262046305", "Computer Science", List.of("algorithms", "data structures", "complexity"), "Comprehensive textbook covering sorting, graph algorithms, and dynamic programming.", olCover("9780262046305"), "1", "CS-01", "A", 6, false),
                new BookSeedSpec("book-011", "Designing Data-Intensive Applications", "Martin Kleppmann", "9781449373320", "Computer Science", List.of("databases", "distributed systems", "architecture"), "Deep exploration of replication, partitioning, consistency, and stream processing.", olCover("9781449373320"), "1", "CS-01", "B", 4, false),
                new BookSeedSpec("book-012", "Operating System Concepts", "Abraham Silberschatz", "9781119800361", "Computer Science", List.of("operating systems", "processes", "memory"), "Core principles of process scheduling, concurrency, virtual memory, and storage.", olCover("9781119800361"), "1", "CS-02", "A", 5, false),
                new BookSeedSpec("book-013", "Computer Networking: A Top-Down Approach", "James F. Kurose", "9780136681557", "Computer Science", List.of("networking", "protocols", "tcp"), "Accessible layered study of internet protocols from HTTP down to link layers.", olCover("9780136681557"), "1", "CS-02", "B", 4, false),
                new BookSeedSpec("book-014", "Database System Internals", "N. Subramanian", null, "Computer Science", List.of("databases", "indexing", "transactions"), "College reference on B-trees, storage engines, and ACID transaction isolation.", null, "1", "CS-02", "C", 3, false),
                new BookSeedSpec("book-015", "Structure and Interpretation of Computer Programs", "Harold Abelson & Gerald Sussman", "9780262510875", "Computer Science", List.of("abstraction", "compilers", "fundamentals"), "Classic exploration of computational abstraction, recursion, and interpreters.", olCover("9780262510875"), "1", "CS-03", "A", 2, false),
                new BookSeedSpec("book-016", "Compilers: Principles and Practice", "S. V. Raghavan", null, "Computer Science", List.of("compilers", "parsing", "languages"), "Practical introduction to lexical analysis, grammars, and intermediate code.", null, "1", "CS-03", "B", 0, false),

                // Mathematics
                new BookSeedSpec("book-017", "Linear Algebra Done Right", "Sheldon Axler", "9783031410253", "Mathematics", List.of("linear algebra", "vectors", "proofs"), "Conceptual approach to vector spaces, eigenvalues, and inner product spaces.", olCover("9783031410253"), "2", "MA-01", "A", 4, false),
                new BookSeedSpec("book-018", "Discrete Mathematics for Computing", "P. Chatterjee", null, "Mathematics", List.of("discrete math", "logic", "graphs"), "Foundational logic, combinatorics, recurrence relations, and graph theory.", null, "2", "MA-01", "B", 5, false),
                new BookSeedSpec("book-019", "Introduction to Probability", "Joseph K. Blitzstein", "9781138369917", "Mathematics", List.of("probability", "statistics", "modeling"), "Intuitive story-proof approach to random variables, distributions, and Bayes rule.", olCover("9781138369917"), "2", "MA-02", "A", 3, false),
                new BookSeedSpec("book-020", "Calculus: Early Transcendentals", "M. R. Iyengar", null, "Mathematics", List.of("calculus", "analysis", "engineering"), "Single- and multivariable calculus with worked engineering applications.", null, "2", "MA-02", "B", 4, false),
                new BookSeedSpec("book-021", "Number Theory and Cryptography", "K. Balasubramanian", null, "Mathematics", List.of("number theory", "cryptography", "primes"), "Modular arithmetic, prime testing, and public-key cryptographic foundations.", null, "2", "MA-03", "A", 3, false),
                new BookSeedSpec("book-022", "Numerical Methods for Engineers", "D. Banerjee", null, "Mathematics", List.of("numerical methods", "matrices", "computation"), "Iterative solvers, interpolation, and numerical integration techniques.", null, "2", "MA-03", "B", 3, false),

                // Science
                new BookSeedSpec("book-023", "A Brief History of Time", "Stephen Hawking", "9780553380163", "Science", List.of("physics", "cosmology", "space"), "Accessible look at black holes, spacetime, and the origins of the universe.", olCover("9780553380163"), "2", "SC-01", "A", 4, false),
                new BookSeedSpec("book-024", "Cosmos", "Carl Sagan", "9780345539434", "Science", List.of("astronomy", "science", "universe"), "Celebrating scientific inquiry across planetary exploration and cosmic evolution.", olCover("9780345539434"), "2", "SC-01", "B", 3, false),
                new BookSeedSpec("book-025", "The Gene: An Intimate History", "Siddhartha Mukherjee", "9781476733524", "Science", List.of("biology", "genetics", "medicine"), "Narrative chronicle of heredity, molecular biology, and modern genomics.", olCover("9781476733524"), "2", "SC-02", "A", 3, false),
                new BookSeedSpec("book-026", "Foundations of Modern Optics", "R. Venkataraman", null, "Science", List.of("physics", "optics", "waves"), "Wave propagation, interference, diffraction, and laser physics for undergraduates.", null, "2", "SC-02", "B", 3, false),
                new BookSeedSpec("book-027", "Environmental Chemistry Principles", "S. Sengupta", null, "Science", List.of("chemistry", "climate", "ecology"), "Atmospheric reactions, water quality analysis, and sustainable chemical processes.", null, "2", "SC-03", "A", 4, false),
                new BookSeedSpec("book-028", "Quantum Mechanics Essentials", "H. Narayanan", null, "Science", List.of("quantum", "physics", "theory"), "Clear introduction to wavefunctions, operators, and perturbation methods.", null, "2", "SC-03", "B", 2, false),

                // Literature
                new BookSeedSpec("book-029", "The Guide", "R. K. Narayan", "9780143039648", "Literature", List.of("fiction", "classic", "indian literature"), "Witty and poignant story of transformation set in the fictional town of Malgudi.", olCover("9780143039648"), "3", "LT-01", "A", 4, false),
                new BookSeedSpec("book-030", "1984", "George Orwell", "9780451524935", "Literature", List.of("dystopian", "classic", "fiction"), "Stark speculative novel examining surveillance, language, and political power.", olCover("9780451524935"), "3", "LT-01", "B", 5, false),
                new BookSeedSpec("book-031", "To Kill a Mockingbird", "Harper Lee", "9780060935467", "Literature", List.of("classic", "fiction", "drama"), "Coming-of-age story centering on conscience, justice, and empathy.", olCover("9780060935467"), "3", "LT-02", "A", 4, false),
                new BookSeedSpec("book-032", "The Midnight Library", "Matt Haig", "9780525559474", "Literature", List.of("fiction", "contemporary", "books"), "Philosophical novel exploring choices, regret, and alternate paths in life.", olCover("9780525559474"), "3", "LT-02", "B", 3, false),
                new BookSeedSpec("book-033", "Collected Short Stories", "Rabindranath Tagore", null, "Literature", List.of("short stories", "classic", "poetry"), "Curated selection of lyrical stories reflecting everyday human resilience.", null, "3", "LT-03", "A", 3, false),
                new BookSeedSpec("book-034", "On Writing Clearly", "E. B. Mercer", null, "Literature", List.of("writing", "style", "essays"), "Concise handbook on clarity, rhythm, and editorial precision in prose.", null, "3", "LT-03", "B", 4, false),

                // History
                new BookSeedSpec("book-035", "Sapiens: A Brief History of Humankind", "Yuval Noah Harari", "9780062316097", "History", List.of("history", "civilization", "anthropology"), "Broad synthesis tracing human societies from foraging bands to modern networks.", olCover("9780062316097"), "3", "HS-01", "A", 4, false),
                new BookSeedSpec("book-036", "India After Gandhi", "Ramachandra Guha", "9780060958589", "History", List.of("indian history", "politics", "modern"), "Detailed chronicle of democratic institutions and social change since 1947.", olCover("9780060958589"), "3", "HS-01", "B", 3, false),
                new BookSeedSpec("book-037", "The Silk Roads", "Peter Frankopan", "9781101912379", "History", List.of("world history", "trade", "geography"), "History of global exchange viewed through the trade corridors linking East and West.", olCover("9781101912379"), "3", "HS-02", "A", 3, false),
                new BookSeedSpec("book-038", "Ancient Maritime Trade", "V. Krishnamurthy", null, "History", List.of("maritime", "ancient history", "trade"), "Study of Indian Ocean navigation, ports, and cultural exchange in antiquity.", null, "3", "HS-02", "B", 2, false),
                new BookSeedSpec("book-039", "Industrial Revolutions Compared", "L. Bhattacharya", null, "History", List.of("economics", "technology", "modern history"), "Comparative examination of mechanization, railways, and urban transformation.", null, "3", "HS-03", "A", 3, false),

                // Self-development
                new BookSeedSpec("book-040", "Atomic Habits", "James Clear", "9780735211292", "Self-development", List.of("habits", "productivity", "behavior"), "Practical framework for building small daily routines that compound over time.", olCover("9780735211292"), "4", "SD-01", "A", 5, false),
                new BookSeedSpec("book-041", "Deep Work", "Cal Newport", "9781455586691", "Self-development", List.of("focus", "productivity", "study"), "Strategies for sustained concentration and distraction-free intellectual work.", olCover("9781455586691"), "4", "SD-01", "B", 4, false),
                new BookSeedSpec("book-042", "Mindset", "Carol S. Dweck", "9780345472328", "Self-development", List.of("psychology", "learning", "growth"), "Research-backed insights on how beliefs about ability shape lifelong learning.", olCover("9780345472328"), "4", "SD-02", "A", 3, false),
                new BookSeedSpec("book-043", "Thinking, Fast and Slow", "Daniel Kahneman", "9780374533557", "Self-development", List.of("psychology", "decision making", "cognition"), "Exploration of intuitive versus analytical judgment and cognitive biases.", olCover("9780374533557"), "4", "SD-02", "B", 3, false),
                new BookSeedSpec("book-044", "Effective Academic Writing", "M. Krishnan", null, "Self-development", List.of("study", "writing", "research"), "Structured guide to literature reviews, citations, and technical reports.", null, "4", "SD-03", "A", 4, false),

                // Archived historical title (visible to librarians only)
                new BookSeedSpec("book-045", "Legacy Systems Archive (1st Ed.)", "G. Subramanian", null, "Computer Science", List.of("archive", "legacy"), "Retired first-edition reference kept solely for historical circulation records.", null, "1", "CS-09", "Z", 1, true));
    }

    private record LoanSeedSpec(
            String id,
            String studentId,
            String bookId,
            int issuedDaysAgo,
            Integer returnedDaysAfterIssue,
            boolean fineSettled) {
    }

    private record StudentSeedSpec(
            String id,
            String email,
            String name,
            String department,
            String studentCode,
            List<String> preferredCategories) {
    }

    private record BookSeedSpec(
            String id,
            String title,
            String author,
            String isbn,
            String category,
            List<String> tags,
            String description,
            String coverUrl,
            String floor,
            String rack,
            String shelf,
            int totalCopies,
            boolean archived) {
    }
}
