import { MongoClient } from 'mongodb';
import 'dotenv/config';

const uri = process.env.MONGODB_URI ?? 'mongodb://127.0.0.1:27017';
const dbName = process.env.MONGODB_DB ?? 'classmate';

export const mongoClient = new MongoClient(uri, { serverSelectionTimeoutMS: 10_000 });
await mongoClient.connect();
export const db = mongoClient.db(dbName);

await Promise.all([
  db.collection('accounts').createIndex({ phone: 1, role: 1 }, { unique: true }),
  db.collection('accounts').createIndex({ username: 1 }, { unique: true, partialFilterExpression: { username: { $type: 'string' } } }),
  db.collection('classes').createIndex({ tutor_id: 1, active: 1, name: 1 }),
  db.collection('students').createIndex({ tutor_id: 1, class_id: 1, active: 1, name: 1 }),
  db.collection('attendance').createIndex({ student_id: 1, attendance_date: 1, subject: 1 }, { unique: true }),
  db.collection('attendance').createIndex({ tutor_id: 1, attendance_date: -1, class_id: 1 }),
  db.collection('payments').createIndex({ tutor_id: 1, paid_at: -1 }),
  db.collection('payments').createIndex({ student_id: 1, paid_at: -1 }),
]);

export async function nextId(collectionName) {
  const result = await db.collection('counters').findOneAndUpdate(
    { _id: collectionName },
    { $inc: { sequence: 1 } },
    { upsert: true, returnDocument: 'after', includeResultMetadata: false },
  );
  const counter = result?.value ?? result;
  if (!counter || !Number.isSafeInteger(counter.sequence)) throw new Error(`Could not allocate an ID for ${collectionName}.`);
  return counter.sequence;
}
