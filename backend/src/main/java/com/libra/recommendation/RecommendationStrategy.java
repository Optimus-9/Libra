package com.libra.recommendation;

import java.util.List;

/**
 * Strategy contract for ranking and explaining book recommendations for a student.
 */
public interface RecommendationStrategy {

    List<Recommendation> recommend(RecommendationContext context);
}
