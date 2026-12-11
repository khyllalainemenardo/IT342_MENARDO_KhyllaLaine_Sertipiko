-- ISS-02: login lockouts and rate limits are stored in the database so they
-- survive a backend restart (they were kept in memory before).
create table if not exists public.rate_limit_counters (
    counter_key  varchar(300) primary key,
    window_start timestamptz  not null,
    hits         integer      not null default 0,
    locked_until timestamptz,
    updated_at   timestamptz  not null default now(),
    constraint ck_rate_limit_counters_hits check (hits >= 0)
);

create index if not exists idx_rate_limit_counters_updated on public.rate_limit_counters (updated_at);

alter table public.rate_limit_counters enable row level security;
revoke all on table public.rate_limit_counters from anon, authenticated;
