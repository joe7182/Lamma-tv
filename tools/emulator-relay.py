"""Lets a real phone reach Lamma's game server inside the Android TV emulator.

The emulator has its own private network, so the phone talks to this computer instead and this script
passes the bytes on. Test use only; a real TV needs none of this.

    adb forward tcp:18765 tcp:8765
    python tools/emulator-relay.py            # listens on 0.0.0.0:8770 -> 127.0.0.1:18765

Stop it with Ctrl+C. Windows may ask once to allow Python through the firewall on private networks.
"""
import socket
import sys
import threading

LISTEN = ("0.0.0.0", int(sys.argv[1]) if len(sys.argv) > 1 else 8770)
TARGET = ("127.0.0.1", int(sys.argv[2]) if len(sys.argv) > 2 else 18765)


def pump(src, dst):
    try:
        while True:
            data = src.recv(65536)
            if not data:
                break
            dst.sendall(data)
    except OSError:
        pass
    finally:
        for s in (src, dst):
            try:
                s.shutdown(socket.SHUT_RDWR)
            except OSError:
                pass
            s.close()


def handle(client, peer):
    try:
        upstream = socket.create_connection(TARGET, timeout=5)
        upstream.settimeout(None)
    except OSError as e:
        print("no emulator behind the relay:", e, flush=True)
        client.close()
        return
    print("phone connected:", peer[0], flush=True)
    threading.Thread(target=pump, args=(client, upstream), daemon=True).start()
    threading.Thread(target=pump, args=(upstream, client), daemon=True).start()


server = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
server.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
server.bind(LISTEN)
server.listen(32)
print("relay %s:%d -> %s:%d" % (LISTEN + TARGET), flush=True)
while True:
    conn, addr = server.accept()
    handle(conn, addr)
