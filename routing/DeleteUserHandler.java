
package routing;

import http.HttpRequest;
import http.HttpResponse;
import http.HttpResponseFactory;

import java.nio.charset.StandardCharsets;

public class DeleteUserHandler implements RouteHandler {

    @Override
    public HttpResponse handle(HttpRequest request) {

        byte[] body = "User deleted successfully".getBytes(
                StandardCharsets.UTF_8
        );

        return HttpResponseFactory.create(
                200,
                "text/plain",
                body
        );
    }
}
