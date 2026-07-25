package com.pocketcombats.admin.plugin.auth.conf;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuration properties for the admin authentication plugin.
 *
 * @param passwordStrength   BCrypt strength used to hash admin passwords
 * @param createDefaultAdmin whether to create a default "admin"/"admin" user on startup when no user exists.
 *                           Never enable this in production!
 */
@ConfigurationProperties("spring.jpa-admin.auth")
public record JpaAdminAuthProperties(
        @DefaultValue("10") int passwordStrength,
        @DefaultValue("false") boolean createDefaultAdmin
) {
}
