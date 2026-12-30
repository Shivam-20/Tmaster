import jwt from 'jsonwebtoken';
import { db } from './db.js';

export function signToken(account) {
  return jwt.sign(
    { sub: String(account.id), role: account.role, tutorId: account.tutor_id ?? null },
    process.env.JWT_SECRET,
    { expiresIn: process.env.JWT_EXPIRES_IN ?? '12h' },
  );
}

export async function requireAuth(req, res, next) {
  try {
    const header = req.get('authorization') ?? '';
    const token = header.startsWith('Bearer ') ? header.slice(7) : '';
    if (!token) return res.status(401).json({ error: 'Sign in required.' });
    const payload = jwt.verify(token, process.env.JWT_SECRET);
    const id = Number(payload.sub);
    if (!Number.isSafeInteger(id) || id < 1) return res.status(401).json({ error: 'Session is invalid or expired.' });
    const account = await db.collection('accounts').findOne(
      { id, active: true },
      { projection: { id: 1, role: 1, tutor_id: 1, student_id: 1 } },
    );
    if (!account) return res.status(401).json({ error: 'Account is unavailable.' });
    req.account = account;
    next();
  } catch {
    res.status(401).json({ error: 'Session is invalid or expired.' });
  }
}

export function requireTutor(req, res, next) {
  if (req.account?.role !== 'tutor') return res.status(403).json({ error: 'Tutor access required.' });
  next();
}
