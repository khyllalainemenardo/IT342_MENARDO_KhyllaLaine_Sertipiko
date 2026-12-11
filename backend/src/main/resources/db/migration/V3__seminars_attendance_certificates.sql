-- Increment 3: seminars, registration, QR attendance, certificate templates,
-- certificates, and Google Drive connections (SRS Features 2-8).

create table if not exists public.seminars (
    seminar_id               bigint generated always as identity primary key,
    organizer_id             bigint        not null references public.users (user_id),
    approved_by              bigint        references public.users (user_id),
    title                    varchar(150)  not null,
    description              text          not null,
    venue                    varchar(150)  not null,
    start_time               timestamptz   not null,
    end_time                 timestamptz   not null,
    capacity                 integer       not null,
    status                   varchar(20)   not null default 'PENDING',
    rejection_reason         varchar(500),
    drive_folder_id          varchar(128),
    certificates_released_at timestamptz,
    created_at               timestamptz   not null default now(),
    constraint ck_seminars_time check (end_time > start_time),
    constraint ck_seminars_capacity check (capacity between 1 and 5000),
    constraint ck_seminars_status check (status in ('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED', 'COMPLETED'))
);

create index if not exists idx_seminars_organizer on public.seminars (organizer_id);
create index if not exists idx_seminars_status_start on public.seminars (status, start_time);

create table if not exists public.registrations (
    registration_id bigint generated always as identity primary key,
    seminar_id      bigint      not null references public.seminars (seminar_id),
    user_id         bigint      not null references public.users (user_id),
    status          varchar(20) not null default 'REGISTERED',
    registered_at   timestamptz not null default now(),
    cancelled_at    timestamptz,
    constraint uk_registrations_seminar_user unique (seminar_id, user_id),
    constraint ck_registrations_status check (status in ('REGISTERED', 'CANCELLED'))
);

create index if not exists idx_registrations_user on public.registrations (user_id);

create table if not exists public.attendance (
    attendance_id          bigint generated always as identity primary key,
    registration_id        bigint      not null references public.registrations (registration_id),
    check_in_at            timestamptz not null,
    check_out_at           timestamptz,
    check_in_scanned_by    bigint      not null references public.users (user_id),
    check_out_scanned_by   bigint      references public.users (user_id),
    completion_status      varchar(20) not null default 'INCOMPLETE',
    constraint uk_attendance_registration unique (registration_id),
    constraint ck_attendance_status check (completion_status in ('INCOMPLETE', 'COMPLETED'))
);

-- The template image is kept in the database (bytea) so certificate PDFs can be
-- regenerated identically for downloads at any time.
create table if not exists public.certificate_templates (
    template_id   bigint generated always as identity primary key,
    seminar_id    bigint       not null references public.seminars (seminar_id),
    image_data    bytea        not null,
    content_type  varchar(20)  not null,
    image_width   integer      not null,
    image_height  integer      not null,
    name_x        integer      not null,
    name_y        integer      not null,
    font_size     integer      not null,
    text_color    varchar(7)   not null default '#1F1D1B',
    show_details  boolean      not null default true,
    uploaded_at   timestamptz  not null default now(),
    constraint uk_certificate_templates_seminar unique (seminar_id),
    constraint ck_certificate_templates_type check (content_type in ('image/png', 'image/jpeg'))
);

-- Name, title, date, and department are copied at issue time so a certificate
-- never changes after it is released (FR-32).
create table if not exists public.certificates (
    certificate_id     bigint generated always as identity primary key,
    registration_id    bigint       not null references public.registrations (registration_id),
    verification_code  varchar(16)  not null,
    holder_name        varchar(100) not null,
    seminar_title      varchar(150) not null,
    seminar_date       timestamptz  not null,
    issuing_department varchar(120),
    drive_file_id      varchar(128),
    drive_status       varchar(20)  not null default 'PENDING',
    drive_error        varchar(500),
    email_status       varchar(20)  not null default 'PENDING',
    email_error        varchar(500),
    issued_at          timestamptz  not null default now(),
    emailed_at         timestamptz,
    constraint uk_certificates_registration unique (registration_id),
    constraint uk_certificates_code unique (verification_code),
    constraint ck_certificates_email_status check (email_status in ('PENDING', 'SENT', 'FAILED')),
    constraint ck_certificates_drive_status check (drive_status in ('PENDING', 'UPLOADED', 'FAILED', 'NOT_CONNECTED'))
);

-- Organizer's Google Drive connection. The refresh token is AES-GCM encrypted.
create table if not exists public.drive_accounts (
    drive_account_id  bigint generated always as identity primary key,
    user_id           bigint       not null references public.users (user_id) on delete cascade,
    refresh_token_enc varchar(1024) not null,
    connected_at      timestamptz  not null default now(),
    constraint uk_drive_accounts_user unique (user_id)
);

alter table public.seminars enable row level security;
alter table public.registrations enable row level security;
alter table public.attendance enable row level security;
alter table public.certificate_templates enable row level security;
alter table public.certificates enable row level security;
alter table public.drive_accounts enable row level security;

revoke all on table public.seminars from anon, authenticated;
revoke all on table public.registrations from anon, authenticated;
revoke all on table public.attendance from anon, authenticated;
revoke all on table public.certificate_templates from anon, authenticated;
revoke all on table public.certificates from anon, authenticated;
revoke all on table public.drive_accounts from anon, authenticated;
