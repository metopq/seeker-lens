/**
 * Zero-dependency Node.js CoinGecko Proxy for SeekerLens.
 * Keeps COINGECKO_API_KEY strictly on the server and off the Android APK.
 *
 * Usage:
 *   COINGECKO_API_KEY=CG-xxxx COINGECKO_API_TIER=demo node backend/node-proxy/server.mjs
 */
import http from 'node:http';

const PORT = Number(process.env.PORT || 8787);
const API_KEY = process.env.COINGECKO_API_KEY || '';
const TIER = (process.env.COINGECKO_API_TIER || 'demo').toLowerCase();

const UPSTREAM_HOST = TIER === 'pro'
  ? 'https://pro-api.coingecko.com/api/v3'
  : 'https://api.coingecko.com/api/v3';

const AUTH_HEADER = TIER === 'pro' ? 'x-cg-pro-api-key' : 'x-cg-demo-api-key';

const ALLOWED_PREFIXES = ['/onchain/networks/solana/', '/simple/', '/coins/solana/'];

const server = http.createServer(async (req, res) => {
  res.setHeader('Access-Control-Allow-Origin', '*');
  res.setHeader('Access-Control-Allow-Methods', 'GET, OPTIONS');

  if (req.method === 'OPTIONS') {
    res.writeHead(204);
    res.end();
    return;
  }

  if (req.method !== 'GET' || !req.url) {
    res.writeHead(405, { 'Content-Type': 'application/json' });
    res.end(JSON.stringify({ error: 'Method not allowed' }));
    return;
  }

  if (req.url === '/health') {
    res.writeHead(200, { 'Content-Type': 'application/json' });
    res.end(JSON.stringify({ ok: true, tier: TIER, hasKey: Boolean(API_KEY) }));
    return;
  }

  if (!ALLOWED_PREFIXES.some((prefix) => req.url.startsWith(prefix))) {
    res.writeHead(403, { 'Content-Type': 'application/json' });
    res.end(JSON.stringify({ error: 'Path not allowed by SeekerLens proxy' }));
    return;
  }

  try {
    const headers = { Accept: 'application/json' };
    if (API_KEY) headers[AUTH_HEADER] = API_KEY;

    const upstream = await fetch(`${UPSTREAM_HOST}${req.url}`, { headers });
    const text = await upstream.text();
    res.writeHead(upstream.status, {
      'Content-Type': upstream.headers.get('content-type') || 'application/json',
      'Cache-Control': 'public, max-age=30'
    });
    res.end(text);
  } catch (err) {
    res.writeHead(502, { 'Content-Type': 'application/json' });
    res.end(JSON.stringify({ error: String(err) }));
  }
});

server.listen(PORT, () => {
  console.log(`SeekerLens CoinGecko proxy listening on http://0.0.0.0:${PORT} (tier=${TIER})`);
});
