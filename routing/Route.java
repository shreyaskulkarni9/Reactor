package routing;

public class Route {
    private final String path;
    private final RouteHandler handler;
    private final String method;
    public Route(String method, String path, RouteHandler handler) {
        if (path == null || method == null || handler == null) {
            throw new IllegalArgumentException("Path, method, and handler cannot be null.");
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
