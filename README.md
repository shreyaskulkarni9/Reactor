# Reactor — Multithreaded HTTP/1.1 Server

A custom HTTP/1.1 server built from scratch in Java using TCP sockets, focused on HTTP protocol handling, persistent connections, concurrent request processing, and reliable message parsing.

Reactor explores the internals of HTTP server development without relying on web frameworks or embedded server libraries.

## Overview

Reactor is a multithreaded HTTP/1.1 server that handles raw TCP connections and implements HTTP request parsing, response serialization, routing, and connection management.

The server is designed to handle persistent client connections, fragmented requests, pipelined messages, and chunked request bodies while maintaining bounded resource usage under concurrent load.

## Features

### HTTP/1.1 Protocol Handling
- Custom HTTP request-line and header parsing.
- HTTP response serialization.
- Method-based routing and RESTful CRUD endpoints.
- Support for persistent connections and sequential requests.
- HTTP request pipelining.
- HEAD request handling.
- Content-Length-based body reading.
- Chunked Transfer-Encoding decoding.
- Chunk extensions and trailer validation.
- HTTP message-framing validation.

### TCP Connection Management
- Raw TCP socket communication using Java sockets.
- Handles fragmented headers and request bodies.
- Binary-safe request body processing.
- Preserves unread bytes for subsequent pipelined requests.
- Configurable request-size limits.
- Socket read timeouts.

### Concurrency and Resource Management
- Bounded `ThreadPoolExecutor` for request processing.
- 4 worker threads and a queue capacity of 20 connections.
- HTTP 503 responses when the request queue is saturated.
- Active connection tracking.
- Graceful server shutdown.
- Cleanup of active sockets and worker resources.

### Error Handling
- HTTP 400 — Malformed requests.
- HTTP 404 — Route not found.
- HTTP 405 — Method not allowed.
- HTTP 408 — Request timeout.
- HTTP 413 — Request body exceeds configured limits.
- HTTP 503 — Server overloaded.

## Architecture

The implementation separates protocol parsing, connection buffering, routing, response construction, and request execution.

```text
                    HTTP Client
                         |
                         | TCP Connection
                         v
                  +--------------+
                  |  HttpServer  |
                  +--------------+
                         |
                         v
                  +--------------+
                  | Connection   |
                  | Buffer       |
                  +--------------+
                         |
                         v
                  +--------------+
                  |  HttpParser  |
                  +--------------+
                         |
                         v
                  +--------------+
                  | Request      |
                  | Processing   |
                  +--------------+
                         |
                         v
                  +--------------+
                  | Thread Pool  |
                  +--------------+
                         |
                         v
                  +--------------+
                  | Router       |
                  +--------------+
                         |
                         v
                  +--------------+
                  | HTTP Response|
                  +--------------+
                         |
                         v
                    HTTP Client
```

### Request Processing

1. The server accepts incoming TCP connections.
2. Connections are submitted to a bounded worker pool.
3. The connection buffer accumulates incoming bytes and handles fragmented reads.
4. The HTTP parser identifies the request line, headers, and message body.
5. Request framing is determined using Content-Length or chunked transfer encoding.
6. The router dispatches the request to the appropriate handler.
7. The response is serialized and written to the client.
8. Persistent connections remain available for subsequent requests when permitted by the connection semantics.

## Concurrency Model

Reactor uses a bounded `ThreadPoolExecutor` to prevent unbounded request-processing resource consumption.

| Configuration | Value |
|---|---:|
| Worker threads | 4 |
| Queue capacity | 20 |
| Maximum accepted active/queued work | 24 |
| Next saturated submission | HTTP 503 |

When all worker threads are occupied and the queue is full, additional work is rejected rather than accumulating indefinitely.

## Testing and Validation

The implementation has been tested using Java unit tests and Python-based HTTP socket tests.

| Test area | Validation |
|---|---|
| HTTP socket tests | 48 test cases |
| Timeout handling | Idle and incomplete request scenarios |
| Concurrent clients | 4 simultaneous clients |
| Concurrent CRUD | 400 operations |
| Thread-pool saturation | Rejection of the 25th connection |
| Buffer handling | Fragmented requests and pipelined data |
| Request limits | Body and wire-size boundary checks |

Additional validation covers chunked transfer decoding, trailer parsing, binary-safe request bodies, and preservation of pipelined read-ahead data.

## Technology Stack

- **Language:** Java
- **Networking:** TCP Sockets
- **Concurrency:** ThreadPoolExecutor
- **Protocol:** HTTP/1.1
- **Testing:** JUnit and Python socket-based tests
- **Version Control:** Git and GitHub

## Running the Project

### Prerequisites

- Java Development Kit (JDK)
- Git
- Your project's configured build tool

### Clone the repository

```bash
git clone https://github.com/shreyaskulkarni9/Reactor.git
cd Reactor
```

Open the project in your Java IDE and run the server's main application class.

The server's configured host and port determine where it accepts connections.

*Build and execution commands should be added here to match the repository's actual Maven or Gradle configuration.*

## Example HTTP Requests

Once the server is running, use `curl` to send requests to the routes configured in the application.

```bash
curl.exe -i http://localhost:9090/
```

For a JSON request, use the appropriate implemented CRUD route:

```bash
curl.exe -i -X POST http://localhost:8080/your-route \
  -H "Content-Type: application/json" \
  -d '{"name":"Alice"}'
```

Replace the example route with an actual route registered in the server.

## Design Considerations

Some of the implementation challenges addressed in this project include:

- Correctly identifying HTTP message boundaries over a TCP byte stream.
- Handling fragmented requests without assuming that one socket read equals one HTTP message.
- Preserving unread bytes when multiple requests arrive in a single read.
- Supporting both Content-Length and chunked request-body framing.
- Preventing unbounded resource consumption through bounded concurrency.
- Handling incomplete requests and connection timeouts.
- Managing graceful shutdown while connections and worker threads are active.

## Scope and Limitations

Reactor is an educational implementation of selected HTTP/1.1 server capabilities. It is not intended to claim complete RFC compliance or production readiness.

Protocol support and behavior are limited to the features implemented and tested in this repository.

## Future Improvements

Potential areas for further development include:

- TLS support.
- More comprehensive HTTP protocol conformance testing.
- Additional routing and middleware capabilities.
- Performance benchmarking under sustained load.
- Improved observability and request logging.

## Author

**Shreyas Shrinivas Kulkarni**

- GitHub: https://github.com/shreyaskulkarni9
- Project: https://github.com/shreyaskulkarni9/Reactor

## compile 
javac -cp ".;lib/*" -d out errors\*.java http\*.java routing\*.java server\*.java json\*.java models\*.java repository\*.java ConnectionBufferTest.java
## run
java -cp "out;lib/*" server.HttpServer