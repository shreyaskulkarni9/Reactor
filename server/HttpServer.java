package server;
import errors.*;
import http.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.*;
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

    private class ClientTask implements Runnable
    {
        private final Socket clientSocket;

        public ClientTask(Socket clientSocket)
        {
            this.clientSocket = clientSocket;
        }

        @Override
        public void run()
        {
            processClient(clientSocket);
        }

        public void closeSocket()
        {
            try
            {
                clientSocket.close();
            }
            catch(IOException e)
            {
                System.err.println("Failed to close queued client socket.");
            }
        }
    }
    public ServerSocket serverSocket;
    private volatile boolean running = false;
    private final Router router = new Router();

    private ThreadPoolExecutor workerPool;
    private final Set<Socket> activeClientSockets = ConcurrentHashMap.newKeySet();
    public static void main(String[] args) {

        HttpServer server = new HttpServer();

        
        UserRepository userRepository = new UserRepository();

        
        server.getRouter().addRoute("GET", "/",
            request -> HttpResponseFactory.create(
                200,
                "text/plain; charset=utf-8",
                "Reactor is running!".getBytes(StandardCharsets.UTF_8)
            )
        );

        
        server.getRouter().addRoute(
            "POST",
            "/users",
            new CreateUserHandler(userRepository)
        );

       
        server.getRouter().addRoute(
            "GET",
            "/users/{id}",
            new UserByIdHandler(userRepository)
        );

       
        server.getRouter().addRoute(
            "PUT",
            "/users/{id}",
            new UpdateUserHandler(userRepository)
        );
          

        server.getRouter().addRoute(
            "DELETE",
            "/users/{id}",
            new DeleteUserHandler(userRepository)
        );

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

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
        System.out.println("Shutting down Reactor...");

        try
        {
            server.stop();
            System.out.println("Reactor stopped.");
        }
        catch(IOException e)
        {
            System.err.println("Error during server shutdown: " + e.getMessage());
        }
    }));

        server.start(8080);
    }
    public void start(int port)
    {
        try{
            serverSocket = new ServerSocket(port);
            workerPool = new ThreadPoolExecutor(4,4,0L,TimeUnit.MILLISECONDS,new ArrayBlockingQueue<>(20));
            running = true;
            try
            {
                while(running)
                {
                    Socket server_socket = serverSocket.accept();
                    server_socket.setSoTimeout(10000);
                    activeClientSockets.add(server_socket);
                    try
                    {
                        workerPool.execute(new ClientTask(server_socket));
                    }
                    catch(RejectedExecutionException e)
                    {
                        try(Socket rejected_socket = server_socket)
                        {
                            sendErrorResponse(rejected_socket, 503);
                        }
                        catch(IOException ioException)
                        {
                            System.err.println("Failed to send overload response.");
                        }
                        finally
                        {
                            activeClientSockets.remove(server_socket);
                        }
                    }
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
            System.err.println("Client Connection Error : "+e.getMessage());
        }
    }
    
    public void processClient(Socket server_socket)
    {
        try(Socket server = server_socket)
        {
            InputStream input = server.getInputStream();
            OutputStream output = server.getOutputStream();

            ConnectionBuffer connectionBuffer = new ConnectionBuffer();

            boolean requestInProgress = false;
            while(true)
            {
                try
                {
                    int headerEnd = connectionBuffer.readHeaders(input);
                    requestInProgress = true;

                    HttpParser parser = new HttpParser();

                    byte[] headerBytes =
                        connectionBuffer.getHeaders(headerEnd);

                    parser.extractAll(headerBytes);
                    parser.parseRequestLine();
                    parser.parseHeaders();
                    parser.validateMessageFraming();
                    
                    byte[] body;
                    int totalRequestBytes;

                    if (parser.isChunkedTransferEncoding()) {

                        connectionBuffer.consumeHeaders(headerEnd);

                        Set<String> connectionOptions = parser.getConnectionOptions();

                        ConnectionBuffer.ChunkedBodyResult result =
                            connectionBuffer.readChunkedBody(input, connectionOptions);

                        body = result.getBody();

                        totalRequestBytes = result.getBytesConsumed();

                    } else {

                        int contentLength = parser.getContentLength();

                        body = connectionBuffer.readBody(
                            headerEnd,
                            input,
                            contentLength
                        );

                        totalRequestBytes = headerEnd + contentLength;
                    }
                    System.out.println("Decoded body length: " + body.length);

                    System.out.println(
                        "Decoded body: " +
                        new String(body, StandardCharsets.UTF_8)
                    );
                    HttpRequest request = new HttpRequest(
                        parser.getMethod(),
                        parser.getVersion(),
                        parser.getTarget(),
                        body,
                        parser.getHeaders()
                    );

                    boolean keepAlive = shouldKeepAlive(request);

                    HttpResponse response = router.handle(request);

                    response = applyConnectionPolicy(
                        response,
                        keepAlive
                    );

                    ResponseWriter writer = new ResponseWriter();
                    boolean headRequest = request.getMethod().equalsIgnoreCase("HEAD");
                    byte[] responseBytes = writer.serialize(response, headRequest);
                    output.write(responseBytes);
                    output.flush();
                    connectionBuffer.consumeRequest(totalRequestBytes);
                    requestInProgress = false;
                    if(!keepAlive)
                    {
                        break;
                    }
                }
                catch(SocketTimeoutException e)
                {
                    boolean partialRequestReceived =
                            connectionBuffer.getBody(0).length > 0;

                    if (requestInProgress || partialRequestReceived) {

                        System.out.println("Request timed out. Sending 408.");

                        try {
                            sendErrorResponse(server, 408);
                        }
                        catch(IOException io) {
                            System.err.println("Could not send timeout response.");
                        }

                    } else {
                        System.out.println("Idle keep-alive connection timed out. Closing.");
                    }

                    break;
                }
                catch(HttpException e)
                {
                    handleException(server, e);
                    break;
                }
                catch(RuntimeException e)
                {
                    handleException(server, e);
                    break;
                }
            }
        }
        catch(EOFException e)
        {
            // Client closed the connection.
        }
        catch(IOException e)
        {
            e.printStackTrace();
        }
        finally
        {
            activeClientSockets.remove(server_socket);
        }
    }

    public void stop() throws IOException
    {
        running = false;


        if(serverSocket != null && !serverSocket.isClosed())
        {
            serverSocket.close();
        }


        if(workerPool != null)
        {
            workerPool.shutdown();

            try
            {
                if(!workerPool.awaitTermination(10, TimeUnit.SECONDS))
                {
                    System.out.println("Workers are taking too long. Forcing shutdown.");
                    List<Runnable> queuedTasks = workerPool.shutdownNow();
                    closeQueuedTasks(queuedTasks);
                    closeActiveSockets();
                    try
                    {
                        if(workerPool.awaitTermination(5, TimeUnit.SECONDS))
                        {
                            System.out.println("All worker threads terminated.");
                        }
                        else
                        {
                            System.err.println("Some worker threads are still running.");
                        }
                    }
                    catch(InterruptedException e)
                    {
                        Thread.currentThread().interrupt();
                        System.err.println("Interrupted while verifying worker termination.");
                    }
                }
            }
            catch(InterruptedException e)
            {
                List<Runnable> queuedTasks = workerPool.shutdownNow();
                closeQueuedTasks(queuedTasks);
                closeActiveSockets();
                Thread.currentThread().interrupt();
            }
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

    private void closeQueuedTasks(List<Runnable> queuedTasks)
    {
        for(Runnable task : queuedTasks)
        {
            if(task instanceof ClientTask)
            {
                ClientTask clientTask = (ClientTask) task;
                clientTask.closeSocket();
            }
        }
        
    }

    private void closeActiveSockets()
    {
        for(Socket socket : activeClientSockets)
        {
            try
            {
                socket.close();
            }
            catch(IOException e)
            {
                System.err.println("Failed to close active client socket.");
            }
        }
        activeClientSockets.clear();
    }

    private boolean shouldKeepAlive(HttpRequest request)
    {
        List<String> connectionHeaders =
            request.getHeaders().get("connection");

        boolean closeRequested = false;
        boolean keepAliveRequested = false;

        if(connectionHeaders != null)
        {
            for(String header : connectionHeaders)
            {
                String[] tokens = header.split(",");

                for(String token : tokens)
                {
                    String value = token.trim();

                    if(value.equalsIgnoreCase("close"))
                    {
                        closeRequested = true;
                    }

                    if(value.equalsIgnoreCase("keep-alive"))
                    {
                        keepAliveRequested = true;
                    }
                }
            }
        }

        if(closeRequested)
        {
            return false;
        }

        if(request.getVersion().equals("HTTP/1.1"))
        {
            return true;
        }

        if(request.getVersion().equals("HTTP/1.0"))
        {
            return keepAliveRequested;
        }

        return false;
    }

    private HttpResponse applyConnectionPolicy(
            HttpResponse response,
            boolean keepAlive)
    {
        Map<String, String> headers =
            new HashMap<>(response.getHttpHeaders());

        headers.put(
            "Connection",
            keepAlive ? "keep-alive" : "close"
        );

        return new HttpResponse(
            response.getVersion(),
            response.getStatusCode(),
            response.getReasonPhrase(),
            headers,
            response.getHttpBody()
        );
    }
}
