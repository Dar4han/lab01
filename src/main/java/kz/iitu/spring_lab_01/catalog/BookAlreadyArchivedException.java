package kz.iitu.spring_lab_01.catalog;

public class BookAlreadyArchivedException extends RuntimeException {

    public BookAlreadyArchivedException(long id) {
        super("Book " + id + " is already archived");
    }
}
