import socket

for port in (5432, 6379, 8000):
    sock = socket.socket()
    sock.settimeout(1.5)
    try:
        sock.connect(("127.0.0.1", port))
        print(port, "open")
    except OSError as exc:
        print(port, "closed", exc)
    finally:
        sock.close()
