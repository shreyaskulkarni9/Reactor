
package routing;

import http.HttpRequest;
import http.HttpResponse;
import java.util.ArrayList;
import java.util.List;

public class Router {

    private final List<Route> routes = new ArrayList<>();

    public void addRoute(String method, String path, RouteHandler handler) {
        Route route = new Route(method, path, handler);
        routes.add(route);
    }

    public HttpResponse handle(HttpRequest request) {

        for (Route route : routes) {

            if (route.getMethod().equalsIgnoreCase(request.getMethod())
                    && route.getPath().equals(request.getRequestTarget())) {

                return route.getHandler().handle(request);
            }
        }

        return null;
    }
}
