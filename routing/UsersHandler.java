package routing;

import http.HttpRequest;
import http.HttpResponse;
import http.HttpResponseFactory;
import errors.HttpException;
import repository.UserRepository;
import models.User;
import java.util.List;
import com.fasterxml.jackson.core.JsonProcessingException;

public class UsersHandler implements RouteHandler {

    private final UserRepository repository;

    public UsersHandler(UserRepository repository) {
        this.repository = repository;
    }

    @Override
    public HttpResponse handle(HttpRequest request) throws HttpException {

        // Retrieve all users
        List<User> users = repository.findAll();

        // Return users as JSON
        try {
            return HttpResponseFactory.createJson(200, users);
        } catch (JsonProcessingException e) {
            throw new HttpException("Failed to serialize users", 500);
        }
    }
}