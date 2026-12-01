
import socket

large_value = b"A" * (17 * 1024)

request = (
    b"GET / HTTP/1.1\r\n"
    b"Host: localhost\r\n"
    b"X-Large: " + large_value + b"\r\n"
    b"\r\n"
)

with socket.create_connection(("localhost", 8080)) as s:
    s.sendall(request)
    response = s.recv(4096)

print(response.decode("iso-8859-1"))
