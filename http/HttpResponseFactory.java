
package http;

import java.util.HashMap;
import java.util.Map;
import com.fasterxml.jackson.core.JsonProcessingException;
import json.JsonUtil;
import java.nio.charset.StandardCharsets;

public class HttpResponseFactory {

    public static HttpResponse create(
            int statusCode,
            String contentType,
            byte[] body) {

        return create(statusCode, contentType, body, new HashMap<>());
    }

    public static HttpResponse create(
            int statusCode,
            String contentType,
            byte[] body,
            Map<String, String> additionalHeaders) {

        String reasonPhrase;

        switch (statusCode) {
            case 200: reasonPhrase = "OK"; break;
            case 201: reasonPhrase = "Created"; break;
            case 204: reasonPhrase = "No Content"; break;
            case 400: reasonPhrase = "Bad Request"; break;
            case 404: reasonPhrase = "Not Found"; break;
            case 405: reasonPhrase = "Method Not Allowed"; break;
            case 408: reasonPhrase = "Request Timeout";break;
            case 409: reasonPhrase = "Conflict"; break;
            case 413: reasonPhrase = "Content Too Large"; break;
            case 415: reasonPhrase = "Unsupported Media Type"; break;
            case 431: reasonPhrase = "Request Header Fields Too Large"; break;
            case 500: reasonPhrase = "Internal Server Error"; break;
            case 501: reasonPhrase = "Not Implemented"; break;
            case 502: reasonPhrase = "Bad Gateway"; break;
            case 503: reasonPhrase = "Service Unavailable"; break;
            case 504: reasonPhrase = "Gateway Timeout"; break;

            default:
                throw new IllegalArgumentException(
                    "Unsupported HTTP status code: " + statusCode
                );
        }

        if (additionalHeaders == null) {
            throw new IllegalArgumentException(
                "Additional headers cannot be null"
            );
        }

        if (body == null) {
            body = new byte[0];
        }

        if (statusCode == 204) {
            body = new byte[0];
            contentType = null;
        }

        Map<String, String> headers = new HashMap<>();


        if (contentType != null) {
            headers.put("Content-Type", contentType);
        }


        if (statusCode != 204) {
            headers.put(
                "Content-Length",
                String.valueOf(body.length)
            );
        }

        headers.put("Connection", "close");

        for (Map.Entry<String, String> entry : additionalHeaders.entrySet()) {

            String name = entry.getKey();

            if (name == null || entry.getValue() == null) {
                throw new IllegalArgumentException(
                    "Additional header names and values cannot be null"
                );
            }

            if (name.equalsIgnoreCase("Content-Length")
                    || name.equalsIgnoreCase("Content-Type")
                    || name.equalsIgnoreCase("Connection")) {
                throw new IllegalArgumentException(
                    "Cannot override automatically managed header: " + name
                );
            }

            headers.put(name, entry.getValue());
        }

        return new HttpResponse(
            "HTTP/1.1",
            statusCode,
            reasonPhrase,
            headers,
            body
        );
    }
    public static HttpResponse createJson(
                int statusCode,
                Object object
        ) throws JsonProcessingException {

            String json = JsonUtil.toJson(object);

            byte[] body = json.getBytes(StandardCharsets.UTF_8);

            return create(
                statusCode,
                "application/json",
                body
            );
        }

        public static HttpResponse create(
                int statusCode,
                String contentType,
                byte[] body,
                Map<String, String> additionalHeaders,
                boolean keepAlive) {

            HttpResponse response = create(
                statusCode,
                contentType,
                body,
                additionalHeaders
            );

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
