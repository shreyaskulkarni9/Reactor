package http;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class ResponseWriter {

    
    public byte[] serialize(HttpResponse response) {
        return serialize(response, false);
    }

    public byte[] serialize(HttpResponse response, boolean headRequest) {
        if (response == null) {
            throw new IllegalArgumentException("HttpResponse cannot be null");
        }

        boolean hasContentLength = response.getHttpHeaders()
                .keySet()
                .stream()
                .anyMatch(name -> name.equalsIgnoreCase("Content-Length"));

        if (response.getStatusCode() == 204) {
            if (response.getHttpBody().length != 0 || hasContentLength) {
                throw new IllegalArgumentException(
                        "204 responses cannot contain a body or Content-Length"
                );
            }
        }

        validateContentLength(response);
        validateStatusLine(response);
        validateHeaders(response);

        String statusLine = response.getVersion() + " "
                + response.getStatusCode() + " "
                + response.getReasonPhrase() + "\r\n";

        StringBuilder headers = new StringBuilder();

        for (Map.Entry<String, String> entry : response.getHttpHeaders().entrySet()) {
            headers.append(entry.getKey())
                .append(": ")
                .append(entry.getValue())
                .append("\r\n");
        }

        headers.append("\r\n");

        String responseHeaders = statusLine + headers;
        byte[] body = response.getHttpBody();

        byte[] respHeaders =
                responseHeaders.getBytes(StandardCharsets.ISO_8859_1);

        ByteArrayOutputStream output = new ByteArrayOutputStream(
                respHeaders.length + (headRequest ? 0 : body.length)
        );

        try {
            output.write(respHeaders);

            if (!headRequest) {
                output.write(body);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Failed to serialize response", e);
        }

        return output.toByteArray();
    }

    private boolean isValidHeaderName(String name) {
        if(name.matches("^[!#$%&'*+.^_`|~0-9a-zA-Z-]+$"))
        {
            return true;
        }
        return false;
    }
    private boolean isValidHeaderValue(String value) {
        for(int i=0;i<value.length();i++)
        {
            char c = value.charAt(i);
            boolean isvalid = c=='\t' || (c>=0x20 && c<=0x7E) || (c>=0x80 && c<=0xFF);
            if(!isvalid)
            {
                return false;
            }
        }
        return true;
    }
    private void validateHeaders(HttpResponse response) {
        if (response.getHttpHeaders() == null) {
            throw new IllegalArgumentException("HTTP headers cannot be null");
        }
        Map<String, String> headers = response.getHttpHeaders();
        Set<String> seenHeaders = new HashSet<>();
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            if (entry.getKey() == null || entry.getValue() == null) {
                throw new IllegalArgumentException(
                        "HTTP header keys and values cannot be null"
                );
            }
            String name = entry.getKey();
            String value = entry.getValue();
            if (!isValidHeaderName(name)) {
                throw new IllegalArgumentException("Invalid HTTP header name");
            }
            if (!isValidHeaderValue(value)) {
                throw new IllegalArgumentException("Invalid HTTP header value");
            }
            
            String normalizedName = name.toLowerCase(Locale.ROOT);
            if (!seenHeaders.add(normalizedName)) {
                throw new IllegalArgumentException(
                        "Duplicate HTTP header: " + name
                );
            }
        }
    }
    private void  validateStatusLine(HttpResponse response)
    {
        if(!isValidVersion(response.getVersion()) || !isValidStatusCode(response.getStatusCode()) || !isValidReasonPhrase(response.getReasonPhrase()))
        {
            throw new IllegalArgumentException("Invalid Status Line");
        }
    }
    private boolean isValidVersion(String version)
    {
        return version!= null && (version.equals("HTTP/1.1") || version.equals("HTTP/1.0")) ;
    }
    private boolean isValidStatusCode(int code)
    {
        if(code>=100 && code<=599) return true;
        return false;
    }
    private boolean isValidReasonPhrase(String phrase)
    {
        if (phrase == null) {
            return false;
        }
        for (int i = 0; i < phrase.length(); i++) {
            char c = phrase.charAt(i);
            boolean valid = c == '\t'
                    || (c >= 0x20 && c <= 0x7E) || (c >= 0x80 && c<=0xFF);
            if (!valid) {
                return false;
            }
        }
        return true;
    }
    private void validateContentLength(HttpResponse response) {
        String contentLength = null;

        for (Map.Entry<String, String> entry : response.getHttpHeaders().entrySet()) {
            if (entry.getKey().equalsIgnoreCase("Content-Length")) {
                if (contentLength != null) {
                    throw new IllegalArgumentException("Duplicate Content-Length header");
                }
                contentLength = entry.getValue();
            }
        }

        if (contentLength != null) {
            try {
                long declaredLength = Long.parseLong(contentLength);

                if (declaredLength < 0 || declaredLength != response.getHttpBody().length) {
                    throw new IllegalArgumentException("Content-Length does not match body length");
                }
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Invalid Content-Length", e);
            }
        }
    }
}