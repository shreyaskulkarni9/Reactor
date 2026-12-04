package routing;

import errors.HttpException;
import http.HttpRequest;
import http.HttpResponse;
import http.HttpResponseFactory;
import repository.UserRepository;

public class DeleteUserHandler implements RouteHandler {

    private final UserRepository repository;

    public DeleteUserHandler(UserRepository repository) {
        this.repository = repository;
    }

    @Override
    public HttpResponse handle(HttpRequest request) throws HttpException {

        int id;

        try {
            id = Integer.parseInt(request.getPathParam("id"));
        } catch (NumberFormatException e) {
            throw new HttpException("Invalid user ID", 400);
        }

        boolean deleted = repository.delete(id);

        if (!deleted) {
            throw new HttpException("User not found", 404);
        }

        return HttpResponseFactory.create(
            204,
            null,
            new byte[0]
        );
    }
}