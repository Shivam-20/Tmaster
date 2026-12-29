import 'dotenv/config';
import crypto from 'node:crypto';
import express from 'express';
import cors from 'cors';
import helmet from 'helmet';
import rateLimit from 'express-rate-limit';
import { db } from './db.js';
import { requireAuth, requireTutor, signToken } from './auth.js';

if (!process.env.JWT_SECRET || process.env.JWT_SECRET.length < 32) throw new Error('JWT_SECRET must contain at least 32 characters.');

const app = express();
app.use(helmet());
app.use(cors({ origin: process.env.CORS_ORIGIN?.split(',') ?? false }));
app.use(express.json({ limit: '32kb' }));
app.use('/api/v1/auth/', rateLimit({ windowMs: 15 * 60 * 1000, limit: 10, standardHeaders: 'draft-7', legacyHeaders: false }));
app.use((req, res, next) => { res.set('Cache-Control', 'no-store'); next(); });

app.get('/health', async (_req, res) => {
  try { await db.query('SELECT 1'); res.json({ ok: true }); }
  catch { res.status(503).json({ ok: false }); }
});

app.post('/api/v1/auth/request-otp', async (req, res, next) => {
  try {
    if (process.env.NODE_ENV === 'production') return res.status(503).json({ error: 'OTP delivery is not configured.' });
    const phone = String(req.body.phone ?? '').replace(/\D/g, '');
    const role = String(req.body.role ?? '');
    if (!/^\d{10}$/.test(phone) || !['tutor', 'student', 'parent'].includes(role)) return res.status(400).json({ error: 'Enter a valid mobile number and role.' });
    const [rows] = await db.execute('SELECT id, otp_sent_at FROM accounts WHERE phone = :phone AND role = :role AND active = 1', { phone, role });
    if (!rows[0]) return res.status(202).json({ message: 'If this account is registered, a code will be sent.' });
    if (rows[0].otp_sent_at && Date.now() - new Date(rows[0].otp_sent_at).getTime() < 45_000) return res.status(429).json({ error: 'Wait before requesting another code.' });
    const code = String(crypto.randomInt(0, 1_000_000)).padStart(6, '0');
    const digest = crypto.createHash('sha256').update(`${phone}:${code}:${process.env.JWT_SECRET}`).digest('hex');
    const ttl = Math.min(Math.max(Number(process.env.OTP_TTL_SECONDS ?? 300), 60), 600);
    if (process.env.NODE_ENV !== 'production') console.info(`[development OTP] ${phone}: ${code}`);
    else {
      if (!process.env.OTP_PROVIDER_URL || !process.env.OTP_PROVIDER_TOKEN) return res.status(503).json({ error: 'OTP delivery is not configured.' });
      const response = await fetch(process.env.OTP_PROVIDER_URL, {
        method: 'POST',
        headers: { 'content-type': 'application/json', authorization: `Bearer ${process.env.OTP_PROVIDER_TOKEN}` },
        body: JSON.stringify({ to: phone, message: `Your ClassMate sign-in code is ${code}. It expires soon.` }),
        signal: AbortSignal.timeout(8000),
      });
      if (!response.ok) return res.status(503).json({ error: 'Could not deliver the sign-in code.' });
    }
    await db.execute('UPDATE accounts SET otp_hash = :digest, otp_expires_at = DATE_ADD(UTC_TIMESTAMP(), INTERVAL :ttl SECOND), otp_sent_at = UTC_TIMESTAMP(), otp_attempts = 0 WHERE id = :id', { digest, ttl, id: rows[0].id });
    res.status(202).json({ message: 'If this account is registered, a code will be sent.' });
  } catch (error) { next(error); }
});

app.post('/api/v1/auth/verify-otp', async (req, res, next) => {
  try {
    const phone = String(req.body.phone ?? '').replace(/\D/g, '');
    const role = String(req.body.role ?? '');
    const code = String(req.body.code ?? '');
    if (!/^\d{10}$/.test(phone) || !/^\d{6}$/.test(code) || !['tutor', 'student', 'parent'].includes(role)) return res.status(400).json({ error: 'Invalid sign-in details.' });
    const [rows] = await db.execute('SELECT id, name, role, tutor_id, student_id, otp_hash, otp_expires_at, otp_attempts FROM accounts WHERE phone = :phone AND role = :role AND active = 1', { phone, role });
    const a = rows[0];
    const digest = crypto.createHash('sha256').update(`${phone}:${code}:${process.env.JWT_SECRET}`).digest('hex');
    if (!a || !a.otp_hash || a.otp_attempts >= 5 || new Date(a.otp_expires_at).getTime() < Date.now() || !crypto.timingSafeEqual(Buffer.from(a.otp_hash), Buffer.from(digest))) {
      if (a) await db.execute('UPDATE accounts SET otp_attempts = otp_attempts + 1 WHERE id = :id', { id: a.id });
      return res.status(401).json({ error: 'Code is invalid or expired.' });
    }
    await db.execute('UPDATE accounts SET otp_hash = NULL, otp_expires_at = NULL, otp_attempts = 0 WHERE id = :id', { id: a.id });
    res.json({ token: signToken(a), account: { id: a.id, name: a.name, role: a.role } });
  } catch (error) { next(error); }
});

app.get('/api/v1/students', requireAuth, async (req, res, next) => {
  try {
    if (req.account.role === 'tutor') {
      const [rows] = await db.execute('SELECT s.id,s.name,s.class_id,c.name AS class_name FROM students s LEFT JOIN classes c ON c.id=s.class_id WHERE s.tutor_id=:tutorId AND s.active=1 ORDER BY s.name', { tutorId: req.account.id });
      return res.json(rows);
    }
    const [rows] = await db.execute('SELECT s.id,s.name,s.class_id,c.name AS class_name FROM students s LEFT JOIN classes c ON c.id=s.class_id WHERE s.id=:studentId AND s.active=1', { studentId: req.account.student_id });
    res.json(rows);
  } catch (error) { next(error); }
});

app.get('/api/v1/classes', requireAuth, async (req, res, next) => {
  try {
    const [rows] = await db.execute('SELECT id, name, subjects, schedule_text, monthly_fee FROM classes WHERE tutor_id=:tutorId AND active=1 ORDER BY name', { tutorId: req.account.tutor_id ?? req.account.id });
    res.json(rows);
  } catch (error) { next(error); }
});

app.post('/api/v1/classes', requireAuth, requireTutor, async (req, res, next) => {
  try {
    const { name, subjects = '', scheduleText = '', monthlyFee } = req.body;
    if (!String(name ?? '').trim() || !Number.isFinite(Number(monthlyFee)) || Number(monthlyFee) < 0) return res.status(400).json({ error: 'Class name and valid monthly fee are required.' });
    const [result] = await db.execute('INSERT INTO classes (tutor_id, name, subjects, schedule_text, monthly_fee) VALUES (:tutorId,:name,:subjects,:scheduleText,:monthlyFee)', { tutorId: req.account.id, name: name.trim(), subjects, scheduleText, monthlyFee: Number(monthlyFee) });
    res.status(201).json({ id: result.insertId });
  } catch (error) { next(error); }
});

app.post('/api/v1/students', requireAuth, requireTutor, async (req, res, next) => {
  try {
    const { name, classId = null, guardianName = null, guardianPhone = null, monthlyFee = 0 } = req.body;
    if (!String(name ?? '').trim() || !Number.isFinite(Number(monthlyFee)) || Number(monthlyFee) < 0) return res.status(400).json({ error: 'Student name and valid fee are required.' });
    if (classId) {
      const [classes] = await db.execute('SELECT id FROM classes WHERE id=:classId AND tutor_id=:tutorId AND active=1', { classId, tutorId: req.account.id });
      if (!classes[0]) return res.status(404).json({ error: 'Class not found.' });
    }
    const [result] = await db.execute('INSERT INTO students (tutor_id,class_id,name,guardian_name,guardian_phone,monthly_fee) VALUES (:tutorId,:classId,:name,:guardianName,:guardianPhone,:monthlyFee)', { tutorId: req.account.id, classId, name: name.trim(), guardianName, guardianPhone, monthlyFee: Number(monthlyFee) });
    res.status(201).json({ id: result.insertId });
  } catch (error) { next(error); }
});

app.get('/api/v1/attendance', requireAuth, async (req, res, next) => {
  try {
    const { date, classId } = req.query;
    if (req.account.role === 'tutor') {
      const [rows] = await db.execute('SELECT a.student_id,s.name,a.present,a.subject FROM attendance a JOIN students s ON s.id=a.student_id WHERE a.tutor_id=:tutorId AND (:classId IS NULL OR a.class_id=:classId) AND (:date IS NULL OR a.attendance_date=:date) ORDER BY a.attendance_date DESC,s.name LIMIT 500', { tutorId: req.account.id, classId: classId ?? null, date: date ?? null });
      return res.json(rows);
    }
    const [rows] = await db.execute('SELECT a.student_id,s.name,a.present,a.subject FROM attendance a JOIN students s ON s.id=a.student_id WHERE a.student_id=:studentId ORDER BY a.attendance_date DESC LIMIT 300', { studentId: req.account.student_id });
    res.json(rows);
  } catch (error) { next(error); }
});

app.post('/api/v1/attendance', requireAuth, requireTutor, async (req, res, next) => {
  const connection = await db.getConnection();
  try {
    const { classId, date, subject = 'All subjects', records } = req.body;
    if (!Number.isInteger(Number(classId)) || !/^\d{4}-\d{2}-\d{2}$/.test(date ?? '') || !Array.isArray(records) || records.length > 200) return res.status(400).json({ error: 'Invalid attendance payload.' });
    await connection.beginTransaction();
    for (const r of records) {
      if (!Number.isInteger(Number(r.studentId)) || typeof r.present !== 'boolean') throw Object.assign(new Error('Invalid attendance row.'), { status: 400 });
      await connection.execute('INSERT INTO attendance (tutor_id,class_id,student_id,attendance_date,subject,present) SELECT :tutorId,:classId,s.id,:date,:subject,:present FROM students s WHERE s.id=:studentId AND s.tutor_id=:tutorId AND s.class_id=:classId ON DUPLICATE KEY UPDATE present=VALUES(present), subject=VALUES(subject)', { tutorId: req.account.id, classId, studentId: r.studentId, date, subject, present: r.present });
    }
    await connection.commit(); res.status(201).json({ saved: records.length });
  } catch (error) { await connection.rollback(); next(error); }
  finally { connection.release(); }
});

app.get('/api/v1/payments', requireAuth, async (req, res, next) => {
  try {
    const query = req.account.role === 'tutor'
      ? ['SELECT p.id,p.student_id,s.name AS student_name,p.period,p.amount,p.paid_at,p.method FROM payments p JOIN students s ON s.id=p.student_id WHERE p.tutor_id=:scopeId ORDER BY p.paid_at DESC LIMIT 500', { scopeId: req.account.id }]
      : ['SELECT p.id,p.student_id,s.name AS student_name,p.period,p.amount,p.paid_at,p.method FROM payments p JOIN students s ON s.id=p.student_id WHERE p.student_id=:scopeId ORDER BY p.paid_at DESC LIMIT 500', { scopeId: req.account.student_id }];
    const [rows] = await db.execute(...query);
    res.json(rows);
  } catch (error) { next(error); }
});

app.post('/api/v1/payments', requireAuth, requireTutor, async (req, res, next) => {
  try {
    const { studentId, period, amount, method } = req.body;
    if (!Number.isInteger(Number(studentId)) || !/^\d{4}-\d{2}$/.test(period ?? '') || !Number.isFinite(Number(amount)) || Number(amount) <= 0 || !['cash','upi','bank','other'].includes(method)) return res.status(400).json({ error: 'Invalid payment details.' });
    const [result] = await db.execute('INSERT INTO payments (tutor_id,student_id,period,amount,method) SELECT :tutorId,s.id,:period,:amount,:method FROM students s WHERE s.id=:studentId AND s.tutor_id=:tutorId AND s.active=1', { tutorId: req.account.id, studentId, period, amount: Number(amount), method });
    if (!result.affectedRows) return res.status(404).json({ error: 'Student not found.' });
    res.status(201).json({ id: result.insertId });
  } catch (error) { next(error); }
});

app.use((error, _req, res, _next) => {
  console.error(error);
  res.status(error.status ?? 500).json({ error: error.status ? error.message : 'Something went wrong.' });
});

const port = Number(process.env.PORT ?? 3000);
app.listen(port, () => console.info(`ClassMate API listening on :${port}`));
