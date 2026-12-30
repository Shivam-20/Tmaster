import 'dotenv/config';
import crypto from 'node:crypto';
import express from 'express';
import cors from 'cors';
import helmet from 'helmet';
import rateLimit from 'express-rate-limit';
import { db, nextId } from './db.js';
import { requireAuth, requireTutor, signToken } from './auth.js';

if (!process.env.JWT_SECRET || process.env.JWT_SECRET.length < 32) throw new Error('JWT_SECRET must contain at least 32 characters.');

const app = express();
const accounts = db.collection('accounts');
const classes = db.collection('classes');
const students = db.collection('students');
const attendance = db.collection('attendance');
const payments = db.collection('payments');

app.use(helmet());
app.use(cors({ origin: process.env.CORS_ORIGIN?.split(',') ?? false }));
app.use(express.json({ limit: '32kb' }));
app.use('/api/v1/auth/', rateLimit({ windowMs: 15 * 60 * 1000, limit: 10, standardHeaders: 'draft-7', legacyHeaders: false }));
app.use((req, res, next) => { res.set('Cache-Control', 'no-store'); next(); });

app.get('/health', async (_req, res) => {
  try { await db.command({ ping: 1 }); res.json({ ok: true }); }
  catch { res.status(503).json({ ok: false }); }
});

app.post('/api/v1/auth/request-otp', async (req, res, next) => {
  try {
    if (process.env.NODE_ENV === 'production' && (!process.env.OTP_PROVIDER_URL || !process.env.OTP_PROVIDER_TOKEN)) {
      return res.status(503).json({ error: 'OTP delivery is not configured.' });
    }
    const phone = String(req.body.phone ?? '').replace(/\D/g, '');
    const role = String(req.body.role ?? '');
    if (!/^\d{10}$/.test(phone) || !['tutor', 'student', 'parent'].includes(role)) return res.status(400).json({ error: 'Enter a valid mobile number and role.' });
    const account = await accounts.findOne({ phone, role, active: true });
    if (!account) return res.status(202).json({ message: 'If this account is registered, a code will be sent.' });
    if (account.otp_sent_at && Date.now() - new Date(account.otp_sent_at).getTime() < 45_000) return res.status(429).json({ error: 'Wait before requesting another code.' });
    const code = String(crypto.randomInt(0, 1_000_000)).padStart(6, '0');
    const digest = crypto.createHash('sha256').update(`${phone}:${code}:${process.env.JWT_SECRET}`).digest('hex');
    const ttl = Math.min(Math.max(Number(process.env.OTP_TTL_SECONDS ?? 300), 60), 600);
    if (process.env.NODE_ENV !== 'production') console.info(`[development OTP] ${phone}: ${code}`);
    else {
      const response = await fetch(process.env.OTP_PROVIDER_URL, {
        method: 'POST',
        headers: { 'content-type': 'application/json', authorization: `Bearer ${process.env.OTP_PROVIDER_TOKEN}` },
        body: JSON.stringify({ to: phone, message: `Your ClassMate sign-in code is ${code}. It expires soon.` }),
        signal: AbortSignal.timeout(8000),
      });
      if (!response.ok) return res.status(503).json({ error: 'Could not deliver the sign-in code.' });
    }
    await accounts.updateOne({ _id: account._id }, { $set: {
      otp_hash: digest,
      otp_expires_at: new Date(Date.now() + ttl * 1000),
      otp_sent_at: new Date(),
      otp_attempts: 0,
    } });
    res.status(202).json({ message: 'If this account is registered, a code will be sent.' });
  } catch (error) { next(error); }
});

app.post('/api/v1/auth/verify-otp', async (req, res, next) => {
  try {
    const phone = String(req.body.phone ?? '').replace(/\D/g, '');
    const role = String(req.body.role ?? '');
    const code = String(req.body.code ?? '');
    if (!/^\d{10}$/.test(phone) || !/^\d{6}$/.test(code) || !['tutor', 'student', 'parent'].includes(role)) return res.status(400).json({ error: 'Invalid sign-in details.' });
    const account = await accounts.findOne({ phone, role, active: true });
    const digest = crypto.createHash('sha256').update(`${phone}:${code}:${process.env.JWT_SECRET}`).digest('hex');
    const isUnexpired = account?.otp_expires_at && new Date(account.otp_expires_at).getTime() >= Date.now();
    const hasAttempts = Number(account?.otp_attempts ?? 0) < 5;
    const matches = account?.otp_hash && crypto.timingSafeEqual(Buffer.from(account.otp_hash), Buffer.from(digest));
    if (!account || !account.otp_hash || !isUnexpired || !hasAttempts || !matches) {
      if (account) await accounts.updateOne({ _id: account._id }, { $inc: { otp_attempts: 1 } });
      return res.status(401).json({ error: 'Code is invalid or expired.' });
    }
    await accounts.updateOne({ _id: account._id }, { $set: { otp_hash: null, otp_expires_at: null, otp_attempts: 0 } });
    res.json({ token: signToken(account), account: { id: account.id, name: account.name, role: account.role } });
  } catch (error) { next(error); }
});

app.get('/api/v1/students', requireAuth, async (req, res, next) => {
  try {
    const filter = req.account.role === 'tutor'
      ? { tutor_id: req.account.id, active: true }
      : { id: req.account.student_id, active: true };
    const rows = await students.find(filter).sort({ name: 1 }).toArray();
    const classIds = [...new Set(rows.map(row => row.class_id).filter(Number.isSafeInteger))];
    const classRows = classIds.length ? await classes.find({ id: { $in: classIds } }, { projection: { id: 1, name: 1 } }).toArray() : [];
    const classNames = new Map(classRows.map(row => [row.id, row.name]));
    res.json(rows.map(row => ({ id: row.id, name: row.name, class_id: row.class_id ?? null, class_name: classNames.get(row.class_id) ?? null })));
  } catch (error) { next(error); }
});

app.get('/api/v1/classes', requireAuth, async (req, res, next) => {
  try {
    const tutorId = req.account.tutor_id ?? req.account.id;
    const rows = await classes.find({ tutor_id: tutorId, active: true }).sort({ name: 1 }).toArray();
    res.json(rows.map(({ id, name, subjects, schedule_text, monthly_fee }) => ({ id, name, subjects, schedule_text, monthly_fee })));
  } catch (error) { next(error); }
});

app.post('/api/v1/classes', requireAuth, requireTutor, async (req, res, next) => {
  try {
    const { name, subjects = '', scheduleText = '', monthlyFee } = req.body;
    if (!String(name ?? '').trim() || !Number.isFinite(Number(monthlyFee)) || Number(monthlyFee) < 0) return res.status(400).json({ error: 'Class name and valid monthly fee are required.' });
    const id = await nextId('classes');
    await classes.insertOne({ id, tutor_id: req.account.id, name: name.trim(), subjects: String(subjects), schedule_text: String(scheduleText), monthly_fee: Number(monthlyFee), active: true, created_at: new Date() });
    res.status(201).json({ id });
  } catch (error) { next(error); }
});

app.post('/api/v1/students', requireAuth, requireTutor, async (req, res, next) => {
  try {
    const { name, classId = null, guardianName = null, guardianPhone = null, monthlyFee = 0 } = req.body;
    if (!String(name ?? '').trim() || !Number.isFinite(Number(monthlyFee)) || Number(monthlyFee) < 0) return res.status(400).json({ error: 'Student name and valid fee are required.' });
    const parsedClassId = classId == null ? null : Number(classId);
    if (parsedClassId != null && !Number.isSafeInteger(parsedClassId)) return res.status(400).json({ error: 'Invalid class.' });
    if (parsedClassId != null && !await classes.findOne({ id: parsedClassId, tutor_id: req.account.id, active: true })) return res.status(404).json({ error: 'Class not found.' });
    const id = await nextId('students');
    await students.insertOne({ id, tutor_id: req.account.id, class_id: parsedClassId, name: name.trim(), guardian_name: guardianName, guardian_phone: guardianPhone, monthly_fee: Number(monthlyFee), active: true, created_at: new Date() });
    res.status(201).json({ id });
  } catch (error) { next(error); }
});

app.get('/api/v1/attendance', requireAuth, async (req, res, next) => {
  try {
    const filter = req.account.role === 'tutor' ? { tutor_id: req.account.id } : { student_id: req.account.student_id };
    if (req.account.role === 'tutor' && req.query.classId != null) {
      const classId = Number(req.query.classId);
      if (!Number.isSafeInteger(classId)) return res.status(400).json({ error: 'Invalid class.' });
      filter.class_id = classId;
    }
    if (req.account.role === 'tutor' && req.query.date != null) {
      const date = String(req.query.date);
      if (!/^\d{4}-\d{2}-\d{2}$/.test(date)) return res.status(400).json({ error: 'Invalid date.' });
      filter.attendance_date = date;
    }
    const rows = await attendance.find(filter).sort({ attendance_date: -1, id: 1 }).limit(req.account.role === 'tutor' ? 500 : 300).toArray();
    const studentIds = [...new Set(rows.map(row => row.student_id))];
    const studentsById = studentIds.length ? await students.find({ id: { $in: studentIds } }, { projection: { id: 1, name: 1 } }).toArray() : [];
    const names = new Map(studentsById.map(row => [row.id, row.name]));
    res.json(rows.map(row => ({ student_id: row.student_id, name: names.get(row.student_id) ?? null, present: row.present, subject: row.subject })));
  } catch (error) { next(error); }
});

app.post('/api/v1/attendance', requireAuth, requireTutor, async (req, res, next) => {
  try {
    const { classId, date, subject = 'All subjects', records } = req.body;
    const parsedClassId = Number(classId);
    if (!Number.isSafeInteger(parsedClassId) || !/^\d{4}-\d{2}-\d{2}$/.test(date ?? '') || typeof subject !== 'string' || subject.length > 120 || !Array.isArray(records) || records.length > 200) return res.status(400).json({ error: 'Invalid attendance payload.' });
    if (!await classes.findOne({ id: parsedClassId, tutor_id: req.account.id, active: true })) return res.status(404).json({ error: 'Class not found.' });
    const normalized = records.map(row => ({ studentId: Number(row.studentId), present: row.present }));
    if (normalized.some(row => !Number.isSafeInteger(row.studentId) || typeof row.present !== 'boolean') || new Set(normalized.map(row => row.studentId)).size !== normalized.length) return res.status(400).json({ error: 'Invalid attendance row.' });
    const studentIds = normalized.map(row => row.studentId);
    const ownedStudents = await students.find({ id: { $in: studentIds }, tutor_id: req.account.id, class_id: parsedClassId, active: true }, { projection: { id: 1 } }).toArray();
    if (ownedStudents.length !== studentIds.length) return res.status(400).json({ error: 'Attendance includes a student outside this class.' });
    const operations = await Promise.all(normalized.map(async row => ({
      updateOne: {
        filter: { student_id: row.studentId, attendance_date: date, subject },
        update: {
          $set: { tutor_id: req.account.id, class_id: parsedClassId, present: row.present, updated_at: new Date() },
          $setOnInsert: { id: await nextId('attendance'), student_id: row.studentId, attendance_date: date, subject, created_at: new Date() },
        },
        upsert: true,
      },
    })));
    if (operations.length) await attendance.bulkWrite(operations, { ordered: true });
    res.status(201).json({ saved: records.length });
  } catch (error) { next(error); }
});

app.get('/api/v1/payments', requireAuth, async (req, res, next) => {
  try {
    const filter = req.account.role === 'tutor' ? { tutor_id: req.account.id } : { student_id: req.account.student_id };
    const rows = await payments.find(filter).sort({ paid_at: -1, id: -1 }).limit(500).toArray();
    const studentIds = [...new Set(rows.map(row => row.student_id))];
    const studentRows = studentIds.length ? await students.find({ id: { $in: studentIds } }, { projection: { id: 1, name: 1 } }).toArray() : [];
    const names = new Map(studentRows.map(row => [row.id, row.name]));
    res.json(rows.map(row => ({ id: row.id, student_id: row.student_id, student_name: names.get(row.student_id) ?? '', period: row.period, amount: row.amount, method: row.method, paid_at: row.paid_at })));
  } catch (error) { next(error); }
});

app.post('/api/v1/payments', requireAuth, requireTutor, async (req, res, next) => {
  try {
    const { studentId, period, amount, method } = req.body;
    const parsedStudentId = Number(studentId);
    if (!Number.isSafeInteger(parsedStudentId) || !/^\d{4}-\d{2}$/.test(period ?? '') || !Number.isFinite(Number(amount)) || Number(amount) <= 0 || !['cash', 'upi', 'bank', 'other'].includes(method)) return res.status(400).json({ error: 'Invalid payment details.' });
    const student = await students.findOne({ id: parsedStudentId, tutor_id: req.account.id, active: true }, { projection: { id: 1 } });
    if (!student) return res.status(404).json({ error: 'Student not found.' });
    const id = await nextId('payments');
    await payments.insertOne({ id, tutor_id: req.account.id, student_id: parsedStudentId, period, amount: Number(amount), method, paid_at: new Date(), created_at: new Date() });
    res.status(201).json({ id });
  } catch (error) { next(error); }
});

app.use((error, _req, res, _next) => {
  console.error(error);
  res.status(error.status ?? 500).json({ error: error.status ? error.message : 'Something went wrong.' });
});

const port = Number(process.env.PORT ?? 3000);
app.listen(port, () => console.info(`ClassMate API listening on :${port}`));
