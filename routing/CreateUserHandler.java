package routing;

import http.HttpRequest;
import http.HttpResponse;
import http.HttpResponseFactory;
import java.nio.charset.StandardCharsets;
public class CreateUserHandler implements RouteHandler{
    @Override
    public HttpResponse handle(HttpRequest request) 
    {
        byte[] responseBody = "User created successfully".getBytes(StandardCharsets.UTF_8);
        return HttpResponseFactory.create(201, "Created", responseBody);
    }
}
