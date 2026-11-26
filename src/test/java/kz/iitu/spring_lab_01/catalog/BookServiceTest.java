package kz.iitu.spring_lab_01.catalog;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class BookServiceTest {

    @Mock
    BookRepository repository;

    @InjectMocks
    BookService service;

    @Test
    void creatingABookReturnsTheCopyStoredByTheRepository() {
        Book requested = new Book(null, "Dune", "Herbert", 1965);
        given(repository.save(requested)).willReturn(new Book(4L, "Dune", "Herbert", 1965));

        Book stored = service.create(requested);

        assertThat(stored.getId()).isEqualTo(4L);
        assertThat(stored.getTitle()).isEqualTo("Dune");
    }

    @Test
    void archivingAMissingBookThrowsNotFound() {
        given(repository.findById(7L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.archive(7L))
                .isInstanceOf(BookNotFoundException.class)
                .hasMessageContaining("7");
    }

    @Test
    void archivingABookStoresItAsUnavailable() {
        given(repository.findById(1L)).willReturn(Optional.of(new Book(1L, "Dune", "Herbert", 1965)));

        service.archive(1L);

        ArgumentCaptor<Book> saved = ArgumentCaptor.forClass(Book.class);
        verify(repository).save(saved.capture());
        assertThat(saved.getValue().isAvailable()).isFalse();
        assertThat(saved.getValue().getTitle()).isEqualTo("Dune");
    }

    @Test
    void archivingAnAlreadyArchivedBookIsRejected() {
        given(repository.findById(1L))
                .willReturn(Optional.of(new Book(1L, "Dune", "Herbert", 1965, false)));

        assertThatThrownBy(() -> service.archive(1L))
                .isInstanceOf(BookAlreadyArchivedException.class);

        verify(repository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @ParameterizedTest
    @CsvSource({
            "bloch, Effective Java",
            "MARTIN, Clean Code",
            "walls, Spring in Action"
    })
    void findAllKeepsBooksWhoseAuthorContainsTheQuery(String query, String expectedTitle) {
        given(repository.findAll()).willReturn(List.of(
                new Book(1L, "Effective Java", "Joshua Bloch", 2018),
                new Book(2L, "Clean Code", "Robert Martin", 2008),
                new Book(3L, "Spring in Action", "Craig Walls", 2022)
        ));

        assertThat(service.findAll(query))
                .extracting(Book::getTitle)
                .containsExactly(expectedTitle);
    }

    @Test
    void findAllReturnsEveryBookWhenTheAuthorFilterIsMissing() {
        List<Book> catalogue = List.of(
                new Book(1L, "Dune", "Herbert", 1965),
                new Book(2L, "Neuromancer", "Gibson", 1984)
        );
        given(repository.findAll()).willReturn(catalogue);

        assertThat(service.findAll(null)).containsExactlyElementsOf(catalogue);
        assertThat(service.findAll("   ")).containsExactlyElementsOf(catalogue);
    }
}
