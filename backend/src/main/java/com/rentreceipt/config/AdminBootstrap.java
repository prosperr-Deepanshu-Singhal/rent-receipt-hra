package com.rentreceipt.config;

import com.rentreceipt.domain.AdminUser;
import com.rentreceipt.repo.AdminUserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Creates the first admin from ADMIN_USERNAME / ADMIN_PASSWORD if the table is empty. */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminBootstrap implements ApplicationRunner {

    private final AdminUserRepository repo;
    private final PasswordEncoder encoder;
    private final AppProperties props;

    @Override
    public void run(ApplicationArguments args) {
        if (repo.count() > 0) return;
        repo.save(new AdminUser(props.admin().username(), encoder.encode(props.admin().password())));
        log.info("Created admin user '{}'. Change the password outside local development.", props.admin().username());
    }
}
