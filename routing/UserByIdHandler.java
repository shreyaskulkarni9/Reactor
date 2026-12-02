package routing;

import http.HttpRequest;
import http.HttpResponse;
import http.HttpResponseFactory;
import java.nio.charset.StandardCharsets;

public class UserByIdHandler implements RouteHandler {

    @Override
    public HttpResponse handle(HttpRequest request) {

        String id = request.getPathParam("id");

        String message = "Requested user ID: " + id;

        return HttpResponseFactory.create(
            200,
            "text/plain",
            message.getBytes(StandardCharsets.UTF_8)
        );
    }
}