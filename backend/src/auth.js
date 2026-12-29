import jwt from 'jsonwebtoken';
import { db } from './db.js';

export function signToken(account) {
  return jwt.sign({ sub: String(account.id), role: account.role, tutorId: account.tutor_id }, process.env.JWT_SECRET, { expiresIn: process.env.JWT_EXPIRES_IN ?? '12h' });
}

export async function requireAuth(req, res, next) {
  try {
    const header = req.get('authorization') ?? '';
    const token = header.startsWith('Bearer ') ? header.slice(7) : '';
    if (!token) return res.status(401).json({ error: 'Sign in required.' });
    const payload = jwt.verify(token, process.env.JWT_SECRET);
    const [rows] = await db.execute('SELECT id, role, tutor_id, student_id FROM accounts WHERE id = :id AND active = 1', { id: payload.sub });
    if (!rows[0]) return res.status(401).json({ error: 'Account is unavailable.' });
    req.account = rows[0];
    next();
  } catch {
    res.status(401).json({ error: 'Session is invalid or expired.' });
  }
}

export function requireTutor(req, res, next) {
  if (req.account?.role !== 'tutor') return res.status(403).json({ error: 'Tutor access required.' });
  next();
}
