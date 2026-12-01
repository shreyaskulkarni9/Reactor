
import socket

body = b"A" * (1024 * 1024 + 1)

headers = (
    b"POST / HTTP/1.1\r\n"
    b"Host: localhost\r\n"
    b"Content-Length: " + str(len(body)).encode() + b"\r\n"
    b"\r\n"
)

with socket.create_connection(("localhost", 8080), timeout=5) as s:
    s.sendall(headers + body)

    response = b""

    while True:
        data = s.recv(4096)
        if not data:
            break
        response += data

print(response.decode("iso-8859-1"))
