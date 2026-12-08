package com.campuspulse.config;

import com.campuspulse.entity.AppUser;
import com.campuspulse.entity.Department;
import com.campuspulse.entity.UserRole;
import com.campuspulse.repository.AppUserRepository;
import com.campuspulse.repository.DepartmentRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Seeds development demo accounts ONLY when non-prod, app.demo.seed=true,
 * and APP_DEMO_DEFAULT_PASSWORD is supplied via environment configuration.
 */
@Component
@Profile("!prod")
@ConditionalOnProperty(name = "app.demo.seed", havingValue = "true")
public class DemoUserSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoUserSeeder.class);

    private final AppUserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final PasswordEncoder passwordEncoder;
    private final String defaultDemoPassword;

    public DemoUserSeeder(
            AppUserRepository userRepository,
            DepartmentRepository departmentRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.demo.default-password:}") String defaultDemoPassword
    ) {
        this.userRepository = userRepository;
        this.departmentRepository = departmentRepository;
        this.passwordEncoder = passwordEncoder;
        this.defaultDemoPassword = defaultDemoPassword;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (defaultDemoPassword == null || defaultDemoPassword.isBlank()) {
            log.info("Demo user seeding skipped because APP_DEMO_DEFAULT_PASSWORD is not set.");
            return;
        }

        Department itDept = departmentRepository.findBySlug("it-services").orElse(null);
        Department adminDept = departmentRepository.findBySlug("administration").orElse(null);

        seedIfMissing("Demo Student", "student@campuspulse.local", UserRole.STUDENT, null);
        seedIfMissing("Demo IT Staff", "staff@campuspulse.local", UserRole.STAFF, itDept);
        seedIfMissing("Demo Administrator", "admin@campuspulse.local", UserRole.ADMIN, adminDept);
    }

    private void seedIfMissing(String fullName, String email, UserRole role, Department department) {
        if (userRepository.existsByEmailIgnoreCase(email)) {
            return;
        }
        AppUser user = new AppUser(
                fullName,
                email,
                passwordEncoder.encode(defaultDemoPassword),
                role,
                department
        );
        user.markEmailVerified(java.time.Instant.now());
        userRepository.save(user);
        log.info("Seeded development demo user: {} ({})", email, role);
    }
}
