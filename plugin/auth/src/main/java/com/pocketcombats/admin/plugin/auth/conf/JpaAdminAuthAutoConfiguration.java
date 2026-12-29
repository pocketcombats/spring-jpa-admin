package com.pocketcombats.admin.plugin.auth.conf;

import com.pocketcombats.admin.core.AdminModelFormService;
import com.pocketcombats.admin.plugin.auth.persistence.SpringJpaAdminUser;
import com.pocketcombats.admin.plugin.auth.persistence.SpringJpaAdminUserRepository;
import com.pocketcombats.admin.plugin.auth.service.SpringJpaAdminAuthService;
import com.pocketcombats.admin.plugin.auth.service.SpringJpaAdminUserDetailsService;
import com.pocketcombats.admin.plugin.auth.web.AdminLoginController;
import com.pocketcombats.admin.plugin.auth.web.ChangePasswordController;
import jakarta.persistence.EntityManager;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurationPackage;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationListener;
import org.springframework.context.annotation.Bean;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.scheduling.annotation.Async;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.ForwardAuthenticationSuccessHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@AutoConfiguration
@EnableConfigurationProperties(JpaAdminAuthProperties.class)
@AutoConfigurationPackage(basePackages = "com.pocketcombats.admin.plugin.auth.persistence")
public class JpaAdminAuthAutoConfiguration implements ApplicationListener<ContextRefreshedEvent> {

    /**
     * Order of the admin {@link SecurityFilterChain}.
     * Registered near {@link Ordered#HIGHEST_PRECEDENCE}, so the admin chain receives {@code /admin/**}
     * requests even when the application defines an explicitly ordered catch-all chain of its own;
     * since it matches nothing but {@code /admin/**}, it never affects other requests.
     */
    public static final int SECURITY_FILTER_CHAIN_ORDER = Ordered.HIGHEST_PRECEDENCE + 10;

    private final EntityManager em;
    private final int passwordStrength;
    private final boolean createDefaultAdmin;


    public JpaAdminAuthAutoConfiguration(
            EntityManager em,
            JpaAdminAuthProperties properties
    ) {
        this.em = em;
        this.passwordStrength = properties.passwordStrength();
        this.createDefaultAdmin = properties.createDefaultAdmin();
    }

    @Bean
    public AdminLoginController adminLoginController(SpringJpaAdminAuthService service) {
        return new AdminLoginController(service);
    }

    @Bean
    public ChangePasswordController changePasswordController(
            AdminModelFormService adminModelFormService,
            PasswordEncoder passwordEncoder
    ) {
        return new ChangePasswordController(adminModelFormService, passwordEncoder);
    }

    @Bean
    @ConditionalOnMissingBean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(BCryptPasswordEncoder.BCryptVersion.$2B, passwordStrength);
    }

    @Bean
    public SpringJpaAdminUserRepository springJpaAdminUserRepository(EntityManager em) {
        return new SpringJpaAdminUserRepository(em);
    }

    @Bean
    public SpringJpaAdminAuthService springJpaAdminAuthService(
            SpringJpaAdminUserRepository userRepository,
            EntityManager em,
            PasswordEncoder passwordEncoder
    ) {
        return new SpringJpaAdminAuthService(userRepository, em, passwordEncoder);
    }

    public UsernamePasswordAuthenticationFilter authenticationFilter() {
        return new CustomUsernamePasswordAuthenticationFilter(createDefaultAdmin);
    }

    @Bean
    @Order(SECURITY_FILTER_CHAIN_ORDER)
    public SecurityFilterChain adminSecurityChain(HttpSecurity http, SpringJpaAdminUserRepository repository) {
        http.securityMatchers(matchers -> matchers.requestMatchers("/admin/**"))
                .userDetailsService(new SpringJpaAdminUserDetailsService(repository))
                .with(new CustomFormLoginConfigurer<>(authenticationFilter()), formLogin -> formLogin
                        .loginPage("/admin/login")
                        .loginProcessingUrl("/admin/login")
                        .failureForwardUrl("/admin/login/error")
                        .successHandler(new ForwardAuthenticationSuccessHandler("/admin/login/success"))
                )
                .logout(logout -> logout
                        .logoutUrl("/admin/logout")
                        .logoutSuccessUrl("/admin/login?logout")
                )
                .authorizeHttpRequests(requests -> {
                    requests
                            .requestMatchers("/admin/login/**").permitAll()
                            .requestMatchers("/admin/logout").permitAll()
                            .requestMatchers("/admin/**").authenticated();
                });

        return http.build();
    }

    @EventListener
    public void onApplicationReady(ApplicationReadyEvent event) {
        try {
            em.getMetamodel().entity(SpringJpaAdminUser.class);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException(
                    "Spring JPA Admin auth plugin entities are not registered. "
                            + "Most likely your app has an explicit @EntityScan annotation. "
                            + "In this case you have to add \"" + SpringJpaAdminUser.class.getPackageName()
                            + "\" to the list of packages to scan.",
                    e
            );
        }
    }

    @Async
    @Override
    public void onApplicationEvent(ContextRefreshedEvent event) {
        if (createDefaultAdmin) {
            event.getApplicationContext().getBean(SpringJpaAdminAuthService.class).createDefaultAdminUser();
        }
    }
}
