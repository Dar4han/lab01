package kz.iitu.spring_lab_01.catalog;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class BookRepositoryTest {

    @Autowired
    BookRepository repository;

    @Autowired
    TestEntityManager em;

    @Test
    void findsOnlyAvailableBooksOfThatAuthor() {
        em.persist(new Book(null, "Dune", "Herbert", 1965, true));
        em.persist(new Book(null, "Dune Messiah", "Herbert", 1969, false));
        em.flush();
        em.clear();

        assertThat(repository.findByAuthorAndAvailableTrue("Herbert"))
                .extracting(Book::getTitle)
                .containsExactly("Dune");
    }

    @Test
    void excludesBooksWrittenBySomeoneElse() {
        em.persist(new Book(null, "Dune", "Herbert", 1965, true));
        em.persist(new Book(null, "Neuromancer", "Gibson", 1984, true));
        em.flush();
        em.clear();

        assertThat(repository.findByAuthorAndAvailableTrue("Herbert"))
                .extracting(Book::getTitle)
                .containsExactly("Dune")
                .doesNotContain("Neuromancer");
    }
}
