package com.solaradviser.admin;

import java.util.List;
import java.util.Locale;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import com.solaradviser.config.AppProperties;

/**
 * Admins are the user names listed in ADMIN_USERNAMES (comma-separated, in .env).
 * Listed accounts are made ADMIN when the backend starts and when they sign up.
 * Removing a name from the list does not take the role away; do that in the database.
 */
@Component
public class AdminAccounts {

    private static final Logger log = LoggerFactory.getLogger(AdminAccounts.class);

    private final JdbcTemplate jdbc;
    private final List<String> usernames;

    public AdminAccounts(JdbcTemplate jdbc, AppProperties props) {
        this.jdbc = jdbc;
        List<String> configured = props.admin() == null || props.admin().usernames() == null
                ? List.of() : props.admin().usernames();
        this.usernames = configured.stream()
                .map(u -> u.trim().toLowerCase(Locale.ROOT))
                .filter(u -> !u.isEmpty())
                .toList();
    }

    public boolean isAdmin(String username) {
        return username != null && usernames.contains(username.trim().toLowerCase(Locale.ROOT));
    }

    @EventListener(ApplicationReadyEvent.class)
    public void promoteListedUsers() {
        for (String username : usernames) {
            int changed = jdbc.update(
                    "UPDATE users SET role = 'ADMIN', updated_at = now() WHERE lower(username) = ? AND role <> 'ADMIN'",
                    username);
            if (changed > 0) {
                log.info("User '{}' is now an admin (from ADMIN_USERNAMES)", username);
            }
        }
    }
}
