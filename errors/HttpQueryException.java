package errors;

public class HttpQueryException extends HttpException {
    public HttpQueryException(String message) {
        super(message, 400);
    }
}