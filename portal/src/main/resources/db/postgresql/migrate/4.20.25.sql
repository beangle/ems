alter table ems.usr_users add column mfa_enabled boolean default false not null;

update ems.usr_users u
set mfa_enabled = true
where exists (
  select 1 from ems.se_user_mfa_credentials c where c.user_id = u.id
);

comment on column ems.usr_users.mfa_enabled is '用户是否主动开启二次验证';
