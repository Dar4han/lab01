package kz.iitu.spring_lab_01.tx;

public class CheckedTransferException extends Exception {

    public CheckedTransferException(String message) {
        super(message);
    }
}
