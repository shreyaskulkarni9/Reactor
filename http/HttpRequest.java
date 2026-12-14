package http;
import errors.*;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import json.JsonUtil;
import com.fasterxml.jackson.core.JsonProcessingException;

public class HttpRequest
{
    private final String httpMethod;
    private final String httpVersion;
    private final Map<String,List<String>> httpHeaders;
    private final String requestTarget;
    private final byte[] httpBody;
    private final String path;
    private final String queryString;
    private final Map<String, List<String>> queryParams;
    private Map<String, String> pathParams = Collections.emptyMap();

    public HttpRequest(String httpMethod,String httpVersion, String requestTarget,byte[] httpBody,Map<String,List<String>> httpHeaders) throws HttpQueryException
    {
        this.httpMethod = httpMethod;
        this.httpVersion = httpVersion;
        Map<String, List<String>> copy = new HashMap<>();
        for (Map.Entry<String, List<String>> entry : httpHeaders.entrySet())
        {
            copy.put(entry.getKey(),Collections.unmodifiableList(new ArrayList<>(entry.getValue())));
        }
        this.httpHeaders = Collections.unmodifiableMap(copy);
        this.requestTarget = requestTarget;
        this.httpBody = httpBody.clone();
        int queryIndex = requestTarget.indexOf('?');
        if (queryIndex == -1) {
            this.path = requestTarget;
            this.queryString = "";
        } else {
            this.path = requestTarget.substring(0, queryIndex);
            this.queryString = requestTarget.substring(queryIndex + 1);
        }
        this.queryParams = new HashMap<>();
        if (!queryString.isEmpty()) {
            try
            {
                String[] pairs = queryString.split("&");

                for (String pair : pairs) {
                    String[] parts = pair.split("=", 2);

                    String key = URLDecoder.decode(
                        parts[0], StandardCharsets.UTF_8
                    );

                    String value = parts.length > 1
                        ? URLDecoder.decode(parts[1], StandardCharsets.UTF_8)
                        : "";

                    queryParams
                        .computeIfAbsent(key, k -> new ArrayList<>())
                        .add(value);
                }
            }
            catch (IllegalArgumentException e)
            {
                throw new HttpQueryException("Invalid query string: " + queryString);
            }
        }
    }
    public void setPathParams(Map<String, String> params) {
        this.pathParams = Collections.unmodifiableMap(
            new HashMap<>(params)
        );
    }
    
    public String getMethod()
    {
        return httpMethod;
    }
    public String getVersion()
    {
        return httpVersion;
    }
    public String getRequestTarget()
    {
        return requestTarget;
    }
    public Map<String,List<String>> getHeaders()
    {
        return httpHeaders;
    }

    public String getContentType() throws HttpBadRequestException {

        List<String> values = httpHeaders.get("content-type");

        if (values == null || values.isEmpty()) {
            return null;
        }

        if (values.size() > 1) {
            throw new HttpBadRequestException(
                "Multiple Content-Type headers are not allowed"
            );
        }

        return values.get(0);
    }

    public void requireJsonContentType()
            throws HttpUnsupportedMediaTypeException,HttpBadRequestException {

        String contentType = getContentType();

        if (contentType == null ||
                !contentType.split(";", 2)[0].trim()
                        .equalsIgnoreCase("application/json")) {

            throw new HttpUnsupportedMediaTypeException(
                "Content-Type must be application/json"
            );
        }
    }
    public byte[] getBody()
    {
        return httpBody.clone();
    }
    public String getPath() {
        return path;
    }

    public String getQueryString() {
        return queryString;
    }

    public List<String> getQueryParams(String key) {
        List<String> values = queryParams.get(key);

        if (values == null) {
            return Collections.emptyList();
        }

        return Collections.unmodifiableList(values);
    }

    public String getPathParam(String key) {
        return pathParams.get(key);
    }
    public <T> T getJsonBody(Class<T> clazz)
            throws HttpException {

        requireJsonContentType();

        String json = new String(httpBody, StandardCharsets.UTF_8);

        try {
            return JsonUtil.fromJson(json, clazz);
        }
        catch (JsonProcessingException e) {
            e.printStackTrace();
            throw new HttpBadRequestException("Malformed JSON request body");
        }
    }
}