package routing;

import errors.HttpException;
import http.HttpRequest;
import http.HttpResponse;

public interface RouteHandler {
    HttpResponse handle(HttpRequest request) throws HttpException;
}