
package routing;
import errors.*;
import http.HttpRequest;
import http.HttpResponse;
import http.HttpResponseFactory;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class Router {

    private final List<Route> routes = new ArrayList<>();

    public void addRoute(String method, String path, RouteHandler handler) {

        Route newRoute = new Route(method, path, handler);

        if (hasConflict(newRoute)) {
            throw new IllegalArgumentException(
                "Duplicate or conflicting route: " + method + " " + path
            );
        }

        routes.add(newRoute);
    }

    public HttpResponse handle(HttpRequest request) throws HttpPathException,HttpException{

        Route bestRoute = null;
        Map<String, String> bestParams = null;
        int bestPriority = -1;

        boolean pathExists = false;
        Set<String> allowedMethods = new LinkedHashSet<>();

        for (Route route : routes) {

            Map<String, String> params =
                matchPath(route.getPath(), request.getPath());

            if (params != null) {

                pathExists = true;
                allowedMethods.add(route.getMethod());
                if (route.getMethod().equalsIgnoreCase("GET")) {
                    allowedMethods.add("HEAD");
                }
                String requestMethod = request.getMethod();
                boolean methodMatches =
                    route.getMethod().equalsIgnoreCase(requestMethod)
                    || (requestMethod.equalsIgnoreCase("HEAD")
                        && route.getMethod().equalsIgnoreCase("GET"));

                if (methodMatches) {

                    int priority = getStaticSegmentCount(route.getPath());

                    if (priority > bestPriority) {
                        bestPriority = priority;
                        bestRoute = route;
                        bestParams = params;
                    }
                }
            }
        }

        if (bestRoute != null) {
            request.setPathParams(bestParams);
            return bestRoute.getHandler().handle(request);
        }

        if (!pathExists) {
            return HttpResponseFactory.create(
                404,
                "text/plain",
                "Not Found".getBytes(StandardCharsets.UTF_8)
            );
        }

        Map<String, String> additionalHeaders = new HashMap<>();
        additionalHeaders.put("Allow", String.join(", ", allowedMethods));

        return HttpResponseFactory.create(
            405,
            "text/plain",
            "Method Not Allowed".getBytes(StandardCharsets.UTF_8),
            additionalHeaders
        );
    }
    
    private Map<String, String> matchPath(String routePath, String requestPath) throws HttpPathException {

        String[] routeParts = routePath.substring(1).split("/", -1);
        String[] requestParts = requestPath.substring(1).split("/", -1);

        if (routeParts.length != requestParts.length) {
            return null;
        }

        Map<String, String> params = new HashMap<>();

        for (int i = 0; i < routeParts.length; i++) {

            String routePart = routeParts[i];
            String requestPart = requestParts[i];

            if (routePart.startsWith("{") && routePart.endsWith("}")) {

                String paramName = routePart.substring(
                    1, routePart.length() - 1
                );

                if (paramName.isEmpty()) {
                    return null;
                }

                if (params.containsKey(paramName)) {
                    return null;
                }

                try {
                String decodedValue = URLDecoder.decode(
                    requestPart.replace("+", "%2B"),
                    StandardCharsets.UTF_8
                );
                if (decodedValue.isEmpty()) {
                    return null;
                }
                params.put(paramName, decodedValue);

            } catch (IllegalArgumentException e) {
                throw new HttpPathException("Invalid path encoding");
            }

            } else if (!routePart.equals(requestPart)) {
                return null;
            }
        }
        return params;
    }
    private boolean hasConflict(Route newRoute) {

        for (Route existing : routes) {

            if (!existing.getMethod().equals(newRoute.getMethod())) {
                continue;
            }

            String[] oldParts = existing.getPath().substring(1).split("/", -1);
            String[] newParts = newRoute.getPath().substring(1).split("/", -1);

            if (oldParts.length != newParts.length) {
                continue;
            }

            boolean samePattern = true;

            for (int i = 0; i < oldParts.length; i++) {

                boolean oldParam = oldParts[i].startsWith("{")
                        && oldParts[i].endsWith("}");

                boolean newParam = newParts[i].startsWith("{")
                        && newParts[i].endsWith("}");

                if (oldParam && newParam) {
                    continue;
                }

                if (!oldParts[i].equals(newParts[i])) {
                    samePattern = false;
                    break;
                }
            }

            if (samePattern) {
                return true;
            }
        }

        return false;
    }
    private int getStaticSegmentCount(String path) {

        String[] segments = path.substring(1).split("/", -1);

        int count = 0;

        for (String segment : segments) {

            if (!(segment.startsWith("{") && segment.endsWith("}"))) {
                count++;
            }
        }

        return count;
    }
}
