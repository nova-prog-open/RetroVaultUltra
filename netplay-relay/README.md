# SuperRetro Netplay Relay

Relay WebSocket mínimo para dos participantes por sala. No interpreta ni
persiste los paquetes Libretro; únicamente reenvía tramas binarias de hasta
2 KB entre los roles `host` y `client`.

## Desarrollo local

```powershell
npm install
npm test
$env:PORT=8080
npm start
```

Configura la app con:

```properties
superretro.relayUrl=wss://relay.ejemplo.com/relay
```

En producción debe publicarse detrás de TLS (`wss://`). Las variables
opcionales son `MAX_ROOMS`, `ROOM_TTL_MS` y `ALLOWED_ORIGIN`. TURN/WebRTC no
es necesario para este modo relay: ambos clientes realizan una conexión WebSocket
saliente, lo que funciona detrás de NAT/4G/5G a cambio de que el tráfico pase
por el servidor.
