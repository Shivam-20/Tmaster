import http from 'node:http';
import { app } from './server.js';

let serverPromise;

function ensureServer() {
  if (!serverPromise) {
    serverPromise = new Promise((resolve, reject) => {
      const server = http.createServer(app);
      server.once('error', reject);
      server.listen(0, '127.0.0.1', () => {
        server.removeListener('error', reject);
        resolve({ server, port: server.address().port });
      });
    });
    serverPromise.catch(() => { serverPromise = undefined; });
  }
  return serverPromise;
}

export default {
  async fetch(request) {
    const { port } = await ensureServer();
    const url = new URL(request.url);
    const headers = {};
    for (const [key, value] of request.headers) headers[key] = value;
    const method = request.method;
    let body;
    if (!['GET', 'HEAD'].includes(method)) {
      body = Buffer.from(await request.arrayBuffer());
      headers['content-length'] = String(body.length);
    }

    const response = await new Promise((resolve, reject) => {
      const req = http.request({
        hostname: '127.0.0.1',
        port,
        path: url.pathname + url.search,
        method,
        headers,
      }, (res) => {
        const chunks = [];
        res.on('data', chunk => chunks.push(chunk));
        res.on('end', () => resolve({ status: res.statusCode ?? 502, headers: res.headers, body: Buffer.concat(chunks) }));
        res.on('error', reject);
      });
      req.on('error', reject);
      if (body !== undefined) req.write(body);
      req.end();
    });

    const outHeaders = new Headers();
    for (const [key, value] of Object.entries(response.headers)) {
      if (value == null) continue;
      if (Array.isArray(value)) for (const item of value) outHeaders.append(key, item);
      else outHeaders.set(key, value);
    }
    return new Response(response.body, { status: response.status, headers: outHeaders });
  },
};
