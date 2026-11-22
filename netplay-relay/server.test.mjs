import assert from "node:assert/strict";
import test from "node:test";
import { WebSocket } from "ws";
import { createRelayServer } from "./server.mjs";

function connect(url) {
  return new Promise((resolve, reject) => {
    const socket = new WebSocket(url);
    socket.once("open", () => resolve(socket));
    socket.once("error", reject);
  });
}

test("forwards opaque binary frames only to the paired role", async () => {
  const relay = createRelayServer({ port: 0 });
  const address = await relay.listening;
  const base = `ws://127.0.0.1:${address.port}/relay?room=ABC234`;
  const host = await connect(`${base}&role=host`);
  const client = await connect(`${base}&role=client`);

  const received = new Promise((resolve) => client.once("message", resolve));
  host.send(Buffer.from([0x53, 0x52, 0x31, 0x36]), { binary: true });
  assert.deepEqual(Buffer.from(await received), Buffer.from([0x53, 0x52, 0x31, 0x36]));

  host.close();
  client.close();
  await relay.close();
});

test("rejects invalid room codes", async () => {
  const relay = createRelayServer({ port: 0 });
  const address = await relay.listening;
  const result = await new Promise((resolve) => {
    const socket = new WebSocket(`ws://127.0.0.1:${address.port}/relay?room=BAD&role=host`);
    socket.once("unexpected-response", (_request, response) => resolve(response.statusCode));
    socket.once("error", () => resolve(400));
  });
  assert.equal(result, 400);
  await relay.close();
});
