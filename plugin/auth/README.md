# Spring JPA Admin — Authentication Plugin

Optional authentication for applications that don't otherwise require it, so the admin site can have
its own login without you wiring up Spring Security. See the
[project README](https://github.com/pocketcombats/spring-jpa-admin/tree/master/README.md#authentication-plugin)
for installation and configuration.

## Roles

The plugin seeds two authorities in its Liquibase changelog (`0001-admin-init.xml`):

- **`ROLE_JPA_ADMIN`** — required to reach the admin site at all. Enforced by the core library's method
  security; users without it get `403` on every admin endpoint.
- **`ROLE_JPA_SUPERADMIN`** — an additional, higher-privilege role that gates managing the admin accounts:
  creating, editing and deleting users and authorities, and the password-change flow.
  The *Change password* link on the password widget and the
  `GET`/`POST /admin/{model}/{id}/change-{field}` endpoints (`ChangePasswordController`) are only
  rendered and permitted for users holding it (`@Secured("ROLE_JPA_SUPERADMIN")`).

A user with `ROLE_JPA_ADMIN` but not `ROLE_JPA_SUPERADMIN` can administer entities normally and view the
admin accounts, but cannot change them or any password-typed field. Grant `ROLE_JPA_SUPERADMIN` only to
the accounts that should manage other users' credentials and authorities.

The optional default `admin` user (`spring.jpa-admin.auth.create-default-admin=true`, **never enable in
production**) is granted every seeded authority, including `ROLE_JPA_SUPERADMIN`.
