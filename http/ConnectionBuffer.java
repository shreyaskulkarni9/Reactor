package http;
import errors.HttpBodyException;
import errors.HttpHeaderException;
import java.io.*;
import java.util.Arrays;
import java.util.Set;
public class ConnectionBuffer {
    public static class ChunkedBodyResult {
        private final byte[] body;
        private final int bytesConsumed;
        public ChunkedBodyResult(byte[] body, int bytesConsumed) {
            this.body = body.clone();
            this.bytesConsumed = bytesConsumed;
        }

        public byte[] getBody() {
            return body.clone();
        }

        public int getBytesConsumed() {
            return bytesConsumed;
        }
    }
    private static class InternalBuffer extends ByteArrayOutputStream {

        public byte[] getInternalBuffer() {
            return this.buf;
        }
    }
    private static final int MAX_HEADER_SIZE = 16*1024;
    private static final int READ_BUFFER_SIZE = 1024;
    private final InternalBuffer buffer = new InternalBuffer();
    private static final long MAX_BODY_SIZE = 1024 * 1024; 
    private static final long MAX_CHUNKED_WIRE_SIZE = 8L * 1024 * 1024;
    public void readMore(InputStream input) throws IOException {
        readMore(input, READ_BUFFER_SIZE);
    }

    private void readMore(InputStream input, int maxBytes)
            throws IOException {

        if (maxBytes <= 0) {
            return;
        }

        byte[] temp = new byte[Math.min(READ_BUFFER_SIZE, maxBytes)];

        int bytesRead;

        do {
            bytesRead = input.read(temp);
        } while (bytesRead == 0);

        if (bytesRead == -1) {
            throw new EOFException("End of stream reached");
        }

        buffer.write(temp, 0, bytesRead);
    }
    public int findHeaderEnd() {
        byte[] data = buffer.getInternalBuffer();
        int size = buffer.size();

        for (int i = 0; i < size - 3; i++) {
            if (data[i] == 13 && data[i + 1] == 10
                    && data[i + 2] == 13 && data[i + 3] == 10) {
                return i + 4;
            }
        }

        return -1;
    }
    
    public int readHeaders(InputStream input) throws IOException, HttpHeaderException {

        while (true) {

            int headerEnd = findHeaderEnd();

            if (headerEnd != -1) {

                byte[] headers = getHeaders(headerEnd);

                if (headers.length > MAX_HEADER_SIZE) {
                    throw new HttpHeaderException(
                        "Request headers exceed maximum allowed size",
                        431
                    );
                }

                return headerEnd;
            }

            if (buffer.size() >= MAX_HEADER_SIZE) {
                throw new HttpHeaderException(
                    "Request headers exceed maximum allowed size",
                    431
                );
            }

            readMore(input);
        }
    }

    public byte[] getHeaders(int headerEnd)
    {
        byte[] data = buffer.getInternalBuffer();
        return Arrays.copyOfRange(data, 0, headerEnd);
    }
    public byte[] getBody(int headerEnd) {
        byte[] data = buffer.getInternalBuffer();
        return Arrays.copyOfRange(data, headerEnd, buffer.size());
    }
    public void consumeHeaders(int headerEnd)
    {
        byte[] remaining = getBody(headerEnd);

        buffer.reset();
        buffer.write(remaining, 0, remaining.length);
    }
    public byte[] readBody(int headerEnd, InputStream input,int contentLength) throws HttpBodyException,IOException
    {
        if(headerEnd < 0 || headerEnd > buffer.size())throw new IOException("Invalid header boundary");
        if(contentLength < 0) throw new IOException("Invalid content length");
        if(contentLength > MAX_BODY_SIZE) throw new HttpBodyException("Content length exceeds maximum limit",413);
        while(buffer.size() - headerEnd < contentLength)
        {
            try{readMore(input);}
            catch(EOFException e)
            {
                throw new HttpBodyException("Unexpected end of stream while reading body",400);
            }
        }
        byte[] body = buffer.toByteArray();
        return Arrays.copyOfRange(body, headerEnd, headerEnd + contentLength);
    }
    public void consumeRequest(int totalBytes) {
        int currentSize = buffer.size();

        if (totalBytes < 0 || totalBytes > currentSize) {
            throw new IllegalArgumentException("Invalid request boundary");
        }

        byte[] data = buffer.toByteArray();

        buffer.reset();

        buffer.write(data, totalBytes, currentSize - totalBytes);
    }

    
    public ChunkedBodyResult readChunkedBody(
        InputStream input,
        Set<String> connectionOptions)
            throws IOException, HttpBodyException {

        ByteArrayOutputStream decodedBody = new ByteArrayOutputStream();

        int cursor = 0;
        long totalBodySize = 0;
        long totalTrailerSize = 0;

        while (true) {

            String sizeLine = readChunkLine(input, cursor, 1024);
            cursor += sizeLine.length() + 2;

            checkChunkedWireLimit(cursor);

            String sizePart = sizeLine.split(";", 2)[0];

            if (sizePart.isEmpty() || !sizePart.matches("[0-9A-Fa-f]+")) {
                throw new HttpBodyException("Invalid chunk size", 400);
            }

            validateChunkExtensions(sizeLine);

            long chunkSize;

            try {
                chunkSize = Long.parseLong(sizePart, 16);
            } catch (NumberFormatException e) {
                throw new HttpBodyException(
                    "Chunk size exceeds supported numeric range",
                    413
                );
            }

            if (chunkSize == 0) {
                break;
            }

            if (chunkSize > MAX_BODY_SIZE - totalBodySize) {
                throw new HttpBodyException(
                    "Chunked body exceeds maximum limit", 413
                );
            }

            long requiredBytes =
                    (long) cursor + chunkSize + 2;

            checkChunkedWireLimit(requiredBytes);

            if (requiredBytes > Integer.MAX_VALUE) {
                throw new HttpBodyException("Chunk size is too large", 413);
            }

            ensureChunkBytes(input, (int) requiredBytes);

            byte[] data = buffer.getInternalBuffer();

            int terminator = cursor + (int) chunkSize;

            if (data[terminator] != 13 || data[terminator + 1] != 10) {
                throw new HttpBodyException(
                    "Invalid chunk data terminator", 400
                );
            }

            decodedBody.write(data, cursor, (int) chunkSize);

            totalBodySize += chunkSize;
            cursor = (int) requiredBytes;
        }

        while (true) {

            String trailer = readChunkLine(input, cursor, 8192);

            cursor += trailer.length() + 2;
            totalTrailerSize += trailer.length() + 2;

            checkChunkedWireLimit(cursor);

            if (totalTrailerSize > MAX_HEADER_SIZE) {
                throw new HttpBodyException(
                    "Chunk trailers exceed maximum limit", 431
                );
            }

            if (trailer.isEmpty()) {
                break;
            }

            validateChunkTrailer(trailer, connectionOptions);
        }

        return new ChunkedBodyResult(
            decodedBody.toByteArray(),
            cursor
        );
    }

    private void checkChunkedWireLimit(long size)
            throws HttpBodyException {

        if (size > MAX_CHUNKED_WIRE_SIZE) {
            throw new HttpBodyException(
                "Encoded chunked body exceeds maximum limit", 413
            );
        }
    }


    private String readChunkLine(
            InputStream input,
            int offset,
            int maxLineLength
    ) throws IOException, HttpBodyException {

        while (true) {

            byte[] data = buffer.getInternalBuffer();
            int size = buffer.size();

            for (int i = offset; i < size - 1; i++) {

                if (data[i] == 13 && data[i + 1] == 10) {

                    int lineLength = i - offset;

                    if (lineLength > maxLineLength) {
                        throw new HttpBodyException(
                                "Chunk line exceeds maximum length", 400
                        );
                    }

                    return new String(
                            data,
                            offset,
                            lineLength,
                            java.nio.charset.StandardCharsets.ISO_8859_1
                    );
                }
            }

            if (size - offset > maxLineLength) {
                throw new HttpBodyException(
                        "Chunk line exceeds maximum length", 400
                );
            }

            ensureChunkBytes(input, size + 1);
        }
    }

    private void ensureChunkBytes(InputStream input, int requiredBytes)
        throws IOException, HttpBodyException {

    while (buffer.size() < requiredBytes) {
        try {
            readMore(input);
        } catch (EOFException e) {
            throw new HttpBodyException(
                "Unexpected end of chunked request body", 400
            );
        }
    }
}

    private void validateChunkTrailer(
        String trailer,
        Set<String> connectionOptions)
            throws HttpBodyException {

        int colon = trailer.indexOf(':');

        if (colon <= 0) {
            throw new HttpBodyException(
                "Invalid chunk trailer", 400
            );
        }

        String name = trailer.substring(0, colon);
        String value = trailer.substring(colon + 1);

        if (!name.matches("^[!#$%&'*+.^_`|~0-9a-zA-Z-]+$")) {
            throw new HttpBodyException(
                "Invalid trailer name", 400
            );
        }

        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);

            if (!(c == '\t' || (c >= 32 && c <= 126)
                    || (c >= 128 && c <= 255))) {
                throw new HttpBodyException(
                    "Invalid trailer value", 400
                );
            }
        }

        String normalizedName = name.toLowerCase(
            java.util.Locale.ROOT
        );
        if (connectionOptions.contains(normalizedName)) {
            throw new HttpBodyException(
                "Trailer field nominated by Connection header",
                400
            );
        }
        if (normalizedName.equals("content-length")
            || normalizedName.equals("transfer-encoding")
            || normalizedName.equals("host")
            || normalizedName.equals("trailer")
            || normalizedName.equals("connection")
            || normalizedName.equals("keep-alive")
            || normalizedName.equals("upgrade")
            || normalizedName.equals("te")
            || normalizedName.equals("proxy-authenticate")
            || normalizedName.equals("proxy-authorization")
            || normalizedName.equals("authorization")
            || normalizedName.equals("content-type")
            || normalizedName.equals("content-encoding")
            || normalizedName.equals("content-range")) {
        throw new HttpBodyException(
            "Forbidden trailer field", 400
        );
    }
    }


    private void validateChunkExtensions(String sizeLine)
            throws HttpBodyException {

        int semicolon = sizeLine.indexOf(';');

        // No extensions.
        if (semicolon == -1) {
            return;
        }

        int i = semicolon;

        while (i < sizeLine.length()) {

            // Every extension must begin with ';'.
            if (sizeLine.charAt(i) != ';') {
                throw new HttpBodyException("Invalid chunk extension", 400);
            }

            i++;

            // Parse extension name.
            int nameStart = i;

            while (i < sizeLine.length()
                    && isTokenCharacter(sizeLine.charAt(i))) {
                i++;
            }

            if (i == nameStart) {
                throw new HttpBodyException(
                        "Invalid chunk extension name", 400);
            }

            // Optional value.
            if (i < sizeLine.length() && sizeLine.charAt(i) == '=') {

                i++;

                if (i >= sizeLine.length()) {
                    throw new HttpBodyException(
                            "Missing chunk extension value", 400);
                }

                if (sizeLine.charAt(i) == '"') {
                    i = parseQuotedExtensionValue(sizeLine, i);
                } else {

                    int valueStart = i;

                    while (i < sizeLine.length()
                            && isTokenCharacter(sizeLine.charAt(i))) {
                        i++;
                    }

                    if (i == valueStart) {
                        throw new HttpBodyException(
                                "Invalid chunk extension value", 400);
                    }
                }
            }

            // Next character must be another ';' or end of line.
            if (i < sizeLine.length() && sizeLine.charAt(i) != ';') {
                throw new HttpBodyException(
                        "Invalid chunk extension syntax", 400);
            }
        }
    }

    private int parseQuotedExtensionValue(String line, int start)
            throws HttpBodyException {

        int i = start + 1;

        while (i < line.length()) {

            char c = line.charAt(i);

            if (c == '"') {
                return i + 1;
            }

            if (c == '\\') {

                i++;

                if (i >= line.length()) {
                    throw new HttpBodyException(
                            "Invalid quoted extension value", 400);
                }

                char escaped = line.charAt(i);

                if (!(escaped == '\t'
                        || escaped == ' '
                        || (escaped >= '!' && escaped <= '~')
                        || (escaped >= 128 && escaped <= 255))) {
                    throw new HttpBodyException(
                            "Invalid quoted extension escape", 400);
                }

                i++;
                continue;
            }

            if (!(c == '\t'
                    || c == ' '
                    || c == '!'
                    || (c >= '#' && c <= '[')
                    || (c >= ']' && c <= '~')
                    || (c >= 128 && c <= 255))) {
                throw new HttpBodyException(
                        "Invalid quoted extension character", 400);
            }

            i++;
        }

        throw new HttpBodyException(
                "Unterminated quoted extension value", 400);
    }

    private boolean isTokenCharacter(char c) {

        return (c >= 'A' && c <= 'Z')
                || (c >= 'a' && c <= 'z')
                || (c >= '0' && c <= '9')
                || "!#$%&'*+-.^_`|~".indexOf(c) >= 0;
    }
}
