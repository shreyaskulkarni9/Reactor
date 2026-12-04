package errors;

public class HttpUnsupportedMediaTypeException extends HttpException {

    public HttpUnsupportedMediaTypeException(String message) {
        super( message,415);
    }
}