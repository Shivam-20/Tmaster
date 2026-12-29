# ClassMate product plan

## Users

- **Tutor/admin:** owns a tuition center, manages classes, subjects, students, attendance, fees, and notices.
- **Student:** views their own schedule, attendance, fee status, and tutor notices.
- **Parent/guardian:** views linked student records and can contact the tutor.

## Screen map

### Tutor app

1. Dashboard: collection summary, amount due, attendance today, and shortcuts.
2. Classes: class list, subject list, batch schedule, and monthly fee defaults.
3. Add/edit class: class name, subjects, meeting days and times, default fee.
4. Students: searchable directory with class, subject, and fee filters.
5. Add/edit student: name, class, subjects, date of birth, address, guardian name and phone, alternate phone, and fee.
6. Student profile: contact actions, address, attendance, fee status, payment history, and notes.
7. Attendance: select class/date, mark present or absent, and save.
8. Fees: record payment, review dues, and send reminders.

### Student and parent app

1. Login: choose student or parent, verify registered mobile by OTP.
2. Home: next class, attendance summary, fee status, and tutor notices.
3. Attendance: read-only calendar and subject filter.
4. Fees: due dates, payment history, and receipts.
5. Profile: student details and guardian contact; parent can switch between linked children.
6. Contact tutor: call or WhatsApp action.

## Core data model

- **Center:** name, owner, timezone, contact details.
- **User:** role, verified mobile, center membership, status.
- **Class:** center, display name, subjects, schedule, default monthly fee.
- **Student:** center, class, subjects, name, date of birth, address, guardian details, alternate contact, status.
- **Attendance record:** student, class, subject (optional), date, present/absent, marked by.
- **Fee record:** student, billing period, amount due, amount paid, payment date, payment method, receipt reference.
- **Notice:** center/class/student audience, title, message, created date.

## Design direction

Warm ivory surfaces, deep navy text, teal primary actions, seafoam for positive states, amber for fee attention, and coral for absent/error states. Keep tutor workflows fast and student/parent screens read-only for attendance and records.

## Decisions to settle before backend implementation

- OTP provider and monthly SMS cost.
- Whether the first release supports one tutor per center or multiple staff accounts.
- Whether fees are only tracked in-app or collected through a payment provider.
- Data retention and backup approach for student contact and address details.
