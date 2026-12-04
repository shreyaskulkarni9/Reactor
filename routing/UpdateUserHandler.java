package routing;

import http.HttpRequest;
import http.HttpResponse;
import http.HttpResponseFactory;
import errors.HttpException;
import models.User;
import repository.UserRepository;
import com.fasterxml.jackson.core.JsonProcessingException;

public class UpdateUserHandler implements RouteHandler {

    private final UserRepository repository;

    public UpdateUserHandler(UserRepository repository) {
        this.repository = repository;
    }

    @Override
    public HttpResponse handle(HttpRequest request) throws HttpException {

        // 1. Extract ID from URL
        int id;

        try {
            id = Integer.parseInt(request.getPathParam("id"));
        } catch (NumberFormatException e) {
            throw new HttpException("Invalid user ID", 400);
        }

        // 2. Deserialize JSON
        User updatedUser = request.getJsonBody(User.class);

        if (updatedUser == null) {
            throw new HttpException("User data cannot be null", 400);
        }

        // 3. Validate fields
        if (updatedUser.getId() != id) {
            throw new HttpException("URL ID and body ID must match", 400);
        }

        if (updatedUser.getName() == null ||
                updatedUser.getName().isBlank()) {
            throw new HttpException("User name cannot be empty", 400);
        }

        if (updatedUser.getAge() < 0) {
            throw new HttpException("Age cannot be negative", 400);
        }

        // 4. Update repository
        boolean updated = repository.update(id, updatedUser);

        if (!updated) {
            throw new HttpException("User not found", 404);
        }

        // 5. Return updated user as JSON
        try {
            return HttpResponseFactory.createJson(200, updatedUser);
        } catch (JsonProcessingException e) {
            throw new HttpException("Failed to serialize user", 500);
        }
    }
}