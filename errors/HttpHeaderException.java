package errors;
public class HttpHeaderException extends HttpException {
    public HttpHeaderException(String message)
    {
        super(message,400);
    }
    public HttpHeaderException(String message,int code)
    {
        super(message,code);
    }
}
