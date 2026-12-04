package errors;

public class HttpBadRequestException extends HttpException {

    public HttpBadRequestException(String message) {
        super(message, 400);
    }
}