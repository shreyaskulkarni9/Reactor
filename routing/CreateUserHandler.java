package routing;

import http.HttpRequest;
import http.HttpResponse;
import http.HttpResponseFactory;
import errors.HttpException;
import models.User;
import repository.UserRepository;
import com.fasterxml.jackson.core.JsonProcessingException;

public class CreateUserHandler implements RouteHandler {

    private final UserRepository repository;

    public CreateUserHandler(UserRepository repository) {
        this.repository = repository;
    }

    @Override
    public HttpResponse handle(HttpRequest request) throws HttpException{

        
        User user = request.getJsonBody(User.class);

        
        if (user == null) {
            throw new HttpException("User data cannot be null", 400);
        }

        if (user.getId() <= 0) {
            throw new HttpException("User ID must be positive", 400);
        }

        if (user.getName() == null || user.getName().isBlank()) {
            throw new HttpException("User name cannot be empty", 400);
        }

        if (user.getAge() < 0) {
            throw new HttpException("Age cannot be negative", 400);
        }

        boolean created = repository.create(user);

        if (!created) {
            throw new HttpException("User ID already exists", 409);
        }

        try {
            return HttpResponseFactory.createJson(201, user);
        } catch (JsonProcessingException e) {
            throw new HttpException("Failed to create JSON response", 500);
        }
    }
}