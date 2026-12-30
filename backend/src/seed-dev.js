import 'dotenv/config';
import { db, mongoClient } from './db.js';
import { hashPassword } from './password.js';

if (process.env.NODE_ENV === 'production') throw new Error('Development sample data cannot be loaded in production.');

const accounts = db.collection('accounts');
const classes = db.collection('classes');
const students = db.collection('students');
const attendance = db.collection('attendance');
const payments = db.collection('payments');
const seededAt = new Date();
const currentPeriod = seededAt.toISOString().slice(0, 7);

try {
  const sampleAccounts = [
    { id: 1, name: 'Sample Tutor', phone: '9000000000', username: 'tutor', role: 'tutor', password: 'Tutor@1234', active: true, tutor_id: null, student_id: null },
    { id: 2, tutor_id: 1, student_id: 1, name: 'Aarav Sharma', phone: '9000000011', username: 'aarav', role: 'student', password: 'Aarav@1234', active: true },
    { id: 3, tutor_id: 1, student_id: 1, name: 'Neha Sharma', phone: '9000000001', username: 'neha', role: 'parent', password: 'Neha@1234', active: true },
  ];
  for (const account of sampleAccounts) {
    const { password, ...document } = account;
    await accounts.updateOne({ id: document.id }, { $setOnInsert: document }, { upsert: true });
    await accounts.updateOne({ id: document.id }, { $set: { username: document.username, password_hash: await hashPassword(password) } });
  }

  const seed = [
    [classes, { id: 1 }, { id: 1, tutor_id: 1, name: 'Class 10 · Board prep', subjects: 'Mathematics, Science', schedule_text: 'Mon, Wed, Fri · 4:00 PM', monthly_fee: 1800, active: true, created_at: seededAt }],
    [classes, { id: 2 }, { id: 2, tutor_id: 1, name: 'Class 9 · Foundation', subjects: 'Mathematics, English', schedule_text: 'Tue, Thu, Sat · 5:00 PM', monthly_fee: 1500, active: true, created_at: seededAt }],
    [students, { id: 1 }, { id: 1, tutor_id: 1, class_id: 1, name: 'Aarav Sharma', date_of_birth: '2010-05-14', address: '12 Lake View Road, Pune', guardian_name: 'Neha Sharma', guardian_phone: '9000000001', alternate_phone: '9000000003', monthly_fee: 1800, active: true, created_at: seededAt }],
    [students, { id: 2 }, { id: 2, tutor_id: 1, class_id: 2, name: 'Diya Mehta', date_of_birth: '2011-09-02', address: '8 Rose Lane, Pune', guardian_name: 'Rohan Mehta', guardian_phone: '9000000002', alternate_phone: null, monthly_fee: 1500, active: true, created_at: seededAt }],
    [attendance, { id: 1 }, { id: 1, tutor_id: 1, class_id: 1, student_id: 1, attendance_date: seededAt.toISOString().slice(0, 10), subject: 'All subjects', present: true, created_at: seededAt }],
    [attendance, { id: 2 }, { id: 2, tutor_id: 1, class_id: 2, student_id: 2, attendance_date: seededAt.toISOString().slice(0, 10), subject: 'All subjects', present: true, created_at: seededAt }],
    [payments, { id: 1 }, { id: 1, tutor_id: 1, student_id: 1, period: currentPeriod, amount: 900, method: 'upi', paid_at: seededAt, created_at: seededAt }],
  ];
  for (const [collection, filter, document] of seed) await collection.updateOne(filter, { $setOnInsert: document }, { upsert: true });
  for (const [name, sequence] of [['accounts', 3], ['classes', 2], ['students', 2], ['attendance', 2], ['payments', 1]]) {
    await db.collection('counters').updateOne({ _id: name }, { $max: { sequence } }, { upsert: true });
  }
  console.info('Inserted or refreshed fictional development sample records.');
  console.info('Sample password sign-in: tutor / Tutor@1234, aarav / Aarav@1234, neha / Neha@1234');
} finally {
  await mongoClient.close();
}
