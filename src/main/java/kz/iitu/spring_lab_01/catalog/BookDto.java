package kz.iitu.spring_lab_01.catalog;

public record BookDto(Long id, String title, String author, int year, boolean available) {

    public static BookDto from(Book book) {
        return new BookDto(book.getId(), book.getTitle(), book.getAuthor(), book.getYear(), book.isAvailable());
    }
}
