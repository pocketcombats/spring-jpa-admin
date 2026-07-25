package com.pocketcombats.admin.conf;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.core.Ordered;

@ConfigurationProperties(prefix = "spring.jpa-admin")
public class JpaAdminProperties {

    /**
     * Gates {@link JpaAdminMethodSecurityConfiguration}. The auto-configuration reads the property
     * through this constant before binding happens, which is why {@link #isMethodSecurity()} has no
     * callers.
     */
    public static final String METHOD_SECURITY_PROPERTY = "spring.jpa-admin.method-security";

    /**
     * Gates {@link JpaAdminSecurityConfiguration}; see {@link #METHOD_SECURITY_PROPERTY} for why
     * this is a constant rather than a read of {@link #isConfigureSecurity()}.
     */
    public static final String CONFIGURE_SECURITY_PROPERTY = "spring.jpa-admin.configure-security";

    /**
     * Order of the admin auto-configuration among Spring Boot's ordered auto-configurations.
     * Defaults to the lowest precedence, so the application's own configuration takes priority.
     */
    private final int autoConfigurationOrder;

    /**
     * Whether to disable the entity change-history feature.
     */
    private final boolean disableHistory;

    /**
     * Number of recent history entries to show on the admin index page.
     */
    private final int historySize;

    /**
     * The most options a to-one field preloads into a select box. When the target has more rows, the
     * field renders as searchable autocomplete if it can, otherwise a select capped at this many
     * options (plus the current selection) with a "more exist" note. 0 always autocompletes when
     * possible; a negative value opts out entirely (an uncapped select box).
     */
    private final int maxPreloadedOptions;

    /**
     * Upper bound on the id probe that computes the "N of M" note for a truncated to-one preload.
     * Once a target table is known to exceed max-preloaded-options, the total is only counted up to
     * this many rows; past it the note reports "M+" rather than scanning the whole (by definition
     * large) table. Must be at least 1.
     */
    private final int maxCountedOptions;

    /**
     * Page size for to-one field autocomplete option queries.
     */
    private final int autocompletePageSize;

    /**
     * Whether the admin site enables @Secured method security. Set to false if the application
     * enables @Secured support itself, e.g. via its own @EnableMethodSecurity(securedEnabled = true).
     */
    private final boolean methodSecurity;

    /**
     * Whether the admin site contributes its own security filter chain configuration. Set to false
     * to manage security filter chains entirely in the application.
     */
    private final boolean configureSecurity;

    /**
     * View template overrides for the admin UI.
     */
    private final Templates templates;

    public JpaAdminProperties(
            @Nullable Integer autoConfigurationOrder,
            @DefaultValue("false") boolean disableHistory,
            @DefaultValue("10") int historySize,
            @DefaultValue("100") int maxPreloadedOptions,
            @DefaultValue("1000") int maxCountedOptions,
            @DefaultValue("20") int autocompletePageSize,
            @DefaultValue("true") boolean methodSecurity,
            @DefaultValue("true") boolean configureSecurity,
            @DefaultValue Templates templates
    ) {
        if (historySize < 0) {
            throw new IllegalArgumentException(
                    "spring.jpa-admin.history-size must not be negative: " + historySize
            );
        }
        if (maxCountedOptions < 1) {
            throw new IllegalArgumentException(
                    "spring.jpa-admin.max-counted-options must be at least 1: " + maxCountedOptions
            );
        }
        if (autocompletePageSize < 1) {
            throw new IllegalArgumentException(
                    "spring.jpa-admin.autocomplete-page-size must be at least 1: " + autocompletePageSize
            );
        }
        this.autoConfigurationOrder = autoConfigurationOrder == null
                ? Ordered.LOWEST_PRECEDENCE
                : autoConfigurationOrder;
        this.disableHistory = disableHistory;
        this.historySize = historySize;
        this.maxPreloadedOptions = maxPreloadedOptions;
        this.maxCountedOptions = maxCountedOptions;
        this.autocompletePageSize = autocompletePageSize;
        this.methodSecurity = methodSecurity;
        this.configureSecurity = configureSecurity;
        this.templates = templates;
    }


    public int getAutoConfigurationOrder() {
        return autoConfigurationOrder;
    }

    public boolean isDisableHistory() {
        return disableHistory;
    }

    public int getHistorySize() {
        return historySize;
    }

    public int getMaxPreloadedOptions() {
        return maxPreloadedOptions;
    }

    public int getMaxCountedOptions() {
        return maxCountedOptions;
    }

    public int getAutocompletePageSize() {
        return autocompletePageSize;
    }

    public boolean isMethodSecurity() {
        return methodSecurity;
    }

    public boolean isConfigureSecurity() {
        return configureSecurity;
    }

    public Templates getTemplates() {
        return templates;
    }

    /**
     * View template overrides for the admin UI.
     *
     * @param index        template name for the admin index page
     * @param list         template name for the list view
     * @param form         template name for the edit form
     * @param actionPrompt template name for the bulk-action confirmation prompt
     */
    public record Templates(
            @DefaultValue("admin/index") String index,
            @DefaultValue("admin/list") String list,
            @DefaultValue("admin/form") String form,
            @DefaultValue("admin/action") String actionPrompt
    ) {
    }
}
