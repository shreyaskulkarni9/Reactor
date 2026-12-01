package server;
import errors.*;
import http.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
public class HttpServer {
    public ServerSocket serverSocket;
    private volatile boolean running = false;
    public static void main(String[] args) {
        HttpServer server = new HttpServer();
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
                String message = "Request received!";
                byte[] responseBody = message.getBytes(StandardCharsets.UTF_8);
                HttpResponse response = HttpResponseFactory.create(200,
                    "text/plain; charset=utf-8",
                    responseBody
                );
                ResponseWriter writer = new ResponseWriter();
                byte[] responseBytes = writer.serialize(response);
                OutputStream output = server.getOutputStream();
                output.write(responseBytes);
                output.flush();
            }
            catch(HttpException e)
            {
                 System.err.println("HTTP Error " + e.getStatusCode() + ": " + e.getMessage());
                try {
                    sendErrorResponse(server, e.getStatusCode());
                } catch(IOException ioException) {
                    System.err.println("Failed to send HTTP error response.");
                }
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
    
    private void sendErrorResponse(Socket server, int statusCode) throws IOException {
        byte[] body = ("HTTP Error: " + statusCode + "\n")
                .getBytes(StandardCharsets.UTF_8);

        Map<String, String> additionalHeaders = new HashMap<>();

        if (statusCode == 405) {
            additionalHeaders.put(
                "Allow",
                "GET, HEAD, POST, PUT, DELETE, PATCH, OPTIONS"
            );
        }

        HttpResponse response = HttpResponseFactory.create(
            statusCode,
            "text/plain; charset=utf-8",
            body,
            additionalHeaders
        );

        ResponseWriter writer = new ResponseWriter();
        byte[] responseBytes = writer.serialize(response);

        OutputStream output = server.getOutputStream();
        output.write(responseBytes);
        output.flush();
    }
}
