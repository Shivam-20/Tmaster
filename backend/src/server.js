import 'dotenv/config';
import crypto from 'node:crypto';
import { pathToFileURL } from 'node:url';
import express from 'express';
import cors from 'cors';
import helmet from 'helmet';
import rateLimit from 'express-rate-limit';
import { db, nextId } from './db.js';
import { requireAuth, requireTutor, signToken } from './auth.js';
import { hashPassword, verifyPassword } from './password.js';

if (!process.env.JWT_SECRET || process.env.JWT_SECRET.length < 32) throw new Error('JWT_SECRET must contain at least 32 characters.');
const dummyPasswordHash = await hashPassword('classmate-unused-password');

const app = express();
app.set('trust proxy', 1);
const accounts = db.collection('accounts');
const classes = db.collection('classes');
const students = db.collection('students');
const attendance = db.collection('attendance');
const payments = db.collection('payments');

const cleanText = (value, max) => String(value ?? '').trim().slice(0, max);
const has = (body, key) => Object.prototype.hasOwnProperty.call(body, key);
const validFee = value => Number.isFinite(Number(value)) && Number(value) >= 0 && Number(value) <= 1_000_000;
const validDate = value => {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(value)) return false;
  const parsed = new Date(`${value}T00:00:00Z`);
  return !Number.isNaN(parsed.getTime()) && parsed.toISOString().slice(0, 10) === value && parsed <= new Date();
};

function parseOptionalText(body, key, max, label) {
  if (!has(body, key)) return {};
  const raw = body[key];
  if (raw == null) return { value: null };
  if (typeof raw !== 'string') return { error: `${label} is invalid.` };
  if (raw.trim().length > max) return { error: `${label} is too long.` };
  return { value: raw.trim() || null };
}

function parseOptionalPhone(body, key, label) {
  if (!has(body, key)) return {};
  const raw = body[key];
  if (raw == null || String(raw).trim() === '') return { value: null };
  const digits = String(raw).replace(/\D/g, '');
  if (!/^\d{10}$/.test(digits)) return { error: `${label} must be a 10-digit mobile number.` };
  return { value: digits };
}

function parseClassInput(body, { partial = false } = {}) {
  const fields = {};
  if (!partial || has(body, 'name')) {
    const name = cleanText(body.name, 120);
    if (!name) return { error: 'Class name is required.' };
    fields.name = name;
  }
  if (!partial || has(body, 'subjects')) {
    if (body.subjects != null && typeof body.subjects !== 'string') return { error: 'Subjects are invalid.' };
    fields.subjects = cleanText(body.subjects, 240);
  }
  if (!partial || has(body, 'scheduleText')) {
    if (body.scheduleText != null && typeof body.scheduleText !== 'string') return { error: 'Schedule is invalid.' };
    fields.schedule_text = cleanText(body.scheduleText, 160);
  }
  if (!partial || has(body, 'monthlyFee')) {
    if (!validFee(body.monthlyFee)) return { error: 'Enter a valid monthly fee.' };
    fields.monthly_fee = Number(body.monthlyFee);
  }
  return { fields };
}

function parseStudentInput(body, { partial = false } = {}) {
  const fields = {};
  if (!partial || has(body, 'name')) {
    const name = cleanText(body.name, 120);
    if (!name) return { error: 'Student name is required.' };
    fields.name = name;
  }
  if (!partial || has(body, 'classId')) {
    const raw = body.classId;
    if (raw == null || raw === '') fields.class_id = null;
    else {
      const classId = Number(raw);
      if (!Number.isSafeInteger(classId) || classId < 1) return { error: 'Invalid class.' };
      fields.class_id = classId;
    }
  }
  if (!partial || has(body, 'monthlyFee')) {
    const fee = partial ? body.monthlyFee : (body.monthlyFee ?? 0);
    if (!validFee(fee)) return { error: 'Enter a valid monthly fee.' };
    fields.monthly_fee = Number(fee);
  }
  const guardianName = parseOptionalText(body, 'guardianName', 120, 'Guardian name');
  if (guardianName.error) return guardianName;
  if ('value' in guardianName) fields.guardian_name = guardianName.value;
  const guardianPhone = parseOptionalPhone(body, 'guardianPhone', 'Guardian phone');
  if (guardianPhone.error) return guardianPhone;
  if ('value' in guardianPhone) fields.guardian_phone = guardianPhone.value;
  const alternatePhone = parseOptionalPhone(body, 'alternatePhone', 'Alternate phone');
  if (alternatePhone.error) return alternatePhone;
  if ('value' in alternatePhone) fields.alternate_phone = alternatePhone.value;
  const address = parseOptionalText(body, 'address', 300, 'Address');
  if (address.error) return address;
  if ('value' in address) fields.address = address.value;
  if (!partial || has(body, 'dateOfBirth')) {
    const raw = body.dateOfBirth;
    if (raw == null || raw === '') fields.date_of_birth = null;
    else if (typeof raw === 'string' && validDate(raw)) fields.date_of_birth = raw;
    else return { error: 'Enter a valid date of birth.' };
  }
  return { fields };
}

const presentStudent = (row, className) => ({
  id: row.id,
  name: row.name,
  class_id: row.class_id ?? null,
  class_name: className ?? null,
  date_of_birth: row.date_of_birth ?? null,
  address: row.address ?? null,
  guardian_name: row.guardian_name ?? null,
  guardian_phone: row.guardian_phone ?? null,
  alternate_phone: row.alternate_phone ?? null,
  monthly_fee: row.monthly_fee ?? 0,
});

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

app.post('/api/v1/auth/login', async (req, res, next) => {
  try {
    const username = cleanText(req.body.username, 80).toLowerCase();
    const password = typeof req.body.password === 'string' ? req.body.password : '';
    if (!username || !password || password.length > 200) return res.status(400).json({ error: 'Enter username and password.' });
    const account = await accounts.findOne({ username, active: true });
    const valid = await verifyPassword(password, account?.password_hash ?? dummyPasswordHash);
    if (!account || !account.password_hash || !valid) return res.status(401).json({ error: 'Invalid username or password.' });
    res.json({ token: signToken(account), account: { id: account.id, name: account.name, role: account.role } });
  } catch (error) { next(error); }
});

app.get('/api/v1/students', requireAuth, async (req, res, next) => {
  try {
    const filter = req.account.role === 'tutor'
      ? { tutor_id: req.account.id, active: true }
      : { id: req.account.student_id, active: true };
    if (req.account.role === 'tutor' && req.query.classId != null && req.query.classId !== '') {
      const classId = Number(req.query.classId);
      if (!Number.isSafeInteger(classId) || classId < 1) return res.status(400).json({ error: 'Invalid class.' });
      filter.class_id = classId;
    }
    if (req.account.role === 'tutor' && typeof req.query.q === 'string' && req.query.q.trim()) {
      const needle = req.query.q.trim().slice(0, 60).replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
      filter.$or = [{ name: { $regex: needle, $options: 'i' } }, { guardian_name: { $regex: needle, $options: 'i' } }];
    }
    const rows = await students.find(filter).sort({ name: 1 }).toArray();
    const classIds = [...new Set(rows.map(row => row.class_id).filter(Number.isSafeInteger))];
    const classRows = classIds.length ? await classes.find({ id: { $in: classIds } }, { projection: { id: 1, name: 1 } }).toArray() : [];
    const classNames = new Map(classRows.map(row => [row.id, row.name]));
    res.json(rows.map(row => presentStudent(row, classNames.get(row.class_id))));
  } catch (error) { next(error); }
});

app.get('/api/v1/students/:id', requireAuth, async (req, res, next) => {
  try {
    const studentId = Number(req.params.id);
    if (!Number.isSafeInteger(studentId) || studentId < 1) return res.status(400).json({ error: 'Invalid student.' });
    const row = await students.findOne({ id: studentId, active: true });
    const canView = row && (req.account.role === 'tutor'
      ? row.tutor_id === req.account.id
      : req.account.student_id === row.id);
    if (!canView) return res.status(404).json({ error: 'Student not found.' });
    const classRow = row.class_id == null ? null : await classes.findOne({ id: row.class_id, tutor_id: row.tutor_id }, { projection: { name: 1 } });
    res.json(presentStudent(row, classRow?.name ?? null));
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
    const parsed = parseClassInput(req.body ?? {});
    if (parsed.error) return res.status(400).json({ error: parsed.error });
    const id = await nextId('classes');
    await classes.insertOne({ id, tutor_id: req.account.id, ...parsed.fields, active: true, created_at: new Date() });
    res.status(201).json({ id });
  } catch (error) { next(error); }
});

app.put('/api/v1/classes/:id', requireAuth, requireTutor, async (req, res, next) => {
  try {
    const classId = Number(req.params.id);
    if (!Number.isSafeInteger(classId) || classId < 1) return res.status(400).json({ error: 'Invalid class.' });
    const existing = await classes.findOne({ id: classId, tutor_id: req.account.id, active: true });
    if (!existing) return res.status(404).json({ error: 'Class not found.' });
    const parsed = parseClassInput(req.body ?? {}, { partial: true });
    if (parsed.error) return res.status(400).json({ error: parsed.error });
    if (Object.keys(parsed.fields).length) {
      await classes.updateOne({ _id: existing._id, tutor_id: req.account.id }, { $set: { ...parsed.fields, updated_at: new Date() } });
    }
    res.json({ id: existing.id });
  } catch (error) { next(error); }
});

app.post('/api/v1/students', requireAuth, requireTutor, async (req, res, next) => {
  try {
    const parsed = parseStudentInput(req.body ?? {});
    if (parsed.error) return res.status(400).json({ error: parsed.error });
    if (parsed.fields.class_id != null && !await classes.findOne({ id: parsed.fields.class_id, tutor_id: req.account.id, active: true })) return res.status(404).json({ error: 'Class not found.' });
    const id = await nextId('students');
    await students.insertOne({
      id,
      tutor_id: req.account.id,
      ...parsed.fields,
      date_of_birth: parsed.fields.date_of_birth ?? null,
      address: parsed.fields.address ?? null,
      guardian_name: parsed.fields.guardian_name ?? null,
      guardian_phone: parsed.fields.guardian_phone ?? null,
      alternate_phone: parsed.fields.alternate_phone ?? null,
      active: true,
      created_at: new Date(),
    });
    res.status(201).json({ id });
  } catch (error) { next(error); }
});

app.put('/api/v1/students/:id', requireAuth, requireTutor, async (req, res, next) => {
  try {
    const studentId = Number(req.params.id);
    if (!Number.isSafeInteger(studentId) || studentId < 1) return res.status(400).json({ error: 'Invalid student.' });
    const existing = await students.findOne({ id: studentId, tutor_id: req.account.id, active: true });
    if (!existing) return res.status(404).json({ error: 'Student not found.' });
    const parsed = parseStudentInput(req.body ?? {}, { partial: true });
    if (parsed.error) return res.status(400).json({ error: parsed.error });
    if (parsed.fields.class_id != null && !await classes.findOne({ id: parsed.fields.class_id, tutor_id: req.account.id, active: true })) return res.status(404).json({ error: 'Class not found.' });
    if (Object.keys(parsed.fields).length) {
      await students.updateOne({ _id: existing._id, tutor_id: req.account.id }, { $set: { ...parsed.fields, updated_at: new Date() } });
    }
    res.json({ id: existing.id });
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

export { app };

if (process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href) {
  const port = Number(process.env.PORT ?? 3000);
  app.listen(port, () => console.info(`ClassMate API listening on :${port}`));
}
