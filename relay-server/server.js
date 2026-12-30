#!/usr/bin/env node
// خادم ترحيل بسيط للعب «المحارب صابر» عبر الإنترنت (TCP JSON لكل سطر)
// التشغيل: node server.js [PORT]
'use strict';
const net = require('net');
const PORT = Number(process.argv[2] || process.env.PORT || 5556);
const rooms = new Map();
let seq = 1;

function send(sock, obj) {
  if (!sock.destroyed) sock.write(JSON.stringify(obj) + '\n');
}

function broadcast(room, obj, except) {
  for (const peer of room.peers) {
    if (peer.sock !== except) send(peer.sock, obj);
  }
}

const server = net.createServer((sock) => {
  sock.setEncoding('utf8');
  sock.setNoDelay(true);
  const id = 'c' + (seq++);
  let room = null;
  let buffer = '';

  sock.on('data', (chunk) => {
    buffer += chunk;
    let idx;
    while ((idx = buffer.indexOf('\n')) >= 0) {
      const line = buffer.slice(0, idx).trim();
      buffer = buffer.slice(idx + 1);
      if (!line || line.length > 65536) continue;
      let msg;
      try { msg = JSON.parse(line); } catch (_) { continue; }

      if (msg.t === 'room') {
        const code = String(msg.code || '').replace(/[^A-Za-z0-9]/g, '').slice(0, 8).toUpperCase();
        if (msg.action === 'create') {
          if (!code || rooms.has(code)) {
            send(sock, { t: 'room', action: 'error', reason: 'رمز الغرفة مستخدم أو غير صالح' });
            continue;
          }
          room = { code, hostId: id, peers: [{ id, sock }] };
          rooms.set(code, room);
          send(sock, { t: 'room', action: 'created', code });
          console.log(`room created ${code} by ${id}`);
        } else if (msg.action === 'join') {
          const target = rooms.get(code);
          if (!target) {
            send(sock, { t: 'room', action: 'error', reason: 'الغرفة غير موجودة' });
            continue;
          }
          room = target;
          room.peers.push({ id, sock });
          send(sock, { t: 'room', action: 'joined', code, hostId: room.hostId });
          broadcast(room, { t: 'peer', action: 'join', id }, sock);
          console.log(`${id} joined ${code}`);
        }
        continue;
      }

      if (room) {
        msg.from = id;
        broadcast(room, msg, sock);
      }
    }
  });

  sock.on('close', () => {
    if (!room) return;
    room.peers = room.peers.filter((p) => p.id !== id);
    broadcast(room, { t: 'peer', action: 'leave', id });
    if (id === room.hostId) {
      broadcast(room, { t: 'room', action: 'closed', reason: 'أغلق المضيف الغرفة' });
      rooms.delete(room.code);
      console.log(`room ${room.code} closed`);
    } else {
      console.log(`${id} left ${room.code}`);
    }
  });
});

server.listen(PORT, '0.0.0.0', () => {
  console.log(`Muharib Saber relay listening on 0.0.0.0:${PORT}`);
});
