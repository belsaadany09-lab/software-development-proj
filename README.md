# GymTrack

A Java console app (plus an optional window version) for a gym or sports academy: memberships, expiry checks
and attendance. Made for the CN4001 Software Development project.

**Roles:** Owner (admin), Trainer, Member.
**Private data:** phone numbers, payment status and **coach reviews**. Only the owner sees them.

## What each role can do

| Role | Can do |
|------|--------|
| Owner | Register and renew members, find members, see expiries, see **member and coach attendance**, read **coach reviews**, manage accounts, **remove a member or coach**, audit log |
| Trainer | **Clock in** with one button, see own attendance history, check in own members, see own members |
| Member | **Check in** with one button, see own membership and visits, **review own coach** (only the owner can read it) |

Member login names come from the name the owner types when registering (`Ahmed Hassan` becomes `ahmedhassan`).
The owner can also type a different username in the register form. Duplicates get a number (`ahmedhassan2`).

**Removing people.** `Manage accounts` (console) or the `Accounts` page (window) has a remove button for members and coaches.
Removing a member deletes their login, visits and reviews. Removing a coach deletes their login, clock-ins and the reviews about them;
if the coach still has members, another coach must take them over first. The owner account cannot be removed.

## Files

| File | What it does |
|------|--------------|
| `GymTrack.java` | The console program (menus). **Run this one.** |
| `GymTrackUI.java` | Optional window version with a nicer design. Uses the same rules as the console. |
| `Service.java` | All the features and **all the permission checks**. Both versions call it. |
| `Security.java` | Password hashing, validation rules, temporary passwords, audit log. |
| `Data.java` | The arrays that hold the data, the recursive binary search, loading and saving files. |

## How to run

```
javac *.java
java GymTrack        (console)
java GymTrackUI      (window)
```

Needs Java 17 or newer. In VS Code you can also press the Run button above `main` in `GymTrack.java`.

### First run

There are **no built-in usernames or passwords**. The first time the program starts it asks you to create the
owner account. After that:

1. Sign in as the owner and add a trainer (`Manage accounts` > `Add a trainer`).
2. Register a member (name, phone, plan, trainer, first payment).
3. Trainers and members get a **temporary password that is shown once**. They must choose their own password
   the first time they sign in.

Everything is saved in a `data` folder next to the program (`users.txt`, `members.txt`, `visits.txt`, `staff.txt`, `reviews.txt`, `audit.log`),
so nothing is lost when you close the program.

## Security checklist and where it is in the code

| # | Security check | Where |
|---|----------------|-------|
| 1 | Passwords are never stored. Only a salted, slow hash (PBKDF2-HMAC-SHA256, 120,000 rounds, random 16-byte salt) | `Security.hashPassword`, `Security.newSalt` |
| 2 | No passwords written in the source code. The first owner is created at first run | `Service.setupOwner` |
| 3 | Hashes are compared in constant time, and an unknown username takes as long as a wrong password | `Security.passwordMatches`, `Security.burnTime`, `Service.login` |
| 4 | Account locks for 15 minutes after 3 wrong passwords. The lock is saved, so restarting does not reset it | `Service.login`, `Data.saveUsers` |
| 5 | One generic login error. It never says whether the username or the password was wrong | `Service.LOGIN_ERROR` |
| 6 | A short delay after each failed login slows down guessing | `Service.pause` |
| 7 | Password rules: 8-64 characters, letter and digit, not a common password, must not contain the username | `Security.passwordError` |
| 8 | Temporary passwords are random, shown once, and must be changed at first sign-in | `Security.generateTempPassword`, `Service.allowed` |
| 9 | Users can change their own password (current password required). Owner can reset or unlock accounts | `Service.changePassword`, `resetPassword`, `unlockAccount` |
| 10 | Role-based access is checked **inside every feature**, not only in the menus | `Service.allowed` |
| 11 | A trainer can only see and check in their own members. A member can only see their own record. Other IDs get the same "not found" message | `Service.lookup`, `myMembership` |
| 12 | Private data (phone, trainer, payment) is only returned to the owner | `Service.memberDetails` |
| 13 | Input validation with whitelists and length limits (names, usernames, phone, plan, payment, dates, IDs); console input is capped at 100 characters | `Security.*Error`, `Security.parseMoney`, `GymTrack.readLine` |
| 14 | Safe errors: no stack traces or technical details shown to the user; bad input is asked again | `GymTrack.readInt`, `Service` messages |
| 15 | Automatic sign-out after 5 minutes of inactivity | `Service.sessionExpired`, `GymTrackUI.startIdleWatch` |
| 16 | Audit log of sign-ins, failed attempts, lockouts, access denied, registrations, renewals, check-ins. Passwords are never logged and log text is cleaned | `Security.audit`, `Security.cleanForLog` |
| 17 | Data files are validated when loaded. Damaged lines are skipped and logged. If a file cannot be read, the program refuses to start instead of overwriting it | `Data.load` |
| 18 | Files are written safely (temporary file, then replace) and restricted to the owner where the system allows it | `Data.writeLines`, `Data.ownerOnly` |
| 19 | `data/` is in `.gitignore`, so hashes and member data are never pushed to GitHub | `.gitignore` |
| 20 | No duplicate phone numbers or usernames. Fixed limits on the number of users, members, visits, staff clock-ins and reviews | `Service.registerMember`, `Data.MAX_*` |
| 21 | Coach reviews are **owner-only**: the check is inside `reviews()` and `reviewSummary()`, so trainers and other members cannot read them. Reviews are not shown in the audit log | `Service.reviews`, `Service.reviewSummary` |
| 22 | Review text is whitelisted (3-500 characters, no `|`, `<`, `>` or new lines) and a member can send one review per day | `Security.commentError`, `Service.submitReview` |
| 23 | Self check-in and coach clock-in follow the same rules as trainer check-in (role check, expiry check, once per day) and are audited | `Service.selfCheckIn`, `Service.coachClockIn` |
| 24 | Removing a member or coach is owner-only, asks for confirmation, cannot remove the owner, deletes the person's login and records, hands a coach's members to another coach, and is audited | `Service.removeAccount`, `Service.removalInfo`, `Data.removeUserAt` |

## Project requirements covered

- Variables and data types, Scanner input, if/else and switch, loops, methods
- **Recursion:** `Data.binarySearch` finds a member by ID
- Input validation, secure login, safe error messages

## Known limits (honest notes)

- Someone who can open the `data` folder on the computer can read the phone numbers and payment amounts, or edit the files.
  Passwords are safe (hashed), but a real product would use a database and encrypt the files.
- Sessions are for one person at a time on one computer. There is no network version.
- If the owner forgets the owner password, the `data` folder has to be deleted to start again.
