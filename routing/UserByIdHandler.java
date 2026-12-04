package routing;

import com.fasterxml.jackson.core.JsonProcessingException;

import errors.HttpException;
import http.HttpRequest;
import http.HttpResponse;
import http.HttpResponseFactory;
import repository.UserRepository;
import errors.HttpException;
import models.User;
import com.fasterxml.jackson.core.JsonProcessingException;

public class UserByIdHandler implements RouteHandler {

    private final UserRepository repository;

    public UserByIdHandler(UserRepository repository) {
        this.repository = repository;
    }

    @Override
    public HttpResponse handle(HttpRequest request) throws HttpException {

        // 1. Extract the ID from the URL
        String idValue = request.getPathParam("id");

        int id;

        try {
            id = Integer.parseInt(idValue);
        } catch (NumberFormatException e) {
            throw new HttpException("Invalid user ID", 400);
        }

        // 2. Retrieve user from repository
        User user = repository.findById(id);

        // 3. Check whether user exists
        if (user == null) {
            throw new HttpException("User not found", 404);
        }

        // 4. Return user as JSON
        try {
            return HttpResponseFactory.createJson(200, user);
        } catch (JsonProcessingException e) {
            throw new HttpException("Failed to serialize user", 500);
        }
    }
}