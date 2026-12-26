# AdmitFlow — Decision Log

This document records the key design and technical decisions taken so far for the **AdmitFlow** backend, written in simple terms for the team to review and update as the project grows.

---

## 1. Database & IDs

### Use normal auto-incrementing number IDs (`BIGSERIAL` / `Long`)
* **Decision:** Use `BIGSERIAL` (mapped to `Long` in Java) for primary keys like `institution_id`, `branch_id`, and `user_id` instead of string IDs like `VIE_1`.
* **Why:** Numbers are faster to search and join, auto-generate safely in PostgreSQL without race conditions, and never break old records if an institution's code changes later.
* **Tenant Isolation:** Every tenant-owned table keeps an `institution_id` column so data from different colleges never mixes. If someone requests another institution's record, the API returns `404 Not Found`.

### Store `status` as text with a `CHECK` rule (not a Postgres enum)
* **Decision:** In PostgreSQL, store `institutions.status` as `VARCHAR(32)` with a `CHECK` constraint allowing only `ACTIVE`, `INACTIVE`, or `SUSPENDED`. In Java, use the `InstitutionStatus` enum mapped with `@Enumerated(EnumType.STRING)`.
* **Why:** Native Postgres enums are painful to change later in Flyway migrations. `VARCHAR` + `CHECK` gives us safety in the database while staying easy to update. Using `EnumType.STRING` in Java also prevents data corruption if enum values are reordered.

### Keep applied Flyway migrations untouched
* **Decision:** Do not edit already-applied migrations (`V1`–`V3`). Any new constraint or table change goes into a new forward migration file (e.g., `V4__...sql`).
* **Why:** Editing old migrations breaks Flyway checksums and causes issues across environments.

---

## 2. Soft Deletes & Fast Updates

### Deactivate instead of deleting rows
* **Decision:** Calling `delete(id)` on an institution changes its status to `INACTIVE` instead of deleting the row from the database.
* **Why:** Keeps historical records safe, protects foreign-key links, and supports auditability (nothing is permanently lost).

### Fast single-column status update query
* **Decision:** Use a bulk `@Modifying` JPA query (`updateStatusById`) on `InstitutionRepo` with `clearAutomatically = true` and `flushAutomatically = true` to update only the `status` column.
* **Why:** Updates status in a single database call without loading the full entity first, while keeping the JPA persistence context clean.

---

## 3. Validation, Errors & Logging

### Assume DTO validation happens at the entry point
* **Decision:** Controllers validate incoming DTOs (using `@Valid`, `@NotBlank`, etc.) for null, empty, or blank inputs. The service layer focuses on trimming/normalizing values and enforcing business rules (uniqueness, valid enum status, existence).
* **Why:** Keeps service logic clean and avoids duplicating basic input checks everywhere.

### Consistent error and response envelopes
* **Decision:**
  * API responses use the standard `ApiResponse<T>` wrapper.
  * Invalid status values throw `GeneralException("400:INVALID STATUS")`.
  * Missing records on lookup throw `NoSuchElementException` (mapped to `404`), and `changeActiveStatus` / `delete` return `boolean` so the controller responds with `404` when 0 rows are affected.

### Production-level logging only
* **Decision:** Use SLF4J logging in `InstitutionService`:
  * Log `INFO` for state changes (`create`, `update`, `status change`, `deactivate`).
  * Log `WARN` for duplicate codes, missing records, or invalid status attempts.
  * Keep read operations quiet on success so logs do not get flooded.
  * Never log sensitive personal data.

---

## 4. API Design

### Institution endpoints
* **Decision:** Expose institution CRUD and status operations under `/api/v1/institution`:
  * `POST /api/v1/institution` — Create institution
  * `GET /api/v1/institution` — List institutions
  * `GET /api/v1/institution/{id}` — Get by ID
  * `GET /api/v1/institution/by-code/{code}` — Get by code
  * `PUT /api/v1/institution/{id}` — Update details
  * `PATCH /api/v1/institution/{id}/status?status=...` — Update status
  * `DELETE /api/v1/institution/{id}` — Deactivate (soft delete)

---

## 5. Admin & Role Ownership

### Do not store `admin_user_id` on the `institutions` table
* **Decision:** Keep admin ownership in `staff_users` using `institution_id` and `role` (for example, `ADMIN` / `INSTITUTE_ADMIN`), rather than adding a single `admin_user_id` column on `institutions`.
* **Why:** People change roles or leave. Storing admins as regular staff rows makes it easy to have multiple admins, promote/demote staff, deactivate old accounts safely, and keep a clean audit trail.
* **Platform vs. Institute Admin:** A platform-level super admin sits outside any single college to onboard or manage tenants; each college's own admin is scoped to its `institution_id`.

---

## 6. Open Items (Pending Confirmation)

| Item | Current Assumption | Next Action |
| :--- | :--- | :--- |
| Official institute code for Vidyanidhi | Using `VIE` as a placeholder in dev/test (matches sample app numbers in the BRD). | Confirm with Dr. Meenal Deshpande whether `VIE` is official or if another code should be used. |
| `Branch` & `StaffUser` entities | Scoped by `institution_id` with `BIGSERIAL` PKs. | Implement entities, scoped repositories, and Task 1 cross-tenant `404` isolation tests. |
| Spring Security & RBAC | Admin-only routes will be locked down once security is wired. | Enforce role checks on all write endpoints (`POST`, `PUT`, `PATCH`, `DELETE`). |



STRICT 1 session policy cannot open 1 account on multiple tabs or multiple devices at smae time, doing so will result in only last session being counted

User profile management is not in scope as it's not documented or explicitly asked, profile in sense of application will only be saved for applicants. Apart from that no special profile data features or overheads will be maintained.

SUPER_ADMIN is the platform admin account planted by default on server bootup(initial) with a default credentials either as preferred(on time of boot up via environmnet variables) or defaulting to 
email : admin@admitflow.com
password : admitflow

users/applicants can apply freely but stuff users must be promoted to roles via ADMIN_STAFF or SUPER_ADMIN, 

1. Who can promote roles ?
  A- SUPER_ADMIN, ADMIN_STAFF
2. How do we get 1st ADMIN_STUFF ?
  A- SUPER_ADMIN registers and promotes
3. What are constraints ?
  A- 
    i. SUPER_ADMIN is Max 1
    ii.  ADMIN_STAFF after first one is assigned cannot go bellow 1
