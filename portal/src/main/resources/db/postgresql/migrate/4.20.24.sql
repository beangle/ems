create table ems.se_user_mfa_credentials (id bigint not null, confirmed_at timestamptz not null, "method" varchar(20) not null, secret_cipher varchar(500) not null, user_id bigint not null);

alter table ems.se_user_mfa_credentials add constraint idx_user_mfa_credential unique (user_id,"method");
alter table ems.se_user_mfa_credentials add constraint pk_kary98wl7hwkh09n6jhiifhwy primary key (id);

alter table ems.se_user_mfa_credentials add constraint fk_kbmuj4xbx96nl0oixutptpavd foreign key (user_id) references ems.usr_users (id);

comment on column ems.se_user_mfa_credentials."method" is '验证方式';
comment on column ems.se_user_mfa_credentials.confirmed_at is '确认时间';
comment on column ems.se_user_mfa_credentials.id is '非业务主键:auto_increment';
comment on column ems.se_user_mfa_credentials.secret_cipher is '密钥密文';
comment on column ems.se_user_mfa_credentials.user_id is '用户ID';
comment on table ems.se_user_mfa_credentials is '用户二次验证凭证';
