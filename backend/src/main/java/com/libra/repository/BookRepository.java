package com.libra.repository;

import com.libra.model.Book;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

/**
 * Spring Data MongoDB repository for {@link Book} documents.
 */
public interface BookRepository extends MongoRepository<Book, String> {

    Optional<Book> findByIdAndArchivedFalse(String id);

    boolean existsByIsbn(String isbn);

    boolean existsByIsbnAndIdNot(String isbn, String id);
}
