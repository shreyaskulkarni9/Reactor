package routing;

import http.HttpRequest;
import http.HttpResponse;
import http.HttpResponseFactory;
import java.nio.charset.StandardCharsets;

public class UserProfileHandler implements RouteHandler {

    @Override
    public HttpResponse handle(HttpRequest request) {

        String message = "User profile page";

        return HttpResponseFactory.create(
            200,
            "text/plain",
            message.getBytes(StandardCharsets.UTF_8)
        );
    }
}