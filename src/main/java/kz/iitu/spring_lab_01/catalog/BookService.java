package kz.iitu.spring_lab_01.catalog;

import org.springframework.cache.annotation.CacheConfig;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
@CacheConfig(cacheNames = "books")
public class BookService {

    private final BookRepository repository;

    public BookService(BookRepository repository) {
        this.repository = repository;
    }

    public List<Book> findAll(String author) {
        if (author == null || author.isBlank()) {
            return repository.findAll();
        }
        return repository.findAll().stream()
                .filter(book -> book.getAuthor().toLowerCase().contains(author.toLowerCase()))
                .toList();
    }

    public Optional<Book> findById(long id) {
        return repository.findById(id);
    }

    public Book requireById(long id) {
        return repository.findById(id).orElseThrow(() -> new BookNotFoundException(id));
    }

    @Cacheable(key = "#id", unless = "#result == null")
    public BookDto byId(long id) {
        return BookDto.from(requireById(id));
    }

    public Book create(Book book) {
        return repository.save(book);
    }

    @CacheEvict(key = "#id")
    public Optional<Book> update(long id, Book book) {
        if (repository.findById(id).isEmpty()) {
            return Optional.empty();
        }
        Book updated = new Book(id, book.getTitle(), book.getAuthor(), book.getYear(), book.isAvailable());
        return Optional.of(repository.save(updated));
    }

    @CacheEvict(key = "#id")
    public Book archive(long id) {
        Book book = requireById(id);
        if (!book.isAvailable()) {
            throw new BookAlreadyArchivedException(id);
        }
        book.archive();
        return repository.save(book);
    }

    @CacheEvict(key = "#id")
    @PreAuthorize("hasRole('ADMIN')")
    public boolean delete(long id) {
        if (!repository.existsById(id)) {
            return false;
        }
        repository.deleteById(id);
        return true;
    }
}
