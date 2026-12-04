package errors;

public class HttpPathException extends HttpException {

    public HttpPathException(String message) {
        super(message, 400);
    }
}