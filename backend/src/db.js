import mysql from 'mysql2/promise';
import 'dotenv/config';
import { readFileSync } from 'node:fs';

export const db = mysql.createPool({
  host: process.env.DB_HOST ?? '127.0.0.1',
  port: Number(process.env.DB_PORT ?? 3306),
  database: process.env.DB_NAME ?? 'classmate',
  user: process.env.DB_USER ?? 'classmate',
  password: process.env.DB_PASSWORD,
  waitForConnections: true,
  connectionLimit: 10,
  namedPlaceholders: true,
  timezone: 'Z',
  ssl: process.env.DB_SSL_CA ? { ca: readFileSync(process.env.DB_SSL_CA, 'utf8'), rejectUnauthorized: true } : undefined,
});
