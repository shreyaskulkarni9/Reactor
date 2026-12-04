package server;
import errors.*;
import http.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import repository.UserRepository;
import routing.AboutHandler;
import routing.CreateUserHandler;
import routing.DeleteUserHandler;
import routing.HealthHandler;
import routing.Router;
import routing.UpdateUserHandler;
import routing.UserByIdHandler;
import routing.UsersHandler;
public class HttpServer {
    public ServerSocket serverSocket;
    private volatile boolean running = false;
    private final Router router = new Router();
    public static void main(String[] args) {

        HttpServer server = new HttpServer();

        // One shared repository for all user operations
        UserRepository userRepository = new UserRepository();

        // Root endpoint
        server.getRouter().addRoute("GET", "/",
            request -> HttpResponseFactory.create(
                200,
                "text/plain; charset=utf-8",
                "Reactor is running!".getBytes(StandardCharsets.UTF_8)
            )
        );

        // Create user
        server.getRouter().addRoute(
            "POST",
            "/users",
            new CreateUserHandler(userRepository)
        );

        // Retrieve user by ID
        server.getRouter().addRoute(
            "GET",
            "/users/{id}",
            new UserByIdHandler(userRepository)
        );

        // Update user
        server.getRouter().addRoute(
            "PUT",
            "/users/{id}",
            new UpdateUserHandler(userRepository)
        ); 
          
        // Delete user
        server.getRouter().addRoute(
            "DELETE",
            "/users/{id}",
            new DeleteUserHandler(userRepository)
        );
        // Get all Users
        server.getRouter().addRoute(
            "GET",
            "/users",
            new UsersHandler(userRepository)
        );

        server.getRouter().addRoute(
            "GET",
            "/health",
            new HealthHandler()
        );

        server.getRouter().addRoute(
            "GET",
            "/about",
            new AboutHandler()
        );
        server.start(8080);
    }
    public void start(int port)
    {
        try{
            serverSocket = new ServerSocket(port);
            running = true;
            try
            {
                while(running)
                {
                    Socket server_socket = serverSocket.accept();
                    processClient(server_socket);
                }
            }
            catch(SocketException e)
            {
                if(running)
                {
                    throw e;
                }
            }
            finally
            {
                running = false;
                if (!serverSocket.isClosed()) 
                {
                    serverSocket.close();
                }
            }
        }
        catch(IOException e)
        {
            e.printStackTrace();
        }
    }
    public void processClient(Socket server_socket)
    {
        try(Socket server = server_socket)
        {
            InputStream input = server.getInputStream();
            ConnectionBuffer connectionBuffer = new ConnectionBuffer();
            try
            {
                int headerEnd = connectionBuffer.readHeaders(input);
                HttpParser parser = new HttpParser();
                byte[] headerBytes = connectionBuffer.getHeaders(headerEnd);
                parser.extractAll(headerBytes);
                parser.parseRequestLine();
                parser.parseHeaders();
                parser.validateMessageFraming();
                int contentLength = parser.getContentLength();
                byte[] body = connectionBuffer.readBody(headerEnd, input, contentLength);
                HttpRequest request = new HttpRequest(parser.getMethod(),parser.getVersion(),parser.getTarget(),body,parser.getHeaders());
                HttpResponse response = router.handle(request);
                ResponseWriter writer = new ResponseWriter();
                byte[] responseBytes = writer.serialize(response);
                OutputStream output = server.getOutputStream();
                output.write(responseBytes);
                output.flush();
            }
            catch (HttpException e)
            {
                handleException(server, e);
                return;
            }
            catch (RuntimeException e)
            {
                handleException(server, e);
                return;
            }
        }
        catch(IOException e)
        {
            e.printStackTrace();
        }
    }
    public void stop() throws IOException
    {
        running = false;
        if(serverSocket!=null && !serverSocket.isClosed())
        {
            serverSocket.close();
        }
    }
    
    private void handleException(Socket server, Exception e)
    {
        int statusCode;

        if (e instanceof HttpException httpException)
        {
            statusCode = httpException.getStatusCode();

            System.err.println(
                "HTTP Error " + statusCode + ": " + e.getMessage()
            );
        }
        else
        {
            statusCode = 500;

            System.err.println("Internal Server Error");
            e.printStackTrace();
        }

        try
        {
            sendErrorResponse(server, statusCode);
        }
        catch (IOException ioException)
        {
            System.err.println("Failed to send HTTP error response.");
            ioException.printStackTrace();
        }
    }

    private void sendErrorResponse(Socket server, int statusCode)
            throws IOException {

        HttpResponse response = HttpResponseFactory.create(
            statusCode,
            "text/plain; charset=utf-8",
            new byte[0]
        );

        byte[] body = response.getReasonPhrase()
                .getBytes(StandardCharsets.UTF_8);

        HttpResponse errorResponse = HttpResponseFactory.create(
            statusCode,
            "text/plain; charset=utf-8",
            body
        );

        ResponseWriter writer = new ResponseWriter();
        byte[] responseBytes = writer.serialize(errorResponse);

        OutputStream output = server.getOutputStream();
        output.write(responseBytes);
        output.flush();
    }
    public Router getRouter() {
        return router;
    }
}
