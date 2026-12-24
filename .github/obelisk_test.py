"""Checks over RCON, on a running server, that an obelisk shoots a hostile mob in range and spares others."""
import socket
import struct
import sys
import time

sock = socket.create_connection(("127.0.0.1", 25575), timeout=30)


def read_exact(n):
    data = b""
    while len(data) < n:
        chunk = sock.recv(n - len(data))
        if not chunk:
            sys.exit("RCON connection closed")
        data += chunk
    return data


def packet(kind, body):
    payload = struct.pack("<ii", 1, kind) + body.encode() + b"\0\0"
    sock.sendall(struct.pack("<i", len(payload)) + payload)
    reply = read_exact(struct.unpack("<i", read_exact(4))[0])
    if struct.unpack("<i", reply[:4])[0] == -1:
        sys.exit("RCON login failed")
    return reply[8:-2].decode()


def run(command):
    reply = packet(2, command)
    print(f"> {command}\n  {reply}", flush=True)
    return reply


def alive(tag):
    return "passed" in run(f"execute if entity @e[tag={tag}]").lower()


def summon(mob, x, tag):
    run(f'summon {mob} {x} 200 8 {{NoAI:1b,NoGravity:1b,PersistenceRequired:1b,Tags:["{tag}"]}}')
    if not alive(tag):
        sys.exit(f"Could not summon {tag}")


packet(3, "boottest")
run("forceload add 0 0 63 15")
time.sleep(5)
# Mobs first, so each is seen alive before there is an obelisk. Husks don't burn in daylight.
summon("minecraft:husk", 14, "near")
summon("minecraft:cow", 5, "cow")
summon("minecraft:husk", 50, "far")
# Lower half first: placing the upper half then tells the lower half that its partner is there.
run("setblock 8 200 8 laser_obelisk:laser_obelisk[half=lower]")
run("setblock 8 201 8 laser_obelisk:laser_obelisk[half=upper]")
time.sleep(10)
near, cow, far = alive("near"), alive("cow"), alive("far")
if near or not cow or not far:
    sys.exit(f"Wrong result: near husk alive={near}, cow alive={cow}, out-of-range husk alive={far}")
print("The obelisk shot the husk in range and spared the cow and the out-of-range husk")
