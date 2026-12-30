import { describe, it, before, after } from 'node:test';
import assert from 'node:assert/strict';
import { MongoMemoryServer } from 'mongodb-memory-server';

let mongo;
let server;
let baseUrl;
let db;
let mongoClient;
let tokenFor;
let accounts;

async function call(method, path, token = null, body = null) {
  const headers = {};
  if (token) headers.Authorization = `Bearer ${token}`;
  if (body != null) headers['content-type'] = 'application/json';
  const response = await fetch(`${baseUrl}${path}`, {
    method,
    headers,
    body: body == null ? undefined : JSON.stringify(body),
  });
  const data = await response.json().catch(() => null);
  return { status: response.status, data };
}

before(async () => {
  mongo = await MongoMemoryServer.create();
  process.env.NODE_ENV = 'test';
  process.env.JWT_SECRET = 'test-secret-that-is-at-least-thirty-two-characters-long';
  process.env.MONGODB_URI = mongo.getUri();
  process.env.MONGODB_DB = 'classmate_test';

  const { app } = await import('../src/server.js');
  const dbModule = await import('../src/db.js');
  const { signToken } = await import('../src/auth.js');
  const { hashPassword } = await import('../src/password.js');
  db = dbModule.db;
  mongoClient = dbModule.mongoClient;

  accounts = {
    tutor: { id: 1, name: 'Tutor One', phone: '9000000000', username: 'tutor', password_hash: await hashPassword('Tutor@1234'), role: 'tutor', active: true, tutor_id: null, student_id: null },
    student: { id: 2, name: 'Aarav Sharma', phone: '9000000011', username: 'aarav', password_hash: await hashPassword('Aarav@1234'), role: 'student', active: true, tutor_id: 1, student_id: 1 },
    parent: { id: 3, name: 'Neha Sharma', phone: '9000000001', username: 'neha', password_hash: await hashPassword('Neha@1234'), role: 'parent', active: true, tutor_id: 1, student_id: 1 },
    otherTutor: { id: 4, name: 'Tutor Two', phone: '9000000004', role: 'tutor', active: true, tutor_id: null, student_id: null },
  };
  await db.collection('accounts').insertMany(Object.values(accounts));
  tokenFor = role => signToken(accounts[role]);

  server = app.listen(0);
  await new Promise(resolve => server.once('listening', resolve));
  baseUrl = `http://127.0.0.1:${server.address().port}`;
});

after(async () => {
  if (server) await new Promise(resolve => server.close(resolve));
  if (mongoClient) await mongoClient.close();
  if (mongo) await mongo.stop();
});

describe('ClassMate API', () => {
  it('requires a valid session for protected routes', async () => {
    const result = await call('GET', '/api/v1/students');
    assert.equal(result.status, 401);
    const bad = await call('GET', '/api/v1/classes', 'not-a-token');
    assert.equal(bad.status, 401);
  });

  it('signs in with username and password', async () => {
    const ok = await call('POST', '/api/v1/auth/login', null, { username: 'Tutor', password: 'Tutor@1234' });
    assert.equal(ok.status, 200);
    assert.ok(ok.data.token);
    assert.equal(ok.data.account.role, 'tutor');
    assert.equal(ok.data.account.username, undefined);
    assert.equal(ok.data.account.password_hash, undefined);
    const classes = await call('GET', '/api/v1/classes', ok.data.token);
    assert.equal(classes.status, 200);

    const student = await call('POST', '/api/v1/auth/login', null, { username: 'aarav', password: 'Aarav@1234' });
    assert.equal(student.status, 200);
    assert.equal(student.data.account.role, 'student');

    const wrong = await call('POST', '/api/v1/auth/login', null, { username: 'tutor', password: 'Wrong@1234' });
    assert.equal(wrong.status, 401);
    assert.equal(wrong.data.error, 'Invalid username or password.');
    const missing = await call('POST', '/api/v1/auth/login', null, { username: 'nobody', password: 'Tutor@1234' });
    assert.equal(missing.status, 401);
    const empty = await call('POST', '/api/v1/auth/login', null, { username: '', password: '' });
    assert.equal(empty.status, 400);
  });

  it('lets a tutor add and edit a class', async () => {
    const created = await call('POST', '/api/v1/classes', tokenFor('tutor'), {
      name: 'Class 10 · Board prep',
      subjects: 'Mathematics, Science',
      scheduleText: 'Mon, Wed, Fri · 4:00 PM',
      monthlyFee: 1800,
    });
    assert.equal(created.status, 201);
    assert.ok(Number.isSafeInteger(created.data.id));

    const updated = await call('PUT', `/api/v1/classes/${created.data.id}`, tokenFor('tutor'), {
      name: 'Class 10 · Final prep',
      monthlyFee: 2100,
    });
    assert.equal(updated.status, 200);

    const listed = await call('GET', '/api/v1/classes', tokenFor('tutor'));
    assert.equal(listed.status, 200);
    const row = listed.data.find(item => item.id === created.data.id);
    assert.equal(row.name, 'Class 10 · Final prep');
    assert.equal(row.monthly_fee, 2100);
    assert.equal(row.subjects, 'Mathematics, Science');
    assert.equal(row.schedule_text, 'Mon, Wed, Fri · 4:00 PM');

    const rejected = await call('PUT', `/api/v1/classes/${created.data.id}`, tokenFor('tutor'), { monthlyFee: -5 });
    assert.equal(rejected.status, 400);
    const unnamed = await call('POST', '/api/v1/classes', tokenFor('tutor'), { name: '  ', monthlyFee: 100 });
    assert.equal(unnamed.status, 400);
    const missingFee = await call('POST', '/api/v1/classes', tokenFor('tutor'), { name: 'No fee class' });
    assert.equal(missingFee.status, 400);
  });

  it('keeps classes inside the owning tutor account', async () => {
    const foreign = await call('PUT', '/api/v1/classes/1', tokenFor('otherTutor'), { name: 'Hijacked' });
    assert.equal(foreign.status, 404);
    const blocked = await call('POST', '/api/v1/classes', tokenFor('student'), { name: 'Student class', monthlyFee: 100 });
    assert.equal(blocked.status, 403);
    const otherList = await call('GET', '/api/v1/classes', tokenFor('otherTutor'));
    assert.deepEqual(otherList.data, []);
  });

  it('creates a student with a complete profile', async () => {
    const created = await call('POST', '/api/v1/students', tokenFor('tutor'), {
      name: 'Aarav Sharma',
      classId: 1,
      monthlyFee: 1800,
      guardianName: 'Neha Sharma',
      guardianPhone: '9000000001',
      alternatePhone: '9000000002',
      dateOfBirth: '2010-05-14',
      address: '12 Lake View Road, Pune',
    });
    assert.equal(created.status, 201);
    assert.equal(created.data.id, 1);

    const fetched = await call('GET', '/api/v1/students/1', tokenFor('tutor'));
    assert.equal(fetched.status, 200);
    assert.deepEqual(fetched.data, {
      id: 1,
      name: 'Aarav Sharma',
      class_id: 1,
      class_name: 'Class 10 · Final prep',
      date_of_birth: '2010-05-14',
      address: '12 Lake View Road, Pune',
      guardian_name: 'Neha Sharma',
      guardian_phone: '9000000001',
      alternate_phone: '9000000002',
      monthly_fee: 1800,
    });
  });

  it('validates student profile fields', async () => {
    const base = { name: 'Diya Mehta', classId: 1, monthlyFee: 1500 };
    assert.equal((await call('POST', '/api/v1/students', tokenFor('tutor'), { ...base, guardianPhone: '12345' })).status, 400);
    assert.equal((await call('POST', '/api/v1/students', tokenFor('tutor'), { ...base, alternatePhone: '90000abcde' })).status, 400);
    assert.equal((await call('POST', '/api/v1/students', tokenFor('tutor'), { ...base, dateOfBirth: '2999-01-01' })).status, 400);
    assert.equal((await call('POST', '/api/v1/students', tokenFor('tutor'), { ...base, dateOfBirth: '2010-02-30' })).status, 400);
    assert.equal((await call('POST', '/api/v1/students', tokenFor('tutor'), { ...base, monthlyFee: -1 })).status, 400);
    assert.equal((await call('POST', '/api/v1/students', tokenFor('tutor'), { ...base, name: '   ' })).status, 400);
    assert.equal((await call('POST', '/api/v1/students', tokenFor('tutor'), { ...base, classId: 999 })).status, 404);
    const second = await call('POST', '/api/v1/students', tokenFor('tutor'), { ...base, classId: null });
    assert.equal(second.status, 201);
    assert.equal(second.data.id, 2);
    const noClass = await call('GET', '/api/v1/students/2', tokenFor('tutor'));
    assert.equal(noClass.data.class_id, null);
    assert.equal(noClass.data.class_name, null);
    assert.equal(noClass.data.date_of_birth, null);
    const blocked = await call('POST', '/api/v1/students', tokenFor('student'), base);
    assert.equal(blocked.status, 403);
  });

  it('searches the tutor student directory', async () => {
    const all = await call('GET', '/api/v1/students', tokenFor('tutor'));
    assert.equal(all.data.length, 2);
    const filtered = await call('GET', '/api/v1/students?classId=1', tokenFor('tutor'));
    assert.deepEqual(filtered.data.map(row => row.id), [1]);
    const searched = await call('GET', '/api/v1/students?q=mehta', tokenFor('tutor'));
    assert.deepEqual(searched.data.map(row => row.id), [2]);
    const guardian = await call('GET', '/api/v1/students?q=Neha', tokenFor('tutor'));
    assert.deepEqual(guardian.data.map(row => row.id), [1]);
    const escaped = await call('GET', '/api/v1/students?q=%5B', tokenFor('tutor'));
    assert.equal(escaped.status, 200);
    assert.deepEqual(escaped.data, []);
    const badClass = await call('GET', '/api/v1/students?classId=abc', tokenFor('tutor'));
    assert.equal(badClass.status, 400);
  });

  it('lets a tutor edit a student profile and clear optional fields', async () => {
    const updated = await call('PUT', '/api/v1/students/1', tokenFor('tutor'), {
      address: '18 Hill Street, Pune',
      guardianPhone: '',
      alternatePhone: null,
      dateOfBirth: '2010-06-01',
    });
    assert.equal(updated.status, 200);
    const fetched = await call('GET', '/api/v1/students/1', tokenFor('tutor'));
    assert.equal(fetched.data.address, '18 Hill Street, Pune');
    assert.equal(fetched.data.guardian_phone, null);
    assert.equal(fetched.data.alternate_phone, null);
    assert.equal(fetched.data.date_of_birth, '2010-06-01');
    assert.equal(fetched.data.name, 'Aarav Sharma');
    assert.equal(fetched.data.monthly_fee, 1800);

    const reassigned = await call('PUT', '/api/v1/students/2', tokenFor('tutor'), { classId: 1, monthlyFee: 1600 });
    assert.equal(reassigned.status, 200);
    const diya = await call('GET', '/api/v1/students/2', tokenFor('tutor'));
    assert.equal(diya.data.class_name, 'Class 10 · Final prep');
    assert.equal(diya.data.monthly_fee, 1600);

    assert.equal((await call('PUT', '/api/v1/students/1', tokenFor('tutor'), { classId: 999 })).status, 404);
    assert.equal((await call('PUT', '/api/v1/students/1', tokenFor('tutor'), { guardianPhone: '123' })).status, 400);
    assert.equal((await call('PUT', '/api/v1/students/1', tokenFor('otherTutor'), { name: 'Taken over' })).status, 404);
    assert.equal((await call('GET', '/api/v1/students/1', tokenFor('otherTutor'))).status, 404);
  });

  it('gives students and parents read-only access to their own profile', async () => {
    for (const role of ['student', 'parent']) {
      const list = await call('GET', '/api/v1/students', tokenFor(role));
      assert.equal(list.status, 200);
      assert.equal(list.data.length, 1);
      assert.equal(list.data[0].id, 1);
      assert.equal(list.data[0].guardian_name, 'Neha Sharma');

      const own = await call('GET', '/api/v1/students/1', tokenFor(role));
      assert.equal(own.status, 200);
      assert.equal(own.data.name, 'Aarav Sharma');

      const other = await call('GET', '/api/v1/students/2', tokenFor(role));
      assert.equal(other.status, 404);

      const edit = await call('PUT', '/api/v1/students/1', tokenFor(role), { name: 'Changed' });
      assert.equal(edit.status, 403);
    }
  });

  it('keeps attendance and payments working with the updated student model', async () => {
    const attendance = await call('POST', '/api/v1/attendance', tokenFor('tutor'), {
      classId: 1,
      date: '2025-06-01',
      records: [{ studentId: 1, present: false }],
    });
    assert.equal(attendance.status, 201);
    const attendanceRows = await call('GET', '/api/v1/attendance?date=2025-06-01&classId=1', tokenFor('tutor'));
    assert.equal(attendanceRows.data.length, 1);
    assert.equal(attendanceRows.data[0].present, false);
    assert.equal(attendanceRows.data[0].name, 'Aarav Sharma');

    const payment = await call('POST', '/api/v1/payments', tokenFor('tutor'), {
      studentId: 1,
      period: '2025-06',
      amount: 900,
      method: 'upi',
    });
    assert.equal(payment.status, 201);
    const payments = await call('GET', '/api/v1/payments', tokenFor('student'));
    assert.equal(payments.data.length, 1);
    assert.equal(payments.data[0].student_name, 'Aarav Sharma');
  });
});
