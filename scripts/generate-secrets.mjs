#!/usr/bin/env node
// Generates strong secrets for local development.
//   node scripts/generate-secrets.mjs          -> print new secrets
//   node scripts/generate-secrets.mjs --write  -> create .env from .env.example with new secrets
//                                                 (refuses to overwrite an existing .env)
import { randomBytes } from 'node:crypto';
import { existsSync, readFileSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = join(dirname(fileURLToPath(import.meta.url)), '..');
const envPath = join(root, '.env');
const examplePath = join(root, '.env.example');

// Hex keeps the DB password free of characters that need escaping in URLs or shells.
const dbPassword = randomBytes(24).toString('hex');
// 64 random bytes, Base64 encoded: well above the 32-byte minimum for HS256.
const jwtSecret = randomBytes(64).toString('base64');

if (!process.argv.includes('--write')) {
  console.log(`DB_PASSWORD / POSTGRES_PASSWORD=${dbPassword}`);
  console.log(`JWT_SECRET=${jwtSecret}`);
  console.log('\nRun with --write to create .env from .env.example.');
  process.exit(0);
}

if (existsSync(envPath)) {
  console.error('.env already exists - not overwriting. Delete it first if you really want new secrets.');
  process.exit(1);
}

const content = readFileSync(examplePath, 'utf8')
  .replace(/^POSTGRES_PASSWORD=.*$/m, `POSTGRES_PASSWORD=${dbPassword}`)
  .replace(/^DB_PASSWORD=.*$/m, `DB_PASSWORD=${dbPassword}`)
  .replace(/^JWT_SECRET=.*$/m, `JWT_SECRET=${jwtSecret}`);

writeFileSync(envPath, content);
console.log('Created .env with fresh secrets (git-ignored).');
