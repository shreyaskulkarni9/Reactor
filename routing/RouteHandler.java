package routing;
import http.HttpRequest;
import http.HttpResponse;
public interface RouteHandler {
    HttpResponse handle(HttpRequest request);
}
