// Verifies that the inline JSON-LD hash in vercel.json's CSP matches the
// built dist/index.html (the script tag is allowed only via that hash).
import fs from 'node:fs';
import crypto from 'node:crypto';

const html = fs.readFileSync('dist/index.html', 'utf8');
const m = html.match(/<script type="application\/ld\+json">([\s\S]*?)<\/script>/);
if (!m) {
  console.error('JSON-LD script missing from dist/index.html');
  process.exit(1);
}
const hash = 'sha256-' + crypto.createHash('sha256').update(m[1]).digest('base64');
const vercel = fs.readFileSync('vercel.json', 'utf8');
if (!vercel.includes(`'${hash}'`)) {
  console.error(`CSP hash mismatch: built JSON-LD hashes to ${hash}, which is not pinned in vercel.json`);
  process.exit(1);
}
console.log('CSP hash OK:', hash);
