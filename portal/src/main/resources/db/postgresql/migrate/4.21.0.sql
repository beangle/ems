alter table ems.usr_users add column mfa_enabled boolean default false not null;

update ems.usr_users u
set mfa_enabled = true
where exists (
  select 1 from ems.se_user_mfa_credentials c where c.user_id = u.id
);

comment on column ems.usr_users.mfa_enabled is '用户是否主动开启二次验证';

create table ems.se_user_mfa_web_authn_credentials (id bigint not null, aaguid varchar(50), attestation_object varchar(8000) not null, confirmed_at timestamptz not null, counter bigint default 0 not null, credential_id varchar(500) not null, last_used_at timestamptz, name varchar(100) not null, transports varchar(200), user_id bigint not null);

alter table ems.se_user_mfa_web_authn_credentials add constraint idx_user_webauthn_credential unique (user_id,credential_id);
alter table ems.se_user_mfa_web_authn_credentials add constraint pk_user_webauthn_credential primary key (id);

alter table ems.se_user_mfa_web_authn_credentials add constraint fk_user_webauthn_credential foreign key (user_id) references ems.usr_users (id);

comment on column ems.se_user_mfa_web_authn_credentials.aaguid is '认证器 AAGUID';
comment on column ems.se_user_mfa_web_authn_credentials.attestation_object is '注册凭证数据';
comment on column ems.se_user_mfa_web_authn_credentials.confirmed_at is '确认时间';
comment on column ems.se_user_mfa_web_authn_credentials.counter is '签名计数器';
comment on column ems.se_user_mfa_web_authn_credentials.credential_id is '凭证ID';
comment on column ems.se_user_mfa_web_authn_credentials.id is '非业务主键:auto_increment';
comment on column ems.se_user_mfa_web_authn_credentials.last_used_at is '最近使用时间';
comment on column ems.se_user_mfa_web_authn_credentials.name is '设备名称';
comment on column ems.se_user_mfa_web_authn_credentials.transports is '传输方式';
comment on column ems.se_user_mfa_web_authn_credentials.user_id is '用户ID';
comment on table ems.se_user_mfa_web_authn_credentials is '用户 WebAuthn 凭证';
