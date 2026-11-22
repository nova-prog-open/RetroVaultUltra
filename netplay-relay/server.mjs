import http from "node:http";
import { fileURLToPath } from "node:url";
import { WebSocket, WebSocketServer } from "ws";

const ROOM_PATTERN = /^[A-HJ-NP-Z2-9]{6}$/;
const MAX_PACKET_BYTES = 2048;
const MAX_ROOMS = Number.parseInt(process.env.MAX_ROOMS ?? "1000", 10);
const ROOM_TTL_MS = Number.parseInt(process.env.ROOM_TTL_MS ?? "7200000", 10);

export function createRelayServer({ port = Number.parseInt(process.env.PORT ?? "8080", 10) } = {}) {
  const rooms = new Map();
  const server = http.createServer((request, response) => {
    if (request.url === "/health") {
      response.writeHead(200, { "content-type": "application/json", "cache-control": "no-store" });
      response.end(JSON.stringify({ ok: true, rooms: rooms.size }));
      return;
    }
    response.writeHead(404).end();
  });
  const wss = new WebSocketServer({ noServer: true, maxPayload: MAX_PACKET_BYTES });

  server.on("upgrade", (request, socket, head) => {
    try {
      const url = new URL(request.url, `http://${request.headers.host ?? "localhost"}`);
      const roomCode = (url.searchParams.get("room") ?? "").toUpperCase();
      const role = url.searchParams.get("role");
      const origin = request.headers.origin ?? "";
      const allowedOrigin = process.env.ALLOWED_ORIGIN ?? "";
      if (url.pathname !== "/relay" || !ROOM_PATTERN.test(roomCode) || !["host", "client"].includes(role)) {
        socket.write("HTTP/1.1 400 Bad Request\r\nConnection: close\r\n\r\n");
        socket.destroy();
        return;
      }
      if (allowedOrigin && origin !== allowedOrigin) {
        socket.write("HTTP/1.1 403 Forbidden\r\nConnection: close\r\n\r\n");
        socket.destroy();
        return;
      }
      if (!rooms.has(roomCode) && rooms.size >= MAX_ROOMS) {
        socket.write("HTTP/1.1 503 Service Unavailable\r\nConnection: close\r\n\r\n");
        socket.destroy();
        return;
      }
      wss.handleUpgrade(request, socket, head, (webSocket) => {
        wss.emit("connection", webSocket, request, { roomCode, role });
      });
    } catch {
      socket.destroy();
    }
  });

  wss.on("connection", (webSocket, _request, identity) => {
    const { roomCode, role } = identity;
    const room = rooms.get(roomCode) ?? { host: null, client: null, createdAt: Date.now() };
    if (room[role]?.readyState === WebSocket.OPEN) {
      webSocket.close(1008, `${role} already connected`);
      return;
    }
    room[role] = webSocket;
    rooms.set(roomCode, room);
    webSocket.isAlive = true;

    webSocket.on("pong", () => { webSocket.isAlive = true; });
    webSocket.on("message", (data, isBinary) => {
      if (!isBinary || data.byteLength === 0 || data.byteLength > MAX_PACKET_BYTES) {
        webSocket.close(1009, "binary packet required");
        return;
      }
      const peer = role === "host" ? room.client : room.host;
      if (peer?.readyState === WebSocket.OPEN) peer.send(data, { binary: true });
    });
    webSocket.on("close", () => {
      if (room[role] === webSocket) room[role] = null;
      if (!room.host && !room.client) rooms.delete(roomCode);
    });
  });

  const heartbeat = setInterval(() => {
    const now = Date.now();
    for (const [code, room] of rooms) {
      for (const peer of [room.host, room.client]) {
        if (!peer) continue;
        if (!peer.isAlive) peer.terminate();
        else {
          peer.isAlive = false;
          peer.ping();
        }
      }
      if (now - room.createdAt > ROOM_TTL_MS) {
        room.host?.close(1000, "room expired");
        room.client?.close(1000, "room expired");
        rooms.delete(code);
      }
    }
  }, 30_000);
  heartbeat.unref();

  const listening = new Promise((resolve, reject) => {
    server.once("error", reject);
    server.listen(port, "0.0.0.0", () => resolve(server.address()));
  });

  async function close() {
    clearInterval(heartbeat);
    for (const room of rooms.values()) {
      room.host?.terminate();
      room.client?.terminate();
    }
    wss.close();
    await new Promise((resolve) => server.close(resolve));
  }

  return { server, listening, close, rooms };
}

if (process.argv[1] === fileURLToPath(import.meta.url)) {
  const relay = createRelayServer();
  const address = await relay.listening;
  console.log(`SuperRetro relay listening on ${address.address}:${address.port}`);
}
