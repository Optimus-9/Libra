package com.libra.service;

import com.libra.exception.ConflictException;
import com.libra.exception.ResourceNotFoundException;
import com.libra.model.Book;
import com.libra.model.Loan;
import com.libra.model.Role;
import com.libra.model.User;
import com.libra.recommendation.PersonalizedRecommendation;
import com.libra.recommendation.PopularBookRecommendation;
import com.libra.recommendation.Recommendation;
import com.libra.recommendation.RecommendationContext;
import com.libra.recommendation.RecommendationStrategy;
import com.libra.repository.BookRepository;
import com.libra.repository.LoanRepository;
import com.libra.repository.UserRepository;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Selects and executes the appropriate {@link RecommendationStrategy} using batch-loaded books
 * and loans for an authenticated student.
 */
@Service
public class RecommendationService {

    private final UserRepository userRepository;
    private final BookRepository bookRepository;
    private final LoanRepository loanRepository;
    private final PersonalizedRecommendation personalizedRecommendation;
    private final PopularBookRecommendation popularBookRecommendation;

    public RecommendationService(
            UserRepository userRepository,
            BookRepository bookRepository,
            LoanRepository loanRepository,
            PersonalizedRecommendation personalizedRecommendation,
            PopularBookRecommendation popularBookRecommendation) {
        this.userRepository = userRepository;
        this.bookRepository = bookRepository;
        this.loanRepository = loanRepository;
        this.personalizedRecommendation = personalizedRecommendation;
        this.popularBookRecommendation = popularBookRecommendation;
    }

    public List<Recommendation> recommendForStudent(String studentId) {
        return recommendForStudent(studentId, RecommendationContext.DEFAULT_LIMIT);
    }

    public List<Recommendation> recommendForStudent(String studentId, int limit) {
        User user = userRepository
                .findById(studentId)
                .orElseThrow(() -> new ResourceNotFoundException("Student account not found."));
        if (user.getRole() != Role.STUDENT) {
            throw new ConflictException(
                    "ROLE_CONFLICT", "Personalized recommendations are available to students only.");
        }

        List<Book> allBooks = bookRepository.findAll();
        List<Loan> allLoans = loanRepository.findAll();
        RecommendationContext context = new RecommendationContext(user, allBooks, allLoans, limit);

        RecommendationStrategy strategy = selectStrategy(context);
        return strategy.recommend(context);
    }

    RecommendationStrategy selectStrategy(RecommendationContext context) {
        return context.hasPersonalizationSignals()
                ? personalizedRecommendation
                : popularBookRecommendation;
    }
}
