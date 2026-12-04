package routing;

import java.util.HashSet;
import java.util.Set;

public class Route {
    private final String path;
    private final RouteHandler handler;
    private final String method;
    public Route(String method, String path, RouteHandler handler) {
        if (path == null || method == null || handler == null) {
            throw new IllegalArgumentException("Path, method, and handler cannot be null.");
        }
        if (!path.startsWith("/") || path.contains("?")) {
            throw new IllegalArgumentException("Invalid route path");
        }
        
        Set<String> parameterNames = new HashSet<>();

        String[] segments = path.substring(1).split("/", -1);

        for (String segment : segments) {

            if (segment.startsWith("{") || segment.endsWith("}")) {

                if (!(segment.startsWith("{") && segment.endsWith("}"))) {
                    throw new IllegalArgumentException("Invalid route parameter");
                }

                String paramName = segment.substring(1, segment.length() - 1);

                if (!paramName.matches("[a-zA-Z][a-zA-Z0-9_]*")) {
                    throw new IllegalArgumentException("Invalid route parameter name");
                }

                if (!parameterNames.add(paramName)) {
                    throw new IllegalArgumentException(
                        "Duplicate route parameter: " + paramName
                    );
                }
            }
        }
        this.path = path;
        this.method = method.toUpperCase(java.util.Locale.ROOT);
        this.handler = handler;
    }
    public String getPath() {
        return path;
    }
    public String getMethod() {
        return method; 
    }
    public RouteHandler getHandler() {
        return handler;
    }
}
